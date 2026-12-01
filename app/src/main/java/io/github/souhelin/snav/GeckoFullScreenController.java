package io.github.souhelin.snav;

import android.app.Activity;
import android.app.PictureInPictureParams;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Build;
import android.util.Rational;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import androidx.core.graphics.ColorUtils;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import java.util.function.IntSupplier;
import org.mozilla.geckoview.MediaSession;

/**
 * Coordinates GeckoView DOM and MediaSession fullscreen transitions across Android 8–15:
 * immersive system bars, display-cutout expansion, video aspect-ratio orientation,
 * screen wake-lock, and Picture-in-Picture continuity.
 */
final class GeckoFullScreenController {
    private static final int MIN_PIP_RATIO_NUM = 100;
    private static final int MAX_PIP_RATIO_NUM = 239;

    private final Activity activity;
    private final IntSupplier normalStatusBarColorSupplier;
    private final IntSupplier normalNavBarColorSupplier;
    private final Runnable onUiSyncRequested;

    private boolean inFullScreen;
    private boolean mediaFullScreen;
    private boolean mediaPlaying;
    private boolean inPipMode;
    private boolean activityVisible = true;
    private boolean keepScreenOnApplied;

    private MediaSession.ElementMetadata mediaMetadata;
    private String viewportFit;

    private boolean cutoutModeSaved;
    private int savedCutoutMode;

    private boolean orientationOverridden;
    private int savedRequestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED;

    GeckoFullScreenController(
        Activity activity,
        IntSupplier normalStatusBarColorSupplier,
        IntSupplier normalNavBarColorSupplier,
        Runnable onUiSyncRequested
    ) {
        this.activity = activity;
        this.normalStatusBarColorSupplier = normalStatusBarColorSupplier;
        this.normalNavBarColorSupplier = normalNavBarColorSupplier;
        this.onUiSyncRequested = onUiSyncRequested;
    }

    boolean isFullScreen() {
        return inFullScreen;
    }

    boolean isFullScreenOrPip() {
        return inFullScreen || inPipMode;
    }

    boolean isInPictureInPicture() {
        return inPipMode;
    }

    void applyNormalSystemBarAppearance(int statusColor, int navColor) {
        Window window = activity.getWindow();
        if (window == null) return;
        window.setStatusBarColor(statusColor);
        window.setNavigationBarColor(navColor);
        WindowInsetsControllerCompat controller =
            WindowCompat.getInsetsController(window, window.getDecorView());
        controller.setAppearanceLightStatusBars(ColorUtils.calculateLuminance(statusColor) > 0.5);
        controller.setAppearanceLightNavigationBars(ColorUtils.calculateLuminance(navColor) > 0.5);
    }

    void onActivityVisibilityChanged(boolean visible) {
        activityVisible = visible;
        syncKeepScreenOn();
        if (visible && inFullScreen && !inPipMode) {
            applyImmersiveSystemBars();
        }
    }

    void onWindowFocusChanged(boolean hasFocus) {
        if (hasFocus && inFullScreen && !inPipMode) {
            applyImmersiveSystemBars();
        }
    }

    void onConfigurationChanged() {
        if (inFullScreen && !inPipMode) {
            applyImmersiveSystemBars();
        }
    }

    void onContentFullScreenChanged(boolean fullScreen) {
        if (inFullScreen == fullScreen) {
            if (fullScreen && !inPipMode) {
                applyImmersiveSystemBars();
            }
            return;
        }

        if (fullScreen) {
            rememberRequestedOrientationIfNeeded();
            inFullScreen = true;
            onUiSyncRequested.run();
            applyImmersiveSystemBars();
            applyFullscreenOrientation();
            updatePictureInPictureParams();
            syncKeepScreenOn();
        } else {
            inFullScreen = false;
            mediaFullScreen = false;
            mediaMetadata = null;
            if (inPipMode && activity.isInPictureInPictureMode()) {
                activity.moveTaskToBack(false);
            }
            restoreNormalSystemBars();
            restoreOrientationIfNeeded();
            onUiSyncRequested.run();
            syncKeepScreenOn();
        }
    }

    void onMediaFullscreenChanged(boolean enabled, MediaSession.ElementMetadata metadata) {
        mediaFullScreen = enabled;
        mediaMetadata = enabled ? metadata : null;
        if (enabled) {
            rememberRequestedOrientationIfNeeded();
            applyFullscreenOrientation();
            updatePictureInPictureParams();
        } else if (!inFullScreen) {
            restoreOrientationIfNeeded();
        }
        syncKeepScreenOn();
    }

    void onMediaPlaybackStateChanged(boolean playing) {
        mediaPlaying = playing;
        syncKeepScreenOn();
    }

    void onMetaViewportFitChanged(String fit) {
        viewportFit = fit;
        if (!inFullScreen) {
            applyLegacyViewportFit(fit);
        }
    }

    void forceExitLocalState() {
        if (!inFullScreen && !mediaFullScreen && !orientationOverridden) return;
        inFullScreen = false;
        mediaFullScreen = false;
        mediaMetadata = null;
        restoreNormalSystemBars();
        restoreOrientationIfNeeded();
        onUiSyncRequested.run();
        syncKeepScreenOn();
    }

    boolean tryEnterPictureInPictureOnUserLeave() {
        if (!inFullScreen || !mediaPlaying || inPipMode) return false;
        if (activity.isFinishing() || activity.isDestroyed()) return false;
        PackageManager pm = activity.getPackageManager();
        if (pm == null || !pm.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) {
            return false;
        }
        try {
            boolean entered = activity.enterPictureInPictureMode(buildPipParams());
            if (entered) {
                inPipMode = true;
                applyFullscreenOrientation();
                onUiSyncRequested.run();
            }
            return entered;
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    void onPictureInPictureModeChanged(boolean pipActive) {
        if (inPipMode == pipActive) return;
        inPipMode = pipActive;
        if (inFullScreen || mediaFullScreen) {
            applyFullscreenOrientation();
            if (!pipActive) {
                applyImmersiveSystemBars();
            }
        } else if (!pipActive) {
            restoreNormalSystemBars();
            restoreOrientationIfNeeded();
        }
        onUiSyncRequested.run();
        syncKeepScreenOn();
    }

    private void rememberRequestedOrientationIfNeeded() {
        if (!orientationOverridden) {
            savedRequestedOrientation = activity.getRequestedOrientation();
        }
    }

    private void applyFullscreenOrientation() {
        orientationOverridden = true;
        if (inPipMode || activity.isInPictureInPictureMode()) {
            activity.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
            return;
        }
        if (mediaFullScreen && mediaMetadata != null
            && mediaMetadata.width > 0 && mediaMetadata.height > 0) {
            if (mediaMetadata.height > mediaMetadata.width) {
                activity.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT);
            } else {
                activity.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
            }
            return;
        }
        if (inFullScreen) {
            activity.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_USER);
        }
    }

    private void restoreOrientationIfNeeded() {
        if (!orientationOverridden) return;
        orientationOverridden = false;
        activity.setRequestedOrientation(savedRequestedOrientation);
    }

    private void applyImmersiveSystemBars() {
        Window window = activity.getWindow();
        if (window == null) return;
        View decorView = window.getDecorView();

        if (Build.VERSION.SDK_INT < 35) {
            WindowCompat.setDecorFitsSystemWindows(window, false);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && Build.VERSION.SDK_INT < 35) {
            WindowManager.LayoutParams attrs = window.getAttributes();
            if (!cutoutModeSaved) {
                savedCutoutMode = attrs.layoutInDisplayCutoutMode;
                cutoutModeSaved = true;
            }
            if (attrs.layoutInDisplayCutoutMode
                != WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES) {
                attrs.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
                window.setAttributes(attrs);
            }
        }

        window.setStatusBarColor(Color.BLACK);
        window.setNavigationBarColor(Color.BLACK);

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(window, decorView);
        controller.setAppearanceLightStatusBars(false);
        controller.setAppearanceLightNavigationBars(false);
        controller.setSystemBarsBehavior(
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        controller.hide(WindowInsetsCompat.Type.systemBars());
        ViewCompat.requestApplyInsets(decorView);
    }

    private void restoreNormalSystemBars() {
        Window window = activity.getWindow();
        if (window == null) return;
        View decorView = window.getDecorView();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && Build.VERSION.SDK_INT < 35) {
            int targetCutoutMode = cutoutModeForViewportFit(viewportFit,
                cutoutModeSaved ? savedCutoutMode
                    : WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT);
            cutoutModeSaved = false;
            WindowManager.LayoutParams attrs = window.getAttributes();
            if (attrs.layoutInDisplayCutoutMode != targetCutoutMode) {
                attrs.layoutInDisplayCutoutMode = targetCutoutMode;
                window.setAttributes(attrs);
            }
        }
        if (Build.VERSION.SDK_INT < 35) {
            WindowCompat.setDecorFitsSystemWindows(window, true);
        }

        int statusColor = normalStatusBarColorSupplier.getAsInt();
        int navColor = normalNavBarColorSupplier.getAsInt();
        window.setStatusBarColor(statusColor);
        window.setNavigationBarColor(navColor);

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(window, decorView);
        controller.show(WindowInsetsCompat.Type.systemBars());
        controller.setAppearanceLightStatusBars(ColorUtils.calculateLuminance(statusColor) > 0.5);
        controller.setAppearanceLightNavigationBars(ColorUtils.calculateLuminance(navColor) > 0.5);
        ViewCompat.requestApplyInsets(decorView);
    }

    private void applyLegacyViewportFit(String fit) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || Build.VERSION.SDK_INT >= 35) return;
        Window window = activity.getWindow();
        if (window == null) return;
        int fallback = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT;
        int mode = cutoutModeForViewportFit(fit, fallback);
        WindowManager.LayoutParams attrs = window.getAttributes();
        if (attrs.layoutInDisplayCutoutMode != mode) {
            attrs.layoutInDisplayCutoutMode = mode;
            window.setAttributes(attrs);
        }
    }

    private static int cutoutModeForViewportFit(String fit, int fallback) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || fit == null) return fallback;
        if ("cover".equalsIgnoreCase(fit)) {
            return WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        if ("contain".equalsIgnoreCase(fit)) {
            return WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_NEVER;
        }
        return fallback;
    }

    private void syncKeepScreenOn() {
        boolean keepOn = activityVisible && (inFullScreen || mediaFullScreen || mediaPlaying);
        if (keepOn == keepScreenOnApplied) return;
        Window window = activity.getWindow();
        if (window == null) return;
        keepScreenOnApplied = keepOn;
        if (keepOn) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
    }

    private void updatePictureInPictureParams() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        if (activity.isFinishing() || activity.isDestroyed()) return;
        PackageManager pm = activity.getPackageManager();
        if (pm == null || !pm.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) return;
        try {
            activity.setPictureInPictureParams(buildPipParams());
        } catch (RuntimeException ignored) {}
    }

    private PictureInPictureParams buildPipParams() {
        PictureInPictureParams.Builder builder = new PictureInPictureParams.Builder();
        Rational aspect = clampedAspectRatio(mediaMetadata);
        if (aspect != null) {
            builder.setAspectRatio(aspect);
        }
        return builder.build();
    }

    static Rational clampedAspectRatio(MediaSession.ElementMetadata meta) {
        if (meta == null || meta.width <= 0 || meta.height <= 0) return null;
        double raw = (double) meta.width / (double) meta.height;
        double minRatio = (double) MIN_PIP_RATIO_NUM / (double) MAX_PIP_RATIO_NUM;
        double maxRatio = (double) MAX_PIP_RATIO_NUM / (double) MIN_PIP_RATIO_NUM;
        if (raw < minRatio) {
            return new Rational(MIN_PIP_RATIO_NUM, MAX_PIP_RATIO_NUM);
        }
        if (raw > maxRatio) {
            return new Rational(MAX_PIP_RATIO_NUM, MIN_PIP_RATIO_NUM);
        }
        long gcd = gcd(meta.width, meta.height);
        long w = meta.width / gcd;
        long h = meta.height / gcd;
        while (w > 10000 || h > 10000) {
            w = Math.max(1, w / 2);
            h = Math.max(1, h / 2);
        }
        return new Rational((int) w, (int) h);
    }

    private static long gcd(long a, long b) {
        long x = Math.abs(a);
        long y = Math.abs(b);
        while (y != 0) {
            long t = x % y;
            x = y;
            y = t;
        }
        return Math.max(1L, x);
    }
}
