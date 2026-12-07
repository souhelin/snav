package io.github.souhelin.snav;

import static io.github.souhelin.snav.TabPersistenceTest.*;
import static org.junit.Assert.*;

import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.session.MediaController;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.ParcelFileDescriptor;
import android.os.PowerManager;
import android.os.SystemClock;
import android.service.notification.StatusBarNotification;
import android.view.KeyEvent;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import androidx.lifecycle.Lifecycle;
import androidx.media3.common.Player;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.FileInputStream;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mozilla.geckoview.GeckoResult;
import org.mozilla.geckoview.GeckoSession;
import org.mozilla.geckoview.MediaSession;
import org.mozilla.geckoview.WebExtension;
import org.mozilla.geckoview.WebExtensionController;

/** Real Android notification/token/focus plus native Gecko HTML audio. Fake transports are explicitly scoped below. */
@RunWith(AndroidJUnit4.class)
public class BackgroundMediaTest {
    private final PrivateBrowsingTest prefs = new PrivateBrowsingTest();
    @Before public void before() { prefs.notificationsAllowed(); }
    @After public void after() { prefs.restoreTabs(); }
    static final long FEATURES = MediaSession.Feature.PLAY | MediaSession.Feature.PAUSE | MediaSession.Feature.STOP
        | MediaSession.Feature.SEEK_TO | MediaSession.Feature.SEEK_FORWARD | MediaSession.Feature.SEEK_BACKWARD
        | MediaSession.Feature.NEXT_TRACK | MediaSession.Feature.PREVIOUS_TRACK;
    private static class Transport extends MediaSession {
        int plays, pauses, stops, next, previous, forward, backward;
        double seek;
        Transport(GeckoSession tab) { super(tab); }
        @Override public void play() { plays++; }
        @Override public void pause() { pauses++; }
        @Override public void stop() { stops++; }
        @Override public void nextTrack() { next++; }
        @Override public void previousTrack() { previous++; }
        @Override public void seekForward() { forward++; }
        @Override public void seekBackward() { backward++; }
        @Override public void seekTo(double seconds, boolean fast) { seek = seconds; }
        @Override public void notifySystemAudioFocusChange(int change) { }
    }
    private static class Metadata extends MediaSession.Metadata {
        Metadata(String title) { super(title, "Artist", "Album", null); }
    }
    private static class Position extends MediaSession.PositionState {
        Position(double duration, double position, double rate) { super(duration, position, rate); }
    }
    private static Transport activate(GeckoSession tab) {
        Transport media = new Transport(tab);
        tab.getMediaSessionDelegate().onActivated(tab, media);
        tab.getMediaSessionDelegate().onFeatures(tab, media, FEATURES);
        return media;
    }
    private static BrowserMediaCoordinator bridge() { return BrowserMediaCoordinator.get(PrivateBrowsingTest.context()); }
    private static void main(Runnable action) { InstrumentationRegistry.getInstrumentation().runOnMainSync(action); }
    private static void until(BooleanSupplier condition, String message) {
        long end = SystemClock.uptimeMillis() + 45000;
        do { if (condition.getAsBoolean()) return; SystemClock.sleep(50); } while (SystemClock.uptimeMillis() < end);
        fail(message);
    }
    private static void untilPlayback(AtomicReference<JSONObject> reply) {
        long end = SystemClock.uptimeMillis() + 45000;
        while (SystemClock.uptimeMillis() < end) {
            if (playing(reply) && notification() != null) return;
            SystemClock.sleep(50);
        }
        AtomicReference<String> owner = new AtomicReference<>();
        main(() -> owner.set(bridge().owner() == null ? "none" : "playing=" + bridge().owner().playing + ", features=" + bridge().owner().features));
        fail("Native playback/notification missing; fixture=" + reply.get() + "; bridge=" + owner.get() + "; notification=" + (notification() != null));
    }
    private static void untilMedia(BooleanSupplier condition, AtomicReference<JSONObject> reply, String message) {
        try { until(condition, message); }
        catch (AssertionError failure) {
            AtomicReference<String> owner = new AtomicReference<>();
            main(() -> owner.set(bridge().owner() == null ? "none" : "playing=" + bridge().owner().playing
                + ", interrupted=" + bridge().owner().interrupted + ", features=" + bridge().owner().features));
            throw new AssertionError(message + "; fixture=" + reply.get() + "; bridge=" + owner.get()
                + "; notification=" + (notification() != null), failure);
        }
    }
    private static Notification notification() {
        for (StatusBarNotification n : PrivateBrowsingTest.context().getSystemService(NotificationManager.class).getActiveNotifications())
            if (n.getId() == BrowserMediaService.NOTIFICATION_ID) return n.getNotification();
        return null;
    }

    @Test public void syntheticDelegatesKeepMediaBoundToItsTabAcrossSwitchBackgroundCloseAndLateCallbacks() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(a -> {
                GeckoSession first = engine(a).getSession();
                Transport media = activate(first);
                first.getMediaSessionDelegate().onMetadata(first, media, new Metadata("First tab media"));
                first.getMediaSessionDelegate().onPlay(first, media);
                call(a, "createBrowserTab");
                GeckoSession second = engine(a).getSession();
                engine(a).setActive(false);
                assertSame(first, bridge().owner().tab);
                assertTrue(bridge().owner().playing); assertEquals(0, media.pauses);
                assertFalse(first.getSettings().getSuspendMediaWhenInactive());
                call(a, "closeBrowserTab", 1);
                assertSame(first, bridge().owner().tab); assertTrue(bridge().owner().playing);
                assertFalse(second.isOpen());
                MediaSession.Delegate late = first.getMediaSessionDelegate();
                call(a, "closeBrowserTab", 0);
                assertNull(bridge().owner()); assertFalse(first.isOpen());
                late.onPlay(first, media); late.onMetadata(first, media, new Metadata("Late media"));
                assertNull(bridge().owner());
            });
        }
        until(() -> notification() == null, "An orphan media notification remained");
    }

    @Test public void syntheticAdapterUsesOnlySupportedNativeCommandsAndNewPlaybackDoesNotMixTabs() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(a -> {
                GeckoSession first = engine(a).getSession(); Transport one = activate(first);
                first.getMediaSessionDelegate().onPlay(first, one);
                first.getMediaSessionDelegate().onPositionState(first, one, new Position(180, 12, 1));
                GeckoMediaPlayer player = new GeckoMediaPlayer(bridge(), () -> true);
                try {
                    assertTrue(player.isCommandAvailable(Player.COMMAND_SEEK_FORWARD));
                    int[] discontinuities = {0};
                    player.addListener(new Player.Listener() {
                        @Override public void onPositionDiscontinuity(Player.PositionInfo oldPosition, Player.PositionInfo newPosition, int reason) { discontinuities[0]++; }
                    });
                    first.getMediaSessionDelegate().onPositionState(first, one, new Position(180, 42, 1));
                    player.refresh();
                    assertTrue("Native position changes must be published to OS controllers", discontinuities[0] > 0);
                    assertEquals(42000, player.getCurrentPosition(), 250);
                    player.seekToNext(); player.seekToPrevious(); player.seekForward(); player.seekBack(); player.seekTo(32000);
                    assertEquals(1, one.next); assertEquals(1, one.previous);
                    assertEquals(1, one.forward); assertEquals(1, one.backward); assertEquals(32, one.seek, .001);
                    call(a, "createBrowserTab"); GeckoSession second = engine(a).getSession(); Transport two = activate(second);
                    second.getMediaSessionDelegate().onFeatures(second, two, MediaSession.Feature.PLAY | MediaSession.Feature.PAUSE);
                    second.getMediaSessionDelegate().onPlay(second, two);
                    assertTrue(one.pauses > 0); assertSame(second, bridge().owner().tab);
                    first.getMediaSessionDelegate().onStop(first, one); // An old tab's stop must not clear the new owner.
                    assertSame(second, bridge().owner().tab);
                    player.refresh(); assertFalse(player.isCommandAvailable(Player.COMMAND_SEEK_FORWARD));
                    player.seekForward(); assertEquals(0, two.forward);
                    second.getMediaSessionDelegate().onStop(second, two); player.refresh();
                    assertNull(bridge().owner()); assertEquals(Player.STATE_IDLE, player.getPlaybackState());
                    second.getMediaSessionDelegate().onPlay(second, two); // Same active native session, no redundant onFeatures callback.
                    player.refresh();
                    assertTrue("Unchanged native capabilities were lost after playback:none", player.isCommandAvailable(Player.COMMAND_PLAY_PAUSE));
                    second.getMediaSessionDelegate().onStop(second, two);
                } finally { player.release(); }
            });
        }
    }

    @Test public void privateMetadataIsRedactedAndActivityDestructionReleasesOwnership() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(a -> {
                PrivateBrowsingTest.open(a); GeckoSession tab = engine(a).getSession(); Transport media = activate(tab);
                tab.getNavigationDelegate().onLocationChange(tab, "https://secret.example.test/private", java.util.Collections.emptyList(), false);
                tab.getMediaSessionDelegate().onMetadata(tab, media, new Metadata("Secret title"));
                tab.getMediaSessionDelegate().onPlay(tab, media);
                assertEquals("Mídia anônima", bridge().owner().title());
                assertEquals("Snav · Navegação anônima", bridge().owner().site());
                assertNull(bridge().owner().metadata); assertNull(bridge().owner().artworkData);
            });
            until(() -> notification() != null, "Private media OS notification missing");
            Notification n = notification();
            assertEquals("Mídia anônima", n.extras.getCharSequence(Notification.EXTRA_TITLE).toString());
            assertFalse(n.extras.toString().contains("Secret title")); assertFalse(n.extras.toString().contains("secret.example.test"));
        }
        AtomicReference<BrowserMediaCoordinator.Entry> owner = new AtomicReference<>();
        main(() -> owner.set(bridge().owner())); assertNull(owner.get());
        until(() -> notification() == null, "Notification survived Activity/session destruction");
    }

    private static void shell(String command) throws Exception {
        try (ParcelFileDescriptor fd = InstrumentationRegistry.getInstrumentation().getUiAutomation().executeShellCommand(command);
             FileInputStream stream = new FileInputStream(fd.getFileDescriptor())) {
            byte[] bytes = new byte[1024]; while (stream.read(bytes) != -1) { }
        }
    }
    private static WebExtension extension(Handler handler, WebExtensionController addons, boolean install, WebExtension fixture) throws Exception {
        CountDownLatch done = new CountDownLatch(1); AtomicReference<WebExtension> value = new AtomicReference<>();
        AtomicReference<Throwable> error = new AtomicReference<>();
        handler.post(() -> {
            if (install) addons.ensureBuiltIn("resource://android/assets/media_playback_fixture/", "media-playback-fixture@snav.test")
                .accept(result -> { value.set(result); done.countDown(); }, failure -> { error.set(failure); done.countDown(); });
            else addons.uninstall(fixture).accept(result -> done.countDown(), failure -> { error.set(failure); done.countDown(); });
        });
        assertTrue("Fixture extension operation timed out", done.await(60, TimeUnit.SECONDS));
        assertNull("Fixture extension error", error.get()); return value.get();
    }
    private static boolean playing(AtomicReference<JSONObject> reply) {
        JSONObject state = reply.get(); return state != null && !state.optBoolean("paused", true);
    }
    private static double time(AtomicReference<JSONObject> reply) { return reply.get() == null ? 0 : reply.get().optDouble("time"); }
    private static void mediaKey(MediaController controller, int key) {
        assertTrue(controller.dispatchMediaButtonEvent(new KeyEvent(KeyEvent.ACTION_DOWN, key)));
        assertTrue(controller.dispatchMediaButtonEvent(new KeyEvent(KeyEvent.ACTION_UP, key)));
    }

    private static void tap(int[] xy) {
        long now = SystemClock.uptimeMillis();
        for (int action : new int[]{MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP}) {
            MotionEvent event = MotionEvent.obtain(now, now + (action == MotionEvent.ACTION_UP ? 80 : 0), action, xy[0], xy[1], 0);
            event.setSource(InputDevice.SOURCE_TOUCHSCREEN);
            assertTrue("Native touchscreen injection failed", InstrumentationRegistry.getInstrumentation().getUiAutomation().injectInputEvent(event, true));
            event.recycle();
        }
    }

    @Test public void realGeckoAudioContinuesBackgroundAndScreenOffWithOsControlsMetadataAndAudioFocus() throws Exception {
        realNativeMedia(false);
    }
    @Test public void realGeckoVideoWithAudioUsesTheSameBackgroundSystemSessionWithoutAnotherPlayer() throws Exception {
        realNativeMedia(true);
    }
    private void realNativeMedia(boolean video) throws Exception {
        HandlerThread worker = new HandlerThread("SnavMediaFixture"); worker.start(); Handler handler = new Handler(worker.getLooper());
        WebExtension fixture = null; WebExtensionController addons = null;
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            AtomicReference<WebExtensionController> addonsRef = new AtomicReference<>();
            scenario.onActivity(a -> addonsRef.set(GeckoEngineController.getRuntime().getWebExtensionController()));
            addons = addonsRef.get();
            fixture = extension(handler, addons, true, null);
            WebExtension installed = fixture;
            AtomicReference<JSONObject> reply = new AtomicReference<>();
            scenario.onActivity(a -> {
                GeckoSession tab = engine(a).getSession();
                tab.getWebExtensionController().setMessageDelegate(installed, new WebExtension.MessageDelegate() {
                    @Override public GeckoResult<Object> onMessage(String app, Object message, WebExtension.MessageSender sender) {
                        if (sender.session == tab && message instanceof JSONObject) reply.set((JSONObject) message);
                        return GeckoResult.fromValue(null);
                    }
                }, "snavMediaFixture");
                call(a, "showScreen", 2);
                engine(a).loadUri("https://example.com/#snav-media-fixture" + (video ? "-video" : ""), false);
            });
            until(() -> reply.get() != null, "Real media fixture did not load over HTTPS");
            assertFalse("Native fixture error: " + reply.get(), reply.get().has("error"));
            int[] xy = new int[2];
            scenario.onActivity(a -> { View view = a.findViewById(R.id.geckoview); view.getLocationOnScreen(xy); xy[0] += view.getWidth()/2; xy[1] += view.getHeight()/2; });
            until(() -> reply.get().optBoolean("playButtonReady"), "Native fixture play button did not paint");
            tap(xy);
            untilPlayback(reply);
            if (video) assertTrue("Native video did not decode its real frame", reply.get().optInt("videoWidth") > 0 && reply.get().optInt("videoHeight") > 0);
            until(() -> notification() != null && "Snav test track 1".contentEquals(notification().extras.getCharSequence(Notification.EXTRA_TITLE)), "Real page MediaSession metadata did not replace the initial fallback title");
            Notification n = notification();
            assertEquals("Snav test track 1", n.extras.getCharSequence(Notification.EXTRA_TITLE).toString());
            assertEquals("example.com", n.extras.getCharSequence(Notification.EXTRA_TEXT).toString());
            assertNotNull(n.extras.getParcelable(Notification.EXTRA_MEDIA_SESSION));
            MediaController controls = new MediaController(PrivateBrowsingTest.context(), n.extras.getParcelable(Notification.EXTRA_MEDIA_SESSION));
            AtomicReference<Boolean> artwork = new AtomicReference<>(false);
            until(() -> { main(() -> artwork.set(bridge().owner() != null && bridge().owner().artworkData != null)); return artwork.get(); }, "Available Gecko artwork was not bridged");
            until(() -> notification() != null && notification().getLargeIcon() != null, "Media3 did not publish artwork");
            double beforeSwitch = time(reply);
            scenario.onActivity(a -> call(a, "createBrowserTab"));
            until(() -> time(reply) > beforeSwitch + .5, "Switching tabs stopped the playing source");
            scenario.onActivity(a -> {
                call(a, "closeBrowserTab", 1);
                // The existing close action intentionally opens the tab panel. Return to
                // the page through the normal Back action before injecting page gestures.
                assertNotNull(field(a, "activePanel"));
                a.onBackPressed();
                assertNull(field(a, "activePanel"));
            });
            double foregroundTime = time(reply);
            scenario.moveToState(Lifecycle.State.CREATED); // Actual Activity onPause/onStop, native engine inactive.
            until(() -> time(reply) > foregroundTime + 1.5, "Native audio stopped when the Activity went into background");
            PowerManager power = PrivateBrowsingTest.context().getSystemService(PowerManager.class);
            shell("input keyevent KEYCODE_SLEEP");
            try {
                until(() -> !power.isInteractive(), "Emulator screen did not switch off");
                double before = time(reply);
                until(() -> time(reply) > before + 1.5, "Audio time did not advance with screen off");
                mediaKey(controls, KeyEvent.KEYCODE_MEDIA_PAUSE);
                until(() -> !playing(reply), "System media pause did not reach Gecko");
                double paused = time(reply); SystemClock.sleep(800); assertEquals(paused, time(reply), .35);
                mediaKey(controls, KeyEvent.KEYCODE_MEDIA_PLAY);
                until(() -> playing(reply) && time(reply) > paused + .5, "System media play did not resume native audio");
                controls.getTransportControls().skipToNext();
                until(() -> reply.get().optInt("next") == 1, "System next-track did not reach Gecko");
                until(() -> notification() != null && "Snav test track 2".contentEquals(notification().extras.getCharSequence(Notification.EXTRA_TITLE)), "Metadata did not update");
                controls.getTransportControls().skipToPrevious();
                until(() -> reply.get().optInt("previous") == 1, "System previous-track did not reach Gecko");
                controls.getTransportControls().seekTo(30000);
                until(() -> time(reply) >= 30, "System absolute seek did not reach the native source");
                until(() -> controls.getPlaybackState() != null && controls.getPlaybackState().getPosition() >= 29000
                    && controls.getPlaybackState().getPosition() < 35000, "Native seek position was not published back to the OS session");
            } finally { shell("input keyevent KEYCODE_WAKEUP"); shell("wm dismiss-keyguard"); }
            scenario.moveToState(Lifecycle.State.RESUMED);
            // ActivityScenario resumes lifecycle callbacks but does not necessarily reorder the
            // task/window above Launcher after STOP + keyguard. Restore real input focus as a user does.
            scenario.onActivity(a -> a.startActivity(new android.content.Intent(a.getIntent())
                .setFlags(android.content.Intent.FLAG_ACTIVITY_REORDER_TO_FRONT | android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP)));
            AtomicReference<Boolean> focused = new AtomicReference<>(false);
            until(() -> { scenario.onActivity(a -> focused.set(a.hasWindowFocus())); return focused.get(); }, "Browser task did not regain real window focus");
            AudioManager audio = PrivateBrowsingTest.context().getSystemService(AudioManager.class);
            AudioFocusRequest competing = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build())
                .setOnAudioFocusChangeListener(change -> {}).build();
            assertEquals(AudioManager.AUDIOFOCUS_REQUEST_GRANTED, audio.requestAudioFocus(competing));
            try {
                AtomicReference<Boolean> interrupted = new AtomicReference<>(false);
                until(() -> { main(() -> interrupted.set(bridge().owner() != null && bridge().owner().interrupted)); return interrupted.get(); }, "Transient focus loss was not routed to native Gecko interruption");
            } finally { audio.abandonAudioFocusRequest(competing); }
            double interruptedTime = time(reply);
            until(() -> playing(reply) && time(reply) > interruptedTime + .5, "Audio did not resume after transient focus gain");
            AudioFocusRequest permanent = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build())
                .setOnAudioFocusChangeListener(change -> {}).build();
            assertEquals(AudioManager.AUDIOFOCUS_REQUEST_GRANTED, audio.requestAudioFocus(permanent));
            try { until(() -> !playing(reply), "Permanent focus loss did not pause Gecko"); }
            finally { audio.abandonAudioFocusRequest(permanent); }
            SystemClock.sleep(800); assertFalse("Permanent focus loss must not auto-resume", playing(reply));
            controls.getTransportControls().play();
            until(() -> playing(reply), "User play after permanent focus loss failed");
            int seeksBeforeEnd = reply.get().optInt("seeks");
            // Leave a real playable tail, rather than racing a 200 ms end against the
            // asynchronous native seek/play and OS-session updates on slower API 26 devices.
            controls.getTransportControls().seekTo(118000);
            untilMedia(() -> reply.get().optInt("seeks") > seeksBeforeEnd
                && Math.abs(reply.get().optDouble("lastSeek") - 118) < .01,
                reply, "System end-of-track seek did not reach the page");
            untilMedia(() -> reply.get().optInt("ended") > 0, reply, "Native source did not reach its natural end");
            untilMedia(() -> !playing(reply) && notification() == null, reply,
                "Natural media end left a session/notification behind");
            until(() -> reply.get().optBoolean("playButtonReady"), "Replay button did not paint after natural end");
            scenario.onActivity(a -> { View view = a.findViewById(R.id.geckoview); view.getLocationOnScreen(xy); xy[0] += view.getWidth()/2; xy[1] += view.getHeight()/2; });
            tap(xy);
            untilPlayback(reply);
            MediaController restarted = new MediaController(PrivateBrowsingTest.context(), notification().extras.getParcelable(Notification.EXTRA_MEDIA_SESSION));
            until(() -> restarted.getPlaybackState() != null && (restarted.getPlaybackState().getActions() & android.media.session.PlaybackState.ACTION_PAUSE) != 0,
                "Replayed native session lost its supported pause command");
            restarted.getTransportControls().stop();
            until(() -> !playing(reply) && notification() == null, "Stop left audio or a media notification alive");
        } finally {
            try { shell("input keyevent KEYCODE_WAKEUP"); shell("wm dismiss-keyguard"); }
            finally { if (fixture != null) extension(handler, addons, false, fixture); worker.quitSafely(); }
        }
    }
}
