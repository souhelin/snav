package io.github.souhelin.snav;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.widget.FrameLayout;

/**
 * Observes touch streams in stationary window coordinates before child translations
 * are applied, allowing the dynamic address bar to move 1:1 with finger gestures
 * without resizing or re-laying out the GeckoView surface.
 */
public final class BrowserChromeLayout extends FrameLayout {
    private BrowserToolbarController toolbar;

    public BrowserChromeLayout(Context context) {
        super(context);
    }

    public BrowserChromeLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    void setToolbarController(BrowserToolbarController controller) {
        toolbar = controller;
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        if (toolbar != null && event != null) {
            toolbar.onPreDispatchTouch(event);
        }
        return super.dispatchTouchEvent(event);
    }
}
