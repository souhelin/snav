package io.github.souhelin.snav;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.Process;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.common.Player;
import androidx.media3.session.CommandButton;
import java.util.ArrayList;
import org.mozilla.geckoview.MediaSession.Feature;
import androidx.media3.session.DefaultMediaNotificationProvider;
import androidx.media3.session.MediaSession;
import androidx.media3.session.MediaSessionService;

/** One OS media session for the last playing live Gecko tab. Playback stays entirely in Gecko. */
@UnstableApi
public final class BrowserMediaService extends MediaSessionService {
    static final int NOTIFICATION_ID = 7202;
    static final String CHANNEL = "snav_media_playback";
    private BrowserMediaCoordinator bridge;
    private GeckoMediaPlayer player;
    private MediaSession mediaSession;
    private AudioManager audioManager;
    private AudioFocusRequest focusRequest;
    private BrowserMediaCoordinator.Entry focusOwner, attachedOwner;
    private final Runnable mediaChanged = this::changed;
    private boolean hasFocus, destroying;
    private PowerManager.WakeLock wakeLock;
    private long advertisedFeatures = -1;
    private final BroadcastReceiver noisy = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (AudioManager.ACTION_AUDIO_BECOMING_NOISY.equals(intent.getAction())) bridge.pause();
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        bridge = BrowserMediaCoordinator.get(this);
        audioManager = getSystemService(AudioManager.class);
        focusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build())
            .setAcceptsDelayedFocusGain(false).setWillPauseWhenDucked(true)
            .setOnAudioFocusChangeListener(this::onAudioFocusChange, new Handler(Looper.getMainLooper())).build();
        wakeLock = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Snav:MediaPlayback");
        wakeLock.setReferenceCounted(false);
        ContextCompat.registerReceiver(this, noisy, new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), ContextCompat.RECEIVER_NOT_EXPORTED);
        DefaultMediaNotificationProvider provider = new DefaultMediaNotificationProvider.Builder(this)
            .setNotificationId(NOTIFICATION_ID).setChannelId(CHANNEL).setChannelName(R.string.media_playback_channel).build();
        provider.setSmallIcon(R.drawable.ms_notifications);
        setMediaNotificationProvider(provider);
        setListener(new MediaSessionService.Listener() {
            @Override public void onForegroundServiceStartNotAllowedException() {
                // Android rejected promotion. Do not silently keep untracked audio running.
                bridge.stop(); stopSelf();
            }
        });
        player = new GeckoMediaPlayer(bridge, this::acquireFocus);
        Intent open = new Intent(this, MainActivity.class).setAction("io.github.souhelin.snav.OPEN_MEDIA")
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent activity = PendingIntent.getActivity(this, 7202, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        mediaSession = new MediaSession.Builder(this, player).setId("snav-gecko-media")
            .setSessionActivity(activity).setCallback(new MediaSession.Callback() {
                @Override public MediaSession.ConnectionResult onConnect(MediaSession session, MediaSession.ControllerInfo controller) {
                    // The exported service is discoverable, but arbitrary apps may not read tab metadata/control playback.
                    if (controller.getUid() != Process.myUid() && !controller.isTrusted()
                        && !session.isMediaNotificationController(controller)) return MediaSession.ConnectionResult.reject();
                    return new MediaSession.ConnectionResult.AcceptedResultBuilder(session).build();
                }
            }).build();
        addSession(mediaSession);
        bridge.observe(mediaChanged);
        changed();
    }

    private void changed() {
        if (destroying || player == null) return;
        BrowserMediaCoordinator.Entry e = bridge.owner();
        if (!bridge.valid(e)) {
            player.refresh();
            abandonFocus(); releaseWakeLock();
            attachedOwner = null;
            bridge.stopObserving(mediaChanged);
            stopForeground(STOP_FOREGROUND_REMOVE); stopSelf();
            return;
        }
        attachedOwner = e;
        if (e.playing) {
            if (!acquireFocus()) { bridge.pause(); return; }
            if (!wakeLock.isHeld()) wakeLock.acquire(); // Held only for actual playback, never merely for a paused notification.
        } else {
            releaseWakeLock();
            if (!e.interrupted) abandonFocus();
        }
        player.refresh();
        if (mediaSession != null && advertisedFeatures != e.features) {
            advertisedFeatures = e.features;
            ArrayList<CommandButton> buttons = new ArrayList<>();
            if (e.supports(Feature.PREVIOUS_TRACK)) buttons.add(new CommandButton.Builder(CommandButton.ICON_PREVIOUS)
                .setPlayerCommand(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM).setDisplayName("Faixa anterior").setSlots(CommandButton.SLOT_BACK).build());
            else if (e.supports(Feature.SEEK_BACKWARD)) buttons.add(new CommandButton.Builder(CommandButton.ICON_REWIND)
                .setPlayerCommand(Player.COMMAND_SEEK_BACK).setDisplayName("Retroceder").setSlots(CommandButton.SLOT_BACK).build());
            if (e.supports(Feature.NEXT_TRACK)) buttons.add(new CommandButton.Builder(CommandButton.ICON_NEXT)
                .setPlayerCommand(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM).setDisplayName("Próxima faixa").setSlots(CommandButton.SLOT_FORWARD).build());
            else if (e.supports(Feature.SEEK_FORWARD)) buttons.add(new CommandButton.Builder(CommandButton.ICON_FAST_FORWARD)
                .setPlayerCommand(Player.COMMAND_SEEK_FORWARD).setDisplayName("Avançar").setSlots(CommandButton.SLOT_FORWARD).build());
            mediaSession.setMediaButtonPreferences(buttons);
        }
    }

    boolean acquireFocus() {
        BrowserMediaCoordinator.Entry e = bridge.owner();
        if (!bridge.valid(e)) return false;
        if (hasFocus && focusOwner == e) return true;
        abandonFocus();
        int result;
        try { result = audioManager.requestAudioFocus(focusRequest); }
        catch (RuntimeException denied) { return false; }
        hasFocus = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
        focusOwner = hasFocus ? e : null;
        if (hasFocus) e.media.notifySystemAudioFocusChange(org.mozilla.geckoview.MediaSession.SYSTEM_AUDIO_FOCUS_GAIN);
        return hasFocus;
    }

    void onAudioFocusChange(int change) {
        if (destroying || focusOwner == null || bridge.owner() != focusOwner) return;
        if (change == AudioManager.AUDIOFOCUS_GAIN) {
            hasFocus = true;
            bridge.focusGained();
        } else if (change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) {
            hasFocus = false;
            // Pause even when ducking is allowed: intelligible speech/calls take precedence; native Gecko remembers the sources.
            bridge.focusLost(true);
        } else if (change == AudioManager.AUDIOFOCUS_LOSS) {
            bridge.focusLost(false);
            abandonFocus();
        }
    }
    private void abandonFocus() {
        if (focusOwner != null && audioManager != null) audioManager.abandonAudioFocusRequest(focusRequest);
        hasFocus = false; focusOwner = null;
    }
    private void releaseWakeLock() { if (wakeLock != null && wakeLock.isHeld()) wakeLock.release(); }

    @Nullable @Override public MediaSession onGetSession(MediaSession.ControllerInfo controllerInfo) {
        return bridge != null && bridge.valid(bridge.owner()) ? mediaSession : null;
    }
    @Override public int onStartCommand(@Nullable Intent intent, int flags, int startId) {
        super.onStartCommand(intent, flags, startId); // Media3 handles platform/media-button transport.
        if (bridge.owner() == null) stopSelf();
        else { bridge.observe(mediaChanged); changed(); }
        return START_NOT_STICKY; // Never resurrect a tab, runtime or private media after process death.
    }
    @Override public void onTaskRemoved(@Nullable Intent intent) {
        bridge.stop();
        stopSelf(); // User removed the browser task: no detached/orphan browser playback.
    }
    @Override public void onDestroy() {
        destroying = true;
        if (bridge != null) {
            bridge.stopObserving(mediaChanged);
            // A fresh play can arrive after terminal cleanup queued stopSelf, before onDestroy.
            // Never pause that replacement source from the dying service's lifecycle callback.
            if (attachedOwner != null && bridge.owner() == attachedOwner) bridge.pause();
        }
        abandonFocus(); releaseWakeLock();
        unregisterReceiver(noisy);
        if (mediaSession != null) { removeSession(mediaSession); mediaSession.release(); mediaSession = null; }
        if (player != null) { player.release(); player = null; }
        stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
    }
}
