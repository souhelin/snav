package io.github.souhelin.snav;

import static org.junit.Assert.*;

import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.EditText;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.material.card.MaterialCardView;
import java.lang.reflect.Field;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Predicate;
import org.json.JSONArray;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mozilla.geckoview.GeckoSession;
import org.mozilla.geckoview.GeckoSessionSettings;

/** Stage 1 only: real Activity operations/Gecko identities, UI drag and native navigation. */
@RunWith(AndroidJUnit4.class)
public class TabManagementTest {
    private final PrivateBrowsingTest preferences = new PrivateBrowsingTest();
    @Before public void before() { preferences.notificationsAllowed(); }
    @After public void after() { preferences.restoreTabs(); }
    private static Object field(Object target, String name) { return PrivateBrowsingTest.field(target, name); }
    private static void set(Object target, String name, Object value) {
        try { Field f = target.getClass().getDeclaredField(name); f.setAccessible(true); f.set(target, value); }
        catch (ReflectiveOperationException error) { throw new AssertionError(error); }
    }
    private static void call(MainActivity a, String method, int... values) {
        Class<?>[] types = new Class<?>[values.length]; Object[] args = new Object[values.length];
        for (int i = 0; i < values.length; i++) { types[i] = int.class; args[i] = values[i]; }
        PrivateBrowsingTest.invoke(a, method, types, args);
    }
    private static List<?> tabs(MainActivity a) { return (List<?>) field(a, "browserTabs"); }
    private static List<?> recent(MainActivity a) { return (List<?>) field(a, "recentlyClosedTabs"); }
    private static GeckoEngineController engine(MainActivity a) { return PrivateBrowsingTest.engine(a); }
    private static GeckoSession session(Object tab) { return (GeckoSession) field(tab, "geckoSession"); }
    private static void create(MainActivity a, String title) {
        call(a, "createBrowserTab");
        set(tabs(a).get(tabs(a).size() - 1), "title", title);
    }
    private static View find(View root, Predicate<View> predicate) {
        if (root.getVisibility() != View.VISIBLE) return null;
        if (predicate.test(root)) return root;
        if (root instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) root).getChildCount(); i++) {
            View found = find(((ViewGroup) root).getChildAt(i), predicate);
            if (found != null) return found;
        }
        return null;
    }
    private static View host(MainActivity a) { return a.findViewById(R.id.snav_snackbar_host); }
    private static View description(View root, String label) {
        return find(root, v -> label.equals(v.getContentDescription()));
    }
    private static View card(MainActivity a, String title) {
        return find(host(a), v -> v instanceof MaterialCardView && v.getContentDescription() != null
            && v.getContentDescription().toString().contains(title));
    }
    private static void click(View view) { assertNotNull(view); assertTrue(view.performClick()); }
    private static void menu(MainActivity a, String label) {
        click(description(host(a), "Mais opções de abas"));
        click(description(host(a), label));
    }

    @Test public void reorderRetainsSelectedObjectSessionsAndPersistsTheNewOrder() throws Exception {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(a -> {
                set(tabs(a).get(0), "title", "Primeira");
                create(a, "Segunda"); create(a, "Terceira");
                Object first = tabs(a).get(0), second = tabs(a).get(1), selected = tabs(a).get(2);
                GeckoSession active = engine(a).getSession(), firstSession = session(first);
                call(a, "moveBrowserTab", 0, 2);
                assertSame(first, tabs(a).get(2)); assertSame(second, tabs(a).get(0));
                assertSame(selected, tabs(a).get((Integer) field(a, "activeBrowserTab")));
                assertSame(active, engine(a).getSession()); assertSame(firstSession, session(first));
                call(a, "moveBrowserTab", 1, 0); // Move the active object itself.
                assertSame(active, engine(a).getSession()); assertEquals(0, field(a, "activeBrowserTab"));
                call(a, "moveBrowserTab", -1, 0); call(a, "moveBrowserTab", 0, 12);
                assertEquals(3, tabs(a).size());
                try {
                    JSONArray saved = new JSONArray(a.getSharedPreferences("Dados", 0).getString("browser_tabs_v1", "[]"));
                    assertEquals("Terceira", saved.getJSONObject(0).getString("title"));
                    assertEquals("Segunda", saved.getJSONObject(1).getString("title"));
                    assertEquals("Primeira", saved.getJSONObject(2).getString("title"));
                    assertEquals(0, a.getSharedPreferences("Dados", 0).getInt("browser_active_tab_v1", -1));
                } catch (org.json.JSONException error) { throw new AssertionError(error); }
            });
            scenario.recreate();
            scenario.onActivity(a -> {
                assertEquals(3, tabs(a).size());
                assertEquals("Terceira", field(tabs(a).get(0), "title"));
                assertEquals("Primeira", field(tabs(a).get(2), "title"));
            });
        }
    }

    @Test public void duplicateAndReopenUseFreshSessionsAndPreserveDesktopMode() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(a -> {
                Object original = tabs(a).get(0);
                set(original, "desktopMode", true); engine(a).setDesktopMode(true);
                GeckoSession source = engine(a).getSession();
                call(a, "showTabsBottomSheet"); menu(a, "Duplicar aba atual");
                assertEquals(2, tabs(a).size());
                GeckoSession duplicate = engine(a).getSession();
                assertNotSame(source, duplicate); assertTrue(source.isOpen());
                assertEquals(GeckoSessionSettings.USER_AGENT_MODE_DESKTOP, duplicate.getSettings().getUserAgentMode());
                call(a, "closeBrowserTab", 1);
                assertFalse(duplicate.isOpen()); assertFalse(engine(a).ownsSession(duplicate));
                assertEquals(1, recent(a).size());
                Object snapshot = recent(a).get(0);
                assertNull(session(snapshot)); assertNull(field(snapshot, "thumbnail"));
                menu(a, "Reabrir última aba fechada");
                GeckoSession reopened = engine(a).getSession();
                assertNotSame(duplicate, reopened); assertNotSame(source, reopened);
                assertTrue((Boolean) field(tabs(a).get(1), "desktopMode"));
                assertEquals(GeckoSessionSettings.USER_AGENT_MODE_DESKTOP, reopened.getSettings().getUserAgentMode());
                assertTrue(recent(a).isEmpty());
            });
        }
    }

    @Test public void closeOthersKeepsTheExactSelectedSessionAndClosesAllOthers() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(a -> {
                GeckoSession first = engine(a).getSession();
                create(a, "Manter"); Object keep = tabs(a).get(1); GeckoSession kept = session(keep);
                create(a, "Fechar"); GeckoSession last = engine(a).getSession();
                call(a, "switchBrowserTab", 1);
                call(a, "showTabsBottomSheet"); menu(a, "Fechar outras abas");
                assertEquals(1, tabs(a).size()); assertSame(keep, tabs(a).get(0));
                assertSame(kept, engine(a).getSession()); assertTrue(kept.isOpen());
                assertFalse(first.isOpen()); assertFalse(last.isOpen());
                assertFalse(engine(a).ownsSession(first)); assertFalse(engine(a).ownsSession(last));
                assertEquals(2, recent(a).size()); assertEquals(0, field(a, "activeBrowserTab"));
                // Simulate an already-queued callback after disposal: it must not resurrect a tab.
                last.getProgressDelegate().onPageStop(last, true);
                assertEquals(1, tabs(a).size()); assertSame(kept, engine(a).getSession());
            });
        }
    }

    @Test public void recentsAreBoundedLifoAndLimitDoesNotConsumeThem() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(a -> {
                for (int i = 0; i < 14; i++) {
                    create(a, "Fechada " + i); call(a, "closeBrowserTab", 1);
                }
                assertEquals(12, recent(a).size());
                assertEquals("Fechada 2", field(recent(a).get(0), "title"));
                for (int i = 1; i < 12; i++) create(a, "Aberta " + i);
                GeckoSession active = engine(a).getSession();
                call(a, "duplicateBrowserTab", 0); call(a, "reopenClosedBrowserTab"); call(a, "createBrowserTab");
                assertEquals(12, tabs(a).size()); assertEquals(12, recent(a).size());
                assertSame(active, engine(a).getSession());
                call(a, "closeBrowserTab", 11); // Recent stack remains bounded.
                call(a, "reopenClosedBrowserTab"); assertEquals(12, tabs(a).size());
                assertEquals("Aberta 11", field(tabs(a).get(11), "title"));
                call(a, "closeAllBrowserTabs");
                assertEquals(1, tabs(a).size()); assertEquals(12, recent(a).size());
                for (Object snapshot : recent(a)) { assertNull(session(snapshot)); assertNull(field(snapshot, "thumbnail")); }
                call(a, "reopenClosedBrowserTab");
                assertEquals("Aberta 11", field(tabs(a).get(1), "title"));
            });
        }
    }

    @Test public void privateDuplicatesNeverEnterRecentsAndMixedReorderingDoesNotChangeContexts() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(a -> {
                GeckoSession normal = engine(a).getSession();
                PrivateBrowsingTest.open(a);
                GeckoSession privateSource = engine(a).getSession();
                call(a, "duplicateBrowserTab", 1);
                GeckoSession copy = engine(a).getSession();
                assertNotSame(privateSource, copy); assertTrue(copy.getSettings().getUsePrivateMode());
                assertEquals(privateSource.getSettings().getContextId(), copy.getSettings().getContextId());
                call(a, "moveBrowserTab", 2, 0);
                assertSame(copy, engine(a).getSession()); assertSame(copy, session(tabs(a).get(0)));
                assertFalse(normal.getSettings().getUsePrivateMode());
                call(a, "closeOtherBrowserTabs", 0);
                assertFalse(privateSource.isOpen()); assertFalse(normal.isOpen());
                assertEquals(1, recent(a).size()); assertFalse((Boolean) field(recent(a).get(0), "privateMode"));
                call(a, "closeBrowserTab", 0);
                assertFalse(copy.isOpen()); assertFalse(engine(a).getSession().getSettings().getUsePrivateMode());
                assertEquals(1, recent(a).size());
                assertFalse(a.getSharedPreferences("Dados", 0).getString("browser_tabs_v1", "").contains("Anônima"));
            });
        }
    }

    @Test public void searchAndStaleCardCallbacksResolveTabIdentityAfterReordering() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(a -> {
                create(a, "Procurada"); Object wanted = tabs(a).get(1); GeckoSession expected = session(wanted);
                create(a, "Outra"); call(a, "showTabsBottomSheet");
                View oldCard = card(a, "Procurada"); assertNotNull(oldCard);
                call(a, "moveBrowserTab", 1, 0);
                click(oldCard); assertSame(expected, engine(a).getSession());
                call(a, "showTabsBottomSheet");
                click(description(host(a), "Pesquisar em abas"));
                View panel = (View) field(field(a, "activePanel"), "frame");
                EditText input = (EditText) find(panel, v -> v instanceof EditText);
                assertNotNull(input); input.setText("Procurada");
                View result = card(a, "Procurada"); assertNotNull(result);
                assertFalse(result.isLongClickable()); // Searching must never reorder the backing list.
                click(result); assertSame(expected, engine(a).getSession());
                assertSame(wanted, tabs(a).get(0));
            });
        }
    }

    @Test public void accessibilityAndRealLongPressDragReorderTheExistingGrid() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            final View[] pair = new View[2]; final Object[] identities = new Object[2];
            scenario.onActivity(a -> {
                set(tabs(a).get(0), "title", "Arrastar A"); create(a, "Arrastar B");
                identities[0] = tabs(a).get(0); identities[1] = tabs(a).get(1);
                call(a, "showTabsBottomSheet");
                View first = card(a, "Arrastar A");
                AccessibilityNodeInfo node = first.createAccessibilityNodeInfo();
                int move = 0;
                for (AccessibilityNodeInfo.AccessibilityAction action : node.getActionList())
                    if ("Mover aba para depois".equals(action.getLabel())) move = action.getId();
                assertNotEquals(0, move); assertTrue(first.performAccessibilityAction(move, null));
                assertSame(identities[0], tabs(a).get(1));
                pair[0] = card(a, "Arrastar A"); pair[1] = card(a, "Arrastar B");
            });
            await(scenario, a -> a.hasWindowFocus() && pair[0].isShown() && pair[0].getWidth() > 0,
                "Tab grid did not acquire window focus/layout");
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            int[][] bounds = {new int[2], new int[2]};
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
                for (int i = 0; i < 2; i++) {
                    pair[i].getLocationOnScreen(bounds[i]);
                    bounds[i][0] += pair[i].getWidth() / 2;
                    bounds[i][1] += pair[i].getHeight() * 3 / 4; // Preview, not the close button.
                }
            });
            long start = SystemClock.uptimeMillis();
            pointer(start, MotionEvent.ACTION_DOWN, bounds[0][0], bounds[0][1]);
            SystemClock.sleep(ViewConfiguration.getLongPressTimeout() + 250);
            for (int i = 1; i <= 16; i++) {
                pointer(start, MotionEvent.ACTION_MOVE,
                    bounds[0][0] + (bounds[1][0] - bounds[0][0]) * i / 16f,
                    bounds[0][1] + (bounds[1][1] - bounds[0][1]) * i / 16f);
                SystemClock.sleep(30);
            }
            pointer(start, MotionEvent.ACTION_UP, bounds[1][0], bounds[1][1]);
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(a -> {
                assertSame(identities[0], tabs(a).get(0)); assertSame(identities[1], tabs(a).get(1));
                assertSame(session(identities[1]), engine(a).getSession());
            });
        }
    }
    private static void pointer(long start, int action, float x, float y) {
        MotionEvent event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, x, y, 0);
        // Native drag installs a system-owned input window. sendPointerSync targets
        // the app UID and rejects MOVE events there; UiAutomation injects the real
        // gesture across that system window without replacing the drag callbacks.
        event.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN);
        assertTrue(InstrumentationRegistry.getInstrumentation().getUiAutomation().injectInputEvent(event, true));
        event.recycle();
    }

    private static void await(ActivityScenario<MainActivity> scenario, Predicate<MainActivity> condition, String message) {
        long deadline = SystemClock.uptimeMillis() + 60000;
        AtomicBoolean ready = new AtomicBoolean();
        do {
            scenario.onActivity(a -> ready.set(condition.test(a)));
            if (ready.get()) return;
            SystemClock.sleep(50);
        } while (SystemClock.uptimeMillis() < deadline);
        fail(message);
    }

    private static boolean snapshotAt(GeckoSession.SessionState state, String uri) {
        if (state == null || state.isEmpty()) return false;
        int index = state.getCurrentIndex();
        return index >= 0 && index < state.size() && uri.equals(state.get(index).getUri());
    }

    @Test public void realNativeHistorySurvivesDuplicateReorderCloseAndReopenIndependently() {
        String first = "https://example.com/#snav-tabs-first", second = "https://example.com/#snav-tabs-second";
        GeckoSession[] sessions = new GeckoSession[2];
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(a -> { sessions[0] = engine(a).getSession(); engine(a).loadUri(first, false); });
            await(scenario, a -> first.equals(engine(a).getCurrentUri()) && !engine(a).isPageLoading(sessions[0]), "First page did not load");
            await(scenario, a -> snapshotAt(engine(a).getSessionState(), first), "First native snapshot did not arrive");
            scenario.onActivity(a -> {
                try {
                    // A genuinely native but stale snapshot must not replace a newer URL.
                    Class<?> type = tabs(a).get(0).getClass();
                    java.lang.reflect.Constructor<?> constructor = type.getDeclaredConstructor(
                        String.class, String.class, GeckoSession.SessionState.class);
                    constructor.setAccessible(true);
                    Object stale = constructor.newInstance("New document", second, engine(a).getSessionState());
                    Object copy = PrivateBrowsingTest.invoke(a, "copyBrowserTab", new Class<?>[]{type}, stale);
                    assertEquals(second, field(copy, "url")); assertNull(field(copy, "state"));
                    assertNull(session(copy));
                } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
                engine(a).loadUri(second, false);
            });
            await(scenario, a -> {
                GeckoSession.SessionState state = engine(a).getSessionState();
                return second.equals(engine(a).getCurrentUri()) && engine(a).canGoBack()
                    && snapshotAt(state, second);
            }, "Native history snapshot did not arrive");
            scenario.onActivity(a -> { call(a, "duplicateBrowserTab", 0); sessions[1] = engine(a).getSession(); });
            await(scenario, a -> second.equals(engine(a).getCurrentUri()) && engine(a).canGoBack(), "Duplicate did not restore native history");
            scenario.onActivity(a -> { assertNotSame(sessions[0], sessions[1]); engine(a).goBack(); });
            await(scenario, a -> first.equals(engine(a).getCurrentUri()) && engine(a).canGoForward(), "Duplicate back navigation failed");
            scenario.onActivity(a -> {
                call(a, "switchBrowserTab", 0);
                assertEquals(second, engine(a).getCurrentUri());
                call(a, "moveBrowserTab", 0, 1); assertSame(sessions[0], engine(a).getSession());
                call(a, "switchBrowserTab", 0); engine(a).goForward();
            });
            await(scenario, a -> second.equals(engine(a).getCurrentUri())
                && snapshotAt(engine(a).getSessionState(), second), "Duplicate forward navigation failed");
            scenario.onActivity(a -> call(a, "closeBrowserTab", 0));
            scenario.onActivity(a -> {
                assertFalse(sessions[1].isOpen()); assertSame(sessions[0], engine(a).getSession());
                call(a, "reopenClosedBrowserTab"); assertNotSame(sessions[1], engine(a).getSession());
            });
            await(scenario, a -> second.equals(engine(a).getCurrentUri()) && engine(a).canGoBack(), "Reopened tab lost available native history");
        }
    }
}
