package io.github.souhelin.snav;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.ContextWrapper;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.Window;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.WeakHashMap;

/** In-app feedback only: no overlay permission, background window or retained Activity. */
final class SnavSnackbar {
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile WeakReference<Activity> foreground = new WeakReference<>(null);
    // Accessed on the main thread. Both keys and dialog/snackbar values are weak.
    private static final WeakHashMap<Activity, List<WeakReference<Dialog>>> DIALOGS = new WeakHashMap<>();
    private static final WeakHashMap<Activity, WeakReference<Snackbar>> VISIBLE = new WeakHashMap<>();

    private SnavSnackbar() { }

    static void onResume(Activity activity) {
        foreground = new WeakReference<>(activity);
    }

    static void onPause(Activity activity) {
        if (foreground.get() == activity) foreground.clear();
        WeakReference<Snackbar> reference = VISIBLE.remove(activity);
        Snackbar snackbar = reference == null ? null : reference.get();
        if (snackbar != null) snackbar.dismiss();
    }

    private static Activity activityOf(Context context) {
        Context current = context;
        while (current instanceof ContextWrapper) {
            if (current instanceof Activity) return (Activity) current;
            Context next = ((ContextWrapper) current).getBaseContext();
            if (next == current) break;
            current = next;
        }
        return null;
    }

    static <T extends Dialog> T track(T dialog) {
        Activity activity = activityOf(dialog.getContext());
        if (activity != null) {
            List<WeakReference<Dialog>> windows = DIALOGS.get(activity);
            if (windows == null) {
                windows = new ArrayList<>();
                DIALOGS.put(activity, windows);
            }
            windows.removeIf(reference -> reference.get() == null);
            windows.add(new WeakReference<>(dialog));
        }
        return dialog;
    }

    // Overriding create also covers Builder.show(), without replacing dialog callbacks.
    static MaterialAlertDialogBuilder dialogBuilder(Context context) {
        return new MaterialAlertDialogBuilder(context) {
            @Override public AlertDialog create() { return track(super.create()); }
        };
    }

    private static View dialogRoot(Dialog dialog) {
        View root = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
        if (root == null) root = dialog.findViewById(android.R.id.content);
        return root;
    }

    private static View visibleRoot(Activity activity) {
        List<WeakReference<Dialog>> windows = DIALOGS.get(activity);
        if (windows != null) {
            windows.removeIf(reference -> reference.get() == null);
            for (int i = windows.size() - 1; i >= 0; i--) {
                Dialog dialog = windows.get(i).get();
                if (dialog == null || !dialog.isShowing()) continue;
                Window window = dialog.getWindow();
                if (window == null) continue;
                // Creation/show order is used rather than focus, which can still belong to
                // the previous window while a newly shown dialog waits for its first frame.
                return dialogRoot(dialog);
            }
        }
        View root = activity.findViewById(R.id.snav_snackbar_host);
        return root == null ? activity.findViewById(android.R.id.content) : root;
    }

    static void show(Context context, String message, int duration) {
        show(context, message, duration, null, null);
    }

    static void show(Context context, String message, int duration, String action, Runnable onAction) {
        if (context == null || message == null || message.isEmpty()) return;
        Activity owner = activityOf(context);
        // Legacy helpers may receive Application context; only a resumed app window can host feedback.
        if (owner == null) owner = foreground.get();
        if (owner == null) return;
        WeakReference<Activity> reference = new WeakReference<>(owner);
        // Always post: click listeners can dismiss a dialog after returning. Resolve the window afterwards.
        MAIN.post(() -> {
            Activity activity = reference.get();
            if (activity == null || activity != foreground.get() || activity.isFinishing() || activity.isDestroyed()) return;
            View root = visibleRoot(activity);
            if (root == null) return;
            // View.post waits for attachment when a dialog has not had its first traversal yet.
            root.post(() -> {
                Activity visibleActivity = reference.get();
                if (visibleActivity == null || visibleActivity != foreground.get() || visibleActivity.isFinishing()
                    || visibleActivity.isDestroyed() || !root.isAttachedToWindow()
                    || root.getWindowVisibility() != View.VISIBLE || visibleRoot(visibleActivity) != root) return;
                WeakReference<Snackbar> previous = VISIBLE.get(visibleActivity);
                Snackbar old = previous == null ? null : previous.get();
                if (old != null) old.dismiss();
                Snackbar snackbar = Snackbar.make(root, message, duration);
                TextView text = snackbar.getView().findViewById(com.google.android.material.R.id.snackbar_text);
                if (text != null) text.setMaxLines(Integer.MAX_VALUE);
                if (action != null && onAction != null) {
                    snackbar.setAction(action, view -> {
                        Activity current = reference.get();
                        if (current != null && current == foreground.get() && !current.isFinishing() && !current.isDestroyed())
                            onAction.run();
                    });
                }
                VISIBLE.put(visibleActivity, new WeakReference<>(snackbar));
                snackbar.show();
            });
        });
    }
}
