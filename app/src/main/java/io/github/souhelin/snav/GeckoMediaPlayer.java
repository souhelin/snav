package io.github.souhelin.snav;

import android.os.Looper;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.Player;
import androidx.media3.common.PlaybackParameters;
import androidx.media3.common.SimpleBasePlayer;
import androidx.media3.common.util.UnstableApi;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import java.util.Collections;
import org.mozilla.geckoview.MediaSession;

/** Media3 state/command adapter only: no source loading, decoder, rendering, or ExoPlayer. */
@UnstableApi
final class GeckoMediaPlayer extends SimpleBasePlayer {
    interface Focus { boolean acquire(); }
    private final BrowserMediaCoordinator bridge;
    private final Focus focus;
    GeckoMediaPlayer(BrowserMediaCoordinator bridge, Focus focus) {
        super(Looper.getMainLooper()); this.bridge = bridge; this.focus = focus;
    }
    void refresh() { invalidateState(); }
    @Override protected State getState() {
        BrowserMediaCoordinator.Entry e = bridge.owner();
        Player.Commands.Builder commands = new Player.Commands.Builder().addAll(
            COMMAND_GET_CURRENT_MEDIA_ITEM, COMMAND_GET_TIMELINE, COMMAND_GET_METADATA,
            COMMAND_GET_AUDIO_ATTRIBUTES, COMMAND_RELEASE);
        State.Builder state = new State.Builder().setAudioAttributes(new AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build());
        if (!bridge.valid(e)) return state.setAvailableCommands(commands.build()).build();
        if (e.supports(e.playing ? MediaSession.Feature.PAUSE : MediaSession.Feature.PLAY)) commands.add(COMMAND_PLAY_PAUSE);
        // Stop also has to be available for Android's dismiss/stop transport even without a DOM stop handler.
        commands.add(COMMAND_STOP);
        if (e.supports(MediaSession.Feature.SEEK_TO)) commands.add(COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM);
        if (e.supports(MediaSession.Feature.SEEK_FORWARD)) commands.add(COMMAND_SEEK_FORWARD);
        if (e.supports(MediaSession.Feature.SEEK_BACKWARD)) commands.add(COMMAND_SEEK_BACK);
        if (e.supports(MediaSession.Feature.NEXT_TRACK)) commands.addAll(COMMAND_SEEK_TO_NEXT, COMMAND_SEEK_TO_NEXT_MEDIA_ITEM);
        if (e.supports(MediaSession.Feature.PREVIOUS_TRACK)) commands.addAll(COMMAND_SEEK_TO_PREVIOUS, COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM);
        MediaMetadata.Builder metadata = new MediaMetadata.Builder().setTitle(e.title())
            .setArtist(e.site()).setDisplayTitle(e.title()).setSubtitle(e.site());
        if (!e.privateMode && e.artworkData != null) metadata.setArtworkData(e.artworkData, MediaMetadata.PICTURE_TYPE_FRONT_COVER);
        MediaItem item = new MediaItem.Builder().setMediaId(e.id).setMediaMetadata(metadata.build()).build();
        long durationUs = Double.isFinite(e.duration) && e.duration >= 0
            && e.duration < Long.MAX_VALUE / 1000000d ? (long) (e.duration * 1000000d) : C.TIME_UNSET;
        MediaItemData data = new MediaItemData.Builder(e.id).setMediaItem(item)
            .setIsSeekable(e.supports(MediaSession.Feature.SEEK_TO)).setDurationUs(durationUs).build();
        // State is immutable: never retain e::positionMs, whose mutable baseline would also
        // change the PREVIOUS state and hide native seeks from Media3's discontinuity detection.
        long position = e.positionMs();
        return state.setAvailableCommands(commands.build()).setPlaylist(Collections.singletonList(data))
            .setCurrentMediaItemIndex(0).setPlaybackState(Player.STATE_READY)
            .setPlayWhenReady(e.playing, Player.PLAY_WHEN_READY_CHANGE_REASON_REMOTE)
            .setPlaybackParameters(new PlaybackParameters((float) (e.rate > 0 && e.rate <= Float.MAX_VALUE ? e.rate : 1)))
            .setContentBufferedPositionMs(PositionSupplier.getConstant(position)).setContentPositionMs(position).build();
    }
    @Override protected ListenableFuture<?> handleSetPlayWhenReady(boolean play) {
        if (play) { if (focus.acquire()) bridge.play(); }
        else bridge.pause();
        return Futures.immediateVoidFuture();
    }
    @Override protected ListenableFuture<?> handleStop() { bridge.stop(); return Futures.immediateVoidFuture(); }
    @Override protected ListenableFuture<?> handleRelease() { return Futures.immediateVoidFuture(); }
    @Override protected ListenableFuture<?> handleSeek(int index, long position, int command) {
        BrowserMediaCoordinator.Entry e = bridge.owner();
        if (!bridge.valid(e)) return Futures.immediateVoidFuture();
        switch (command) {
            case COMMAND_SEEK_TO_NEXT: case COMMAND_SEEK_TO_NEXT_MEDIA_ITEM:
                if (e.supports(MediaSession.Feature.NEXT_TRACK)) e.media.nextTrack(); break;
            case COMMAND_SEEK_TO_PREVIOUS: case COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM:
                if (e.supports(MediaSession.Feature.PREVIOUS_TRACK)) e.media.previousTrack(); break;
            case COMMAND_SEEK_FORWARD:
                if (e.supports(MediaSession.Feature.SEEK_FORWARD)) e.media.seekForward(); break;
            case COMMAND_SEEK_BACK:
                if (e.supports(MediaSession.Feature.SEEK_BACKWARD)) e.media.seekBackward(); break;
            default:
                if (e.supports(MediaSession.Feature.SEEK_TO) && position != C.TIME_UNSET) e.media.seekTo(Math.max(0, position) / 1000d, false);
        }
        return Futures.immediateVoidFuture();
    }
}
