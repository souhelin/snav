package io.github.souhelin.snav;

import static org.junit.Assert.*;

import android.app.Dialog;
import android.content.Context;
import android.os.SystemClock;
import android.view.ContextThemeWrapper;
import android.view.View;
import android.widget.TextView;
import androidx.lifecycle.Lifecycle;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.snackbar.Snackbar;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class SnackbarFeedbackTest {
    private static void awaitMessage(ActivityScenario<MainActivity> scenario, Dialog window, String expected) {
        AtomicBoolean found = new AtomicBoolean();
        long deadline = SystemClock.uptimeMillis() + 5000;
        do {
            scenario.onActivity(activity -> {
                TextView text = window == null
                    ? activity.findViewById(com.google.android.material.R.id.snackbar_text)
                    : window.findViewById(com.google.android.material.R.id.snackbar_text);
                found.set(text != null && text.isShown() && expected.contentEquals(text.getText()));
            });
            if (found.get()) break;
            SystemClock.sleep(25);
        } while (SystemClock.uptimeMillis() < deadline);
        assertTrue("Snackbar não encontrado na janela esperada: " + expected, found.get());
    }

    @Test public void legacyHelpersAndApplicationContextUseSnackbarOnMainThread() throws Exception {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> activity.showMessage("Mensagem da Activity"));
            awaitMessage(scenario, null, "Mensagem da Activity");
            scenario.onActivity(activity -> SketchwareUtil.showMessage(
                new ContextThemeWrapper(activity, R.style.AppTheme), "Contexto com tema"));
            awaitMessage(scenario, null, "Contexto com tema");
            Context application = InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();
            Thread worker = new Thread(() -> SketchwareUtil.showMessage(application, "Operação concluída"));
            worker.start();
            worker.join(5000);
            assertFalse(worker.isAlive());
            awaitMessage(scenario, null, "Operação concluída");
            scenario.onActivity(activity -> SketchwareUtil.CustomToast(activity, "Utilitário legado", 0, 12, 0, 0, 1));
            awaitMessage(scenario, null, "Utilitário legado");
            scenario.onActivity(activity -> SketchwareUtil.CustomToastWithIcon(activity, "Utilitário com ícone legado",
                0, 12, 0, 0, 1, R.drawable.ms_check));
            awaitMessage(scenario, null, "Utilitário com ícone legado");
        }
    }

    @Test public void feedbackUsesVisibleDialogThenSheetThenActivityWithoutChangingDismissCallbacks() {
        AtomicReference<BottomSheetDialog> sheet = new AtomicReference<>();
        AtomicReference<androidx.appcompat.app.AlertDialog> dialog = new AtomicReference<>();
        AtomicBoolean sheetDismissed = new AtomicBoolean();
        AtomicBoolean dialogDismissed = new AtomicBoolean();
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            try {
                scenario.onActivity(activity -> {
                    BottomSheetDialog window = SnavSnackbar.track(new BottomSheetDialog(activity));
                    TextView body = new TextView(activity);
                    body.setText("Conteúdo da folha");
                    body.setMinHeight(300);
                    window.setContentView(body);
                    window.setOnDismissListener(ignored -> sheetDismissed.set(true));
                    sheet.set(window);
                    window.show();
                    activity.showFeedback("Mensagem na folha", Snackbar.LENGTH_LONG);
                });
                awaitMessage(scenario, sheet.get(), "Mensagem na folha");
                scenario.onActivity(activity -> {
                    // Builder.show() must register the dialog through the overridden create().
                    dialog.set(SnavSnackbar.dialogBuilder(activity).setTitle("Diálogo")
                        .setMessage("Conteúdo do diálogo").setPositiveButton("Fechar", null).show());
                    dialog.get().setOnDismissListener(ignored -> dialogDismissed.set(true));
                    activity.showFeedback("Mensagem no diálogo", Snackbar.LENGTH_LONG);
                });
                awaitMessage(scenario, dialog.get(), "Mensagem no diálogo");
                scenario.onActivity(activity -> {
                    dialog.get().dismiss();
                    activity.showFeedback("Voltou à folha", Snackbar.LENGTH_LONG);
                });
                awaitMessage(scenario, sheet.get(), "Voltou à folha");
                assertTrue(dialogDismissed.get());
                scenario.onActivity(activity -> {
                    sheet.get().dismiss();
                    activity.showFeedback("Voltou ao navegador", Snackbar.LENGTH_LONG);
                });
                awaitMessage(scenario, null, "Voltou ao navegador");
                assertTrue(sheetDismissed.get());
            } finally {
                scenario.onActivity(activity -> {
                    if (dialog.get() != null) dialog.get().dismiss();
                    if (sheet.get() != null) sheet.get().dismiss();
                });
            }
        }
    }

    @Test public void extensionFeedbackAppearsInsideItsWindow() {
        AtomicReference<BottomSheetDialog> sheet = new AtomicReference<>();
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            try {
                scenario.onActivity(activity -> {
                    TextView content = new TextView(activity);
                    content.setText("Configurações da extensão");
                    sheet.set(ExtensionManager.createExtensionWindow(activity, content, "Extensão"));
                    sheet.get().show();
                    try {
                        java.lang.reflect.Field field = MainActivity.class.getDeclaredField("extensionManager");
                        field.setAccessible(true);
                        ExtensionManager manager = (ExtensionManager) field.get(activity);
                        java.lang.reflect.Method notify = ExtensionManager.class.getDeclaredMethod("notifyUser", String.class);
                        notify.setAccessible(true);
                        notify.invoke(manager, "Feedback da extensão");
                    } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
                });
                awaitMessage(scenario, sheet.get(), "Feedback da extensão");
            } finally {
                scenario.onActivity(activity -> { if (sheet.get() != null) sheet.get().dismiss(); });
            }
        }
    }

    @Test public void pausedActivityDoesNotRunStaleActionsOrReplayBackgroundFeedback() {
        AtomicReference<View> action = new AtomicReference<>();
        AtomicBoolean executed = new AtomicBoolean();
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> activity.showFeedback("Alteração realizada", "Desfazer", () -> executed.set(true)));
            awaitMessage(scenario, null, "Alteração realizada");
            scenario.onActivity(activity -> action.set(activity.findViewById(com.google.android.material.R.id.snackbar_action)));
            assertNotNull(action.get());
            scenario.moveToState(Lifecycle.State.CREATED);
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
                action.get().performClick();
                SketchwareUtil.showMessage(InstrumentationRegistry.getInstrumentation().getTargetContext(), "Mensagem em segundo plano");
            });
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            assertFalse(executed.get());
            scenario.moveToState(Lifecycle.State.RESUMED);
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                TextView text = activity.findViewById(com.google.android.material.R.id.snackbar_text);
                assertTrue(text == null || !text.isShown() || !"Mensagem em segundo plano".contentEquals(text.getText()));
                activity.showFeedback("Após retomar", Snackbar.LENGTH_LONG);
            });
            awaitMessage(scenario, null, "Após retomar");
        }
    }
}
