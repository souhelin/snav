package io.github.souhelin.snav;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.io.ByteArrayOutputStream;
import java.util.IdentityHashMap;
import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;
import org.mozilla.geckoview.GeckoSession;
import org.mozilla.geckoview.Image;
import org.mozilla.geckoview.MediaSession;

/** Main-thread, process-only transport bridge. Never owns an Activity, View, runtime or decoder. */
final class BrowserMediaCoordinator {
    private static BrowserMediaCoordinator instance;
    static BrowserMediaCoordinator get(Context context) {
        if (instance == null) instance = new BrowserMediaCoordinator(context.getApplicationContext());
        return instance;
    }
    static final class Entry {
        final GeckoSession tab;
        final boolean privateMode;
        final String id = UUID.randomUUID().toString();
        MediaSession media;
        MediaSession.Metadata metadata;
        Image artwork;
        byte[] artworkData;
        String uri, pageTitle;
        long features, artworkRevision, positionTime;
        double duration = Double.NaN, position, rate = 1;
        boolean playing, interrupted;
        Entry(GeckoSession tab) { this.tab = tab; privateMode = tab.getSettings().getUsePrivateMode(); }
        boolean supports(long feature) { return (features & feature) != 0; }
        String title() {
            if (privateMode) return "Mídia anônima";
            String title = metadata == null ? null : metadata.title;
            return bounded(title == null || title.trim().isEmpty() ? pageTitle : title, "Reprodução de mídia");
        }
        String site() {
            if (privateMode) return "Snav · Navegação anônima";
            return bounded(uri == null ? null : Uri.parse(uri).getHost(), "Snav");
        }
        long positionMs() {
            double value = position;
            if (playing) value += (SystemClock.elapsedRealtime() - positionTime) * rate / 1000d;
            if (Double.isFinite(duration) && duration >= 0) value = Math.min(value, duration);
            return (long) (Math.max(0, value) * 1000d);
        }
        void setPlaying(boolean value) {
            position = positionMs() / 1000d;
            positionTime = SystemClock.elapsedRealtime();
            playing = value;
        }
    }
    private final Context context;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Map<GeckoSession, Entry> entries = new IdentityHashMap<>();
    // Lazily creates one worker, only for compressing public artwork already fetched by Gecko.
    private final java.util.concurrent.ExecutorService artworkWorker = Executors.newSingleThreadExecutor();
    private boolean artworkPending, serviceRequested;
    private Runnable observer;
    private Entry owner;
    private BrowserMediaCoordinator(Context context) { this.context = context; }
    Entry owner() { return owner; }
    void register(GeckoSession tab) {
        unregister(tab); // Also invalidate a closed/reopened session even when Gecko delivered no onKill.
        entries.put(tab, new Entry(tab));
    }
    boolean valid(Entry e) { return e != null && entries.get(e.tab) == e && e.tab.isOpen() && e.media != null; }
    private Entry entry(GeckoSession tab, MediaSession media) {
        Entry e = entries.get(tab);
        return valid(e) && e.media == media ? e : null;
    }
    void activated(GeckoSession tab, MediaSession media) {
        Entry e = entries.get(tab);
        if (e == null || !tab.isOpen()) return;
        if (e.media != media) { clear(e); e.media = media; }
    }
    void metadata(GeckoSession tab, MediaSession media, MediaSession.Metadata metadata) {
        Entry e = entry(tab, media);
        if (e == null || e.privateMode) return;
        e.metadata = metadata;
        Image image = metadata.artwork;
        if (image != e.artwork) { e.artwork = image; e.artworkData = null; e.artworkRevision++; }
        if (e == owner) { changed(); loadArtwork(); }
    }
    void features(GeckoSession tab, MediaSession media, long features) {
        Entry e = entry(tab, media);
        if (e != null) { e.features = features; if (e == owner) changed(); }
    }
    void position(GeckoSession tab, MediaSession media, MediaSession.PositionState state) {
        Entry e = entry(tab, media);
        if (e == null) return;
        e.duration = state.duration;
        e.position = Double.isFinite(state.position) ? Math.max(0, state.position) : 0;
        e.rate = Double.isFinite(state.playbackRate) ? state.playbackRate : 1;
        e.positionTime = SystemClock.elapsedRealtime();
        if (e == owner) changed();
    }
    void page(GeckoSession tab, String uri, String title) {
        Entry e = entries.get(tab);
        if (e == null) return;
        e.uri = uri; e.pageTitle = title;
        if (e == owner) changed();
    }
    void played(GeckoSession tab, MediaSession media) {
        Entry e = entries.get(tab);
        if (e == null || !tab.isOpen() || (e.media != null && e.media != media)) return;
        e.media = media;
        if (owner != null && owner != e) pause(); // Last playing tab owns system transport; never auto-resume the old tab.
        owner = e;
        e.interrupted = false;
        e.setPlaying(true);
        changed(); loadArtwork();
    }
    void paused(GeckoSession tab, MediaSession media) {
        Entry e = entry(tab, media);
        if (e != null) { e.setPlaying(false); if (e == owner) changed(); }
    }
    void stopped(GeckoSession tab, MediaSession media) {
        Entry e = entry(tab, media);
        if (e == null) return;
        e.setPlaying(false); e.interrupted = false; e.position = 0;
        e.artworkData = null; e.artworkRevision++;
        // Playback:none is not deactivation. Gecko may play again without re-announcing
        // unchanged features/metadata. Preserve that native capability cache until deactivated.
        if (owner == e) { owner = null; changed(); }
    }
    void ended(GeckoSession tab, MediaSession media) {
        Entry e = entries.get(tab);
        if (e != null && e.media == media) {
            clear(e);
            if (owner == e) { owner = null; changed(); }
        }
    }
    void unregister(GeckoSession tab) {
        Entry e = entries.remove(tab);
        if (e == null) return;
        if (e.media != null && tab.isOpen()) e.media.pause();
        clear(e);
        if (owner == e) { owner = null; changed(); }
    }
    private void clear(Entry e) {
        e.setPlaying(false); e.interrupted = false; e.media = null;
        e.metadata = null; e.artwork = null; e.artworkData = null; e.artworkRevision++;
        e.features = 0; e.duration = Double.NaN; e.position = 0; e.rate = 1;
    }
    void observe(Runnable observer) { this.observer = observer; serviceRequested = observer != null; }
    void stopObserving(Runnable expected) {
        if (observer == expected) { observer = null; serviceRequested = false; }
    }
    private void changed() {
        if (observer != null) { observer.run(); return; }
        if (owner == null || !owner.playing || serviceRequested) return;
        serviceRequested = true;
        try { // Media3 promotes itself only once its session/notification exists. Starting this
            // while visible avoids an orphan startForegroundService handshake if the tab closes immediately.
            context.startService(new Intent(context, BrowserMediaService.class)); }
        catch (IllegalStateException | SecurityException error) {
            serviceRequested = false;
            pause(); // OS denied background start: never leave untracked audio running.
        }
    }
    void play() {
        if (!valid(owner) || !owner.supports(MediaSession.Feature.PLAY)) return;
        owner.interrupted = false;
        owner.media.notifySystemAudioFocusChange(MediaSession.SYSTEM_AUDIO_FOCUS_GAIN);
        owner.media.play();
    }
    void pause() {
        if (!valid(owner)) return;
        owner.interrupted = false;
        owner.media.pause();
        owner.media.notifySystemAudioFocusChange(MediaSession.SYSTEM_AUDIO_FOCUS_PERMANENT_LOSS);
        owner.setPlaying(false);
        changed();
    }
    void stop() {
        Entry e = owner;
        if (e == null) return;
        if (valid(e)) {
            e.media.pause();
            e.media.notifySystemAudioFocusChange(MediaSession.SYSTEM_AUDIO_FOCUS_PERMANENT_LOSS);
            e.media.stop();
        }
        stopped(e.tab, e.media);
    }
    void focusLost(boolean transientLoss) {
        if (!valid(owner)) return;
        owner.interrupted = transientLoss && owner.playing;
        owner.media.notifySystemAudioFocusChange(transientLoss
            ? MediaSession.SYSTEM_AUDIO_FOCUS_TRANSIENT_LOSS : MediaSession.SYSTEM_AUDIO_FOCUS_PERMANENT_LOSS);
        if (!transientLoss) owner.media.pause();
        owner.setPlaying(false);
        changed();
    }
    void focusGained() {
        if (!valid(owner) || !owner.interrupted) return;
        owner.interrupted = false;
        owner.media.notifySystemAudioFocusChange(MediaSession.SYSTEM_AUDIO_FOCUS_GAIN);
        // Gecko resumes exactly the audible sources silenced by the native interruption.
    }
    private void loadArtwork() {
        Entry e = owner;
        if (artworkPending || !valid(e) || e.privateMode || e.artwork == null || e.artworkData != null) return;
        artworkPending = true;
        Image image = e.artwork;
        long revision = e.artworkRevision;
        WeakReference<Entry> reference = new WeakReference<>(e);
        try {
            image.getBitmap(256).accept(bitmap -> artworkWorker.execute(() -> {
                byte[] result = null;
                Bitmap scaled = null;
                try {
                    if (bitmap != null && !bitmap.isRecycled()) {
                        int width = bitmap.getWidth(), height = bitmap.getHeight();
                        float scale = Math.min(1f, 256f / Math.max(width, height));
                        scaled = Bitmap.createScaledBitmap(bitmap, Math.max(1, Math.round(width * scale)),
                            Math.max(1, Math.round(height * scale)), true);
                        ByteArrayOutputStream output = new ByteArrayOutputStream();
                        scaled.compress(Bitmap.CompressFormat.PNG, 100, output);
                        if (output.size() <= 512 * 1024) result = output.toByteArray();
                    }
                } catch (RuntimeException | OutOfMemoryError ignored) { }
                finally { if (scaled != null && scaled != bitmap) scaled.recycle(); }
                byte[] bytes = result;
                main.post(() -> artworkFinished(reference, image, revision, bytes));
            }), error -> main.post(() -> artworkFinished(reference, image, revision, null)));
        } catch (RuntimeException | OutOfMemoryError error) { artworkFinished(reference, image, revision, null); }
    }
    private void artworkFinished(WeakReference<Entry> reference, Image image, long revision, byte[] bytes) {
        artworkPending = false;
        Entry e = reference.get();
        if (owner == e && valid(e) && e.artworkRevision == revision) {
            e.artworkData = bytes;
            if (observer != null) observer.run();
            // Failure keeps text-only notification. Do not poll/retry the same artwork.
        }
        if (e == null || owner != e || e.artwork != image || e.artworkRevision != revision) loadArtwork();
    }
    private static String bounded(String text, String fallback) {
        if (text == null || text.trim().isEmpty()) return fallback;
        return text.substring(0, Math.min(512, text.length()));
    }
}
