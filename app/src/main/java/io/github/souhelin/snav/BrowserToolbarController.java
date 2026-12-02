package io.github.souhelin.snav;

import android.animation.ValueAnimator;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import java.util.function.BooleanSupplier;

/**
 * Coordinates the dynamic address bar exclusively via compositor translations and
 * GeckoView's dynamic-toolbar clipping API, avoiding View re-measurement or
 * SurfaceView buffer reallocation during scroll gestures.
 */
final class BrowserToolbarController {
    private static final long MAX_SNAP_DURATION_MS = 160L;
    private static final long MIN_SNAP_DURATION_MS = 60L;

    private final View bar;
    private final View content;
    private final int height;
    private final int touchSlop;
    private final int minFlingVelocity;
    private final int maxFlingVelocity;
    private final ScrollDirectionTracker direction;
    private final ValueAnimator animator;

    private RefreshAwareGeckoView browserView;
    private BooleanSupplier interactiveCheck = () -> false;
    private VelocityTracker velocityTracker;

    private boolean browserEnabled;
    private boolean visible;
    private float offset;
    private int appliedMaxHeight = -1;
    private int appliedClipping = Integer.MIN_VALUE;

    private boolean touchActive;
    private boolean dragging;
    private boolean multiTouch;
    private float downX;
    private float downY;
    private float lastY;
    private int lastKnownScrollY;

    BrowserToolbarController(View bar, View content) {
        this.bar = bar;
        this.content = content;
        this.height = bar.getLayoutParams().height;
        ViewConfiguration vc = ViewConfiguration.get(bar.getContext());
        this.touchSlop = vc.getScaledTouchSlop();
        this.minFlingVelocity = vc.getScaledMinimumFlingVelocity();
        this.maxFlingVelocity = vc.getScaledMaximumFlingVelocity();
        this.direction = new ScrollDirectionTracker(
            Math.round(24 * bar.getResources().getDisplayMetrics().density));
        this.offset = -height;

        if (content.getLayoutParams() instanceof FrameLayout.LayoutParams) {
            FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) content.getLayoutParams();
            if (params.topMargin != 0) {
                params.topMargin = 0;
                content.setLayoutParams(params);
            }
        }

        this.animator = new ValueAnimator();
        this.animator.setInterpolator(new DecelerateInterpolator());
        this.animator.addUpdateListener(anim -> applyOffset((Float) anim.getAnimatedValue()));

        bar.bringToFront();
        applyOffset(-height);
    }

    void attachBrowser(RefreshAwareGeckoView view, BooleanSupplier canInteractiveScroll) {
        this.browserView = view;
        this.interactiveCheck = canInteractiveScroll != null ? canInteractiveScroll : () -> false;
        this.appliedMaxHeight = -1;
        this.appliedClipping = Integer.MIN_VALUE;
        applyOffset(offset);
    }

    boolean isExpanded() {
        return browserEnabled && offset >= -0.5f;
    }

    void onScroll(int y) {
        lastKnownScrollY = Math.max(0, y);
        if (!browserEnabled) return;
        if (touchActive) {
            direction.resetAt(lastKnownScrollY);
            return;
        }
        int decision = direction.update(lastKnownScrollY);
        if (decision != 0) {
            setVisible(decision > 0, true);
        }
    }

    void reset(boolean browser) {
        reset(browser, 0);
    }

    void reset(boolean browser, int scrollY) {
        cancel();
        browserEnabled = browser;
        lastKnownScrollY = Math.max(0, scrollY);
        syncScroll(lastKnownScrollY);
        visible = browser;
        applyOffset(browser ? 0f : -height);
    }

    void syncScroll(int scrollY) {
        lastKnownScrollY = Math.max(0, scrollY);
        direction.resetAt(lastKnownScrollY);
    }

    void cancel() {
        cancelAnimation();
        recycleVelocity();
        touchActive = false;
        dragging = false;
        multiTouch = false;
    }

    void setVisible(boolean show, boolean animate) {
        if (!browserEnabled && show) {
            browserEnabled = true;
        }
        boolean shouldShow = browserEnabled && show;
        float target = shouldShow ? 0f : -height;
        if (animate && shouldShow == visible
            && (animator.isRunning() || Math.abs(offset - target) < 0.5f)) {
            return;
        }
        visible = shouldShow;
        if (!animate) {
            cancelAnimation();
            applyOffset(target);
        } else {
            animateTo(target);
        }
    }

    void onPreDispatchTouch(MotionEvent ev) {
        int action = ev.getActionMasked();
        switch (action) {
            case MotionEvent.ACTION_DOWN: {
                recycleVelocity();
                dragging = false;
                multiTouch = false;
                if (!browserEnabled || !interactiveCheck.getAsBoolean()
                    || ev.getY() < content.getTranslationY()) {
                    touchActive = false;
                    return;
                }
                cancelAnimation();
                touchActive = true;
                downX = ev.getX();
                downY = ev.getY();
                lastY = downY;
                velocityTracker = VelocityTracker.obtain();
                velocityTracker.addMovement(ev);
                break;
            }
            case MotionEvent.ACTION_POINTER_DOWN: {
                if (touchActive) {
                    multiTouch = true;
                    dragging = false;
                    recycleVelocity();
                    if (offset > -height + 0.5f && offset < -0.5f) {
                        boolean showTarget = offset >= -height / 2f;
                        visible = showTarget;
                        animateTo(showTarget ? 0f : -height);
                    }
                }
                break;
            }
            case MotionEvent.ACTION_MOVE: {
                if (!touchActive || multiTouch) return;
                if (!browserEnabled || !interactiveCheck.getAsBoolean()) {
                    endTouch(true);
                    return;
                }
                if (velocityTracker != null) {
                    velocityTracker.addMovement(ev);
                }
                if (browserView != null) {
                    if (browserView.isWaitingForGeckoTouchResult()) {
                        lastY = ev.getY();
                        return;
                    }
                    if (!browserView.canScrollToolbar()) {
                        touchActive = false;
                        dragging = false;
                        recycleVelocity();
                        return;
                    }
                }
                if (!dragging) {
                    float dx = ev.getX() - downX;
                    float dy = ev.getY() - downY;
                    if (Math.abs(dy) > touchSlop && Math.abs(dy) > Math.abs(dx)) {
                        dragging = true;
                        float excess = dy > 0f ? dy - touchSlop : dy + touchSlop;
                        lastY = ev.getY();
                        if (excess != 0f) {
                            applyOffset(offset + excess);
                            visible = offset >= -height / 2f;
                        }
                    } else if (Math.abs(dx) > touchSlop && Math.abs(dx) > Math.abs(dy)) {
                        touchActive = false;
                        recycleVelocity();
                    }
                } else {
                    float dy = ev.getY() - lastY;
                    lastY = ev.getY();
                    if (dy != 0f) {
                        applyOffset(offset + dy);
                        visible = offset >= -height / 2f;
                    }
                }
                break;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                if (!touchActive) return;
                if (velocityTracker != null) {
                    velocityTracker.addMovement(ev);
                }
                endTouch(action == MotionEvent.ACTION_CANCEL);
                break;
            }
            default:
                break;
        }
    }

    private void endTouch(boolean cancelled) {
        float vy = 0f;
        if (!cancelled && velocityTracker != null) {
            velocityTracker.computeCurrentVelocity(1000, maxFlingVelocity);
            vy = velocityTracker.getYVelocity();
        }
        recycleVelocity();
        boolean wasDragging = dragging;
        touchActive = false;
        dragging = false;
        multiTouch = false;
        direction.resetAt(lastKnownScrollY);
        if (!browserEnabled) return;

        if (offset > -height + 0.5f && offset < -0.5f) {
            boolean showTarget;
            if (!cancelled && Math.abs(vy) >= minFlingVelocity) {
                showTarget = vy > 0f;
            } else {
                showTarget = offset >= -height / 2f;
            }
            visible = showTarget;
            animateTo(showTarget ? 0f : -height);
        } else {
            visible = offset >= -height / 2f;
            applyOffset(visible ? 0f : -height);
            if (!cancelled && wasDragging && lastKnownScrollY == 0 && vy > 0f && !visible) {
                setVisible(true, true);
            }
        }
    }

    private void animateTo(float target) {
        cancelAnimation();
        if (Math.abs(target - offset) < 0.5f || height <= 0) {
            applyOffset(target);
            return;
        }
        float fraction = Math.min(1f, Math.abs(target - offset) / (float) height);
        long duration = Math.max(MIN_SNAP_DURATION_MS, Math.round(MAX_SNAP_DURATION_MS * fraction));
        animator.setDuration(duration);
        animator.setFloatValues(offset, target);
        animator.start();
    }

    private void cancelAnimation() {
        if (animator.isRunning() || animator.isStarted()) {
            animator.cancel();
        }
    }

    private void recycleVelocity() {
        if (velocityTracker != null) {
            velocityTracker.recycle();
            velocityTracker = null;
        }
    }

    private void applyOffset(float rawOffset) {
        if (!browserEnabled || height <= 0) {
            offset = -height;
            bar.setTranslationY(-height);
            if (bar.getVisibility() != View.INVISIBLE) {
                bar.setVisibility(View.INVISIBLE);
            }
            content.setTranslationY(0f);
            if (bar.getImportantForAccessibility() != View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS) {
                bar.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            }
            syncGeckoDynamicToolbar(0, 0);
            return;
        }

        float clamped = Float.isNaN(rawOffset) ? 0f : Math.max(-height, Math.min(0f, rawOffset));
        offset = clamped;
        boolean hidden = clamped <= -height + 0.5f;
        boolean expanded = clamped >= -0.5f;

        bar.setTranslationY(hidden ? -height : (expanded ? 0f : clamped));
        int targetVisibility = hidden ? View.INVISIBLE : View.VISIBLE;
        if (bar.getVisibility() != targetVisibility) {
            bar.setVisibility(targetVisibility);
        }

        content.setTranslationY(hidden ? 0f : (expanded ? height : (clamped + height)));

        int a11y = hidden
            ? View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            : View.IMPORTANT_FOR_ACCESSIBILITY_AUTO;
        if (bar.getImportantForAccessibility() != a11y) {
            bar.setImportantForAccessibility(a11y);
        }

        int rounded = Math.round(clamped);
        int clipping;
        if (hidden || Math.abs(height + rounded) <= 2) {
            clipping = -height;
        } else if (expanded) {
            clipping = 0;
        } else {
            clipping = rounded;
        }
        syncGeckoDynamicToolbar(height, clipping);
    }

    private void syncGeckoDynamicToolbar(int maxToolbarHeight, int verticalClipping) {
        if (browserView == null) return;
        if (appliedMaxHeight != maxToolbarHeight) {
            appliedMaxHeight = maxToolbarHeight;
            appliedClipping = 0;
            browserView.setDynamicToolbarMaxHeight(maxToolbarHeight);
        }
        if (maxToolbarHeight > 0 && appliedClipping != verticalClipping) {
            appliedClipping = verticalClipping;
            browserView.setVerticalClipping(verticalClipping);
        }
    }
}
