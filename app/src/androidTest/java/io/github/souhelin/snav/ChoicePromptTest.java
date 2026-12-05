package io.github.souhelin.snav;

import static org.junit.Assert.*;

import android.os.SystemClock;
import android.view.View;
import android.widget.ListView;
import androidx.appcompat.app.AlertDialog;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.radiobutton.MaterialRadioButton;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mozilla.gecko.util.GeckoBundle;
import org.mozilla.geckoview.GeckoSession;
import org.mozilla.geckoview.GeckoSession.PromptDelegate.*;

/** Tests real Gecko prompt objects and MDC surfaces without changing production visibility. */
@RunWith(AndroidJUnit4.class)
public class ChoicePromptTest {
    static final class Prompt extends ChoicePrompt {
        String[] confirmed;
        int dismissals;
        Prompt(int type, Choice... choices) {
            super("choice-test", "Untrusted page title", null, type, choices, new Observer() {});
        }
        @Override public PromptResponse confirm(String[] ids) {
            confirmed = ids;
            return super.confirm(ids);
        }
        @Override public PromptResponse dismiss() {
            dismissals++;
            return super.dismiss();
        }
    }

    static ChoicePrompt.Choice choice(String id, boolean selected, boolean disabled, boolean separator,
                                      ChoicePrompt.Choice... children) {
        try {
            GeckoBundle data = bundle(id, selected, disabled, separator);
            if (children.length > 0) {
                GeckoBundle[] nested = new GeckoBundle[children.length];
                // Read only public Gecko metadata; exercise Gecko's actual constructor/parser.
                for (int i = 0; i < children.length; i++) {
                    ChoicePrompt.Choice child = children[i];
                    nested[i] = bundle(child.id, child.selected, child.disabled, child.separator);
                }
                data.putBundleArray("items", nested);
            }
            Constructor<ChoicePrompt.Choice> constructor = ChoicePrompt.Choice.class.getDeclaredConstructor(GeckoBundle.class);
            constructor.setAccessible(true);
            return constructor.newInstance(data);
        } catch (Exception error) { throw new AssertionError(error); }
    }

    static GeckoBundle bundle(String id, boolean selected, boolean disabled, boolean separator) {
        GeckoBundle bundle = new GeckoBundle();
        bundle.putString("id", id);
        // Deliberately duplicate all labels: confirmation must use IDs, never visible text.
        bundle.putString("label", "Opção");
        bundle.putBoolean("selected", selected);
        bundle.putBoolean("disabled", disabled);
        bundle.putBoolean("separator", separator);
        return bundle;
    }

    static AlertDialog dialog(GeckoPromptController controller) {
        try {
            Field pending = GeckoPromptController.class.getDeclaredField("pending");
            pending.setAccessible(true);
            Object value = pending.get(controller);
            assertNotNull("Prompt já finalizado", value);
            Field window = value.getClass().getDeclaredField("dialog");
            window.setAccessible(true);
            return (AlertDialog) window.get(value);
        } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
    }

    static ListView list(AlertDialog dialog) {
        return dialog.getWindow().getDecorView().findViewWithTag("snav_choice_list");
    }

    static void click(ListView list, int position) {
        assertTrue("Linha deveria estar habilitada", list.getAdapter().isEnabled(position));
        View row = list.getAdapter().getView(position, null, list);
        assertTrue(list.performItemClick(row, position, position));
    }

    @Test public void singleUsesRadioAndReturnsIdOnlyOnce() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                GeckoSession session = new GeckoSession();
                GeckoPromptController controller = new GeckoPromptController(activity, session, () -> "https://example.test/", () -> true);
                Prompt prompt = new Prompt(ChoicePrompt.Type.SINGLE, choice("a", true, false, false), choice("b", false, false, false));
                controller.onChoicePrompt(session, prompt);
                AlertDialog window = dialog(controller);
                ListView rows = list(window);
                assertTrue(rows.getAdapter().getView(0, null, rows) instanceof MaterialRadioButton);
                assertTrue(((MaterialRadioButton) rows.getAdapter().getView(0, null, rows)).isChecked());
                click(rows, 1);
                assertArrayEquals(new String[] {"b"}, prompt.confirmed);
                assertTrue(prompt.isComplete());
                assertEquals(0, prompt.dismissals);
                assertFalse(window.isShowing());
                controller.close();
            });
        }
    }

    @Test public void multiplePreservesGroupsDisabledSelectionAndEmptySelection() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            GeckoPromptController[] controller = new GeckoPromptController[1];
            GeckoSession[] session = new GeckoSession[1];
            Prompt prompt = new Prompt(ChoicePrompt.Type.MULTIPLE,
                choice("group", false, true, false, choice("locked", true, false, false)),
                choice("a", true, false, false), choice("b", false, false, false));
            Prompt empty = new Prompt(ChoicePrompt.Type.MULTIPLE, choice("a", true, false, false));
            scenario.onActivity(activity -> {
                session[0] = new GeckoSession();
                controller[0] = new GeckoPromptController(activity, session[0], () -> "https://example.test/", () -> true);
                controller[0].onChoicePrompt(session[0], prompt);
                AlertDialog window = dialog(controller[0]);
                ListView rows = list(window);
                assertFalse(rows.getAdapter().isEnabled(0));
                assertFalse(rows.getAdapter().isEnabled(1));
                assertTrue(rows.getAdapter().getView(2, null, rows) instanceof MaterialCheckBox);
                click(rows, 2); click(rows, 3);
                assertNull(prompt.confirmed);
                window.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            });
            // AlertController dispatches button callbacks through its Handler, not inline.
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            assertArrayEquals(new String[] {"locked", "b"}, prompt.confirmed);
            scenario.onActivity(activity -> {
                controller[0].onChoicePrompt(session[0], empty);
                click(list(dialog(controller[0])), 0);
                dialog(controller[0]).getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            });
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            assertArrayEquals(new String[0], empty.confirmed);
            scenario.onActivity(activity -> controller[0].close());
        }
    }

    @Test public void menuHandlesSeparatorsDisabledItemsSubmenuAndBack() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                GeckoSession session = new GeckoSession();
                GeckoPromptController controller = new GeckoPromptController(activity, session, () -> null, () -> true);
                Prompt prompt = new Prompt(ChoicePrompt.Type.MENU, choice("separator", false, false, true),
                    choice("disabled", false, true, false),
                    choice("submenu", false, false, false, choice("leaf", true, false, false)));
                controller.onChoicePrompt(session, prompt);
                AlertDialog window = dialog(controller);
                ListView rows = list(window);
                assertFalse(rows.getAdapter().isEnabled(0)); assertFalse(rows.getAdapter().isEnabled(1));
                click(rows, 2);
                assertNull(prompt.confirmed);
                assertEquals(1, rows.getAdapter().getCount());
                assertEquals(View.VISIBLE, window.getButton(AlertDialog.BUTTON_NEUTRAL).getVisibility());
                window.getButton(AlertDialog.BUTTON_NEUTRAL).performClick();
                assertEquals(3, rows.getAdapter().getCount());
                click(rows, 2); click(rows, 0);
                assertArrayEquals(new String[] {"leaf"}, prompt.confirmed);
                controller.close();
            });
        }
    }

    @Test public void updatesReplaceUiAndCancelNeverConfirmsOrCompletesTwice() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                GeckoSession session = new GeckoSession();
                GeckoPromptController controller = new GeckoPromptController(activity, session, () -> null, () -> true);
                Prompt initial = new Prompt(ChoicePrompt.Type.SINGLE, choice("old", true, false, false));
                controller.onChoicePrompt(session, initial);
                AlertDialog old = dialog(controller);
                Prompt updated = new Prompt(ChoicePrompt.Type.SINGLE, choice("new", true, false, false));
                initial.getDelegate().onPromptUpdate(updated);
                assertFalse(old.isShowing());
                assertFalse(initial.isComplete());
                click(list(dialog(controller)), 0);
                assertArrayEquals(new String[] {"new"}, updated.confirmed);
                assertNull(initial.confirmed);
                for (int mode : new int[] {ChoicePrompt.Type.MENU, ChoicePrompt.Type.SINGLE, ChoicePrompt.Type.MULTIPLE}) {
                    Prompt cancel = new Prompt(mode, choice("a", true, false, false));
                    controller.onChoicePrompt(session, cancel);
                    dialog(controller).cancel();
                    controller.cancelPending();
                    assertEquals(1, cancel.dismissals);
                    assertNull(cancel.confirmed);
                }
                Prompt tab = new Prompt(ChoicePrompt.Type.SINGLE, choice("a", true, false, false));
                controller.onChoicePrompt(session, tab);
                controller.setActiveSession(new GeckoSession());
                assertEquals(1, tab.dismissals);
                Prompt background = new Prompt(ChoicePrompt.Type.SINGLE, choice("a", false, false, false));
                controller.onChoicePrompt(session, background);
                assertEquals(1, background.dismissals);
                controller.close();
            });
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
        }
    }

    @Test public void queuedOldWindowCancellationCannotDismissUpdatedPrompt() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            GeckoPromptController[] controller = new GeckoPromptController[1];
            Prompt initial = new Prompt(ChoicePrompt.Type.SINGLE, choice("old", true, false, false));
            Prompt updated = new Prompt(ChoicePrompt.Type.SINGLE, choice("new", true, false, false));
            scenario.onActivity(activity -> {
                GeckoSession session = new GeckoSession();
                controller[0] = new GeckoPromptController(activity, session, () -> null, () -> true);
                controller[0].onChoicePrompt(session, initial);
                dialog(controller[0]).cancel(); // posts its OnCancel/OnDismiss messages
                initial.getDelegate().onPromptUpdate(updated); // replace before messages dispatch
            });
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                assertFalse(updated.isComplete());
                assertTrue(dialog(controller[0]).isShowing());
                click(list(dialog(controller[0])), 0);
                assertArrayEquals(new String[] {"new"}, updated.confirmed);
                controller[0].close();
            });
        }
    }

    @Test public void choiceListIsMeasuredAndPauseDismissalIsScoped() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            final GeckoPromptController[] controller = new GeckoPromptController[1];
            final Prompt prompt = new Prompt(ChoicePrompt.Type.SINGLE, choice("a", true, false, false));
            scenario.onActivity(activity -> {
                GeckoSession session = new GeckoSession();
                controller[0] = new GeckoPromptController(activity, session, () -> null, () -> true);
                controller[0].onChoicePrompt(session, prompt);
            });
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            SystemClock.sleep(150);
            scenario.onActivity(activity -> {
                ListView rows = list(dialog(controller[0]));
                assertTrue("Lista sem altura", rows.getHeight() > 0);
                controller[0].cancelChoicePrompt();
                assertEquals(1, prompt.dismissals);
                controller[0].close();
            });
        }
    }
}
