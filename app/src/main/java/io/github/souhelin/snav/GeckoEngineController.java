package io.github.souhelin.snav;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;

import org.mozilla.geckoview.AllowOrDeny;
import org.mozilla.geckoview.ContentBlocking;
import org.mozilla.geckoview.GeckoResult;
import org.mozilla.geckoview.GeckoRuntime;
import org.mozilla.geckoview.GeckoRuntimeSettings;
import org.mozilla.geckoview.GeckoSession;
import org.mozilla.geckoview.GeckoSessionSettings;
import org.mozilla.geckoview.GeckoView;
import org.mozilla.geckoview.MediaSession;
import org.mozilla.geckoview.StorageController;
import org.mozilla.geckoview.WebRequestError;
import org.mozilla.geckoview.WebResponse;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Owns the process-wide Gecko runtime and isolated per-tab GeckoSessions so each browser tab
 * maintains its own independent navigation history, DOM/scroll state, and async callbacks.
 */
public final class GeckoEngineController {
    public interface Listener {
        default void onDocumentStarted(GeckoSession session, String uri) {}
        default void onSessionStateChanged(GeckoSession session, GeckoSession.SessionState state) {}
        default void onPageStarted(String uri) {}
        default void onTabLoadChanged(GeckoSession session) {}
        default void onTabPainted(GeckoSession session) {}
        default void onPageStopped(boolean success) {}
        default void onPageLoadError(String uri) {}
        default void onProgressChanged(int progress) {}
        default void onLocationChanged(String uri) {}
        default void onTitleChanged(String title) {}
        default void onCanGoBackChanged(boolean canGoBack) {}
        default void onCanGoForwardChanged(boolean canGoForward) {}
        default void onInsecureNavigationBlocked(String uri, String sourceUri) {}
        default void onExternalNavigationRequested(String uri) {}
        default void onNewTabRequested(String uri) {}
        default void onExtensionInstallRequested(String uri) {}
        default void onExternalResponse(WebResponse response) {}
        default void onContextMenu(int x, int y, GeckoSession.ContentDelegate.ContextElement element) {}
        default void onFullScreenChanged(boolean fullScreen) {}
        default void onMetaViewportFitChanged(String viewportFit) {}
        default void onMediaFullscreenChanged(boolean enabled, MediaSession.ElementMetadata metadata) {}
        default void onMediaPlaybackStateChanged(boolean playing) {}
        default void onContentProcessCrashed() {}
        default void onScrollChanged(int scrollY) {}
        default void onBackgroundTabUpdated(
            GeckoSession tabSession, String uri, String title, GeckoSession.SessionState state) {}
    }

    // A page may request installation only through an explicit direct XPI link.
    static boolean isDirectExtensionLink(Uri uri, boolean hasUserGesture) {
        if (!hasUserGesture || uri == null || !"https".equalsIgnoreCase(uri.getScheme())
                || uri.getHost() == null || uri.getUserInfo() != null) return false;
        String path = uri.getPath();
        return path != null && path.toLowerCase(java.util.Locale.ROOT).endsWith(".xpi");
    }

    private static final class TabSessionState {
        String currentUri;
        String loadingUri;
        // Gecko can report the initial blank document after a real load was requested.
        boolean awaitingInitialLocation;
        String title;
        boolean pageLoading;
        boolean contentLost;
        int progress;
        boolean canGoBack;
        boolean canGoForward;
        int scrollY;
        boolean readerable;
        String detectedLanguage;
        MediaSession mediaSession;
        boolean mediaPlaying;
        GeckoSession.PermissionDelegate.ContentPermission trackingPermission;
        GeckoSession.SessionState sessionState;
    }

    private final BrowserMediaCoordinator mediaCoordinator;
    private static GeckoRuntime runtime;
    private String privateContextId;

    private final GeckoView view;
    private final Map<GeckoSession, TabSessionState> sessions = new IdentityHashMap<>();
    private GeckoSession session;
    private final Handler mainHandler;
    private final HandlerThread storageThread;
    private final Handler storageHandler;
    private Listener listener;
    private Consumer<GeckoSession> sessionConfigurer;
    private Consumer<GeckoSession> sessionDisposeListener;
    private volatile boolean closed;
    private boolean active;
    private boolean activeStateApplied;
    private boolean sessionActive;
    private boolean javaScriptEnabled;
    private final android.content.SharedPreferences trackingPreferences;
    private final org.mozilla.geckoview.ContentBlockingController contentBlockingController;
    private final StorageController storageController;
    private MediaSession mediaSession;
    private boolean mediaPlaying;
    private boolean canGoBack;
    private boolean canGoForward;
    private boolean storageOperationInProgress;
    private String currentUri;
    private String loadingUri;
    private GeckoSession.SessionState sessionState;

    public GeckoEngineController(Context context, GeckoView view, Listener listener,
                                 boolean javaScriptEnabled, boolean trackingProtectionEnabled) {
        if (context == null || view == null) {
            throw new IllegalArgumentException("Context and GeckoView are required");
        }
        mediaCoordinator = BrowserMediaCoordinator.get(context);
        this.view = view;
        this.listener = listener;
        this.javaScriptEnabled = javaScriptEnabled;
        // The legacy constructor argument is retained for source compatibility. User policy now
        // controls categories; keep the session gate on so site exceptions stay native and scoped.
        trackingPreferences = context.getSharedPreferences("Dados", Context.MODE_PRIVATE);
        TrackingProtectionPolicy.migrate(trackingPreferences);
        TrackingProtectionPolicy trackingPolicy = new TrackingProtectionPolicy(trackingPreferences);

        synchronized (GeckoEngineController.class) {
            if (runtime == null) {
                ContentBlocking.Settings contentBlocking = trackingPolicy.initialSettings();

                GeckoRuntimeSettings settings = new GeckoRuntimeSettings.Builder()
                    .contentBlocking(contentBlocking)
                    .javaScriptEnabled(javaScriptEnabled)
                    .aboutConfigEnabled(false)
                    .remoteDebuggingEnabled(false)
                    .allowInsecureConnections(GeckoRuntimeSettings.HTTPS_ONLY)
                    .build();
                runtime = GeckoRuntime.create(context.getApplicationContext(), settings);
                runtime.setWebNotificationDelegate(new WebNotificationBridge(context));
            }
        }

        trackingPolicy.apply(runtime.getSettings());
        contentBlockingController = runtime.getContentBlockingController();
        // Runtime controller getters are @UiThread; the controller operations below
        // have their own @AnyThread/@HandlerThread contracts. Never fetch it in a worker.
        storageController = runtime.getStorageController();
        mainHandler = new Handler(Looper.getMainLooper());
        storageThread = new HandlerThread("SnavGeckoStorage");
        storageThread.start();
        storageHandler = new Handler(storageThread.getLooper());

        session = createConfiguredSession();
        view.setSession(session);
    }

    public static GeckoRuntime getRuntime() {
        synchronized (GeckoEngineController.class) {
            if (runtime == null) throw new IllegalStateException("GeckoRuntime has not been initialized");
            return runtime;
        }
    }

    private GeckoSession createConfiguredSession() { return createConfiguredSession(false); }

    private GeckoSession createConfiguredSession(boolean privateMode) {
        if (privateMode && privateContextId == null) privateContextId = "snav-private-" + java.util.UUID.randomUUID();
        GeckoSessionSettings.Builder settings = new GeckoSessionSettings.Builder().usePrivateMode(privateMode)
            .suspendMediaWhenInactive(false);
        if (privateMode) settings.contextId(privateContextId);
        GeckoSession tabSession = new GeckoSession(settings.build());
        TabSessionState tabState = new TabSessionState();
        sessions.put(tabSession, tabState);
        mediaCoordinator.register(tabSession);
        tabSession.getSettings().setUseTrackingProtection(true);
        tabSession.getSettings().setAllowJavascript(javaScriptEnabled);
        attachDelegates(tabSession);
        tabSession.open(runtime);
        if (sessionConfigurer != null) {
            sessionConfigurer.accept(tabSession);
        }
        return tabSession;
    }

    private void syncTopLevelFromActiveState() {
        TabSessionState activeState = sessions.get(session);
        if (activeState == null) {
            currentUri = null;
            loadingUri = null;
            canGoBack = false;
            canGoForward = false;
            sessionState = null;
            mediaSession = null;
            updateMediaPlaying(false);
            return;
        }
        currentUri = activeState.currentUri;
        loadingUri = activeState.loadingUri;
        canGoBack = activeState.canGoBack;
        canGoForward = activeState.canGoForward;
        sessionState = activeState.sessionState == null
            ? null : new GeckoSession.SessionState(activeState.sessionState);
        mediaSession = activeState.mediaSession;
        updateMediaPlaying(activeState.mediaPlaying);
    }

    private void notifyBackgroundTab(GeckoSession tabSession, TabSessionState state) {
        Listener callback = this.listener;
        if (!closed && callback != null && state != null) {
            callback.onBackgroundTabUpdated(tabSession, state.currentUri, state.title, state.sessionState);
        }
    }

    private void attachDelegates(GeckoSession targetSession) {
        // Prompt UI belongs to the embedding app, not to GeckoView.
        targetSession.setMediaSessionDelegate(new MediaSession.Delegate() {
            @Override public void onActivated(GeckoSession current, MediaSession media) {
                TabSessionState state = sessions.get(current);
                if (closed || state == null) return;
                state.mediaSession = media;
                mediaCoordinator.activated(current, media);
                if (current == session) mediaSession = media;
            }
            @Override public void onDeactivated(GeckoSession current, MediaSession media) {
                TabSessionState state = sessions.get(current);
                if (closed || state == null) return;
                mediaCoordinator.ended(current, media);
                if (state.mediaSession == media) {
                    state.mediaSession = null;
                    state.mediaPlaying = false;
                }
                if (current == session && mediaSession == media) {
                    mediaSession = null;
                    updateMediaPlaying(false);
                    Listener callback = GeckoEngineController.this.listener;
                    if (!closed && callback != null) {
                        callback.onMediaFullscreenChanged(false, null);
                    }
                }
            }
            @Override public void onPlay(GeckoSession current, MediaSession media) {
                TabSessionState state = sessions.get(current);
                if (closed || state == null) return;
                state.mediaSession = media;
                state.mediaPlaying = true;
                mediaCoordinator.played(current, media);
                if (current == session) { mediaSession = media; updateMediaPlaying(true); }
            }
            @Override public void onPause(GeckoSession current, MediaSession media) {
                TabSessionState state = sessions.get(current);
                if (closed || state == null || state.mediaSession != media) return;
                state.mediaPlaying = false;
                mediaCoordinator.paused(current, media);
                if (current == session) updateMediaPlaying(false);
            }
            @Override public void onStop(GeckoSession current, MediaSession media) {
                TabSessionState state = sessions.get(current);
                if (closed || state == null || state.mediaSession != media) return;
                state.mediaPlaying = false;
                mediaCoordinator.ended(current, media);
                if (current == session) updateMediaPlaying(false);
            }
            @Override public void onMetadata(GeckoSession current, MediaSession media, MediaSession.Metadata meta) {
                if (!closed && sessions.containsKey(current)) mediaCoordinator.metadata(current, media, meta);
            }
            @Override public void onFeatures(GeckoSession current, MediaSession media, long features) {
                if (!closed && sessions.containsKey(current)) mediaCoordinator.features(current, media, features);
            }
            @Override public void onPositionState(GeckoSession current, MediaSession media, MediaSession.PositionState position) {
                if (!closed && sessions.containsKey(current)) mediaCoordinator.position(current, media, position);
            }
            @Override public void onFullscreen(GeckoSession current, MediaSession media,
                                               boolean enabled, MediaSession.ElementMetadata meta) {
                TabSessionState state = sessions.get(current);
                if (closed || state == null) return;
                state.mediaSession = media;
                if (current == session) {
                    mediaSession = media;
                    Listener callback = GeckoEngineController.this.listener;
                    if (!closed && callback != null) {
                        callback.onMediaFullscreenChanged(enabled, meta);
                    }
                }
            }
        });

        targetSession.setContentDelegate(new GeckoSession.ContentDelegate() {
            @Override public void onFirstContentfulPaint(GeckoSession currentSession) {
                if (!closed && sessions.containsKey(currentSession) && !needsContentRecovery(currentSession)
                    && listener != null) listener.onTabPainted(currentSession);
            }

            @Override
            public void onTitleChange(GeckoSession currentSession, String title) {
                TabSessionState state = sessions.get(currentSession);
                if (closed || state == null) return;
                state.title = title;
                mediaCoordinator.page(currentSession, state.currentUri, title);
                if (currentSession == session) {
                    Listener callback = GeckoEngineController.this.listener;
                    if (callback != null) callback.onTitleChanged(title);
                } else {
                    notifyBackgroundTab(currentSession, state);
                }
            }

            @Override
            public void onContextMenu(GeckoSession currentSession, int x, int y, GeckoSession.ContentDelegate.ContextElement element) {
                if (currentSession != session) return;
                Listener callback = GeckoEngineController.this.listener;
                if (!closed && callback != null) callback.onContextMenu(x, y, element);
            }

            @Override
            public void onExternalResponse(GeckoSession currentSession, WebResponse response) {
                if (currentSession == session) {
                    Listener callback = GeckoEngineController.this.listener;
                    if (!closed && callback != null) {
                        callback.onExternalResponse(response);
                        return;
                    }
                }
                if (response != null && response.body != null) {
                    try { response.body.close(); } catch (Exception ignored) {}
                }
            }

            @Override
            public void onFullScreen(GeckoSession currentSession, boolean fullScreen) {
                if (currentSession == session) {
                    Listener callback = GeckoEngineController.this.listener;
                    if (!closed && callback != null) callback.onFullScreenChanged(fullScreen);
                } else if (fullScreen) {
                    currentSession.exitFullScreen();
                }
            }

            @Override
            public void onMetaViewportFitChange(GeckoSession currentSession, String viewportFit) {
                if (currentSession != session) return;
                Listener callback = GeckoEngineController.this.listener;
                if (!closed && callback != null) callback.onMetaViewportFitChanged(viewportFit);
            }

            @Override public void onCrash(GeckoSession currentSession) { contentProcessLost(currentSession); }
            @Override public void onKill(GeckoSession currentSession) { contentProcessLost(currentSession); }
        });

        targetSession.setProgressDelegate(new GeckoSession.ProgressDelegate() {
            @Override
            public void onPageStart(GeckoSession currentSession, String uri) {
                TabSessionState state = sessions.get(currentSession);
                if (closed || state == null || state.contentLost) return;
                state.loadingUri = uri;
                state.trackingPermission = null;
                state.pageLoading = true;
                state.progress = 8;
                state.readerable = false;
                state.detectedLanguage = null;
                Listener documentListener = GeckoEngineController.this.listener;
                if (documentListener != null) documentListener.onDocumentStarted(currentSession, uri);
                if (currentSession == session) {
                    loadingUri = uri;
                    Listener callback = GeckoEngineController.this.listener;
                    if (callback != null) callback.onPageStarted(uri);
                }
                notifyTabLoadChanged(currentSession);
            }

            @Override
            public void onPageStop(GeckoSession currentSession, boolean success) {
                TabSessionState state = sessions.get(currentSession);
                if (closed || state == null || state.contentLost) return;
                state.pageLoading = false;
                state.progress = 100;
                if (currentSession == session) {
                    Listener callback = GeckoEngineController.this.listener;
                    if (callback != null) callback.onPageStopped(success);
                } else {
                    notifyBackgroundTab(currentSession, state);
                }
                notifyTabLoadChanged(currentSession);
            }

            @Override
            public void onProgressChange(GeckoSession currentSession, int progress) {
                TabSessionState state = sessions.get(currentSession);
                if (closed || state == null || state.contentLost) return;
                state.progress = progress;
                if (currentSession == session) {
                    Listener callback = GeckoEngineController.this.listener;
                    if (callback != null) callback.onProgressChanged(progress);
                }
                notifyTabLoadChanged(currentSession);
            }

            @Override
            public void onSessionStateChange(GeckoSession currentSession, GeckoSession.SessionState updatedState) {
                TabSessionState state = sessions.get(currentSession);
                if (closed || state == null || state.contentLost) return;
                GeckoSession.SessionState copy = updatedState == null
                    ? null : new GeckoSession.SessionState(updatedState);
                state.sessionState = copy;
                if (currentSession == session) {
                    sessionState = copy == null ? null : new GeckoSession.SessionState(copy);
                } else {
                    notifyBackgroundTab(currentSession, state);
                }
                Listener callback = GeckoEngineController.this.listener;
                if (callback != null) callback.onSessionStateChanged(currentSession, copy);
            }
        });

        targetSession.setNavigationDelegate(new GeckoSession.NavigationDelegate() {
            @Override
            public GeckoResult<AllowOrDeny> onLoadRequest(
                GeckoSession currentSession,
                GeckoSession.NavigationDelegate.LoadRequest request
            ) {
                String uri = request == null ? null : request.uri;
                if (uri == null) return GeckoResult.deny();
                Uri parsed = Uri.parse(uri);
                boolean isForegroundSession = currentSession == session;
                if ("https".equalsIgnoreCase(parsed.getScheme())
                    && parsed.getHost() != null && parsed.getUserInfo() == null) {
                    if (isDirectExtensionLink(parsed, request.hasUserGesture)) {
                        Listener callback = GeckoEngineController.this.listener;
                        if (isForegroundSession && !closed && callback != null) {
                            callback.onExtensionInstallRequested(uri);
                        }
                        return GeckoResult.deny();
                    }
                    if (request.target == GeckoSession.NavigationDelegate.TARGET_WINDOW_NEW) {
                        Listener callback = GeckoEngineController.this.listener;
                        if (isForegroundSession && request.hasUserGesture && !closed && callback != null) {
                            callback.onNewTabRequested(uri);
                        }
                        return GeckoResult.deny();
                    }
                    return GeckoResult.allow();
                }
                if (uri.equals("about:blank")) return GeckoResult.allow();
                if (uri.regionMatches(true, 0, "about:reader?", 0, 13)) {
                    String readerTarget = readerTargetFromUri(uri);
                    Uri readerUri = readerTarget == null ? null : Uri.parse(readerTarget);
                    if (readerUri != null && "https".equalsIgnoreCase(readerUri.getScheme())
                        && readerUri.getHost() != null && readerUri.getUserInfo() == null) {
                        return GeckoResult.allow();
                    }
                    return GeckoResult.deny();
                }
                if (isForegroundSession) {
                    Listener callback = GeckoEngineController.this.listener;
                    if ("http".equalsIgnoreCase(parsed.getScheme())) {
                        if (!closed && callback != null) callback.onInsecureNavigationBlocked(uri, request.triggerUri);
                    } else if (!closed && callback != null) {
                        callback.onExternalNavigationRequested(uri);
                    }
                }
                return GeckoResult.deny();
            }

            @Override
            public GeckoResult<String> onLoadError(GeckoSession currentSession, String uri, WebRequestError error) {
                TabSessionState state = sessions.get(currentSession);
                if (closed || state == null) return null;
                String targetLoadingUri = state != null ? state.loadingUri : loadingUri;
                if (state != null) {
                    state.pageLoading = false;
                    state.readerable = false;
                }
                if (currentSession == session) {
                    Listener callback = GeckoEngineController.this.listener;
                    if (!closed && callback != null && uri != null && uri.equals(targetLoadingUri)) {
                        callback.onPageLoadError(uri);
                    }
                }
                notifyTabLoadChanged(currentSession);
                // Never bypass TLS errors or load an insecure error page.
                return null;
            }

            @Override
            public void onLocationChange(
                GeckoSession currentSession,
                String uri,
                List<GeckoSession.PermissionDelegate.ContentPermission> permissions,
                Boolean hasUserGesture
            ) {
                TabSessionState state = sessions.get(currentSession);
                if (closed || state == null) return;
                if (state.awaitingInitialLocation && "about:blank".equals(uri)) return;
                if (uri != null && !"about:blank".equals(uri)) state.awaitingInitialLocation = false;
                if (uri != null && !uri.equals(state.currentUri)) {
                    state.readerable = false;
                }
                state.currentUri = uri;
                mediaCoordinator.page(currentSession, uri, state.title);
                state.trackingPermission = null;
                if (permissions != null) for (GeckoSession.PermissionDelegate.ContentPermission permission : permissions) {
                    if (permission.permission == GeckoSession.PermissionDelegate.PERMISSION_TRACKING) state.trackingPermission = permission;
                }
                if (currentSession == session) {
                    currentUri = uri;
                    Listener callback = GeckoEngineController.this.listener;
                    if (callback != null) callback.onLocationChanged(uri);
                } else {
                    notifyBackgroundTab(currentSession, state);
                }
            }

            @Override
            public void onCanGoBack(GeckoSession currentSession, boolean value) {
                TabSessionState state = sessions.get(currentSession);
                if (closed || state == null) return;
                state.canGoBack = value;
                if (currentSession == session) {
                    canGoBack = value;
                    Listener callback = GeckoEngineController.this.listener;
                    if (callback != null) callback.onCanGoBackChanged(value);
                }
            }

            @Override
            public void onCanGoForward(GeckoSession currentSession, boolean value) {
                TabSessionState state = sessions.get(currentSession);
                if (closed || state == null) return;
                state.canGoForward = value;
                if (currentSession == session) {
                    canGoForward = value;
                    Listener callback = GeckoEngineController.this.listener;
                    if (callback != null) callback.onCanGoForwardChanged(value);
                }
            }
        });

        targetSession.setScrollDelegate(new GeckoSession.ScrollDelegate() {
            @Override
            public void onScrollChanged(GeckoSession currentSession, int scrollX, int scrollY) {
                TabSessionState state = sessions.get(currentSession);
                if (closed || state == null) return;
                state.scrollY = scrollY;
                if (currentSession == session) {
                    Listener callback = GeckoEngineController.this.listener;
                    if (callback != null) callback.onScrollChanged(scrollY);
                }
            }
        });
    }

    private void notifyTabLoadChanged(GeckoSession source) {
        if (!closed && sessions.containsKey(source) && listener != null) listener.onTabLoadChanged(source);
    }

    private void contentProcessLost(GeckoSession target) {
        TabSessionState state = sessions.get(target);
        if (closed || state == null || state.contentLost) return;
        mediaCoordinator.unregister(target);
        state.contentLost = true;
        state.trackingPermission = null;
        state.pageLoading = false;
        state.readerable = false;
        state.detectedLanguage = null;
        state.mediaSession = null;
        state.mediaPlaying = false;
        state.canGoBack = false;
        state.canGoForward = false;
        // Invalidate prompts/translation work tied to the dead content process.
        if (sessionDisposeListener != null) sessionDisposeListener.accept(target);
        if (listener != null) listener.onDocumentStarted(target, state.currentUri);
        if (target == session) {
            canGoBack = false; canGoForward = false;
            activeStateApplied = false;
            mediaSession = null;
            updateMediaPlaying(false);
            Listener callback = listener;
            if (callback != null) {
                callback.onMediaFullscreenChanged(false, null);
                callback.onFullScreenChanged(false);
                callback.onContentProcessCrashed();
            }
        } else notifyBackgroundTab(target, state);
        notifyTabLoadChanged(target);
    }

    public String getRecoveryUri() {
        TabSessionState state = sessions.get(session);
        String candidate = state == null ? null : state.loadingUri;
        if (candidate != null && "https".equalsIgnoreCase(Uri.parse(candidate).getScheme())) return candidate;
        return currentUri;
    }

    public boolean needsContentRecovery(GeckoSession target) {
        TabSessionState state = sessions.get(target);
        return state != null && state.contentLost;
    }

    /** Reopen the documented closed session only for a user-requested load, never reload-loop. */
    private void prepareActiveSessionForLoad() {
        TabSessionState state = sessions.get(session);
        if (state == null || (!state.contentLost && session.isOpen())) return;
        view.releaseSession();
        if (session.isOpen()) session.close();
        session.open(runtime);
        mediaCoordinator.register(session);
        state.contentLost = false;
        state.awaitingInitialLocation = true;
        state.sessionState = null;
        sessionState = null;
        if (sessionConfigurer != null) sessionConfigurer.accept(session);
        view.setSession(session);
        activeStateApplied = false;
        setActive(active);
    }

    public void setSessionConfigurer(
        Consumer<GeckoSession> configurer,
        Consumer<GeckoSession> disposeListener
    ) {
        ensureOpen();
        this.sessionConfigurer = configurer;
        this.sessionDisposeListener = disposeListener;
        if (configurer != null) {
            for (GeckoSession existing : new ArrayList<>(sessions.keySet())) {
                configurer.accept(existing);
            }
        }
    }

    public GeckoSession createTabSession() { return createTabSession(false); }

    public GeckoSession createTabSession(boolean privateMode) {
        ensureOpen();
        GeckoSession created = createConfiguredSession(privateMode);
        created.setActive(false);
        created.setFocused(false);
        return created;
    }

    public boolean ownsSession(GeckoSession candidate) {
        return candidate != null && sessions.containsKey(candidate);
    }

    public void selectSession(GeckoSession targetSession) {
        ensureOpen();
        if (targetSession == null || !sessions.containsKey(targetSession)) {
            throw new IllegalArgumentException("Target GeckoSession is not managed by GeckoEngineController");
        }
        if (targetSession == session) {
            syncTopLevelFromActiveState();
            return;
        }
        if (session.isOpen()) {
            session.flushSessionState();
            session.setActive(false);
            session.setFocused(false);
        }
        view.releaseSession();

        session = targetSession;
        if (!session.isOpen() && !needsContentRecovery(session)) {
            session.open(runtime);
        }
        if (!session.isOpen()) {
            activeStateApplied = false;
            syncTopLevelFromActiveState();
            return;
        }
        view.setSession(session);
        activeStateApplied = true;
        sessionActive = active;
        session.setActive(active);
        session.setFocused(active);
        syncTopLevelFromActiveState();
    }

    public void closeTabSession(GeckoSession tabSession) {
        if (closed || tabSession == null || tabSession == session) return;
        mediaCoordinator.unregister(tabSession);
        TabSessionState removed = sessions.remove(tabSession);
        if (removed != null && removed.mediaSession != null) {
            removed.mediaSession.pause();
        }
        if (sessionDisposeListener != null) {
            sessionDisposeListener.accept(tabSession);
        }
        if (tabSession.isOpen()) {
            tabSession.close();
        }
        clearUnusedPrivateContext();
    }

    /** Native cleanup is scoped to this private epoch, never to ordinary browsing data.
     * The Gecko API dispatches cleanup without a completion result. A new epoch gets
     * a different context even if native teardown of the previous epoch is pending. */
    private void clearUnusedPrivateContext() {
        for (GeckoSession candidate : sessions.keySet()) {
            if (candidate.getSettings().getUsePrivateMode()) return;
        }
        if (privateContextId != null) {
            storageController.clearDataForSessionContext(privateContextId);
            privateContextId = null;
        }
    }

    public GeckoSession replaceActiveWithFreshSession() {
        ensureOpen();
        GeckoSession previous = session;
        GeckoSession fresh = createConfiguredSession();
        selectSession(fresh);
        closeTabSession(previous);
        return fresh;
    }

    /** Configure only the selected session; callers reload after changing an existing page. */
    public void setDesktopMode(boolean desktop) {
        ensureOpen();
        applyDesktopMode(session, desktop);
    }

    static void applyDesktopMode(GeckoSession targetSession, boolean desktop) {
        GeckoSessionSettings settings = targetSession.getSettings();
        settings.setUserAgentMode(desktop ? GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
            : GeckoSessionSettings.USER_AGENT_MODE_MOBILE);
        settings.setViewportMode(desktop ? GeckoSessionSettings.VIEWPORT_MODE_DESKTOP
            : GeckoSessionSettings.VIEWPORT_MODE_MOBILE);
    }

    public GeckoSession getSession() { ensureOpen(); return session; }
    public GeckoSession.SessionState getSessionState() {
        ensureOpen();
        return sessionState == null ? null : new GeckoSession.SessionState(sessionState);
    }

    public GeckoSession.SessionState getSessionState(GeckoSession targetSession) {
        ensureOpen();
        TabSessionState state = sessions.get(targetSession);
        return state == null || state.sessionState == null
            ? null : new GeckoSession.SessionState(state.sessionState);
    }

    public void flushSessionState() {
        ensureOpen();
        if (session.isOpen()) session.flushSessionState();
    }

    public void flushSessionState(GeckoSession targetSession) {
        ensureOpen();
        if (targetSession != null && sessions.containsKey(targetSession) && targetSession.isOpen()) {
            targetSession.flushSessionState();
        }
    }

    public void restoreState(GeckoSession.SessionState state, String expectedUri) {
        ensureOpen();
        if (state == null) return;
        loadingUri = expectedUri;
        sessionState = new GeckoSession.SessionState(state);
        TabSessionState tabState = sessions.get(session);
        if (tabState != null) {
            tabState.loadingUri = expectedUri;
            tabState.awaitingInitialLocation = expectedUri != null && expectedUri.startsWith("https://");
            tabState.sessionState = new GeckoSession.SessionState(state);
            tabState.readerable = false;
        }
        session.restoreState(sessionState);
    }

    public String getCurrentUri() { ensureOpen(); return currentUri; }
    public String getCurrentUri(GeckoSession targetSession) {
        ensureOpen();
        TabSessionState state = sessions.get(targetSession);
        return state == null ? null : state.currentUri;
    }
    public boolean isPageLoading(GeckoSession targetSession) {
        TabSessionState state = sessions.get(targetSession);
        return state != null && state.pageLoading;
    }
    public int getLoadProgress(GeckoSession targetSession) {
        TabSessionState state = sessions.get(targetSession);
        return state == null ? 0 : Math.max(0, Math.min(100, state.progress));
    }
    public int getScrollY(GeckoSession targetSession) {
        TabSessionState state = sessions.get(targetSession);
        return state == null ? 0 : state.scrollY;
    }
    public boolean isReaderable(GeckoSession targetSession) {
        TabSessionState state = sessions.get(targetSession);
        return state != null && state.readerable;
    }
    public void setReaderable(GeckoSession targetSession, boolean readerable) {
        TabSessionState state = sessions.get(targetSession);
        if (state != null) state.readerable = readerable;
    }
    public String getDetectedLanguage(GeckoSession targetSession) {
        TabSessionState state = sessions.get(targetSession);
        return state == null ? null : state.detectedLanguage;
    }
    public void setDetectedLanguage(GeckoSession targetSession, String language) {
        TabSessionState state = sessions.get(targetSession);
        if (state != null) state.detectedLanguage = language;
    }
    public boolean canGoBack() { ensureOpen(); return canGoBack; }
    public boolean canGoForward() { ensureOpen(); return canGoForward; }

    public void setListener(Listener listener) {
        ensureOpen();
        this.listener = listener;
    }

    private static String readerTargetFromUri(String value) {
        if (value == null || !value.regionMatches(true, 0, "about:reader?", 0, 13)) return null;
        int queryStart = value.indexOf('?');
        if (queryStart < 0 || queryStart + 1 >= value.length()) return null;
        String[] parameters = value.substring(queryStart + 1).split("&");
        for (String parameter : parameters) {
            int separator = parameter.indexOf('=');
            if (separator < 0) continue;
            String name = Uri.decode(parameter.substring(0, separator).replace("+", "%20"));
            if ("url".equals(name)) {
                String target = Uri.decode(parameter.substring(separator + 1).replace("+", "%20"));
                return target == null || target.trim().isEmpty() ? null : target;
            }
        }
        return null;
    }

    public void loadUri(String uri, boolean doNotTrack) {
        ensureOpen();
        if (uri == null || uri.trim().isEmpty()) throw new IllegalArgumentException("URI must not be empty");
        Uri parsed = Uri.parse(uri);
        boolean https = "https".equalsIgnoreCase(parsed.getScheme())
            && parsed.getHost() != null && parsed.getUserInfo() == null;
        boolean blank = uri.equals("about:blank");
        boolean reader = false;
        if (uri.regionMatches(true, 0, "about:reader?", 0, 13)) {
            String target = readerTargetFromUri(uri);
            Uri targetUri = target == null ? null : Uri.parse(target);
            reader = targetUri != null && "https".equalsIgnoreCase(targetUri.getScheme())
                && targetUri.getHost() != null && targetUri.getUserInfo() == null;
        }
        if (!https && !blank && !reader) {
            throw new SecurityException("Only valid HTTPS pages and internal reader pages are allowed");
        }
        prepareActiveSessionForLoad();
        loadingUri = uri;
        TabSessionState state = sessions.get(session);
        if (state != null) {
            state.awaitingInitialLocation = https
                && (state.awaitingInitialLocation || state.currentUri == null || "about:blank".equals(state.currentUri));
            state.loadingUri = uri;
            state.readerable = false;
        }
        if (doNotTrack) {
            Map<String, String> headers = new java.util.HashMap<>();
            headers.put("DNT", "1");
            session.load(new GeckoSession.Loader()
                .uri(uri)
                .additionalHeaders(headers)
                .headerFilter(GeckoSession.HEADER_FILTER_UNRESTRICTED_UNSAFE));
        } else {
            session.load(new GeckoSession.Loader().uri(uri));
        }
    }

    public void setJavaScriptEnabled(boolean enabled) {
        ensureOpen();
        javaScriptEnabled = enabled;
        for (GeckoSession s : sessions.keySet()) {
            s.getSettings().setAllowJavascript(enabled);
        }
    }

    /** Legacy entry point retained for callers; there is no second hidden global switch. */
    public void setTrackingProtectionEnabled(boolean enabled) {
        ensureOpen();
        android.content.SharedPreferences.Editor edit = trackingPreferences.edit()
            .putString(TrackingProtectionPolicy.MODE, enabled ? TrackingProtectionPolicy.NORMAL : TrackingProtectionPolicy.CUSTOM);
        if (!enabled) for (int i = 0; i < 8; i++) edit.putBoolean(TrackingProtectionPolicy.key(TrackingProtectionPolicy.KEYS[i]), false);
        edit.apply();
        applyTrackingProtection();
    }

    public void applyTrackingProtection() {
        ensureOpen();
        new TrackingProtectionPolicy(trackingPreferences).apply(runtime.getSettings());
        // Per-site exceptions live in Gecko's permission manager, never in this session-wide gate.
        for (GeckoSession candidate : sessions.keySet()) candidate.getSettings().setUseTrackingProtection(true);
    }

    public GeckoSession.PermissionDelegate.ContentPermission getTrackingPermission(GeckoSession source) {
        TabSessionState state = sessions.get(source);
        return state == null || state.contentLost || !source.isOpen() ? null : state.trackingPermission;
    }

    /** Only accept the permission Gecko supplied for this exact current document/context. */
    public void setTrackingException(GeckoSession source,
            GeckoSession.PermissionDelegate.ContentPermission permission, boolean excepted) {
        ensureOpen();
        if (permission == null || permission != getTrackingPermission(source)
                || permission.permission != GeckoSession.PermissionDelegate.PERMISSION_TRACKING
                || !sameHttpsHost(permission.uri, getCurrentUri(source)))
            throw new IllegalStateException("The tracking document changed");
        storageController.setPermission(permission, excepted
            ? GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW : GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY);
    }

    private static boolean sameHttpsHost(String first, String second) {
        if (first == null || second == null) return false;
        Uri a = Uri.parse(first), b = Uri.parse(second);
        return "https".equalsIgnoreCase(a.getScheme()) && "https".equalsIgnoreCase(b.getScheme())
            && a.getHost() != null && a.getHost().equalsIgnoreCase(b.getHost());
    }

    private <T> GeckoResult<T> trackingQuery(java.util.function.Supplier<GeckoResult<T>> operation) {
        ensureOpen();
        GeckoResult<T> result = new GeckoResult<>(mainHandler);
        if (!storageHandler.post(() -> {
            if (closed) { mainHandler.post(() -> result.completeExceptionally(new IllegalStateException("Engine closed"))); return; }
            try { operation.get().accept(value -> mainHandler.post(() -> {
                if (closed) result.completeExceptionally(new IllegalStateException("Engine closed")); else result.complete(value);
            }), error -> mainHandler.post(() -> result.completeExceptionally(error))); }
            catch (Exception error) { mainHandler.post(() -> result.completeExceptionally(error)); }
        })) result.completeExceptionally(new IllegalStateException("Storage worker unavailable"));
        return result;
    }

    public GeckoResult<java.util.List<GeckoSession.PermissionDelegate.ContentPermission>> getTrackingExceptions() {
        return trackingQuery(() -> storageController.getAllPermissions().map(permissions -> {
            java.util.List<GeckoSession.PermissionDelegate.ContentPermission> result = new ArrayList<>();
            for (GeckoSession.PermissionDelegate.ContentPermission permission : permissions)
                if (!permission.privateMode && permission.permission == GeckoSession.PermissionDelegate.PERMISSION_TRACKING
                    && permission.value == GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW) result.add(permission);
            return result;
        }));
    }

    public GeckoResult<Integer> getTrackingStatistics() {
        return trackingQuery(() -> contentBlockingController.sumAllTrackingDbEvents());
    }

    public GeckoResult<Void> clearTrackingStatistics() {
        return trackingQuery(() -> contentBlockingController.clearTrackingDb());
    }

    public GeckoResult<Boolean> processBackPressed() { ensureOpen(); return session.isOpen() ? session.processBackPressed() : GeckoResult.fromValue(false); }
    public void exitFullScreen() { ensureOpen(); if (session.isOpen()) session.exitFullScreen(); }
    public boolean isMediaPlaying() { return mediaPlaying; }
    public void reload() {
        ensureOpen();
        if (needsContentRecovery(session)) { if (currentUri != null) loadUri(currentUri, false); }
        else if (session.isOpen()) session.reload();
    }
    public void reloadBypassingCache() {
        ensureOpen();
        if (needsContentRecovery(session)) { if (currentUri != null) loadUri(currentUri, false); }
        else if (session.isOpen()) session.reload(GeckoSession.LOAD_FLAGS_BYPASS_CACHE);
    }
    public void stop() {
        ensureOpen();
        TabSessionState state = sessions.get(session);
        if (state != null) { state.awaitingInitialLocation = false; state.pageLoading = false; }
        if (session.isOpen()) session.stop();
        notifyTabLoadChanged(session);
    }
    public void goBack() { ensureOpen(); if (canGoBack) session.goBack(); }
    public void goForward() { ensureOpen(); if (canGoForward) session.goForward(); }
    public void setActive(boolean active) {
        if (closed) return;
        this.active = active;
        if (!session.isOpen()) { activeStateApplied = false; return; }
        if (activeStateApplied && sessionActive == active) return;
        activeStateApplied = true;
        sessionActive = active;
        session.setActive(active);
        session.setFocused(active);
    }

    private void updateMediaPlaying(boolean playing) {
        if (mediaPlaying == playing) return;
        mediaPlaying = playing;
        Listener callback = listener;
        if (!closed && callback != null) {
            callback.onMediaPlaybackStateChanged(playing);
        }
    }

    public GeckoResult<java.util.List<GeckoSession.PermissionDelegate.ContentPermission>> getSitePermissions(String uri) {
        ensureOpen();
        GeckoResult<java.util.List<GeckoSession.PermissionDelegate.ContentPermission>> result = new GeckoResult<>(mainHandler);
        final boolean privateMode = session.getSettings().getUsePrivateMode();
        final String contextId = session.getSettings().getContextId();
        if (!storageHandler.post(() -> {
            if (closed) { mainHandler.post(() -> result.completeExceptionally(new IllegalStateException("Gecko engine is closed"))); return; }
            try {
                storageController.getPermissions(uri, contextId, privateMode).accept(
                    permissions -> mainHandler.post(() -> result.complete(permissions)),
                    error -> mainHandler.post(() -> result.completeExceptionally(error)));
            } catch (Throwable error) { mainHandler.post(() -> result.completeExceptionally(error)); }
        })) result.completeExceptionally(new IllegalStateException("Storage worker is unavailable"));
        return result;
    }

    public void setSitePermission(GeckoSession.PermissionDelegate.ContentPermission permission, int value) {
        ensureOpen();
        storageController.setPermission(permission, value);
    }

    public GeckoResult<Void> clearSiteData(String host) {
        ensureOpen();
        if (session.getSettings().getUsePrivateMode()) return GeckoResult.fromException(
            new IllegalStateException("Close the private session instead of clearing a normal origin"));
        if (host == null || host.trim().isEmpty()) throw new IllegalArgumentException("Host is required");
        if (storageOperationInProgress) return GeckoResult.fromException(new IllegalStateException("A storage operation is already running"));
        return clearAndReattach(host,
            StorageController.ClearFlags.SITE_DATA | StorageController.ClearFlags.SITE_SETTINGS, false);
    }

    public GeckoResult<Void> clearBrowsingData() {
        ensureOpen();
        if (storageOperationInProgress) return GeckoResult.fromException(new IllegalStateException("A storage operation is already running"));
        for (GeckoSession s : new ArrayList<>(sessions.keySet())) {
            if (s != session) {
                closeTabSession(s);
            } else {
                s.purgeHistory();
            }
        }
        return clearAndReattach(null, StorageController.ClearFlags.ALL, true);
    }

    private GeckoResult<Void> clearAndReattach(final String host, final long flags, final boolean allHosts) {
        storageOperationInProgress = true;
        mediaCoordinator.unregister(session);
        view.releaseSession();
        if (session.isOpen()) session.close();
        final GeckoResult<Void> result = new GeckoResult<Void>(mainHandler);
        boolean posted = storageHandler.post(new Runnable() {
            @Override public void run() {
                if (closed) {
                    mainHandler.post(new Runnable() {
                        @Override public void run() {
                            storageOperationInProgress = false;
                            result.completeExceptionally(new IllegalStateException("Gecko engine is closed"));
                        }
                    });
                    return;
                }
                final GeckoResult<Void> clearing;
                try {
                    StorageController storage = storageController;
                    clearing = allHosts ? storage.clearData(flags) : storage.clearDataFromHost(host, flags);
                } catch (final Throwable error) {
                    mainHandler.post(new Runnable() {
                        @Override public void run() {
                            if (!closed) reattachSession(false);
                            storageOperationInProgress = false;
                            result.completeExceptionally(error);
                        }
                    });
                    return;
                }
                clearing.accept(
                    new GeckoResult.Consumer<Void>() {
                        @Override public void accept(Void ignored) {
                            mainHandler.post(new Runnable() {
                                @Override public void run() {
                                    if (closed) {
                                        storageOperationInProgress = false;
                                        result.completeExceptionally(new IllegalStateException("Gecko engine is closed"));
                                        return;
                                    }
                                    reattachSession(true);
                                    storageOperationInProgress = false;
                                    result.complete(null);
                                }
                            });
                        }
                    },
                    new GeckoResult.Consumer<Throwable>() {
                        @Override public void accept(final Throwable error) {
                            mainHandler.post(new Runnable() {
                                @Override public void run() {
                                    if (!closed) reattachSession(false);
                                    storageOperationInProgress = false;
                                    result.completeExceptionally(error);
                                }
                            });
                        }
                    });
            }
        });
        if (!posted) {
            storageOperationInProgress = false;
            result.completeExceptionally(new IllegalStateException("Storage worker is unavailable"));
        }
        return result;
    }

    private void reattachSession(boolean dataCleared) {
        if (closed) return;
        session.open(runtime);
        mediaCoordinator.register(session);
        view.setSession(session);
        activeStateApplied = false;
        setActive(active);
        TabSessionState state = sessions.get(session);
        if (state != null && state.contentLost) {
            state.contentLost = false;
            if (sessionConfigurer != null) sessionConfigurer.accept(session);
        }
        if (dataCleared) {
            sessionState = null;
            currentUri = "about:blank";
            loadingUri = "about:blank";
            canGoBack = false;
            canGoForward = false;
            if (state != null) {
                state.sessionState = null;
                state.awaitingInitialLocation = false;
                state.currentUri = "about:blank";
                state.loadingUri = "about:blank";
                state.canGoBack = false;
                state.canGoForward = false;
                state.readerable = false;
                state.scrollY = 0;
            }
            session.loadUri("about:blank");
        } else if (sessionState != null) {
            session.restoreState(sessionState);
        }
    }

    public void close() {
        if (closed) return;
        closed = true;
        storageOperationInProgress = false;
        listener = null;
        view.releaseSession();
        for (GeckoSession s : new ArrayList<>(sessions.keySet())) {
            mediaCoordinator.unregister(s);
            if (sessionDisposeListener != null) {
                sessionDisposeListener.accept(s);
            }
            if (s.isOpen()) {
                s.close();
            }
        }
        sessions.clear();
        clearUnusedPrivateContext();
        storageThread.quitSafely();
    }

    private void ensureOpen() {
        if (closed) throw new IllegalStateException("Gecko engine session is closed");
    }
}
