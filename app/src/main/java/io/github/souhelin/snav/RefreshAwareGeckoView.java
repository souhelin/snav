package io.github.souhelin.snav;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import androidx.annotation.NonNull;
import androidx.core.view.NestedScrollingChild3;
import androidx.core.view.NestedScrollingChildHelper;
import androidx.core.view.ViewCompat;
import org.mozilla.geckoview.GeckoView;
import org.mozilla.geckoview.PanZoomController;
import java.util.function.Supplier;

/**
 * Dispatches only Gecko-approved, unconsumed vertical pull deltas through Android
 * nested scroll. All original MotionEvents still go to Gecko, exactly once.
 */
public final class RefreshAwareGeckoView extends GeckoView implements NestedScrollingChild3 {
    private final NestedScrollingChildHelper nested;
    private final PullGestureTracker gesture;
    private final int touchSlop;
    private final int[] consumed = new int[2];
    private long gestureSerial;
    private float downX, downY, sentDistance;
    private boolean waitingForGecko, movedBeforeDecision, refreshEligible, toolbarScrollEligible, blocked;
    private String gesturePage, refreshConfirmedPage;
    private Supplier<String> eligiblePage = () -> null;

    public RefreshAwareGeckoView(Context context, AttributeSet attrs) {
        super(context, attrs);
        // The browser translates this view with its dynamic toolbar. Gecko explicitly
        // requires TextureView for transforms; SurfaceView can expose black/white buffers.
        setViewBackend(GeckoView.BACKEND_TEXTURE_VIEW);
        coverUntilFirstPaint(com.google.android.material.color.MaterialColors.getColor(
            context, com.google.android.material.R.attr.colorSurface, android.graphics.Color.WHITE));
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        gesture = new PullGestureTracker(110f * getResources().getDisplayMetrics().density,
            touchSlop, ViewConfiguration.getLongPressTimeout());
        nested = new NestedScrollingChildHelper(this);
        setNestedScrollingEnabled(true);
    }

    void setEligiblePage(Supplier<String> supplier) { eligiblePage = supplier; }
    boolean isWaitingForGeckoTouchResult() { return waitingForGecko; }
    boolean canScrollToolbar() { return !waitingForGecko && toolbarScrollEligible && !shouldPinOnScreen(); }
    String consumeConfirmedRefresh() {
        String confirmed = refreshConfirmedPage;
        refreshConfirmedPage = null;
        return confirmed;
    }
    private boolean sameEligiblePage() {
        return gesturePage != null && gesturePage.equals(eligiblePage.get());
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                final long serial = ++gestureSerial;
                downX = event.getX(); downY = event.getY();
                waitingForGecko = true; movedBeforeDecision = false;
                refreshEligible = false; toolbarScrollEligible = false; blocked = false;
                refreshConfirmedPage = null; sentDistance = 0;
                gesturePage = eligiblePage.get();
                gesture.begin(downX, downY, event.getEventTime(), gesturePage != null);
                // DOWN goes through Gecko's detailed API, never through both APIs.
                super.onTouchEventForDetailResult(event).accept(detail -> {
                    if (serial != gestureSerial) return;
                    waitingForGecko = false;
                    toolbarScrollEligible = permitsToolbarScroll(detail);
                    refreshEligible = !movedBeforeDecision && permitsRefresh(detail);
                    if (refreshEligible) startNestedScroll(ViewCompat.SCROLL_AXIS_VERTICAL, ViewCompat.TYPE_TOUCH);
                }, error -> {
                    if (serial == gestureSerial) {
                        waitingForGecko = false;
                        refreshEligible = false;
                        toolbarScrollEligible = false;
                    }
                });
                return true;
            case MotionEvent.ACTION_MOVE:
                if (waitingForGecko) {
                    if (Math.abs(event.getX() - downX) > touchSlop || Math.abs(event.getY() - downY) > touchSlop)
                        movedBeforeDecision = true;
                } else if (!blocked) {
                    float distance = gesture.move(event.getX(), event.getY(), event.getEventTime(),
                        event.getPointerCount(), refreshEligible && sameEligiblePage());
                    if (distance == 0 && sentDistance > 0) {
                        cancelNestedPull(); blocked = true;
                    } else updateNestedPull(distance);
                }
                break;
            case MotionEvent.ACTION_UP:
                if (!blocked && !waitingForGecko) {
                    boolean eligible = refreshEligible && sameEligiblePage();
                    float distance = gesture.move(event.getX(), event.getY(), event.getEventTime(), 1, eligible);
                    updateNestedPull(distance);
                    refreshConfirmedPage = gesture.release(event.getX(), event.getY(), event.getEventTime(), eligible)
                        ? gesturePage : null;
                    // The Compose parent decides on release, even for zero velocity.
                    dispatchNestedPreFling(0, 0);
                } else cancelNestedPull();
                gestureSerial++; waitingForGecko = false; refreshEligible = false; toolbarScrollEligible = false;
                stopNestedScroll(ViewCompat.TYPE_TOUCH);
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_CANCEL:
                gesture.cancel(); cancelNestedPull(); blocked = true;
                gestureSerial++; waitingForGecko = false; refreshEligible = false; toolbarScrollEligible = false;
                stopNestedScroll(ViewCompat.TYPE_TOUCH);
                break;
            default:
                break;
        }
        return super.onTouchEvent(event);
    }

    static boolean permitsToolbarScroll(PanZoomController.InputResultDetail detail) {
        return detail != null && detail.handledResult() == PanZoomController.INPUT_RESULT_HANDLED
            && (detail.scrollableDirections()
                & (PanZoomController.SCROLLABLE_FLAG_TOP | PanZoomController.SCROLLABLE_FLAG_BOTTOM)) != 0;
    }

    static boolean permitsRefresh(PanZoomController.InputResultDetail detail) {
        // GeckoView only documents direction flags for HANDLED. In tests,
        // both a short ordinary page and a short page with touch-action:none
        // returned UNHANDLED with the same flags; accepting it can steal a
        // website gesture. Fail closed until Gecko can distinguish them.
        return detail != null && detail.handledResult() == PanZoomController.INPUT_RESULT_HANDLED
            && (detail.scrollableDirections() & PanZoomController.SCROLLABLE_FLAG_TOP) == 0
            && (detail.overscrollDirections() & PanZoomController.OVERSCROLL_FLAG_VERTICAL) != 0;
    }

    private void updateNestedPull(float distance) {
        // Material 3 uses an 80 dp positional threshold and a 0.5 drag
        // multiplier. Scale 110 dp of finger travel to 160 dp nested travel.
        int delta = Math.round(distance * 16f / 11f) - Math.round(sentDistance * 16f / 11f);
        if (delta > 0) {
            consumed[0] = consumed[1] = 0;
            dispatchNestedScroll(0, 0, 0, -delta, null, ViewCompat.TYPE_TOUCH, consumed);
        } else if (delta < 0) {
            consumed[0] = consumed[1] = 0;
            dispatchNestedPreScroll(0, -delta, consumed, null, ViewCompat.TYPE_TOUCH);
        }
        sentDistance = distance;
    }

    private void cancelNestedPull() {
        refreshConfirmedPage = null;
        if (sentDistance > 0) {
            consumed[0] = consumed[1] = 0;
            dispatchNestedPreScroll(0, (int) Math.ceil(sentDistance * 16f / 11f) + 1, consumed, null, ViewCompat.TYPE_TOUCH);
            dispatchNestedPreFling(0, 0);
        }
        sentDistance = 0;
    }

    @Override public void setNestedScrollingEnabled(boolean enabled) { if (nested != null) nested.setNestedScrollingEnabled(enabled); }
    @Override public boolean isNestedScrollingEnabled() { return nested != null && nested.isNestedScrollingEnabled(); }
    @Override public boolean startNestedScroll(int axes) { return nested.startNestedScroll(axes); }
    @Override public boolean startNestedScroll(int axes, int type) { return nested.startNestedScroll(axes, type); }
    @Override public void stopNestedScroll() { nested.stopNestedScroll(); }
    @Override public void stopNestedScroll(int type) { nested.stopNestedScroll(type); }
    @Override public boolean hasNestedScrollingParent() { return nested.hasNestedScrollingParent(); }
    @Override public boolean hasNestedScrollingParent(int type) { return nested.hasNestedScrollingParent(type); }
    @Override public boolean dispatchNestedScroll(int dxConsumed, int dyConsumed, int dxUnconsumed, int dyUnconsumed, int[] offset) {
        return nested.dispatchNestedScroll(dxConsumed, dyConsumed, dxUnconsumed, dyUnconsumed, offset);
    }
    @Override public boolean dispatchNestedScroll(int dxConsumed, int dyConsumed, int dxUnconsumed, int dyUnconsumed, int[] offset, int type) {
        return nested.dispatchNestedScroll(dxConsumed, dyConsumed, dxUnconsumed, dyUnconsumed, offset, type);
    }
    @Override public void dispatchNestedScroll(int dxConsumed, int dyConsumed, int dxUnconsumed, int dyUnconsumed, int[] offset, int type, @NonNull int[] consumed) {
        nested.dispatchNestedScroll(dxConsumed, dyConsumed, dxUnconsumed, dyUnconsumed, offset, type, consumed);
    }
    @Override public boolean dispatchNestedPreScroll(int dx, int dy, int[] consumed, int[] offset) {
        return nested.dispatchNestedPreScroll(dx, dy, consumed, offset);
    }
    @Override public boolean dispatchNestedPreScroll(int dx, int dy, int[] consumed, int[] offset, int type) {
        return nested.dispatchNestedPreScroll(dx, dy, consumed, offset, type);
    }
    @Override public boolean dispatchNestedFling(float x, float y, boolean consumed) { return nested.dispatchNestedFling(x, y, consumed); }
    @Override public boolean dispatchNestedPreFling(float x, float y) { return nested.dispatchNestedPreFling(x, y); }
}
