package io.github.souhelin.snav;

import static org.junit.Assert.*;

import android.content.pm.ActivityInfo;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Tests the extension window container with long content, without installing an extension. */
@RunWith(AndroidJUnit4.class)
public class ExtensionWindowTest {
    private static View findDescription(View root, String description) {
        if (root.getContentDescription() != null && description.contentEquals(root.getContentDescription())) return root;
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                View result = findDescription(group.getChildAt(i), description);
                if (result != null) return result;
            }
        }
        return null;
    }

    private static void swipe(View content, boolean down) {
        android.app.Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        int[] bounds = new int[4];
        instrumentation.runOnMainSync(() -> {
            content.getLocationOnScreen(bounds);
            bounds[2] = content.getWidth();
            bounds[3] = content.getHeight();
        });
        assertTrue(bounds[2] > 0 && bounds[3] > 0);
        float x = bounds[0] + bounds[2] * 0.5f;
        float top = bounds[1] + bounds[3] * 0.25f;
        float bottom = bounds[1] + bounds[3] * 0.75f;
        float start = down ? top : bottom;
        float end = down ? bottom : top;
        long began = SystemClock.uptimeMillis();
        for (int i = 0; i <= 12; i++) {
            int action = i == 0 ? MotionEvent.ACTION_DOWN : i == 12 ? MotionEvent.ACTION_UP : MotionEvent.ACTION_MOVE;
            MotionEvent event = MotionEvent.obtain(began, SystemClock.uptimeMillis(), action,
                x, start + (end - start) * i / 12f, 0);
            instrumentation.sendPointerSync(event);
            event.recycle();
            SystemClock.sleep(16);
        }
        instrumentation.waitForIdleSync();
    }

    @Test public void longContentFitsAfterRotationAndScrollingDoesNotDismissWindow() {
        AtomicReference<BottomSheetDialog> window = new AtomicReference<>();
        AtomicReference<ScrollView> scrolling = new AtomicReference<>();
        AtomicReference<TextView> last = new AtomicReference<>();
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            try {
                scenario.onActivity(activity -> {
                    ScrollView scroll = new ScrollView(activity);
                    scroll.setSmoothScrollingEnabled(false);
                    LinearLayout column = new LinearLayout(activity);
                    column.setOrientation(LinearLayout.VERTICAL);
                    for (int i = 0; i < 80; i++) {
                        TextView line = new TextView(activity);
                        line.setText("Configuração da extensão " + i);
                        line.setTextSize(22);
                        line.setPadding(16, 16, 16, 16);
                        column.addView(line);
                        last.set(line);
                    }
                    scroll.addView(column);
                    BottomSheetDialog sheet = ExtensionManager.createExtensionWindow(activity, scroll, "Extensão de teste");
                    window.set(sheet);
                    scrolling.set(scroll);
                    sheet.show();
                });
                InstrumentationRegistry.getInstrumentation().waitForIdleSync();
                scenario.onActivity(activity -> {
                    assertTrue(window.get().isShowing());
                    assertFalse(window.get().getBehavior().isDraggable());
                    assertEquals(BottomSheetBehavior.STATE_EXPANDED, window.get().getBehavior().getState());
                });
                swipe(scrolling.get(), false);
                swipe(scrolling.get(), true);
                scenario.onActivity(activity -> {
                    assertTrue("Rolar não deve fechar a extensão", window.get().isShowing());
                    activity.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
                });
                InstrumentationRegistry.getInstrumentation().waitForIdleSync();
                scenario.onActivity(activity -> scrolling.get().fullScroll(View.FOCUS_DOWN));
                InstrumentationRegistry.getInstrumentation().waitForIdleSync();
                scenario.onActivity(activity -> {
                    ScrollView scroll = scrolling.get();
                    assertTrue(window.get().isShowing());
                    assertTrue("O conteúdo deve ter espaço visível", scroll.getHeight() > 0);
                    assertTrue("O final não deve ficar cortado",
                        last.get().getBottom() <= scroll.getScrollY() + scroll.getHeight() - scroll.getPaddingBottom());
                    View surface = window.get().findViewById(com.google.android.material.R.id.design_bottom_sheet);
                    assertEquals(ViewGroup.LayoutParams.MATCH_PARENT, surface.getLayoutParams().height);
                    View close = findDescription(surface, "Fechar janela da extensão");
                    assertNotNull(close);
                    close.performClick();
                    assertFalse(window.get().isShowing());
                });
            } finally {
                scenario.onActivity(activity -> { if (window.get() != null) window.get().dismiss(); });
            }
        }
    }
}
