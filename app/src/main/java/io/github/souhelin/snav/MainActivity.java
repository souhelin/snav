package io.github.souhelin.snav;

import android.animation.*;
import android.app.*;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.*;
import android.graphics.*;
import android.graphics.Typeface;
import android.graphics.drawable.*;
import android.media.*;
import android.net.*;
import android.net.Uri;
import android.os.*;
import android.text.*;
import android.text.style.*;
import android.util.*;
import android.view.*;
import android.view.View;
import android.view.View.*;
import android.view.animation.*;
import android.provider.MediaStore;
import org.mozilla.geckoview.GeckoResult;
import org.mozilla.geckoview.GeckoSession;
import org.mozilla.geckoview.PageExtractionController;
import org.mozilla.geckoview.GeckoView;
import org.mozilla.geckoview.WebResponse;
import org.mozilla.geckoview.WebRequest;
import org.mozilla.geckoview.GeckoWebExecutor;
import android.widget.*;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDragHandleView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.textfield.TextInputLayout;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import androidx.core.widget.NestedScrollView;
import org.mozilla.geckoview.TranslationsController;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.*;
import java.text.*;
import java.util.*;
import java.util.Timer;
import java.util.TimerTask;
import java.util.regex.*;
import org.json.*;

public class MainActivity extends androidx.appcompat.app.AppCompatActivity implements PrivateBrowsingService.Owner {
	
	private Timer _timer = new Timer();
	
	private double toque = 0;
	private GeckoEngineController geckoEngine;
	private int geckoScrollY;
    private boolean activityStarted;
    private boolean activityResumed;
    private String pendingExternalHttp;
    private BottomSheetDialog externalLinkDialog;
    private GeckoSession externalReturnSession;
    private static final String STATE_EXTERNAL_RETURN = "snav_external_return";
    private static final String STATE_EXTERNAL_HTTP = "snav_external_http";
    private static final int REQUEST_DEFAULT_BROWSER = 6123;
    private boolean browserFullScreen;
    private GeckoFullScreenController fullScreenController;
    private BrowserToolbarController browserToolbar;
    private BrowserChromeLayout browserChromeFrame;
    private View browserTopDivider;
    private GeckoPromptController geckoPrompts;
	private boolean javaScriptEnabled = true;
	private boolean readerMode;
	private boolean readerModePending;
	private int readerRequestId;
	private String readerOriginalUri;
	private String currentPageTitle;
	private View readerContentView;
	private volatile String detectedPageLanguage;
	private HandlerThread translationThread;
	private Handler translationHandler;
	private GeckoSession.PermissionDelegate.Callback pendingAndroidPermissionCallback;
	private String pendingAndroidPermissionOrigin;
    private GeckoSession pendingAndroidPermissionSession;
    private androidx.appcompat.app.AlertDialog androidConsentDialog;
    private GeckoSession mediaConsentSession;
    private String mediaConsentOrigin;
    private java.util.Set<String> mediaConsentPermissions = new java.util.HashSet<>();
    private long mediaConsentDeadline;
    private long permissionDocumentEpoch, pendingAndroidPermissionEpoch, pendingNotificationEpoch;
    private GeckoSession pendingNotificationSession;
    private final java.util.List<androidx.appcompat.app.AlertDialog> sitePermissionDialogs = new java.util.ArrayList<>();
	private String[] pendingAndroidPermissions;
    private final java.util.List<GeckoResult<Integer>> pendingContentPermissions = new java.util.ArrayList<>();
    private GeckoResult<Integer> pendingNotificationPermission;
    private String pendingNotificationOrigin;
    private boolean pendingDownloadNotificationPermission;
    private boolean pendingGeckoDownloadPrivate;
	private GeckoSession.PermissionDelegate.MediaCallback pendingMediaPermissionCallback;
	private GeckoSession.PermissionDelegate.MediaSource[] pendingVideoSources;
	private GeckoSession.PermissionDelegate.MediaSource[] pendingAudioSources;
	private String pendingMediaPermissionOrigin;
	private WebResponse pendingGeckoDownload;
	private String pendingGeckoDownloadName;
	private final java.util.concurrent.ExecutorService downloadExecutor = java.util.concurrent.Executors.newSingleThreadExecutor();
    private static final java.util.concurrent.atomic.AtomicInteger DOWNLOAD_IDS = new java.util.concurrent.atomic.AtomicInteger(7000);
    private static final java.util.concurrent.ConcurrentHashMap<Integer, DownloadStatus> ACTIVE_DOWNLOADS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final String DOWNLOAD_CHANNEL = "snav_downloads";
    private static final class DownloadStatus {
        final String name;
        final long total;
        final boolean privateMode;
        volatile long bytes;
        DownloadStatus(String name, long total, boolean privateMode) {
            this.name = name; this.total = total; this.privateMode = privateMode;
        }
    }
	
	private LinearLayout linear1;
	private LinearLayout tela1;
	private LinearLayout tela2;
	private FrameLayout tela3;
    private SettingsSearchController settingsSearch;
    private TextView searchEngineSummary;
    private androidx.appcompat.app.AlertDialog webContextMenu;
    private final java.util.Set<File> privateImageExports = new java.util.HashSet<>();
    private final ArrayList<java.lang.ref.WeakReference<android.app.Dialog>> privateDialogs = new ArrayList<>();
    private boolean contextImageBusy;
    private static final int REQUEST_PRIVATE_NOTIFICATIONS = 4114;
    private boolean privateNotificationStarted, pendingPrivateRequest, closingPrivateBrowsing;
    private String pendingPrivateUrl;
    private long privateBrowsingEpoch;
    private final java.util.Set<WebResponse> privateDownloadResponses = java.util.Collections.synchronizedSet(new java.util.HashSet<>());
    private final java.util.Set<WebResponse> confirmedPrivateDownloads = java.util.Collections.synchronizedSet(new java.util.HashSet<>());
    private TranslationOfferController translationOffers;
    private volatile long translationDocumentEpoch;
	private TextView text_icon;
	private LinearLayout linear_barra_pesquisa;
	private EditText edittext1;
	private LinearLayout linear20;
	private LinearLayout linear_b;
	private LinearLayout vazio;
	private GeckoView geckoView;
	private FrameLayout browserContentContainer;
    private RefreshComposeHost refreshHost;
	private TextView text_barra;
	private ImageButton button_menu;
	private ProgressBar prog;
	private TextView text1;
	private TextView text2;
	private ScrollView vscroll1;
	private LinearLayout linear33;
    private final java.util.LinkedHashMap<String, LinearLayout> settingsCategories = new java.util.LinkedHashMap<>();

	private LinearLayout linear_escurecer;
	private LinearLayout linear_JavaScript;
	private LinearLayout linear_limpar_dados2;

	private MaterialSwitch checkbox_brilho;
    private LinearLayout homeShortcuts;
    private View pageErrorView;
    private String failedPageUrl;
    private String loadingPageUrl;
    private boolean stoppedByUser;
    private boolean toolsOpenedFromBrowser;
    private final java.util.concurrent.ExecutorService faviconExecutor = java.util.concurrent.Executors.newFixedThreadPool(2);
    private final android.util.LruCache<String, Bitmap> faviconCache = new android.util.LruCache<>(24);
    private final java.util.concurrent.ExecutorService thumbnailExecutor = java.util.concurrent.Executors.newSingleThreadExecutor();
    private final Handler thumbnailHandler = new Handler(Looper.getMainLooper());
    private final Runnable thumbnailRequest = () -> captureActiveTabThumbnail(null);
    private boolean thumbnailCapturePending;
    private boolean thumbnailCaptureAgain;
    private final java.util.IdentityHashMap<BrowserTab, TabCardViews> visibleTabCards = new java.util.IdentityHashMap<>();
    private Runnable activeTabSearchRefresh;
    private final Set<String> faviconRequests = new HashSet<>();
    private final Set<String> faviconAttempted = new HashSet<>();
    private ExtensionManager extensionManager;
    private Uri pendingExtensionFile;
	private MaterialSwitch checkbox_javascript2;
	private TextView text5;
	
	private SharedPreferences Dados;
	private BrowserLibraryStore browserLibraryStore;
	private final ArrayList<BrowserTab> browserTabs = new ArrayList<>();
    // Bounded, Activity-local snapshots only: never retain a closed session or private tab.
    private final ArrayList<BrowserTab> recentlyClosedTabs = new ArrayList<>();
    private TabStateStore tabStateStore;
    private final Handler tabCheckpointHandler = new Handler(Looper.getMainLooper());
    private final Runnable tabCheckpoint = this::persistTabStatesNow;
	private int activeBrowserTab = 0;
	private TextView tabCounterButton;
	private TextView toolbarTabCounterButton;
	private View browserAddressPill;
	private ImageButton toolbarSiteInfoButton;
	private ImageButton toolbarReaderButton;
	private ImageButton toolbarNewTabButton;
	private View toolbarTabsButton;
	private LinearLayout searchScreenOverlay;
	private View searchTopBar;
	private LinearLayout searchSuggestionsContainer;
	private int searchReturnScreen = 1;
	private View homeTopBar;
	private View homeTabsButton;
	private ImageButton homeMenuButton;
	private ImageButton clearSearchButton;
	private MaterialButton homePrivacyButton;
	private boolean homeShortcutsExpanded = false;
	private boolean currentPageReaderable = false;
	private int readerCheckId = 0;
	private static final String STATE_BROWSER_TABS = "snav_browser_tabs";
	private static final String STATE_ACTIVE_TAB = "snav_active_tab";
	private TimerTask time;
	
	@Override
	protected void onCreate(Bundle _savedInstanceState) {
		super.onCreate(_savedInstanceState);
        if (getSharedPreferences("Dados", MODE_PRIVATE).getBoolean("dynamic_color", true)) {
            com.google.android.material.color.DynamicColors.applyToActivityIfAvailable(this);
        }
        int background = themeColor(android.R.attr.colorBackground, R.color.snav_background);
        int surface = themeColor(com.google.android.material.R.attr.colorSurface, R.color.snav_surface);
        fullScreenController = new GeckoFullScreenController(
            this,
            () -> themeColor(android.R.attr.colorBackground, R.color.snav_background),
            () -> themeColor(com.google.android.material.R.attr.colorSurface, R.color.snav_surface),
            this::syncFullScreenUiState);
		setContentView(R.layout.main);
        fullScreenController.applyNormalSystemBarAppearance(background, surface);
		applyImeInsetsWorkaround();
		if (_savedInstanceState != null) {
			ArrayList<Bundle> tabBundles = _savedInstanceState.getParcelableArrayList(STATE_BROWSER_TABS);
            // Durable metadata is authoritative: a framework Bundle may predate
            // an explicit close/reorder/clear operation performed after it was saved.
			if (tabBundles != null && !getSharedPreferences("Dados", MODE_PRIVATE).contains("browser_tabs_v1")) {
                for (Bundle item : tabBundles) {
                    if (browserTabs.size() >= 12) break;
                    if (item == null || item.getBoolean("private_mode", false) || !TabStateStore.restorableUrl(item.getString("url"))) continue;
                    BrowserTab tab = new BrowserTab(item.getString("title"), item.getString("url"), null);
                    tab.id = restoredTabId(item.getString("id"));
                    tab.restorePending = true;
                    tab.needsRestore = true;
                    tab.desktopMode = item.getBoolean("desktop_mode", false);
                    browserTabs.add(tab);
				}
				if (!browserTabs.isEmpty()) activeBrowserTab = Math.max(0, Math.min(_savedInstanceState.getInt(STATE_ACTIVE_TAB, 0), browserTabs.size() - 1));
			}
		}
		startDiagnostics();
		initialize(_savedInstanceState);
		initializeLogic();
        setupAdaptiveWidths();
        if (_savedInstanceState != null && _savedInstanceState.containsKey("snav_visible_screen")) {
            toolsOpenedFromBrowser = _savedInstanceState.getBoolean("snav_tools_from_browser", false);
            showScreen(_savedInstanceState.getInt("snav_visible_screen", 1));
        }
		addDiagnosticMenuAction();
        setupSettingsSearch();
        ContextImageStore.clearPrivate(getCacheDir());
        GeckoFilePicker.purgePrivateFiles(getCacheDir());
        PrivateBrowsingService.stop(this);
        geckoView.setSaveEnabled(false);
        edittext1.setSaveEnabled(false);
        edittext1.setImeOptions(edittext1.getImeOptions() | android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        text_barra.setSaveEnabled(false);
		showPendingCrashReport();
        if (_savedInstanceState != null && _savedInstanceState.getBoolean(STATE_EXTERNAL_RETURN, false)
            && geckoEngine != null) externalReturnSession = geckoEngine.getSession();
        if (_savedInstanceState == null) {
            handleExternalWebIntent(getIntent());
        } else {
            String pendingHttp = _savedInstanceState.getString(STATE_EXTERNAL_HTTP);
            if (pendingHttp != null) handleExternalWebIntent(new Intent(Intent.ACTION_VIEW, Uri.parse(pendingHttp)));
        }
        if (getIntent() != null && !Intent.ACTION_VIEW.equals(getIntent().getAction())
            && getIntent().getBooleanExtra("snav_show_downloads", false)) {
            getIntent().removeExtra("snav_show_downloads");
            findViewById(R.id.snav_snackbar_host).post(this::showDownloadsBottomSheet);
        }
	}

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleExternalWebIntent(intent);
        if (intent != null && !Intent.ACTION_VIEW.equals(intent.getAction())
            && intent.getBooleanExtra("snav_show_downloads", false)) {
            intent.removeExtra("snav_show_downloads");
            showDownloadsBottomSheet();
        }
    }
	
    /** Only ordinary web links are accepted from exported ACTION_VIEW intents. */
    static Uri externalWebUri(Intent intent) {
        if (intent == null || !Intent.ACTION_VIEW.equals(intent.getAction())) return null;
        Uri uri = intent.getData();
        if (uri == null || !uri.isHierarchical()) return null;
        String value = uri.toString();
        try {
            // Android Uri is permissive; reject malformed escapes, spaces and backslashes.
            new java.net.URI(value);
            String scheme = uri.getScheme();
            if ((!"https".equalsIgnoreCase(scheme) && !"http".equalsIgnoreCase(scheme))
                || uri.getHost() == null || uri.getHost().isEmpty() || uri.getUserInfo() != null) return null;
            return uri.normalizeScheme();
        } catch (java.net.URISyntaxException | IllegalArgumentException e) {
            return null;
        }
    }

    private void handleExternalWebIntent(Intent intent) {
        Uri uri = externalWebUri(intent);
        if (uri == null) return;
        if (externalLinkDialog != null) externalLinkDialog.dismiss();
        externalLinkDialog = null;
        pendingExternalHttp = null;
        if (activePanel != null) activePanel.dismiss();
        if (activeMenuSheet != null && activeMenuSheet.isShowing()) activeMenuSheet.dismiss();
        if (isSearchScreenVisible()) closeSearchScreen(false);
        if (isInBrowserFullScreenOrPip()) exitBrowserFullScreen();
        if ("http".equals(uri.getScheme())) {
            pendingExternalHttp = uri.toString();
            externalLinkDialog = showInsecureConnectionDialog(pendingExternalHttp, secureUrl -> {
                pendingExternalHttp = null;
                externalLinkDialog = null;
                openExternalWebPage(secureUrl);
            }, () -> { pendingExternalHttp = null; externalLinkDialog = null; });
        } else {
            openExternalWebPage(uri.toString());
        }
    }

    private void openExternalWebPage(String url) {
        if (!isSecureOrigin(url) || geckoEngine == null) return;
        // Reuse an empty tab; otherwise preserve existing tabs when possible.
        if (isPrivateTab()) {
            if (browserTabs.size() < 12) createBrowserTab(url, false);
            else showFeedback("Limite de abas atingido. Feche uma aba para abrir o link externo em navegação normal.", com.google.android.material.snackbar.Snackbar.LENGTH_LONG);
            return;
        }
        BrowserTab active = browserTabs.isEmpty() ? null : browserTabs.get(activeBrowserTab);
        if (active != null && (active.url == null || "about:blank".equals(active.url))) {
            active.url = url;
            persistBrowserTabs();
            loadUrlWithPrivacyHeaders(url);
            showScreen(2);
            vazio.setVisibility(View.GONE);
        } else if (browserTabs.size() < 12) {
            createBrowserTab(url);
        } else {
            // Never discard the requested link when the tab limit has been reached.
            showFeedback("Limite de abas atingido. Abrindo na aba atual.", com.google.android.material.snackbar.Snackbar.LENGTH_SHORT);
            exitReaderMode();
            loadUrlWithPrivacyHeaders(url);
            showScreen(2);
            vazio.setVisibility(View.GONE);
        }
        externalReturnSession = geckoEngine.getSession();
    }

	/**
	 * Android 15 enforces edge-to-edge for apps targeting SDK 35. In that mode
	 * adjustResize alone may leave the content drawing behind the IME. Apply the
	 * IME/system-bar insets to the content host so the weighted browser/home area
	 * is measured in the actually visible region. Older releases keep the
	 * manifest's adjustResize behavior.
	 */
	private static final class BrowserTab {
        String id = java.util.UUID.randomUUID().toString();
        boolean restorePending;
        boolean needsRestore;
		String title;
		String url;
		GeckoSession.SessionState state;
		GeckoSession geckoSession;
		Bitmap thumbnail;
        long thumbnailRevision;
        long capturedThumbnailRevision = -1;
		boolean readerable;
        boolean desktopMode;
        boolean privateMode;
		BrowserTab(String title, String url, GeckoSession.SessionState state) {
			this.title = title;
			this.url = url;
			this.state = state;
		}
	}

	private void applyImeInsetsWorkaround() {
		if (Build.VERSION.SDK_INT < 30) return;
		final View content = findViewById(android.R.id.content);
		if (content == null) return;
		final int initialLeft = content.getPaddingLeft();
		final int initialTop = content.getPaddingTop();
		final int initialRight = content.getPaddingRight();
		final int initialBottom = content.getPaddingBottom();
		androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(content, (view, windowInsets) -> {
			if (isInBrowserFullScreenOrPip()) {
				view.setPadding(0, 0, 0, 0);
				return windowInsets;
			}
			int barTypes = androidx.core.view.WindowInsetsCompat.Type.systemBars()
				| androidx.core.view.WindowInsetsCompat.Type.displayCutout();
			androidx.core.graphics.Insets bars = windowInsets.getInsets(barTypes);
			androidx.core.graphics.Insets ime = windowInsets.getInsets(
				androidx.core.view.WindowInsetsCompat.Type.ime());
			int bottomInset = Math.max(bars.bottom, ime.bottom);
			view.setPadding(
				Math.max(initialLeft, bars.left),
				Math.max(initialTop, bars.top),
				Math.max(initialRight, bars.right),
				Math.max(initialBottom, bottomInset));
			return new androidx.core.view.WindowInsetsCompat.Builder(windowInsets)
				.setInsets(barTypes | androidx.core.view.WindowInsetsCompat.Type.ime(),
					androidx.core.graphics.Insets.NONE)
				.build();
		});
		androidx.core.view.ViewCompat.requestApplyInsets(content);
	}

	private void initialize(Bundle _savedInstanceState) {
		linear1 = findViewById(R.id.linear1);
		tela1 = findViewById(R.id.tela1);
		tela2 = findViewById(R.id.tela2);
		tela3 = findViewById(R.id.tela3);
		text_icon = findViewById(R.id.text_icon);
		linear_barra_pesquisa = findViewById(R.id.linear_barra_pesquisa);
		edittext1 = findViewById(R.id.edittext1);
		linear20 = findViewById(R.id.linear20);
		linear_b = findViewById(R.id.linear_b);
        browserToolbar = new BrowserToolbarController(linear_b, linear1);
		vazio = findViewById(R.id.vazio);
		geckoView = findViewById(R.id.geckoview);
		browserContentContainer = findViewById(R.id.browser_content_container);
        browserTopDivider = findViewById(R.id.browser_top_divider);
        browserChromeFrame = findViewById(R.id.browser_chrome_frame);
        if (browserChromeFrame != null) browserChromeFrame.setToolbarController(browserToolbar);
        if (geckoView instanceof RefreshAwareGeckoView) {
            browserToolbar.attachBrowser((RefreshAwareGeckoView) geckoView,
                () -> activityResumed && tela2.getVisibility() == View.VISIBLE
                    && activePanel == null && !isSearchScreenVisible()
                    && !isInBrowserFullScreenOrPip() && !pageLoading
                    && vazio.getVisibility() != View.VISIBLE
                    && (pageErrorView == null || pageErrorView.getVisibility() != View.VISIBLE));
        }

		text_barra = findViewById(R.id.text_barra);
		browserAddressPill = findViewById(R.id.browser_address_pill);
		toolbarSiteInfoButton = findViewById(R.id.button_toolbar_site_info);
		toolbarReaderButton = findViewById(R.id.button_toolbar_reader);
		toolbarNewTabButton = findViewById(R.id.button_toolbar_new_tab);
		toolbarTabsButton = findViewById(R.id.button_toolbar_tabs);
		toolbarTabCounterButton = findViewById(R.id.text_toolbar_tab_count);
		button_menu = findViewById(R.id.button_menu);
		prog = findViewById(R.id.prog);
		text1 = findViewById(R.id.text1);
		text2 = findViewById(R.id.text2);
		vscroll1 = findViewById(R.id.vscroll1);
		linear33 = findViewById(R.id.linear33);


		linear_escurecer = findViewById(R.id.linear_escurecer);
		linear_JavaScript = findViewById(R.id.linear_JavaScript);
		linear_limpar_dados2 = findViewById(R.id.linear_limpar_dados2);

		checkbox_brilho = findViewById(R.id.checkbox_brilho);
		homeShortcuts = findViewById(R.id.home_shortcuts);
		homeTopBar = findViewById(R.id.home_top_bar);
		homeTabsButton = findViewById(R.id.button_home_tabs);
		tabCounterButton = findViewById(R.id.text_home_tab_count);
		homeMenuButton = findViewById(R.id.button_home_menu);
		searchScreenOverlay = findViewById(R.id.tela_pesquisa);
		searchTopBar = findViewById(R.id.search_top_bar);
		searchSuggestionsContainer = findViewById(R.id.search_suggestions_container);
		clearSearchButton = findViewById(R.id.button_clear_search);
		homePrivacyButton = findViewById(R.id.button_home_privacy);
		checkbox_javascript2 = findViewById(R.id.checkbox_javascript2);
		text5 = findViewById(R.id.text5);
		Dados = getSharedPreferences("Dados", Activity.MODE_PRIVATE);
		browserLibraryStore = new BrowserLibraryStore(this);
		cleanupLegacyWallpaperStorage();
		updateTabCounter();
		updateAddressBarDisplay(null);
		updateHomePrivacyPill();

        ((com.google.android.material.appbar.MaterialToolbar) findViewById(R.id.settings_toolbar))
            .setNavigationOnClickListener(view -> returnFromTools());
        View searchBackButton = findViewById(R.id.button_search_back);
        if (searchBackButton != null) {
            searchBackButton.setOnClickListener(view -> closeSearchScreen(true));
        }
        setupPageErrorView();
        refreshHomeShortcuts();


		linear_barra_pesquisa.setOnClickListener(new View.OnClickListener() {
			@Override public void onClick(View view) { openSearchScreen(); }
		});
		edittext1.setFocusableInTouchMode(true);
		edittext1.setOnFocusChangeListener(new View.OnFocusChangeListener() {
			@Override public void onFocusChange(View view, boolean hasFocus) {
				if (hasFocus && isSearchScreenVisible()) showSearchKeyboard();
			}
		});
		edittext1.setOnClickListener(new View.OnClickListener() {
			@Override public void onClick(View view) {
				if (!isSearchScreenVisible()) openSearchScreen();
				else showSearchKeyboard();
			}
		});
		edittext1.setOnEditorActionListener((view, actionId, event) -> {
			boolean enterKey = event != null
				&& event.getKeyCode() == KeyEvent.KEYCODE_ENTER
				&& event.getAction() == KeyEvent.ACTION_DOWN;
			if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
				|| actionId == android.view.inputmethod.EditorInfo.IME_ACTION_GO
				|| actionId == android.view.inputmethod.EditorInfo.IME_ACTION_DONE
				|| enterKey) {
				submitSearch();
				return true;
			}
			return false;
		});
		edittext1.addTextChangedListener(new TextWatcher() {
			@Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
			@Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
			@Override public void afterTextChanged(Editable s) {
				String text = s == null ? "" : s.toString();
				if (clearSearchButton != null) {
					clearSearchButton.setVisibility(!text.isEmpty() ? View.VISIBLE : View.GONE);
				}
				if (isSearchScreenVisible()) {
					refreshSearchSuggestions(text);
				}
			}
		});
		if (clearSearchButton != null) {
			clearSearchButton.setOnClickListener(view -> {
				edittext1.setText("");
				if (edittext1.hasFocus() && isSearchScreenVisible()) {
					showSearchKeyboard();
				}
			});
		}

		ImageView searchAction = findViewById(R.id.image_search_action);
		if (searchAction != null) {
			searchAction.setOnClickListener(new View.OnClickListener() {
				@Override
				public void onClick(View view) {
					submitSearch();
				}
			});
		}
		if (homeTabsButton != null) {
			homeTabsButton.setOnClickListener(view -> {
				dismissHomeSearchKeyboard();
				showTabsBottomSheet();
			});
		}
		if (homePrivacyButton != null) {
			homePrivacyButton.setOnClickListener(view -> {
				dismissHomeSearchKeyboard();
				openPrivacyToolsPanel();
			});
		}

		View.OnClickListener openSearchFromToolbar = view -> openSearchScreen();
		linear_b.setOnClickListener(openSearchFromToolbar);
		if (browserAddressPill != null) {
			browserAddressPill.setOnClickListener(openSearchFromToolbar);
		}
		if (text_barra != null) {
			text_barra.setOnClickListener(openSearchFromToolbar);
		}
		if (toolbarSiteInfoButton != null) {
			toolbarSiteInfoButton.setOnClickListener(view -> {
				if (hasPageForActions()) showSiteInfoBottomSheet();
				else openSearchScreen();
			});
		}
		if (toolbarReaderButton != null) {
			toolbarReaderButton.setOnClickListener(view -> toggleToolbarReaderMode());
		}
		if (toolbarNewTabButton != null) {
			toolbarNewTabButton.setOnClickListener(view -> createBrowserTab());
		}
		if (toolbarTabsButton != null) {
			toolbarTabsButton.setOnClickListener(view -> showTabsBottomSheet());
		}

		if (button_menu != null) {
			button_menu.setOnClickListener(new View.OnClickListener() {
				@Override public void onClick(View view) { showMenuBottomSheet(); }
			});
		}
        findViewById(R.id.button_extensions).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { if (extensionManager != null) extensionManager.show(); }
        });
        findViewById(R.id.button_home_menu).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { showMenuBottomSheet(); }
        });



		text2.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View _view) {
				openSearchScreen();
			}
		});
		

		
		linear_limpar_dados2.setOnClickListener(new View.OnClickListener() {
			@Override public void onClick(View view) {
				showSnavDecisionSheet("Limpar dados de navegação?",
					"O histórico e os dados de sites serão removidos. Favoritos e páginas fixadas serão mantidos.",
					"Limpar", "Cancelar", new Runnable() {
						@Override public void run() { clearGeckoBrowsingData(); }
					}, null);
			}
		});
		

		checkbox_brilho.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
			@Override
			public void onCheckedChanged(CompoundButton _param1, boolean _param2) {
				final boolean _isChecked = _param2;
				if (_isChecked) {
					Dados.edit().putString("brilho", "ativado").apply();
					applyPageDimming(true);
				} else {
					Dados.edit().putString("brilho", "desativado").apply();
					applyPageDimming(false);
				}
			}
		});
		
		checkbox_javascript2.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
			@Override
			public void onCheckedChanged(CompoundButton _param1, boolean _param2) {
				final boolean _isChecked = _param2;
				if (_isChecked) {
					Dados.edit().putString("java", "ativado").apply();
					javaScriptEnabled = true;
					if (geckoEngine != null) geckoEngine.setJavaScriptEnabled(true); 
				} else {
					javaScriptEnabled = false;
					if (geckoEngine != null) geckoEngine.setJavaScriptEnabled(false); 
					Dados.edit().putString("java", "desativado").apply();
				}
			}
		});
		

	}
	

	private boolean submitSearch() {
		String input = edittext1 == null || edittext1.getText() == null
			? "" : edittext1.getText().toString().trim();
		if (input.isEmpty()) {
			if (!isSearchScreenVisible()) openSearchScreen();
			return false;
		}

		String destination = resolveNavigationInput(input);
		if (destination == null) return false;

		if (!isPrivateTab() && browserLibraryStore != null && destination.equals(buildSearchUrl(input))) {
			browserLibraryStore.addRecentSearch(input);
		}

		closeSearchScreen(false);

		if (destination.regionMatches(true, 0, "http://", 0, 7)) {
			showInsecureConnectionDialog(destination);
            return true;
		} else {
			loadUrlWithPrivacyHeaders(destination);
		}
        showScreen(2);
		vazio.setVisibility(View.GONE);
		if (!isPrivateTab()) Dados.edit().putString("vazio", "desativado").apply();
		logDiagnostic("Pesquisa enviada pelo botão ou teclado");
		return true;
	}

	private boolean isSearchScreenVisible() {
		return searchScreenOverlay != null && searchScreenOverlay.getVisibility() == View.VISIBLE;
	}

	private void openSearchScreen() {
		openSearchScreen(null);
	}

	private void openSearchScreen(String prefillText) {
		if (!isSearchScreenVisible()) {
			searchReturnScreen = (tela2 != null && tela2.getVisibility() == View.VISIBLE) ? 2 : 1;
		}
		if (activePanel != null) {
			activePanel.dismiss();
		}
		if (isInBrowserFullScreenOrPip()) {
			exitBrowserFullScreen();
		}
		if (searchScreenOverlay == null || edittext1 == null) return;

		searchScreenOverlay.setVisibility(View.VISIBLE);
		searchScreenOverlay.bringToFront();
		updateBrowserActivity();

		String initial = prefillText == null ? "" : prefillText;
		edittext1.setText(initial);
		edittext1.setSelection(initial.length());
		refreshSearchSuggestions(initial);

		edittext1.setShowSoftInputOnFocus(true);
		getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
		edittext1.requestFocus();
		showSearchKeyboard();
	}

	private void closeSearchScreen(boolean restorePreviousScreen) {
		if (searchScreenOverlay == null) return;
		dismissHomeSearchKeyboard();
		if (edittext1 != null && edittext1.getText() != null && edittext1.getText().length() > 0) {
			edittext1.setText("");
		}
		searchScreenOverlay.setVisibility(View.GONE);
		if (restorePreviousScreen) {
			showScreen(searchReturnScreen == 2 ? 2 : 1);
		} else {
			updateBrowserActivity();
		}
	}

	private void fillSearchInput(String text) {
		if (edittext1 == null || text == null) return;
		edittext1.setText(text);
		edittext1.setSelection(text.length());
		edittext1.requestFocus();
		showSearchKeyboard();
	}

	private void navigateFromSearchSuggestion(String value, boolean isSearchQuery) {
		if (value == null || value.trim().isEmpty()) return;
		String trimmed = value.trim();
		if (!isPrivateTab() && isSearchQuery && browserLibraryStore != null) {
			browserLibraryStore.addRecentSearch(trimmed);
		}
		String destination = isSearchQuery ? buildSearchUrl(trimmed) : trimmed;
		closeSearchScreen(false);
		if (readerMode) exitReaderMode();
		loadUrlWithPrivacyHeaders(destination);
		showScreen(2);
		vazio.setVisibility(View.GONE);
		if (!isPrivateTab()) Dados.edit().putString("vazio", "desativado").apply();
	}

	private void refreshSearchSuggestions(String rawQuery) {
		if (searchSuggestionsContainer == null || browserLibraryStore == null) return;
		searchSuggestionsContainer.removeAllViews();

		final int surfaceColor = themeColor(com.google.android.material.R.attr.colorSurface, R.color.snav_surface);
		final int onSurfaceColor = themeColor(com.google.android.material.R.attr.colorOnSurface, R.color.snav_on_surface);
		final int onSurfaceVariantColor = themeColor(com.google.android.material.R.attr.colorOnSurfaceVariant, R.color.snav_on_surface_variant);
		final int outlineVariantColor = themeColor(com.google.android.material.R.attr.colorOutlineVariant, R.color.snav_outline);
		final int primaryColor = themeColor(androidx.appcompat.R.attr.colorPrimary, R.color.snav_primary);
		final int rippleColor = themeColor(android.R.attr.colorControlHighlight, R.color.colorControlHighlight);

		final String query = rawQuery == null ? "" : rawQuery.trim();

        if (isPrivateTab() && query.isEmpty()) return;
		if (query.isEmpty()) {
			String activeUrl = (searchReturnScreen == 2 && geckoEngine != null)
				? geckoEngine.getCurrentUri() : null;
			if (activeUrl != null && isSecureOrigin(activeUrl)
				&& vazio.getVisibility() != View.VISIBLE
				&& (pageErrorView == null || pageErrorView.getVisibility() != View.VISIBLE)) {
				addCurrentPageSearchCard(activeUrl, surfaceColor, onSurfaceColor,
					onSurfaceVariantColor, outlineVariantColor, rippleColor);
			}

			List<String> recentSearches = browserLibraryStore.getRecentSearches();
			if (!recentSearches.isEmpty()) {
				LinearLayout header = new LinearLayout(this);
				header.setOrientation(LinearLayout.HORIZONTAL);
				header.setGravity(Gravity.CENTER_VERTICAL);
				header.setPadding(dp(16), dp(6), dp(8), dp(2));

				TextView title = new TextView(this);
				title.setText("Pesquisas recentes");
				title.setTextSize(12);
				title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
				title.setTextColor(onSurfaceVariantColor);
				header.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));

				MaterialButton clearAll = new MaterialButton(
					this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
				clearAll.setStrokeWidth(0);
				clearAll.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.TRANSPARENT));
				clearAll.setAllCaps(false);
				clearAll.setMinHeight(dp(48));
				clearAll.setText("Limpar");
				clearAll.setTextSize(12);
				clearAll.setTextColor(primaryColor);
				clearAll.setContentDescription("Limpar pesquisas recentes");
				clearAll.setOnClickListener(v -> {
					browserLibraryStore.clearRecentSearches();
					refreshSearchSuggestions("");
				});
				header.addView(clearAll, new LinearLayout.LayoutParams(-2, -2));
				searchSuggestionsContainer.addView(header, new LinearLayout.LayoutParams(-1, -2));

				int limit = Math.min(8, recentSearches.size());
				for (int i = 0; i < limit; i++) {
					final String savedQuery = recentSearches.get(i);
					addRecentSearchRow(savedQuery, onSurfaceColor, onSurfaceVariantColor, rippleColor);
				}
			}

			List<BrowserLibraryStore.Entry> history = browserLibraryStore.getHistory();
			if (!history.isEmpty()) {
				TextView historyHeader = new TextView(this);
				historyHeader.setText("Visitados recentemente");
				historyHeader.setTextSize(12);
				historyHeader.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
				historyHeader.setTextColor(onSurfaceVariantColor);
				historyHeader.setPadding(dp(16), dp(12), dp(16), dp(4));
				searchSuggestionsContainer.addView(historyHeader, new LinearLayout.LayoutParams(-1, -2));

				int limit = Math.min(5, history.size());
				for (int i = 0; i < limit; i++) {
					addLibrarySuggestionRow(history.get(i), R.drawable.ms_language, true,
						surfaceColor, onSurfaceColor, onSurfaceVariantColor, outlineVariantColor, rippleColor);
				}
			}

			if (searchSuggestionsContainer.getChildCount() == 0) {
				TextView emptyHint = new TextView(this);
				emptyHint.setText("Digite um termo para pesquisar ou um endereço HTTPS");
				emptyHint.setTextSize(13);
				emptyHint.setTextColor(onSurfaceVariantColor);
				emptyHint.setGravity(Gravity.CENTER);
				emptyHint.setPadding(dp(24), dp(36), dp(24), dp(24));
				searchSuggestionsContainer.addView(emptyHint, new LinearLayout.LayoutParams(-1, -2));
			}
			return;
		}

		String resolved = resolveNavigationInput(query);
		boolean directNavigation = resolved != null && !resolved.equals(buildSearchUrl(query));

		LinearLayout primaryRow = new LinearLayout(this);
		primaryRow.setOrientation(LinearLayout.HORIZONTAL);
		primaryRow.setGravity(Gravity.CENTER_VERTICAL);
		primaryRow.setMinimumHeight(dp(52));
		primaryRow.setPadding(dp(16), dp(8), dp(16), dp(8));
		GradientDrawable primaryMask = new GradientDrawable();
		primaryMask.setShape(GradientDrawable.RECTANGLE);
		primaryMask.setCornerRadius(dp(12));
		primaryMask.setColor(Color.WHITE);
		primaryRow.setBackground(new RippleDrawable(
			android.content.res.ColorStateList.valueOf(rippleColor), null, primaryMask));

		ImageView primaryIcon = new ImageView(this);
		primaryIcon.setImageResource(directNavigation ? R.drawable.ms_language : R.drawable.ic_snav_search);
		primaryIcon.setImageTintList(android.content.res.ColorStateList.valueOf(primaryColor));
		primaryIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
		primaryRow.addView(primaryIcon, new LinearLayout.LayoutParams(dp(20), dp(20)));

		TextView primaryLabel = new TextView(this);
		primaryLabel.setText(directNavigation ? ("Abrir " + query) : ("Pesquisar \"" + query + "\""));
		primaryLabel.setTextSize(15);
		primaryLabel.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
		primaryLabel.setTextColor(onSurfaceColor);
		primaryLabel.setMaxLines(1);
		primaryLabel.setEllipsize(TextUtils.TruncateAt.END);
		LinearLayout.LayoutParams primaryLabelParams = new LinearLayout.LayoutParams(0, -2, 1f);
		primaryLabelParams.setMarginStart(dp(14));
		primaryRow.addView(primaryLabel, primaryLabelParams);

		primaryRow.setOnClickListener(v -> submitSearch());
		searchSuggestionsContainer.addView(primaryRow, new LinearLayout.LayoutParams(-1, -2));

        if (isPrivateTab()) return;
		String lower = query.toLowerCase(Locale.ROOT);
		List<String> recentSearches = browserLibraryStore.getRecentSearches();
		int matchedQueries = 0;
		for (String savedQuery : recentSearches) {
			if (savedQuery.equalsIgnoreCase(query)) continue;
			if (savedQuery.toLowerCase(Locale.ROOT).contains(lower)) {
				addRecentSearchRow(savedQuery, onSurfaceColor, onSurfaceVariantColor, rippleColor);
				if (++matchedQueries >= 4) break;
			}
		}

		HashSet<String> seenUrls = new HashSet<>();
		int matchedSites = 0;
		for (BrowserLibraryStore.Entry pinned : browserLibraryStore.getPinned()) {
			if (matchesEntry(pinned, lower) && seenUrls.add(pinned.url)) {
				addLibrarySuggestionRow(pinned, R.drawable.ms_keep, false,
					surfaceColor, onSurfaceColor, onSurfaceVariantColor, outlineVariantColor, rippleColor);
				if (++matchedSites >= 6) break;
			}
		}
		if (matchedSites < 6) {
			for (BrowserLibraryStore.Entry bookmark : browserLibraryStore.getBookmarks()) {
				if (matchesEntry(bookmark, lower) && seenUrls.add(bookmark.url)) {
					addLibrarySuggestionRow(bookmark, R.drawable.ms_bookmark, false,
						surfaceColor, onSurfaceColor, onSurfaceVariantColor, outlineVariantColor, rippleColor);
					if (++matchedSites >= 6) break;
				}
			}
		}
		if (matchedSites < 6) {
			for (BrowserLibraryStore.Entry visit : browserLibraryStore.getHistory()) {
				if (matchesEntry(visit, lower) && seenUrls.add(visit.url)) {
					addLibrarySuggestionRow(visit, R.drawable.ms_language, true,
						surfaceColor, onSurfaceColor, onSurfaceVariantColor, outlineVariantColor, rippleColor);
					if (++matchedSites >= 6) break;
				}
			}
		}
	}

	private boolean matchesEntry(BrowserLibraryStore.Entry entry, String lowerQuery) {
		if (entry == null) return false;
		String title = entry.title == null ? "" : entry.title.toLowerCase(Locale.ROOT);
		String url = entry.url == null ? "" : entry.url.toLowerCase(Locale.ROOT);
		return title.contains(lowerQuery) || url.contains(lowerQuery);
	}

	private void addCurrentPageSearchCard(final String activeUrl, int surfaceColor,
			int onSurfaceColor, int onSurfaceVariantColor, int outlineVariantColor, int rippleColor) {
		MaterialCardView card = new MaterialCardView(this);
		card.setCardBackgroundColor(surfaceColor);
		card.setRadius(dp(18));
		card.setCardElevation(0f);
		card.setStrokeWidth(dp(1));
		card.setStrokeColor(outlineVariantColor);

		LinearLayout row = new LinearLayout(this);
		row.setOrientation(LinearLayout.HORIZONTAL);
		row.setGravity(Gravity.CENTER_VERTICAL);
		row.setPadding(dp(14), dp(8), dp(6), dp(8));

		ImageView favicon = new ImageView(this);
		favicon.setImageResource(R.drawable.ms_language);
		favicon.setImageTintList(android.content.res.ColorStateList.valueOf(onSurfaceVariantColor));
		favicon.setScaleType(ImageView.ScaleType.FIT_CENTER);
		favicon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
		bindFavicon(favicon, activeUrl);
		row.addView(favicon, new LinearLayout.LayoutParams(dp(22), dp(22)));

		LinearLayout textCol = new LinearLayout(this);
		textCol.setOrientation(LinearLayout.VERTICAL);
		String displayTitle = (currentPageTitle != null && !currentPageTitle.trim().isEmpty())
			? currentPageTitle : domainForAddressBar(activeUrl);

		TextView titleView = new TextView(this);
		titleView.setText(displayTitle);
		titleView.setTextSize(14);
		titleView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
		titleView.setTextColor(onSurfaceColor);
		titleView.setMaxLines(1);
		titleView.setEllipsize(TextUtils.TruncateAt.END);
		textCol.addView(titleView, new LinearLayout.LayoutParams(-1, -2));

		TextView urlView = new TextView(this);
		urlView.setText(activeUrl);
		urlView.setTextSize(12);
		urlView.setTextColor(onSurfaceVariantColor);
		urlView.setMaxLines(1);
		urlView.setEllipsize(TextUtils.TruncateAt.END);
		textCol.addView(urlView, new LinearLayout.LayoutParams(-1, -2));

		LinearLayout.LayoutParams colParams = new LinearLayout.LayoutParams(0, -2, 1f);
		colParams.setMarginStart(dp(12));
		colParams.setMarginEnd(dp(4));
		row.addView(textCol, colParams);

		ImageButton editBtn = createTabsIconButton(
			R.drawable.ms_edit_square, "Editar endereço atual", onSurfaceVariantColor, rippleColor);
		editBtn.setPadding(dp(12), dp(12), dp(12), dp(12));
		editBtn.setOnClickListener(v -> fillSearchInput(activeUrl));
		row.addView(editBtn, new LinearLayout.LayoutParams(dp(44), dp(48)));

		ImageButton copyBtn = createTabsIconButton(
			R.drawable.ms_content_copy, "Copiar endereço atual", onSurfaceVariantColor, rippleColor);
		copyBtn.setPadding(dp(12), dp(12), dp(12), dp(12));
		copyBtn.setOnClickListener(v -> copyContextAddress(activeUrl));
		row.addView(copyBtn, new LinearLayout.LayoutParams(dp(44), dp(48)));

		ImageButton shareBtn = createTabsIconButton(
			R.drawable.ms_share, "Compartilhar endereço atual", onSurfaceVariantColor, rippleColor);
		shareBtn.setPadding(dp(12), dp(12), dp(12), dp(12));
		shareBtn.setOnClickListener(v -> shareContextAddress(activeUrl));
		row.addView(shareBtn, new LinearLayout.LayoutParams(dp(44), dp(48)));

		card.addView(row, new FrameLayout.LayoutParams(-1, -2));
		LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(-1, -2);
		cardParams.setMargins(dp(12), dp(4), dp(12), dp(8));
		searchSuggestionsContainer.addView(card, cardParams);
	}

	private void addRecentSearchRow(final String savedQuery, int onSurfaceColor,
			int onSurfaceVariantColor, int rippleColor) {
		LinearLayout row = new LinearLayout(this);
		row.setOrientation(LinearLayout.HORIZONTAL);
		row.setGravity(Gravity.CENTER_VERTICAL);
		row.setMinimumHeight(dp(52));
		row.setPadding(dp(16), dp(2), dp(6), dp(2));

		GradientDrawable mask = new GradientDrawable();
		mask.setShape(GradientDrawable.RECTANGLE);
		mask.setCornerRadius(dp(12));
		mask.setColor(Color.WHITE);
		row.setBackground(new RippleDrawable(
			android.content.res.ColorStateList.valueOf(rippleColor), null, mask));

		ImageView icon = new ImageView(this);
		icon.setImageResource(R.drawable.ms_history);
		icon.setImageTintList(android.content.res.ColorStateList.valueOf(onSurfaceVariantColor));
		icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
		row.addView(icon, new LinearLayout.LayoutParams(dp(20), dp(20)));

		TextView label = new TextView(this);
		label.setText(savedQuery);
		label.setTextSize(15);
		label.setTextColor(onSurfaceColor);
		label.setMaxLines(1);
		label.setEllipsize(TextUtils.TruncateAt.END);
		LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(0, -2, 1f);
		labelParams.setMarginStart(dp(14));
		labelParams.setMarginEnd(dp(4));
		row.addView(label, labelParams);

		ImageButton fillBtn = createTabsIconButton(
			R.drawable.ms_north_west, "Preencher pesquisa: " + savedQuery, onSurfaceVariantColor, rippleColor);
		fillBtn.setPadding(dp(14), dp(14), dp(14), dp(14));
		fillBtn.setOnClickListener(v -> fillSearchInput(savedQuery));
		row.addView(fillBtn, new LinearLayout.LayoutParams(dp(48), dp(48)));

		row.setContentDescription("Pesquisar novamente: " + savedQuery);
		row.setOnClickListener(v -> navigateFromSearchSuggestion(savedQuery, true));
		row.setOnLongClickListener(v -> {
			if (browserLibraryStore.removeRecentSearch(savedQuery)) {
				String currentText = edittext1 == null || edittext1.getText() == null
					? "" : edittext1.getText().toString();
				refreshSearchSuggestions(currentText);
				showFeedback("Pesquisa removida", "Desfazer", () -> {
					browserLibraryStore.addRecentSearch(savedQuery);
					if (isSearchScreenVisible()) {
						String activeText = edittext1 == null || edittext1.getText() == null
							? "" : edittext1.getText().toString();
						refreshSearchSuggestions(activeText);
					}
				});
			}
			return true;
		});
		searchSuggestionsContainer.addView(row, new LinearLayout.LayoutParams(-1, -2));
	}

	private void addLibrarySuggestionRow(final BrowserLibraryStore.Entry entry, int fallbackIconRes,
			boolean loadFavicon, int surfaceColor, int onSurfaceColor, int onSurfaceVariantColor,
			int outlineVariantColor, int rippleColor) {
		LinearLayout row = new LinearLayout(this);
		row.setOrientation(LinearLayout.HORIZONTAL);
		row.setGravity(Gravity.CENTER_VERTICAL);
		row.setMinimumHeight(dp(56));
		row.setPadding(dp(14), dp(4), dp(6), dp(4));

		GradientDrawable mask = new GradientDrawable();
		mask.setShape(GradientDrawable.RECTANGLE);
		mask.setCornerRadius(dp(12));
		mask.setColor(Color.WHITE);
		row.setBackground(new RippleDrawable(
			android.content.res.ColorStateList.valueOf(rippleColor), null, mask));

		FrameLayout iconBox = new FrameLayout(this);
		GradientDrawable boxBg = new GradientDrawable();
		boxBg.setShape(GradientDrawable.RECTANGLE);
		boxBg.setCornerRadius(dp(10));
		boxBg.setColor(com.google.android.material.color.MaterialColors.layer(surfaceColor, onSurfaceColor, 0.05f));
		boxBg.setStroke(dp(1), androidx.core.graphics.ColorUtils.setAlphaComponent(outlineVariantColor, 140));
		iconBox.setBackground(boxBg);

		ImageView icon = new ImageView(this);
		icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
		icon.setImageResource(fallbackIconRes);
		icon.setImageTintList(android.content.res.ColorStateList.valueOf(onSurfaceVariantColor));
		icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
		if (loadFavicon) bindFavicon(icon, entry.url);
		iconBox.addView(icon, new FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER));
		row.addView(iconBox, new LinearLayout.LayoutParams(dp(34), dp(34)));

		String displayTitle = entry.title == null || entry.title.trim().isEmpty()
			? domainForAddressBar(entry.url) : entry.title;

		LinearLayout textCol = new LinearLayout(this);
		textCol.setOrientation(LinearLayout.VERTICAL);

		TextView titleView = new TextView(this);
		titleView.setText(displayTitle);
		titleView.setTextSize(14);
		titleView.setTextColor(onSurfaceColor);
		titleView.setMaxLines(1);
		titleView.setEllipsize(TextUtils.TruncateAt.END);
		textCol.addView(titleView, new LinearLayout.LayoutParams(-1, -2));

		TextView urlView = new TextView(this);
		urlView.setText(entry.url);
		urlView.setTextSize(12);
		urlView.setTextColor(onSurfaceVariantColor);
		urlView.setMaxLines(1);
		urlView.setEllipsize(TextUtils.TruncateAt.END);
		textCol.addView(urlView, new LinearLayout.LayoutParams(-1, -2));

		LinearLayout.LayoutParams colParams = new LinearLayout.LayoutParams(0, -2, 1f);
		colParams.setMarginStart(dp(12));
		colParams.setMarginEnd(dp(4));
		row.addView(textCol, colParams);

		ImageButton fillBtn = createTabsIconButton(
			R.drawable.ms_north_west, "Preencher endereço: " + displayTitle, onSurfaceVariantColor, rippleColor);
		fillBtn.setPadding(dp(14), dp(14), dp(14), dp(14));
		fillBtn.setOnClickListener(v -> fillSearchInput(entry.url));
		row.addView(fillBtn, new LinearLayout.LayoutParams(dp(48), dp(48)));

		row.setContentDescription("Abrir " + displayTitle);
		row.setOnClickListener(v -> navigateFromSearchSuggestion(entry.url, false));
		searchSuggestionsContainer.addView(row, new LinearLayout.LayoutParams(-1, -2));
	}

	private void showSearchKeyboard() {
		if (edittext1 == null) return;
		edittext1.post(new Runnable() {
			@Override public void run() {
				if (isFinishing() || isDestroyed() || !isSearchScreenVisible()
					|| !edittext1.isShown() || !edittext1.hasFocus()) return;
				android.view.inputmethod.InputMethodManager keyboard =
					(android.view.inputmethod.InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
				if (keyboard != null) keyboard.showSoftInput(edittext1,
					android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
			}
		});
	}

	private static final String DIAGNOSTIC_FILE = "snav-diagnostic.log";
	private static final String PREVIOUS_DIAGNOSTIC_FILE = "snav-diagnostic.log.old";
	private static final String PENDING_CRASH_FILE = "snav-crash-pending";
	private static final int MAX_DIAGNOSTIC_BYTES = 262144;
	private static volatile java.io.File diagnosticDirectory;
	private static boolean diagnosticCrashHandlerInstalled;
    private static volatile boolean privateDiagnostics;

	private static final java.util.concurrent.ThreadPoolExecutor DIAGNOSTIC_EXECUTOR =
		new java.util.concurrent.ThreadPoolExecutor(
			1, 1, 0L, java.util.concurrent.TimeUnit.MILLISECONDS,
			new java.util.concurrent.ArrayBlockingQueue<Runnable>(128),
			new java.util.concurrent.ThreadFactory() {
				@Override
				public Thread newThread(Runnable task) {
					Thread thread = new Thread(task, "Snav-Diagnostics");
					thread.setDaemon(true);
					return thread;
				}
			},
			new java.util.concurrent.ThreadPoolExecutor.DiscardOldestPolicy()
		);

	private String resolveNavigationInput(String input) {
		String value = input == null ? "" : input.trim();
		if (value.isEmpty()) return null;
		if (value.matches("(?i)^https?://.*")) {
			if (value.matches(".*\\s+.*")) return buildSearchUrl(value);
			try {
				Uri parsed = Uri.parse(value);
				if (parsed.getHost() != null) return value;
			} catch (Exception ignored) {
			}
			return buildSearchUrl(value);
		}

		if (!value.matches(".*\\s+.*") && isDomainOrIp(value)) {
			String candidate = "https://" + value;
			try {
				if (Uri.parse(candidate).getHost() != null) return candidate;
			} catch (Exception ignored) {
			}
		}
		return buildSearchUrl(value);
	}

	private boolean isDomainOrIp(String value) {
		if (value == null || value.isEmpty()) return false;
		return value.matches("(?i)^(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z]{2,}(?::\\d{1,5})?(?:[/?#][^\\s]*)?$")
			|| value.matches("^(?:\\d{1,3}\\.){3}\\d{1,3}(?::\\d{1,5})?(?:[/?#][^\\s]*)?$")
			|| value.matches("(?i)^localhost(?::\\d{1,5})?(?:/[^\\s]*)?$");
	}

    private String buildSearchUrl(String query) {
        return SearchEngine.fromId(Dados == null ? null : Dados.getString(SearchEngine.PREFERENCE, "google")).searchUrl(query);
    }

    private void chooseSearchEngine() {
        SearchEngine[] engines = SearchEngine.values();
        String[] labels = new String[engines.length];
        for (int i = 0; i < engines.length; i++) labels[i] = engines[i].label;
        int[] selected = {SearchEngine.fromId(Dados.getString(SearchEngine.PREFERENCE, "google")).ordinal()};
        SnavSnackbar.dialogBuilder(this).setTitle("Mecanismo de pesquisa")
            .setSingleChoiceItems(labels, selected[0], (dialog, index) -> selected[0] = index)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Salvar", (dialog, which) -> {
                Dados.edit().putString(SearchEngine.PREFERENCE, engines[selected[0]].id).apply();
                if (searchEngineSummary != null) searchEngineSummary.setText("Mecanismo padrão: " + engines[selected[0]].label);
            }).show();
    }

	private void startDiagnostics() {
		final java.io.File directory = getFilesDir();
		diagnosticDirectory = directory;
		synchronized (MainActivity.class) {
			if (!diagnosticCrashHandlerInstalled) {
				final Thread.UncaughtExceptionHandler previous =
					Thread.getDefaultUncaughtExceptionHandler();
				try {
					Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
						@Override
						public void uncaughtException(Thread thread, Throwable error) {
							writeDiagnosticSynchronously(directory,
								"CRASH NÃO TRATADO na thread " + thread.getName(), error);
							try {
								java.io.File marker = new java.io.File(directory, PENDING_CRASH_FILE);
								java.io.FileOutputStream output = new java.io.FileOutputStream(marker, false);
								output.write(String.valueOf(System.currentTimeMillis()).getBytes("UTF-8"));
								output.close();
							} catch (Throwable markerError) {
								android.util.Log.e("SnavDiagnostic", "Falha ao salvar marcador de crash", markerError);
							}
							if (previous != null) {
								previous.uncaughtException(thread, error);
							} else {
								android.os.Process.killProcess(android.os.Process.myPid());
								System.exit(10);
							}
						}
					});
					diagnosticCrashHandlerInstalled = true;
				} catch (Throwable handlerError) {
					android.util.Log.e("SnavDiagnostic", "Não foi possível instalar o capturador de falhas", handlerError);
				}
			}
		}
		logDiagnostic("========== INICIALIZAÇÃO DO SNAV ==========");
		logDiagnostic("Android=" + android.os.Build.VERSION.RELEASE
			+ " (SDK " + android.os.Build.VERSION.SDK_INT + ")");
		logDiagnostic("Dispositivo=" + android.os.Build.MANUFACTURER
			+ " " + android.os.Build.MODEL);
		logDiagnostic("Processo=" + android.os.Process.myPid());
	}

	private void logDiagnostic(final String event) {
		final java.io.File directory = diagnosticDirectory;
		if (directory == null || event == null) return;
		try {
			DIAGNOSTIC_EXECUTOR.execute(new Runnable() {
				@Override
				public void run() {
					writeDiagnosticSynchronously(directory, event, null);
				}
			});
		} catch (RuntimeException ignored) {
			android.util.Log.w("SnavDiagnostic", "Evento de diagnóstico descartado");
		}
	}

	private static synchronized void writeDiagnosticSynchronously(
		java.io.File directory, String event, Throwable error) {
		if (directory == null) return;
		java.io.FileOutputStream output = null;
		java.io.OutputStreamWriter writer = null;
		try {
			if (!directory.exists() && !directory.mkdirs()) return;
			java.io.File file = new java.io.File(directory, DIAGNOSTIC_FILE);
			if (file.exists() && file.length() >= MAX_DIAGNOSTIC_BYTES) {
				java.io.File previous = new java.io.File(directory, PREVIOUS_DIAGNOSTIC_FILE);
				if (previous.exists()) previous.delete();
				if (!file.renameTo(previous)) file.delete();
			}
			output = new java.io.FileOutputStream(file, true);
			writer = new java.io.OutputStreamWriter(output, "UTF-8");
			writer.write(new java.text.SimpleDateFormat(
				"yyyy-MM-dd HH:mm:ss.SSS", java.util.Locale.US).format(new java.util.Date()));
			writer.write(" [");
			writer.write(Thread.currentThread().getName());
			writer.write("] ");
			writer.write(event);
			writer.write("\n");
            if (error != null && privateDiagnostics) {
                writer.write("Falha durante sessão privada: " + error.getClass().getSimpleName() + "\n");
            } else if (error != null) {
				java.io.StringWriter trace = new java.io.StringWriter();
				error.printStackTrace(new java.io.PrintWriter(trace));
				String stack = trace.toString();
				if (stack.length() > 32768) stack = stack.substring(0, 32768);
				writer.write(stack);
				writer.write("\n");
			}
			writer.flush();
		} catch (Throwable logError) {
			android.util.Log.e("SnavDiagnostic", "Falha ao gravar diagnóstico", logError);
		} finally {
			try {
				if (writer != null) writer.close();
				else if (output != null) output.close();
			} catch (Exception ignored) {
			}
		}
	}

	private String safeHostForDiagnostics(String address) {
		try {
			String host = address == null ? null : Uri.parse(address).getHost();
			return host == null ? "(host indisponível)" : host;
		} catch (Exception ignored) {
			return "(host inválido)";
		}
	}

    private void addDiagnosticMenuAction() {
        if (linear33 == null) return;
        LinearLayout diagnostics = settingsCategories.get("Avançado");
        if (diagnostics == null) return;
        addPreferenceHeading(diagnostics, "Diagnóstico");
        View action = createPreferenceRow(R.drawable.ms_content_copy, "Copiar diagnóstico",
            "Copiar o relatório do Snav", this::copyDiagnosticReport);
        action.setContentDescription("Copiar relatório de diagnóstico do Snav");
        diagnostics.addView(action, new LinearLayout.LayoutParams(-1, -2));
    }

	private void showPendingCrashReport() {
		final java.io.File marker = new java.io.File(getFilesDir(), PENDING_CRASH_FILE);
		if (!marker.exists()) return;
		showSnavDecisionSheet("O Snav foi fechado",
			"O Snav foi encerrado inesperadamente. Copie o diagnóstico para ajudar a identificar a causa.",
			"Copiar diagnóstico", "Depois", new Runnable() {
				@Override public void run() { if (copyDiagnosticReport()) marker.delete(); }
			}, null);
	}

	private boolean copyDiagnosticReport() {
		try {
			StringBuilder report = new StringBuilder();
			report.append("SNAV BROWSER - RELATÓRIO DE DIAGNÓSTICO\n");
			report.append("Android: ").append(android.os.Build.VERSION.RELEASE)
				.append(" (SDK ").append(android.os.Build.VERSION.SDK_INT).append(")\n");
			report.append("Dispositivo: ").append(android.os.Build.MANUFACTURER)
				.append(" ").append(android.os.Build.MODEL).append("\n\n");
			appendDiagnosticFile(report, new java.io.File(getFilesDir(), PREVIOUS_DIAGNOSTIC_FILE));
			appendDiagnosticFile(report, new java.io.File(getFilesDir(), DIAGNOSTIC_FILE));
			ClipboardManager clipboard =
				(ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
			if (clipboard == null) return false;
			clipboard.setPrimaryClip(ClipData.newPlainText("Snav diagnóstico", report.toString()));
			showFeedback("Diagnóstico copiado. Revise o conteúdo antes de compartilhar.", com.google.android.material.snackbar.Snackbar.LENGTH_LONG);
			return true;
		} catch (Exception error) {
			android.util.Log.e("SnavDiagnostic", "Falha ao copiar diagnóstico", error);
			showFeedback("Não foi possível copiar o diagnóstico", com.google.android.material.snackbar.Snackbar.LENGTH_LONG);
			return false;
		}
	}

	private void appendDiagnosticFile(StringBuilder report, java.io.File file) throws IOException {
		if (!file.exists()) return;
		report.append("--- ").append(file.getName()).append(" ---\n");
		java.io.BufferedReader reader = new java.io.BufferedReader(
			new java.io.InputStreamReader(new java.io.FileInputStream(file), "UTF-8"));
		try {
			String line;
			int total = 0;
			while ((line = reader.readLine()) != null && total < MAX_DIAGNOSTIC_BYTES * 2) {
				report.append(line).append('\n');
				total += line.length();
			}
		} finally {
			reader.close();
		}
	}

    @Override protected void onSaveInstanceState(Bundle outState) {
        if (pendingExternalHttp != null && !isPrivateTab()) outState.putString(STATE_EXTERNAL_HTTP, pendingExternalHttp);
        if (geckoEngine != null && !isPrivateTab() && externalReturnSession == geckoEngine.getSession()) outState.putBoolean(STATE_EXTERNAL_RETURN, true);
        outState.putInt("snav_visible_screen", isPrivateTab() ? 1 : tela3.getVisibility() == View.VISIBLE ? 3 : tela2.getVisibility() == View.VISIBLE ? 2 : 1);
        outState.putBoolean("snav_tools_from_browser", !isPrivateTab() && toolsOpenedFromBrowser);
        if (geckoEngine != null) {
            checkpointBrowserTabs();
            ArrayList<Bundle> saved = new ArrayList<>();
            int selected = 0;
            for (int i = 0; i < browserTabs.size(); i++) {
                BrowserTab tab = browserTabs.get(i);
                if (tab.privateMode) continue;
                if (i == activeBrowserTab) selected = saved.size();
                Bundle item = new Bundle();
                item.putString("id", tab.id);
                item.putString("title", tab.title); item.putString("url", tab.url);
                item.putBoolean("desktop_mode", tab.desktopMode);
                saved.add(item);
            }
            outState.putParcelableArrayList(STATE_BROWSER_TABS, saved);
            outState.putInt(STATE_ACTIVE_TAB, selected);
        }
        super.onSaveInstanceState(outState);
    }

	@Override
	protected void onStart() {
		super.onStart();
		activityStarted = true;
		if (fullScreenController != null) {
			fullScreenController.onActivityVisibilityChanged(true);
		}
		updateBrowserActivity();
	}

	@Override
	protected void onResume() {
		super.onResume();
        activityResumed = true;
        SnavSnackbar.onResume(this);
        if (fullScreenController != null) {
            fullScreenController.onActivityVisibilityChanged(true);
        }
        updateBrowserActivity();
        updateDefaultBrowserStatus();
        if (privateNotificationStarted && !PrivateBrowsingService.canNotify(this)) closePrivateBrowsing();
        if (extensionManager != null) {
            extensionManager.setActive(true);
            if (pendingExtensionFile != null) {
                Uri file = pendingExtensionFile;
                pendingExtensionFile = null;
                extensionManager.installFile(file);
            }
        }
		logDiagnostic("Ciclo de vida: onResume");
	
		clearGrantedPermissionDenials();}

	@Override
	protected void onPause() {
        activityResumed = false;
        thumbnailHandler.removeCallbacks(thumbnailRequest);
        thumbnailCaptureAgain = false;
        for (BrowserTab tab : browserTabs) tab.thumbnailRevision++;
        checkpointBrowserTabs();
        dismissWebContextMenu();
        SnavSnackbar.onPause(this);
        if (androidConsentDialog != null) androidConsentDialog.dismiss();
        for (androidx.appcompat.app.AlertDialog dialog : new java.util.ArrayList<>(sitePermissionDialogs)) dialog.dismiss();
        if (geckoPrompts != null) geckoPrompts.cancelChoicePrompt();
        if (browserToolbar != null) browserToolbar.cancel();
        if (extensionManager != null) extensionManager.setActive(false);
        updateBrowserActivity();
		logDiagnostic("Ciclo de vida: onPause");
		super.onPause();
	}

	@Override
	protected void onStop() {
		activityStarted = false;
		if (fullScreenController != null) {
			fullScreenController.onActivityVisibilityChanged(false);
		}
		updateBrowserActivity();
		super.onStop();
	}

	@Override
	public void onWindowFocusChanged(boolean hasFocus) {
		super.onWindowFocusChanged(hasFocus);
		if (fullScreenController != null) {
			fullScreenController.onWindowFocusChanged(hasFocus);
		}
	}

	@Override
	public void onConfigurationChanged(Configuration newConfig) {
		super.onConfigurationChanged(newConfig);
		if (fullScreenController != null) {
			fullScreenController.onConfigurationChanged();
		}
	}

	@Override
	protected void onUserLeaveHint() {
		super.onUserLeaveHint();
		if (fullScreenController != null && activePanel == null && tela2 != null
			&& tela2.getVisibility() == View.VISIBLE) {
			fullScreenController.tryEnterPictureInPictureOnUserLeave();
		}
	}

	@Override
	public void onPictureInPictureModeChanged(boolean isInPictureInPictureMode, Configuration newConfig) {
		super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig);
		if (fullScreenController != null) {
			fullScreenController.onPictureInPictureModeChanged(isInPictureInPictureMode);
		}
		updateBrowserActivity();
	}

	@Override
	protected void onDestroy() {
		logDiagnostic("Ciclo de vida: onDestroy; isFinishing=" + isFinishing());
        if (externalLinkDialog != null) externalLinkDialog.dismiss();
        externalLinkDialog = null;
        dismissWebContextMenu();
        pendingPrivateRequest = false;
        pendingPrivateUrl = null;
        closePrivateBrowsing();
        recentlyClosedTabs.clear();
        thumbnailHandler.removeCallbacks(thumbnailRequest);
        for (BrowserTab tab : browserTabs) releaseTabThumbnail(tab);
        clearTabCardBindings();
        activeTabSearchRefresh = null;
        thumbnailExecutor.shutdown();
        checkpointBrowserTabs();
        tabCheckpointHandler.removeCallbacks(tabCheckpoint);
        if (tabStateStore != null) tabStateStore.close();
        PrivateBrowsingService.stop(this);
        for (File file : privateImageExports) file.delete();
        privateImageExports.clear();
        if (translationOffers != null) translationOffers.close();
        if (settingsSearch != null) settingsSearch.close();
        if (geckoPrompts != null) geckoPrompts.close();
        if (browserToolbar != null) browserToolbar.cancel();
		if (activeMenuSheet != null && activeMenuSheet.isShowing()) activeMenuSheet.dismiss();
		activeMenuSheet = null;
		if (activePanel != null) activePanel.dismiss();
		readerRequestId++;
		readerCheckId++;
		readerModePending = false;
		if (pendingGeckoDownload != null) {
			closeResponseBody(pendingGeckoDownload);
			pendingGeckoDownload = null;
		}
		if (pendingAndroidPermissionCallback != null) {
			pendingAndroidPermissionCallback.reject();
			pendingAndroidPermissionCallback = null;
		}
		if (pendingMediaPermissionCallback != null) {
			pendingMediaPermissionCallback.reject();
			pendingMediaPermissionCallback = null;
		}
		pendingAndroidPermissions = null;
        for (GeckoResult<Integer> pending : new java.util.ArrayList<>(pendingContentPermissions)) {
            finishContentPermission(pending, false);
        }
		if (downloadExecutor != null) downloadExecutor.shutdown();
		if (translationThread != null) translationThread.quitSafely();
        faviconExecutor.shutdownNow();
        faviconCache.evictAll();
        faviconRequests.clear();
        faviconAttempted.clear();
        if (extensionManager != null) { extensionManager.close(); extensionManager = null; }
		GeckoEngineController engineToClose = geckoEngine;
		geckoEngine = null;
		if (engineToClose != null) engineToClose.close();
		super.onDestroy();
	}

	private final Handler progressHandler = new Handler(Looper.getMainLooper());
	private ObjectAnimator progressAnimator;
	private Runnable showProgressRunnable;
	private boolean pageLoading = false;

	private void beginPageProgress() {
		pageLoading = true;
		if (showProgressRunnable != null) {
			progressHandler.removeCallbacks(showProgressRunnable);
		}
		if (progressAnimator != null) {
			progressAnimator.cancel();
		}
		prog.animate().cancel();
		prog.setAlpha(1f);
		prog.setProgress(0);
		prog.setIndeterminate(true);

		showProgressRunnable = new Runnable() {
			@Override
			public void run() {
				if (pageLoading && !isInBrowserFullScreenOrPip()) {
					prog.setVisibility(View.VISIBLE);
				}
			}
		};
		progressHandler.postDelayed(showProgressRunnable, 120);
	}

	private void finishPageProgress() {
		if (!pageLoading) {
			return;
		}
		pageLoading = false;
        if (refreshHost != null) refreshHost.setRefreshing(false);
		if (showProgressRunnable != null) {
			progressHandler.removeCallbacks(showProgressRunnable);
		}
		if (progressAnimator != null) {
			progressAnimator.cancel();
		}
		prog.setIndeterminate(false);
		prog.setProgress(100);

		if (prog.getVisibility() != View.VISIBLE) {
			prog.setProgress(0);
			return;
		}

		prog.animate()
			.alpha(0f)
			.setDuration(160)
			.withEndAction(new Runnable() {
				@Override
				public void run() {
					prog.setVisibility(View.GONE);
					prog.setAlpha(1f);
					prog.setProgress(0);
				}
			})
			.start();
	}

	private void ensureTranslationThread() {
		if (translationThread != null && translationThread.isAlive()) return;
		translationThread = new HandlerThread("SnavTranslations");
		translationThread.start();
		translationHandler = new Handler(translationThread.getLooper());
	}

	private int findLanguageIndex(List<TranslationsController.Language> languages, String code) {
		if (languages == null || code == null) return 0;
		for (int i = 0; i < languages.size(); i++) {
			if (code.equalsIgnoreCase(languages.get(i).code)) return i;
		}
		return 0;
	}

	private void showTranslationBottomSheet() {
		if (geckoEngine == null || !isSecureOrigin(geckoEngine.getCurrentUri())) {
			showFeedback("Abra uma página HTTPS para traduzir", com.google.android.material.snackbar.Snackbar.LENGTH_SHORT);
			return;
		}
        final GeckoSession translatingSession = geckoEngine.getSession();
        final String translatingUri = geckoEngine.getCurrentUri();
        final long documentEpoch = translationDocumentEpoch;
		final BottomSheetDialog sheet = trackPrivateDialog(SnavSnackbar.track(new BottomSheetDialog(this)));
		LinearLayout content = new LinearLayout(this);
		content.setOrientation(LinearLayout.VERTICAL);
		content.setPadding(dp(24), dp(8), dp(24), dp(28));

		BottomSheetDragHandleView handle = new BottomSheetDragHandleView(this);
		content.addView(handle, new LinearLayout.LayoutParams(-1, dp(48)));
		TextView title = new TextView(this);
		title.setText("Traduzir página");
		title.setTextColor(themeColor(com.google.android.material.R.attr.colorOnSurface, R.color.snav_on_surface));
		title.setTextSize(20);
		title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
		LinearLayout.LayoutParams translationTitleParams = new LinearLayout.LayoutParams(-1, -2);
		translationTitleParams.bottomMargin = dp(8);
		content.addView(title, translationTitleParams);
		TextView subtitle = new TextView(this);
		subtitle.setText("Os idiomas necessários podem ser baixados na primeira tradução");
		subtitle.setTextColor(themeColor(com.google.android.material.R.attr.colorOnSurfaceVariant, R.color.snav_on_surface_variant));
		subtitle.setTextSize(13);
		subtitle.setPadding(0, dp(6), 0, dp(16));
		content.addView(subtitle);
		final TextInputLayout fromLayout = new TextInputLayout(this);
		fromLayout.setHint("Idioma da página");
		fromLayout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
		final MaterialAutoCompleteTextView fromInput = new MaterialAutoCompleteTextView(this);
		fromInput.setInputType(android.text.InputType.TYPE_NULL);
		fromInput.setKeyListener(null);
		fromInput.setThreshold(0);
		fromLayout.addView(fromInput, new LinearLayout.LayoutParams(-1, -2));
		LinearLayout.LayoutParams fromParams = new LinearLayout.LayoutParams(-1, -2);
		fromParams.topMargin = dp(4);
		content.addView(fromLayout, fromParams);
		final TextInputLayout toLayout = new TextInputLayout(this);
		toLayout.setHint("Traduzir para");
		toLayout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
		final MaterialAutoCompleteTextView toInput = new MaterialAutoCompleteTextView(this);
		toInput.setInputType(android.text.InputType.TYPE_NULL);
		toInput.setKeyListener(null);
		toInput.setThreshold(0);
		toLayout.addView(toInput, new LinearLayout.LayoutParams(-1, -2));
		LinearLayout.LayoutParams toParams = new LinearLayout.LayoutParams(-1, -2);
		toParams.topMargin = dp(12);
		content.addView(toLayout, toParams);
		final TextView status = new TextView(this);
		status.setText("Carregando idiomas…");
		status.setTextColor(themeColor(com.google.android.material.R.attr.colorOnSurfaceVariant, R.color.snav_on_surface_variant));
		status.setTextSize(12);
		status.setPadding(0, dp(8), 0, dp(12));
		content.addView(status);
		LinearLayout actions = new LinearLayout(this);
		actions.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
		MaterialButton restore = new MaterialButton(this);
		restore.setText("Ver original");
		restore.setAllCaps(false);
		restore.setTextColor(themeColor(com.google.android.material.R.attr.colorOnSurface, R.color.snav_on_surface));
		restore.setBackgroundTintList(android.content.res.ColorStateList.valueOf(themeColor(com.google.android.material.R.attr.colorSurface, R.color.snav_surface)));
		restore.setStrokeColor(android.content.res.ColorStateList.valueOf(themeColor(com.google.android.material.R.attr.colorOutlineVariant, R.color.snav_outline)));
		restore.setStrokeWidth(dp(1));
		restore.setCornerRadius(dp(20));
		LinearLayout.LayoutParams restoreParams = new LinearLayout.LayoutParams(0, dp(48), 1f);
		actions.addView(restore, restoreParams);
		MaterialButton translate = new MaterialButton(this);
		translate.setText("Traduzir");
		translate.setAllCaps(false);
		translate.setCornerRadius(dp(20));
		translate.setEnabled(false);
		LinearLayout.LayoutParams translateParams = new LinearLayout.LayoutParams(0, dp(48), 1f);
		translateParams.leftMargin = dp(12);
		actions.addView(translate, translateParams);
		LinearLayout.LayoutParams translationActionsParams = new LinearLayout.LayoutParams(-1, -2);
		translationActionsParams.topMargin = dp(8);
		content.addView(actions, translationActionsParams);
		ScrollView scroll = new ScrollView(this);
		scroll.setFillViewport(true);
		scroll.addView(content, new ScrollView.LayoutParams(-1, -2));
		sheet.setContentView(scroll);
		sheet.show();
		sheet.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
		sheet.getBehavior().setSkipCollapsed(true);

		final ArrayList<TranslationsController.Language> sourceLanguages = new ArrayList<>();
		final ArrayList<TranslationsController.Language> targetLanguages = new ArrayList<>();
		final ArrayList<String> sourceNames = new ArrayList<>();
		final ArrayList<String> targetNames = new ArrayList<>();
		ensureTranslationThread();
		translationHandler.post(new Runnable() {
			@Override public void run() {
				TranslationsController.RuntimeTranslation.listSupportedLanguages().accept(
					new GeckoResult.Consumer<TranslationsController.RuntimeTranslation.TranslationSupport>() {
						@Override public void accept(final TranslationsController.RuntimeTranslation.TranslationSupport support) {
							runOnUiThread(new Runnable() {
								@Override public void run() {
									if (isFinishing() || isDestroyed() || !sheet.isShowing()) return;
									if (support == null || support.fromLanguages == null || support.toLanguages == null
										|| support.fromLanguages.isEmpty() || support.toLanguages.isEmpty()) {
										status.setText("A tradução não está disponível neste dispositivo");
										return;
									}
									sourceLanguages.clear();
									targetLanguages.clear();
									sourceLanguages.addAll(support.fromLanguages);
									targetLanguages.addAll(support.toLanguages);
									Collections.sort(sourceLanguages);
									Collections.sort(targetLanguages);
									sourceNames.clear();
									targetNames.clear();
									for (TranslationsController.Language language : sourceLanguages) sourceNames.add(language.localizedDisplayName == null ? language.code : language.localizedDisplayName);
									for (TranslationsController.Language language : targetLanguages) targetNames.add(language.localizedDisplayName == null ? language.code : language.localizedDisplayName);
									ArrayAdapter<String> sourceAdapter = new ArrayAdapter<>(MainActivity.this, android.R.layout.simple_dropdown_item_1line, sourceNames);
									fromInput.setAdapter(sourceAdapter);
									ArrayAdapter<String> targetAdapter = new ArrayAdapter<>(MainActivity.this, android.R.layout.simple_dropdown_item_1line, targetNames);
									toInput.setAdapter(targetAdapter);
									fromInput.setText(sourceNames.get(findLanguageIndex(sourceLanguages, detectedPageLanguage)), false);
									toInput.setText(targetNames.get(findLanguageIndex(targetLanguages, TranslationOfferController.supported(targetLanguages, userTranslationLocale().toLanguageTag()))), false);
									status.setText(detectedPageLanguage == null
										? "Selecione o idioma da página"
										: "Idioma detectado: " + detectedPageLanguage);
									translate.setEnabled(true);
								}
							});
						}
					},
					new GeckoResult.Consumer<Throwable>() {
						@Override public void accept(final Throwable error) {
							runOnUiThread(new Runnable() {
								@Override public void run() {
									if (!isFinishing() && !isDestroyed() && sheet.isShowing()) status.setText("Não foi possível carregar os idiomas. Tente novamente.");
								}
							});
						}
					});
			}
		});
		translate.setOnClickListener(new View.OnClickListener() {
			@Override public void onClick(View view) {
				if (sourceLanguages.isEmpty() || targetLanguages.isEmpty() || geckoEngine == null) return;
                if (documentEpoch != translationDocumentEpoch || translatingSession != geckoEngine.getSession()
                    || !translatingUri.equals(geckoEngine.getCurrentUri())) { sheet.dismiss(); return; }
				int fromIndex = sourceNames.indexOf(fromInput.getText().toString());
				int toIndex = targetNames.indexOf(toInput.getText().toString());
				if (fromIndex < 0 || toIndex < 0) {
					status.setText("Selecione os idiomas da página e da tradução");
					return;
				}
				final String from = sourceLanguages.get(fromIndex).code;
				final String to = targetLanguages.get(toIndex).code;
				if (from.equalsIgnoreCase(to)) {
					status.setText("Escolha idiomas diferentes");
					return;
				}
				status.setText("Preparando tradução…");
				translate.setEnabled(false);
				translationHandler.post(new Runnable() {
					@Override public void run() {
						if (isFinishing() || isDestroyed() || documentEpoch != translationDocumentEpoch) return;
						translatingSession.getSessionTranslation().translate(from, to,
							new TranslationsController.SessionTranslation.TranslationOptions.Builder().downloadModel(true).build()
						).accept(
							new GeckoResult.Consumer<Void>() {
								@Override public void accept(Void ignored) {
									runOnUiThread(new Runnable() {
										@Override public void run() {
											if (!isFinishing() && !isDestroyed()) showFeedback("Tradução iniciada", com.google.android.material.snackbar.Snackbar.LENGTH_SHORT);
											sheet.dismiss();
										}
									});
								}
							},
							new GeckoResult.Consumer<Throwable>() {
								@Override public void accept(final Throwable error) {
									runOnUiThread(new Runnable() {
										@Override public void run() {
											translate.setEnabled(true);
											status.setText("Não foi possível iniciar a tradução. Os idiomas selecionados podem não estar disponíveis.");
											logDiagnostic("Falha na tradução Gecko: " + error.getClass().getSimpleName());
										}
									});
								}
							}
						);
					}
				});
			}
		});
		restore.setOnClickListener(new View.OnClickListener() {
			@Override public void onClick(View view) {
				if (geckoEngine == null) return;
				translationHandler.post(new Runnable() {
					@Override public void run() {
						if (isFinishing() || isDestroyed() || documentEpoch != translationDocumentEpoch) return;
						translatingSession.getSessionTranslation().restoreOriginalPage().accept(
							new GeckoResult.Consumer<Void>() {
								@Override public void accept(Void ignored) {
									runOnUiThread(new Runnable() {
										@Override public void run() { sheet.dismiss(); }
									});
								}
							},
							new GeckoResult.Consumer<Throwable>() {
								@Override public void accept(Throwable error) {
									runOnUiThread(new Runnable() {
										@Override public void run() { status.setText("A página já está no idioma original ou não foi possível restaurá-la"); }
									});
								}
							}
						);
					}
				});
			}
		});
	}

	private void showReaderOptionsBottomSheet() {
		final String current = geckoEngine == null ? null : geckoEngine.getCurrentUri();
		if (current == null || !isSecureOrigin(current)) {
			showFeedback("Abra uma página HTTPS para usar o modo de leitura", com.google.android.material.snackbar.Snackbar.LENGTH_SHORT);
			return;
		}
		final BottomSheetDialog sheet = trackPrivateDialog(SnavSnackbar.track(new BottomSheetDialog(this)));
		LinearLayout content = new LinearLayout(this);
		content.setOrientation(LinearLayout.VERTICAL);
		content.setPadding(dp(24), dp(8), dp(24), dp(28));

		BottomSheetDragHandleView handle = new BottomSheetDragHandleView(this);
		content.addView(handle, new LinearLayout.LayoutParams(-1, dp(48)));
		TextView title = new TextView(this);
		title.setText("Modo de leitura");
		title.setTextColor(themeColor(com.google.android.material.R.attr.colorOnSurface, R.color.snav_on_surface));
		title.setTextSize(20);
		title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
		content.addView(title);
		TextView description = new TextView(this);
		description.setText("Mostra o conteúdo principal da página em uma visualização simplificada");
		description.setTextColor(themeColor(com.google.android.material.R.attr.colorOnSurfaceVariant, R.color.snav_on_surface_variant));
		description.setTextSize(14);
		description.setPadding(0, dp(8), 0, dp(20));
		content.addView(description);
		MaterialButton action = new MaterialButton(this);
		action.setText(readerMode ? "Voltar à página original" : "Ativar modo de leitura");
		action.setAllCaps(false);
		action.setCornerRadius(dp(20));
		LinearLayout.LayoutParams readerActionParams = new LinearLayout.LayoutParams(-1, dp(48));
		readerActionParams.topMargin = dp(8);
		content.addView(action, readerActionParams);
		action.setOnClickListener(new View.OnClickListener() {
			@Override public void onClick(View view) {
				if (readerMode) {
					exitReaderMode();
				} else if (!readerModePending) {
					readerOriginalUri = current;
					readerModePending = true;
					activateReaderMode(current);
				}
				sheet.dismiss();
			}
		});
		ScrollView scroll = new ScrollView(this);
		scroll.addView(content, new ScrollView.LayoutParams(-1, -2));
		sheet.setContentView(scroll);
		sheet.show();
		sheet.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
		sheet.getBehavior().setSkipCollapsed(true);
	}

	private void activateReaderMode(final String sourceUri) {
		if (geckoEngine == null || !isSecureOrigin(sourceUri)) {
			readerModePending = false;
			readerOriginalUri = null;
			showFeedback("Não foi possível preparar a página para leitura", com.google.android.material.snackbar.Snackbar.LENGTH_LONG);
			return;
		}
		final GeckoSession sourceSession = geckoEngine.getSession();
		final int requestId = ++readerRequestId;
		ensureTranslationThread();
		translationHandler.post(new Runnable() {
			@Override public void run() {
				try {
					sourceSession.getSessionPageExtractor().getPageMetadata().accept(
						new GeckoResult.Consumer<PageExtractionController.PageMetadata>() {
							@Override public void accept(final PageExtractionController.PageMetadata metadata) {
								if (metadata == null || !metadata.isReaderable) {
								runOnUiThread(() -> setCurrentPageReaderable(false));
								showReaderExtractionError(requestId, sourceUri, sourceSession,
									"Esta página não possui um artigo compatível com o modo de leitura");
									return;
								}
								translationHandler.post(new Runnable() {
									@Override public void run() {
										try {
											sourceSession.getSessionPageExtractor().getPageContent(
												new PageExtractionController.ContentParams(true, true)
											).accept(
											new GeckoResult.Consumer<String>() {
												@Override public void accept(final String article) {
													runOnUiThread(new Runnable() {
														@Override public void run() {
															if (!isCurrentReaderRequest(requestId, sourceUri, sourceSession)) return;
															if (article == null || article.trim().isEmpty()) {
																showReaderExtractionErrorOnUi("Não foi possível extrair o conteúdo principal desta página");
																return;
															}
															displayReaderContent(sourceUri, article);
														}
													});
												}
											},
											new GeckoResult.Consumer<Throwable>() {
												@Override public void accept(Throwable error) {
													runOnUiThread(new Runnable() {
													@Override public void run() {
														if (isCurrentReaderRequest(requestId, sourceUri, sourceSession)) {
															showReaderExtractionErrorOnUi("Não foi possível extrair o conteúdo desta página");
														}
													}
												});
												}
											}
										);
										} catch (RuntimeException error) {
										showReaderExtractionError(requestId, sourceUri, sourceSession,
											"Não foi possível extrair o conteúdo desta página");
									}
								}
							});
							}
						},
						new GeckoResult.Consumer<Throwable>() {
							@Override public void accept(Throwable error) {
								showReaderExtractionError(requestId, sourceUri, sourceSession,
									"Não foi possível analisar esta página para leitura");
							}
						}
					);
				} catch (RuntimeException error) {
					showReaderExtractionError(requestId, sourceUri, sourceSession,
						"Não foi possível iniciar o modo de leitura");
				}
			}
		});
	}

	private boolean isCurrentReaderRequest(int requestId, String sourceUri, GeckoSession sourceSession) {
		return !isFinishing() && !isDestroyed() && readerModePending
			&& readerRequestId == requestId && geckoEngine != null
			&& geckoEngine.getSession() == sourceSession
			&& sourceUri.equals(geckoEngine.getCurrentUri());
	}

	private void showReaderExtractionError(int requestId, String sourceUri,
		GeckoSession sourceSession, final String message) {
		runOnUiThread(new Runnable() {
			@Override public void run() {
				if (isCurrentReaderRequest(requestId, sourceUri, sourceSession)) {
					showReaderExtractionErrorOnUi(message);
				}
			}
		});
	}

	private void showReaderExtractionErrorOnUi(String message) {
		readerModePending = false;
		readerOriginalUri = null;
		updateTopBar();
		showFeedback(message, com.google.android.material.snackbar.Snackbar.LENGTH_LONG);
	}

	private void displayReaderContent(String sourceUri, String article) {
		if (browserContentContainer == null || geckoView == null) {
			showReaderExtractionErrorOnUi("A visualização de leitura não está disponível");
			return;
		}
		setCurrentPageReaderable(true);
		if (readerContentView != null) browserContentContainer.removeView(readerContentView);
		LinearLayout page = new LinearLayout(this);
		page.setOrientation(LinearLayout.VERTICAL);
		page.setPadding(dp(24), dp(24), dp(24), dp(32));
		page.setBackgroundColor(themeColor(com.google.android.material.R.attr.colorSurface, R.color.snav_surface));

		TextView eyebrow = new TextView(this);
		eyebrow.setText("Modo de leitura");
		eyebrow.setTextColor(themeColor(com.google.android.material.R.attr.colorOnSurfaceVariant, R.color.snav_on_surface_variant));
		eyebrow.setTextSize(12);
		eyebrow.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
		page.addView(eyebrow);

		String heading = currentPageTitle == null || currentPageTitle.trim().isEmpty()
			? Uri.parse(sourceUri).getHost() : currentPageTitle.trim();
		TextView title = new TextView(this);
		title.setText(heading == null ? "Artigo" : heading);
		title.setTextColor(themeColor(com.google.android.material.R.attr.colorOnSurface, R.color.snav_on_surface));
		title.setTextSize(25);
		title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
		title.setLineSpacing(dp(2), 1.05f);
		LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(-1, -2);
		titleParams.topMargin = dp(10);
		page.addView(title, titleParams);

		TextView source = new TextView(this);
		source.setText(Uri.parse(sourceUri).getHost() == null ? sourceUri : Uri.parse(sourceUri).getHost());
		source.setTextColor(themeColor(com.google.android.material.R.attr.colorOnSurfaceVariant, R.color.snav_on_surface_variant));
		source.setTextSize(13);
		LinearLayout.LayoutParams sourceParams = new LinearLayout.LayoutParams(-1, -2);
		sourceParams.topMargin = dp(8);
		sourceParams.bottomMargin = dp(20);
		page.addView(source, sourceParams);

		MaterialButton back = new MaterialButton(this);
		back.setText("Voltar à página original");
		back.setAllCaps(false);
		back.setCornerRadius(dp(20));
		page.addView(back, new LinearLayout.LayoutParams(-1, dp(48)));
		back.setOnClickListener(new View.OnClickListener() {
			@Override public void onClick(View view) { exitReaderMode(); }
		});

		TextView body = new TextView(this);
		body.setText(article);
		body.setTextColor(themeColor(com.google.android.material.R.attr.colorOnSurface, R.color.snav_on_surface));
		body.setTextSize(18);
		body.setLineSpacing(dp(8), 1.18f);
		body.setTextIsSelectable(true);
		LinearLayout.LayoutParams bodyParams = new LinearLayout.LayoutParams(-1, -2);
		bodyParams.topMargin = dp(24);
		page.addView(body, bodyParams);

		ScrollView readerScroll = new ScrollView(this);
		readerScroll.setFillViewport(false);
		readerScroll.setClipToPadding(false);
		readerScroll.addView(page, new ScrollView.LayoutParams(-1, -2));
		readerContentView = readerScroll;
		if (isInBrowserFullScreenOrPip()) exitBrowserFullScreen();
		browserContentContainer.addView(readerContentView,
			new FrameLayout.LayoutParams(-1, -1));
		geckoView.setVisibility(View.GONE);
		readerModePending = false;
		readerMode = true;
		updateTopBar();
	}

	private void exitReaderMode() {
		if (readerContentView != null && browserContentContainer != null) {
			browserContentContainer.removeView(readerContentView);
		}
		readerContentView = null;
		if (geckoView != null) geckoView.setVisibility(View.VISIBLE);
		readerMode = false;
		readerModePending = false;
		readerOriginalUri = null;
		readerRequestId++;
		updateTopBar();
	}

	private void toggleToolbarReaderMode() {
		if (readerMode) {
			exitReaderMode();
			return;
		}
		final String current = geckoEngine == null ? null : geckoEngine.getCurrentUri();
		if (current == null || !isSecureOrigin(current)) {
			showFeedback("Abra uma página HTTPS para usar o modo de leitura", com.google.android.material.snackbar.Snackbar.LENGTH_SHORT);
			return;
		}
		if (!readerModePending) {
			readerOriginalUri = current;
			readerModePending = true;
			updateTopBar();
			activateReaderMode(current);
		}
	}

	private int siteInfoDp(float value) {
		return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
	}

	private void addSiteInfoRow(LinearLayout parent, String title, String value) {
		TextView heading = new TextView(this);
		heading.setText(title);
		heading.setTextColor(themeColor(com.google.android.material.R.attr.colorOnSurfaceVariant, R.color.snav_on_surface_variant));
		heading.setTextSize(12);
		parent.addView(heading);

		TextView detail = new TextView(this);
		detail.setText(value);
		detail.setTextColor(themeColor(com.google.android.material.R.attr.colorOnSurface, R.color.snav_on_surface));
		detail.setTextSize(14);
		detail.setTextIsSelectable(true);
		detail.setPadding(0, siteInfoDp(3), 0, siteInfoDp(12));
		parent.addView(detail);
	}


    private boolean isInBrowserFullScreenOrPip() {
        return browserFullScreen
            || (fullScreenController != null && fullScreenController.isFullScreenOrPip())
            || isInPictureInPictureMode();
    }

    private void exitBrowserFullScreen() {
        if (geckoEngine != null && (browserFullScreen
            || (fullScreenController != null && fullScreenController.isFullScreen()))) {
            geckoEngine.exitFullScreen();
        }
        if (fullScreenController != null) {
            fullScreenController.forceExitLocalState();
        } else if (browserFullScreen) {
            browserFullScreen = false;
            syncFullScreenUiState();
        }
    }

    private void syncFullScreenUiState() {
        boolean immersive = fullScreenController != null
            ? fullScreenController.isFullScreenOrPip()
            : (browserFullScreen || isInPictureInPictureMode());
        browserFullScreen = fullScreenController != null && fullScreenController.isFullScreen();

        if (immersive && activeMenuSheet != null && activeMenuSheet.isShowing()) {
            activeMenuSheet.dismiss();
        }
        if (immersive && prog != null) {
            prog.setVisibility(View.GONE);
        }
        if (browserTopDivider != null) {
            browserTopDivider.setVisibility(immersive ? View.GONE : View.VISIBLE);
        }

        int bgColor = immersive
            ? Color.BLACK
            : themeColor(android.R.attr.colorBackground, R.color.snav_background);
        int surfaceColor = immersive
            ? Color.BLACK
            : themeColor(com.google.android.material.R.attr.colorSurface, R.color.snav_surface);
        if (browserChromeFrame != null) browserChromeFrame.setBackgroundColor(bgColor);
        if (linear1 != null) linear1.setBackgroundColor(bgColor);
        if (tela2 != null) tela2.setBackgroundColor(surfaceColor);
        if (linear20 != null) linear20.setBackgroundColor(surfaceColor);
        if (browserContentContainer != null) browserContentContainer.setBackgroundColor(surfaceColor);
        if (geckoView != null) geckoView.setBackgroundColor(surfaceColor);

        if (browserToolbar != null && tela2 != null) {
            browserToolbar.reset(!immersive && tela2.getVisibility() == View.VISIBLE, geckoScrollY);
        }

        View content = findViewById(android.R.id.content);
        if (content != null) {
            if (Build.VERSION.SDK_INT >= 30 && immersive) {
                content.setPadding(0, 0, 0, 0);
            }
            content.requestApplyInsets();
        }
        updateTopBar();
    }

    private void showScreen(int screen) {
        if (isSearchScreenVisible()) {
            dismissHomeSearchKeyboard();
            searchScreenOverlay.setVisibility(View.GONE);
        }
        if (screen != 3 && settingsSearch != null) settingsSearch.close();
        if (screen != 2) dismissWebContextMenu();
        if (screen != 2 && geckoPrompts != null) geckoPrompts.cancelPending();
        if (screen != 2 && isInBrowserFullScreenOrPip()) exitBrowserFullScreen();
        tela1.setVisibility(screen == 1 ? View.VISIBLE : View.GONE);
        tela2.setVisibility(screen == 2 ? View.VISIBLE : View.GONE);
        tela3.setVisibility(screen == 3 ? View.VISIBLE : View.GONE);
        browserToolbar.reset(screen == 2 && !isInBrowserFullScreenOrPip(), geckoScrollY);
        updateBrowserActivity();
        updateTopBar();
        if (screen == 1) refreshHomeShortcuts();
    }

    private void applyPageDimming(boolean dimmed) {
        if (geckoView != null) geckoView.setAlpha(1f);
        View overlay = findViewById(R.id.page_dimming_overlay);
        if (overlay != null) overlay.setVisibility(dimmed ? View.VISIBLE : View.GONE);
    }

    private boolean hasUsablePage() {
        return geckoEngine != null && isSecureOrigin(geckoEngine.getCurrentUri())
            && !geckoEngine.needsContentRecovery(geckoEngine.getSession())
            && !pageLoading && vazio.getVisibility() != View.VISIBLE
            && (pageErrorView == null || pageErrorView.getVisibility() != View.VISIBLE);
    }

    private boolean hasPageForActions() {
        return tela2.getVisibility() == View.VISIBLE && hasUsablePage();
    }

    private void updateBrowserActivity() {
        refreshTranslationOffer();
        if (geckoEngine != null) {
            boolean keepActiveInPip = activityStarted && isInPictureInPictureMode();
            geckoEngine.setActive((activityResumed || keepActiveInPip)
                && tela2.getVisibility() == View.VISIBLE
                && activePanel == null
                && !isSearchScreenVisible());
        }
    }

    void setCurrentPageReaderable(boolean compatible) {
        readerCheckId++;
        currentPageReaderable = compatible;
        if (geckoEngine != null) {
            GeckoSession activeSession = geckoEngine.getSession();
            geckoEngine.setReaderable(activeSession, compatible);
            if (!browserTabs.isEmpty() && activeBrowserTab >= 0 && activeBrowserTab < browserTabs.size()) {
                browserTabs.get(activeBrowserTab).readerable = compatible;
            }
        }
        updateTopBar();
    }

    private void scheduleReaderabilityCheck() {
        if (geckoEngine == null || !hasUsablePage()) {
            setCurrentPageReaderable(false);
            return;
        }
        final GeckoSession targetSession = geckoEngine.getSession();
        final String targetUri = geckoEngine.getCurrentUri();
        if (targetSession == null || !isSecureOrigin(targetUri)) {
            setCurrentPageReaderable(false);
            return;
        }
        final int checkId = ++readerCheckId;
        try {
            targetSession.getSessionPageExtractor().getPageMetadata().accept(
                new GeckoResult.Consumer<PageExtractionController.PageMetadata>() {
                    @Override public void accept(final PageExtractionController.PageMetadata metadata) {
                        runOnUiThread(() -> {
                            if (isFinishing() || isDestroyed() || geckoEngine == null) return;
                            boolean compatible = metadata != null && metadata.isReaderable;
                            geckoEngine.setReaderable(targetSession, compatible);
                            for (BrowserTab tab : browserTabs) {
                                if (tab.geckoSession == targetSession) {
                                    tab.readerable = compatible;
                                    break;
                                }
                            }
                            if (checkId == readerCheckId
                                && targetSession == geckoEngine.getSession()
                                && targetUri.equals(geckoEngine.getCurrentUri())) {
                                currentPageReaderable = compatible;
                                updateTopBar();
                            }
                        });
                    }
                },
                new GeckoResult.Consumer<Throwable>() {
                    @Override public void accept(final Throwable error) {
                        runOnUiThread(() -> {
                            if (isFinishing() || isDestroyed() || geckoEngine == null) return;
                            geckoEngine.setReaderable(targetSession, false);
                            for (BrowserTab tab : browserTabs) {
                                if (tab.geckoSession == targetSession) {
                                    tab.readerable = false;
                                    break;
                                }
                            }
                            if (checkId == readerCheckId && targetSession == geckoEngine.getSession()) {
                                currentPageReaderable = false;
                                updateTopBar();
                            }
                        });
                    }
                });
        } catch (RuntimeException ignored) {
            setCurrentPageReaderable(false);
        }
    }

    private void updateTopBar() {
        refreshTranslationOffer();
        if (linear_b == null || tela1 == null || text_barra == null) return;
        boolean browser = tela2.getVisibility() == View.VISIBLE;
        linear_b.setClickable(browser);
        text_barra.setVisibility(browser ? View.VISIBLE : View.GONE);

        int primaryColor = themeColor(androidx.appcompat.R.attr.colorPrimary, R.color.snav_primary);
        int onSurfaceVariantColor = themeColor(
            com.google.android.material.R.attr.colorOnSurfaceVariant, R.color.snav_on_surface_variant);
        boolean pageReady = hasPageForActions();

        if (toolbarSiteInfoButton != null) {
            toolbarSiteInfoButton.setImageTintList(android.content.res.ColorStateList.valueOf(
                pageReady ? primaryColor : onSurfaceVariantColor));
            toolbarSiteInfoButton.setContentDescription(pageReady
                ? "Informações e segurança do site"
                : "Pesquisar ou inserir endereço");
        }
        if (toolbarReaderButton != null) {
            boolean showReader = browser && ((pageReady && currentPageReaderable) || readerMode || readerModePending);
            toolbarReaderButton.setVisibility(showReader ? View.VISIBLE : View.GONE);
            boolean activeReader = readerMode || readerModePending;
            toolbarReaderButton.setImageTintList(android.content.res.ColorStateList.valueOf(
                activeReader ? primaryColor : onSurfaceVariantColor));
            toolbarReaderButton.setContentDescription(readerMode
                ? "Sair do modo de leitura"
                : "Modo de leitura");
        }
    }

    private void updateAddressBarDisplay(String uri) {
        if (text_barra == null) return;
        int onSurfaceColor = themeColor(
            com.google.android.material.R.attr.colorOnSurface, R.color.snav_on_surface);
        int onSurfaceVariantColor = themeColor(
            com.google.android.material.R.attr.colorOnSurfaceVariant, R.color.snav_on_surface_variant);
        CharSequence address = formatAddressForToolbar(uri, onSurfaceColor, onSurfaceVariantColor);
        text_barra.setText(isPrivateTab() ? android.text.TextUtils.concat("Anônima · ", address) : address);
    }

    static CharSequence formatAddressForToolbar(String uri, int hostColor, int pathColor) {
        String placeholder = "Pesquisar ou inserir endereço";
        if (uri == null || uri.trim().isEmpty() || "about:blank".equalsIgnoreCase(uri.trim())) {
            SpannableString hint = new SpannableString(placeholder);
            hint.setSpan(new ForegroundColorSpan(pathColor), 0, hint.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            return hint;
        }
        String candidate = uri.trim();
        if (candidate.regionMatches(true, 0, "about:reader?", 0, 13)) {
            int queryStart = candidate.indexOf('?');
            if (queryStart >= 0) {
                for (String parameter : candidate.substring(queryStart + 1).split("&")) {
                    int separator = parameter.indexOf('=');
                    if (separator > 0 && "url".equals(Uri.decode(parameter.substring(0, separator)))) {
                        candidate = Uri.decode(parameter.substring(separator + 1).replace("+", "%20"));
                        break;
                    }
                }
            }
        }
        try {
            Uri parsed = Uri.parse(candidate);
            String host = parsed.getHost();
            if (host == null || host.trim().isEmpty()) {
                SpannableString hint = new SpannableString(placeholder);
                hint.setSpan(new ForegroundColorSpan(pathColor), 0, hint.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                return hint;
            }
            String displayHost = host;
            if (displayHost.length() > 4
                && displayHost.regionMatches(true, 0, "www.", 0, 4)
                && displayHost.indexOf('.', 4) > 4) {
                displayHost = displayHost.substring(4);
            }
            String path = parsed.getPath();
            boolean hasPath = path != null && !path.isEmpty() && !"/".equals(path);
            SpannableStringBuilder formatted = new SpannableStringBuilder();
            formatted.append(displayHost);
            formatted.setSpan(new ForegroundColorSpan(hostColor),
                0, displayHost.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            formatted.setSpan(new StyleSpan(Typeface.BOLD),
                0, displayHost.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            if (hasPath) {
                int start = formatted.length();
                formatted.append(path);
                formatted.setSpan(new ForegroundColorSpan(pathColor),
                    start, formatted.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            return formatted;
        } catch (RuntimeException ignored) {
            SpannableString hint = new SpannableString(placeholder);
            hint.setSpan(new ForegroundColorSpan(pathColor), 0, hint.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            return hint;
        }
    }

    private void returnFromTools() {
        showScreen(toolsOpenedFromBrowser ? 2 : 1);
    }

    private void showContentRecovery() {
        clearTransientPermissionConsent();
        exitReaderMode();
        finishPageProgress();
        currentPageReaderable = false;
        detectedPageLanguage = null;
        readerCheckId++;
        failedPageUrl = geckoEngine == null ? null : geckoEngine.getRecoveryUri();
        if (vazio != null) vazio.setVisibility(View.GONE);
        if (pageErrorView != null) {
            TextView message = pageErrorView.findViewWithTag("page_error_message");
            if (message != null) message.setText("A página foi interrompida pelo sistema ou pelo motor de navegação. Toque em Tentar novamente para reabri-la.");
            pageErrorView.setVisibility(View.VISIBLE);
            pageErrorView.bringToFront();
        }
        updateTopBar();
    }

    private void setupPageErrorView() {
        LinearLayout error = new LinearLayout(this);
        error.setOrientation(LinearLayout.VERTICAL);
        error.setGravity(Gravity.CENTER);
        error.setPadding(dp(24), dp(24), dp(24), dp(24));
        error.setBackgroundColor(themeColor(com.google.android.material.R.attr.colorSurface, R.color.snav_surface));
        TextView message = new TextView(this);
        message.setTag("page_error_message");
        message.setText("Não foi possível carregar a página. Verifique a conexão e tente novamente.");
        message.setGravity(Gravity.CENTER);
        message.setTextColor(themeColor(com.google.android.material.R.attr.colorOnSurface, R.color.snav_on_surface));
        message.setTextSize(16);
        error.addView(message);
        MaterialButton retry = new MaterialButton(this);
        retry.setText("Tentar novamente");
        retry.setAllCaps(false);
        retry.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                pageErrorView.setVisibility(View.GONE);
                if (failedPageUrl != null) loadUrlWithPrivacyHeaders(failedPageUrl);
            }
        });
        error.addView(retry);
        error.setVisibility(View.GONE);
        browserContentContainer.addView(error, new FrameLayout.LayoutParams(-1, -1));
        pageErrorView = error;
    }

    private static final class HomeShortcutItem {
        final BrowserLibraryStore.Entry entry;
        final boolean pinned;

        HomeShortcutItem(BrowserLibraryStore.Entry entry, boolean pinned) {
            this.entry = entry;
            this.pinned = pinned;
        }
    }

    private void refreshHomeShortcuts() {
        if (homeShortcuts == null || browserLibraryStore == null) return;
        homeShortcuts.removeAllViews();
        View card = (View) homeShortcuts.getParent();
        boolean visible = !isPrivateTab() && Dados.getBoolean("home_shortcuts_visible", true);
        if (!visible) {
            card.setVisibility(View.GONE);
            return;
        }
        boolean showPinned = Dados.getBoolean("home_show_pinned", true);
        boolean showRecent = Dados.getBoolean("home_show_recent", true);
        if (!showPinned && !showRecent) {
            card.setVisibility(View.GONE);
            return;
        }

        List<BrowserLibraryStore.Entry> pinned = browserLibraryStore.getPinned();
        List<BrowserLibraryStore.Entry> recent = browserLibraryStore.getHistory();
        ArrayList<HomeShortcutItem> items = new ArrayList<>();
        HashSet<String> seenUrls = new HashSet<>();
        if (showPinned) {
            for (BrowserLibraryStore.Entry entry : pinned) {
                items.add(new HomeShortcutItem(entry, true));
                seenUrls.add(entry.url);
            }
        }
        if (showRecent) {
            for (BrowserLibraryStore.Entry entry : recent) {
                if (seenUrls.add(entry.url)) {
                    items.add(new HomeShortcutItem(entry, false));
                    if (items.size() >= 12) break;
                }
            }
        }

        int surfaceColor = themeColor(com.google.android.material.R.attr.colorSurface, R.color.snav_surface);
        int onSurfaceColor = themeColor(com.google.android.material.R.attr.colorOnSurface, R.color.snav_on_surface);
        int onSurfaceVariantColor = themeColor(com.google.android.material.R.attr.colorOnSurfaceVariant, R.color.snav_on_surface_variant);
        int outlineVariantColor = themeColor(com.google.android.material.R.attr.colorOutlineVariant, R.color.snav_outline);
        int primaryColor = themeColor(androidx.appcompat.R.attr.colorPrimary, R.color.snav_primary);
        int primaryContainerColor = themeColor(com.google.android.material.R.attr.colorPrimaryContainer, R.color.snav_switch_primary_container);
        int rippleColor = themeColor(android.R.attr.colorControlHighlight, R.color.colorControlHighlight);
        int tileSurfaceColor = com.google.android.material.color.MaterialColors.layer(surfaceColor, onSurfaceColor, 0.05f);

        if (!items.isEmpty()) {
            LinearLayout headerRow = new LinearLayout(this);
            headerRow.setOrientation(LinearLayout.HORIZONTAL);
            headerRow.setGravity(Gravity.CENTER_VERTICAL);
            headerRow.setPadding(dp(6), 0, 0, dp(4));

            TextView heading = new TextView(this);
            heading.setText("Atalhos");
            heading.setTextSize(13);
            heading.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            heading.setTextColor(onSurfaceVariantColor);
            headerRow.addView(heading, new LinearLayout.LayoutParams(0, -2, 1f));

            ImageButton optionsButton = createTabsIconButton(
                R.drawable.ms_more_horiz, "Opções de atalhos", onSurfaceVariantColor, rippleColor);
            optionsButton.setPadding(dp(14), dp(14), dp(14), dp(14));
            optionsButton.setOnClickListener(v -> showShortcutMenu(null, false));
            headerRow.addView(optionsButton, new LinearLayout.LayoutParams(dp(48), dp(48)));
            homeShortcuts.addView(headerRow, new LinearLayout.LayoutParams(-1, -2));

            final int collapsedLimit = 8;
            boolean canExpand = items.size() > collapsedLimit;
            if (!canExpand) homeShortcutsExpanded = false;
            int displayCount = (canExpand && homeShortcutsExpanded)
                ? items.size() : Math.min(items.size(), collapsedLimit);
            int rowCount = (displayCount + 3) / 4;

            for (int r = 0; r < rowCount; r++) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
                if (r > 0) rowParams.topMargin = dp(6);
                homeShortcuts.addView(row, rowParams);

                for (int c = 0; c < 4; c++) {
                    int index = r * 4 + c;
                    if (index >= displayCount) {
                        row.addView(new Space(this), new LinearLayout.LayoutParams(0, 1, 1f));
                        continue;
                    }
                    addHomeShortcutTile(row, items.get(index), surfaceColor, tileSurfaceColor,
                        onSurfaceColor, onSurfaceVariantColor, outlineVariantColor,
                        primaryColor, primaryContainerColor, rippleColor);
                }
            }

            if (canExpand) {
                MaterialButton expandButton = new MaterialButton(
                    this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
                expandButton.setTag("shortcuts_expand_toggle");
                expandButton.setStrokeWidth(0);
                expandButton.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.TRANSPARENT));
                expandButton.setAllCaps(false);
                expandButton.setMinHeight(dp(48));
                expandButton.setCornerRadius(dp(24));
                expandButton.setTextSize(13);
                expandButton.setTextColor(primaryColor);
                expandButton.setIconResource(homeShortcutsExpanded ? R.drawable.ms_expand_less : R.drawable.ms_expand_more);
                expandButton.setIconSize(dp(18));
                expandButton.setIconPadding(dp(6));
                expandButton.setIconTint(android.content.res.ColorStateList.valueOf(primaryColor));
                expandButton.setText(homeShortcutsExpanded ? "Mostrar menos" : "Mostrar tudo");
                expandButton.setOnClickListener(v -> {
                    homeShortcutsExpanded = !homeShortcutsExpanded;
                    refreshHomeShortcuts();
                });
                LinearLayout.LayoutParams expandParams = new LinearLayout.LayoutParams(-2, -2);
                expandParams.gravity = Gravity.CENTER_HORIZONTAL;
                expandParams.topMargin = dp(4);
                homeShortcuts.addView(expandButton, expandParams);
            }
        } else if (showPinned) {
            LinearLayout emptyRow = new LinearLayout(this);
            emptyRow.setOrientation(LinearLayout.HORIZONTAL);
            emptyRow.setGravity(Gravity.CENTER_VERTICAL);
            emptyRow.setPadding(dp(8), dp(4), dp(4), dp(4));

            ImageView pinHintIcon = new ImageView(this);
            pinHintIcon.setImageResource(R.drawable.ms_keep);
            pinHintIcon.setImageTintList(android.content.res.ColorStateList.valueOf(onSurfaceVariantColor));
            pinHintIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            emptyRow.addView(pinHintIcon, new LinearLayout.LayoutParams(dp(20), dp(20)));

            TextView hint = new TextView(this);
            hint.setText("Fixe até 4 páginas favoritas para acesso rápido");
            hint.setTextColor(onSurfaceVariantColor);
            hint.setTextSize(13);
            LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(0, -2, 1f);
            hintParams.setMarginStart(dp(10));
            hintParams.setMarginEnd(dp(8));
            emptyRow.addView(hint, hintParams);

            MaterialButton addSiteButton = new MaterialButton(
                this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
            addSiteButton.setStrokeWidth(0);
            addSiteButton.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.TRANSPARENT));
            addSiteButton.setText("Adicionar");
            addSiteButton.setAllCaps(false);
            addSiteButton.setMinHeight(dp(48));
            addSiteButton.setTextSize(13);
            addSiteButton.setTextColor(primaryColor);
            addSiteButton.setOnClickListener(v -> showShortcutEditor(null));
            emptyRow.addView(addSiteButton, new LinearLayout.LayoutParams(-2, -2));

            homeShortcuts.addView(emptyRow, new LinearLayout.LayoutParams(-1, -2));
        }

        card.setVisibility(homeShortcuts.getChildCount() == 0 ? View.GONE : View.VISIBLE);
    }

    private void addHomeShortcutTile(LinearLayout row, final HomeShortcutItem shortcut,
            int surfaceColor, int tileSurfaceColor, int onSurfaceColor, int onSurfaceVariantColor,
            int outlineVariantColor, int primaryColor, int primaryContainerColor, int rippleColor) {
        final BrowserLibraryStore.Entry entry = shortcut.entry;
        String name = entry.title == null || entry.title.trim().isEmpty() || entry.title.equals(entry.url)
            ? domainForAddressBar(entry.url) : entry.title;

        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        item.setPadding(dp(4), dp(6), dp(4), dp(6));
        item.setMinimumHeight(dp(48));

        GradientDrawable rippleMask = new GradientDrawable();
        rippleMask.setShape(GradientDrawable.RECTANGLE);
        rippleMask.setCornerRadius(dp(14));
        rippleMask.setColor(Color.WHITE);
        item.setBackground(new RippleDrawable(
            android.content.res.ColorStateList.valueOf(rippleColor), null, rippleMask));

        FrameLayout iconContainer = new FrameLayout(this);
        FrameLayout tileBox = new FrameLayout(this);
        GradientDrawable tileBg = new GradientDrawable();
        tileBg.setShape(GradientDrawable.RECTANGLE);
        tileBg.setCornerRadius(dp(14));
        tileBg.setColor(tileSurfaceColor);
        tileBg.setStroke(dp(1), androidx.core.graphics.ColorUtils.setAlphaComponent(outlineVariantColor, 150));
        tileBox.setBackground(tileBg);

        ImageView image = new ImageView(this);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        image.setImageResource(R.drawable.ms_language);
        image.setImageTintList(android.content.res.ColorStateList.valueOf(onSurfaceVariantColor));
        tileBox.addView(image, new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER));
        iconContainer.addView(tileBox, new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.CENTER));

        if (shortcut.pinned) {
            FrameLayout pinBadge = new FrameLayout(this);
            pinBadge.setTag("pinned_badge");
            GradientDrawable pinBg = new GradientDrawable();
            pinBg.setShape(GradientDrawable.OVAL);
            pinBg.setColor(primaryContainerColor);
            pinBg.setStroke(dp(1), surfaceColor);
            pinBadge.setBackground(pinBg);

            ImageView pinIcon = new ImageView(this);
            pinIcon.setImageResource(R.drawable.ms_keep);
            pinIcon.setImageTintList(android.content.res.ColorStateList.valueOf(primaryColor));
            pinIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            pinBadge.addView(pinIcon, new FrameLayout.LayoutParams(dp(11), dp(11), Gravity.CENTER));
            iconContainer.addView(pinBadge, new FrameLayout.LayoutParams(dp(18), dp(18), Gravity.TOP | Gravity.END));
        }

        item.addView(iconContainer, new LinearLayout.LayoutParams(dp(52), dp(52)));
        bindFavicon(image, entry.url);

        TextView label = new TextView(this);
        label.setText(name);
        label.setTextSize(12);
        label.setTextColor(onSurfaceColor);
        label.setGravity(Gravity.CENTER);
        label.setMaxLines(1);
        label.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(-1, -2);
        labelParams.topMargin = dp(4);
        item.addView(label, labelParams);

        item.setContentDescription("Abrir " + name
            + (shortcut.pinned ? ", página fixada" : "")
            + ". Toque e segure para ver opções");

        View.OnClickListener open = view -> {
            if (readerMode) exitReaderMode();
            loadUrlWithPrivacyHeaders(entry.url);
            vazio.setVisibility(View.GONE);
            showScreen(2);
            edittext1.clearFocus();
            android.view.inputmethod.InputMethodManager keyboard =
                (android.view.inputmethod.InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (keyboard != null) keyboard.hideSoftInputFromWindow(edittext1.getWindowToken(), 0);
        };
        View.OnLongClickListener manage = view -> {
            showShortcutMenu(entry, shortcut.pinned);
            return true;
        };
        item.setOnClickListener(open);
        item.setOnLongClickListener(manage);
        row.addView(item, new LinearLayout.LayoutParams(0, -2, 1f));
    }

    private void showShortcutMenu(final BrowserLibraryStore.Entry entry, final boolean pinned) {
        final BottomSheetDialog sheet = trackPrivateDialog(SnavSnackbar.track(new BottomSheetDialog(this)));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(22), dp(8), dp(22), dp(24));
        root.addView(new BottomSheetDragHandleView(this), new LinearLayout.LayoutParams(-1, dp(42)));
        addMenuSheetRow(root, R.drawable.ms_add_box, "Adicionar site", true, new Runnable() {
            @Override public void run() { sheet.dismiss(); showShortcutEditor(null); }
        });
        if (entry != null) {
            addMenuSheetRow(root, R.drawable.ms_tab_duplicate, "Abrir em nova aba", true, new Runnable() {
                @Override public void run() { sheet.dismiss(); createBrowserTab(entry.url); }
            });
            addMenuSheetRow(root, R.drawable.ms_download, "Baixar link", true, new Runnable() {
                @Override public void run() { sheet.dismiss(); downloadShortcut(entry.url); }
            });
            if (pinned) {
                addMenuSheetRow(root, R.drawable.ms_edit_square, "Editar página fixada", true, new Runnable() {
                    @Override public void run() { sheet.dismiss(); showShortcutEditor(entry); }
                });
                addMenuSheetRow(root, R.drawable.ms_keep_off, "Desafixar página", true, new Runnable() {
                    @Override public void run() {
                        sheet.dismiss();
                        if (browserLibraryStore.unpin(entry.url)) {
                            refreshHomeShortcuts();
                            showFeedback("Página desafixada", "Desfazer", () -> {
                                boolean restored = browserLibraryStore.pin(entry.title, entry.url);
                                refreshHomeShortcuts();
                                if (!restored) showFeedback("Não foi possível restaurar a página fixada", null, null);
                            });
                        }
                    }
                });
            } else {
                addMenuSheetRow(root, R.drawable.ms_keep, "Fixar página", true, new Runnable() {
                    @Override public void run() {
                        sheet.dismiss();
                        boolean saved = browserLibraryStore.pin(entry.title, entry.url);
                        showFeedback(saved ? "Página fixada" : "Fixe até 4 páginas", null, null);
                        refreshHomeShortcuts();
                    }
                });
                addMenuSheetRow(root, R.drawable.ms_delete, "Remover dos recentes", true, new Runnable() {
                    @Override public void run() {
                        sheet.dismiss(); browserLibraryStore.removeHistory(entry.url); refreshHomeShortcuts();
                        showFeedback("Página removida dos recentes", com.google.android.material.snackbar.Snackbar.LENGTH_SHORT);
                    }
                });
            }
        }
        View divider = new View(this);
        divider.setBackgroundColor(themeColor(com.google.android.material.R.attr.colorOutlineVariant, R.color.snav_outline));
        LinearLayout.LayoutParams dividerParams = new LinearLayout.LayoutParams(-1, dp(1));
        dividerParams.topMargin = dp(8); dividerParams.bottomMargin = dp(8);
        root.addView(divider, dividerParams);
        addShortcutVisibilitySwitch(root, "Mostrar recentes", "home_show_recent");
        addShortcutVisibilitySwitch(root, "Mostrar fixados", "home_show_pinned");
        final boolean visible = Dados.getBoolean("home_shortcuts_visible", true);
        addMenuSheetRow(root, visible ? R.drawable.ms_visibility_off : R.drawable.ms_visibility,
            visible ? "Ocultar atalhos" : "Mostrar atalhos", true, new Runnable() {
                @Override public void run() {
                    Dados.edit().putBoolean("home_shortcuts_visible", !visible).apply();
                    sheet.dismiss(); refreshHomeShortcuts();
                }
            });
        ScrollView scroll = new ScrollView(this);
        scroll.addView(root, new ScrollView.LayoutParams(-1, -2));
        sheet.setContentView(scroll); sheet.show();
        sheet.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        sheet.getBehavior().setSkipCollapsed(true);
    }

    private void addShortcutVisibilitySwitch(LinearLayout parent, String label, final String key) {
        MaterialSwitch toggle = new MaterialSwitch(this);
        toggle.setText(label);
        toggle.setTextColor(themeColor(com.google.android.material.R.attr.colorOnSurface, R.color.snav_on_surface));
        toggle.setTextSize(14);
        toggle.setPadding(dp(12), 0, dp(12), 0);
        toggle.setChecked(Dados.getBoolean(key, true));
        toggle.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton button, boolean checked) {
                Dados.edit().putBoolean(key, checked).apply();
                refreshHomeShortcuts();
            }
        });
        parent.addView(toggle, new LinearLayout.LayoutParams(-1, dp(56)));
    }

    private void showShortcutEditor(final BrowserLibraryStore.Entry entry) {
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(24), dp(8), dp(24), 0);
        final TextInputLayout nameLayout = new TextInputLayout(this);
        nameLayout.setHint("Nome");
        final EditText name = new EditText(this);
        name.setSingleLine(true);
        name.setFilters(new android.text.InputFilter[] { new android.text.InputFilter.LengthFilter(512) });
        if (entry != null) name.setText(entry.title);
        nameLayout.addView(name, new LinearLayout.LayoutParams(-1, -2));
        content.addView(nameLayout, new LinearLayout.LayoutParams(-1, -2));
        final TextInputLayout urlLayout = new TextInputLayout(this);
        urlLayout.setHint("Endereço HTTPS");
        final EditText url = new EditText(this);
        url.setSingleLine(true);
        url.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        url.setFilters(new android.text.InputFilter[] { new android.text.InputFilter.LengthFilter(8192) });
        if (entry != null) url.setText(entry.url);
        urlLayout.addView(url, new LinearLayout.LayoutParams(-1, -2));
        content.addView(urlLayout, new LinearLayout.LayoutParams(-1, -2));
        final androidx.appcompat.app.AlertDialog dialog = SnavSnackbar.dialogBuilder(this)
            .setTitle(entry == null ? "Adicionar site" : "Editar página fixada")
            .setView(content).setNegativeButton("Cancelar", null).setPositiveButton("Salvar", null).create();
        dialog.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override public void onShow(DialogInterface ignored) {
                dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View view) {
                        String value = url.getText().toString().trim();
                        if (!value.contains("://") && isDomainOrIp(value)) value = "https://" + value;
                        if (value.matches(".*\\s+.*") || !isSecureOrigin(value)) {
                            urlLayout.setError("Insira um endereço HTTPS válido"); return;
                        }
                        urlLayout.setError(null);
                        boolean saved = entry == null ? browserLibraryStore.pin(name.getText().toString(), value)
                            : browserLibraryStore.updatePinned(entry.url, name.getText().toString(), value);
                        if (!saved) {
                            urlLayout.setError(entry == null ? "Limite de 4 páginas ou endereço inválido" : "Endereço inválido ou já fixado");
                            return;
                        }
                        Dados.edit().putBoolean("home_shortcuts_visible", true).putBoolean("home_show_pinned", true).apply();
                        dialog.dismiss(); refreshHomeShortcuts();
                        showFeedback(entry == null ? "Página fixada" : "Página atualizada", com.google.android.material.snackbar.Snackbar.LENGTH_SHORT);
                    }
                });
            }
        });
        dialog.show();
    }

    private void dismissWebContextMenu() {
        if (webContextMenu != null) webContextMenu.dismiss();
        webContextMenu = null;
    }

    private java.util.function.BooleanSupplier contextValidity(GeckoSession source) {
        final long epoch = permissionDocumentEpoch;
        final String document = geckoEngine == null ? null : geckoEngine.getCurrentUri();
        return () -> !isFinishing() && !isDestroyed() && activityResumed && geckoEngine != null
            && geckoEngine.ownsSession(source) && geckoEngine.getSession() == source
            && epoch == permissionDocumentEpoch && java.util.Objects.equals(document, geckoEngine.getCurrentUri())
            && hasPageForActions();
    }

    private void showWebContextMenu(int x, int y, GeckoSession.ContentDelegate.ContextElement element) {
        if (element == null || geckoEngine == null || !hasPageForActions() || !activityResumed || activePanel != null) return;
        dismissWebContextMenu();
        final GeckoSession source = geckoEngine.getSession();
        final boolean privateMode = source.getSettings().getUsePrivateMode();
        final java.util.function.BooleanSupplier valid = contextValidity(source);
        final List<WebContextActions.Action> actions = WebContextActions.forElement(element);
        if (actions.isEmpty()) {
            showFeedback("Conteúdo indisponível. Links e imagens precisam de um endereço HTTPS acessível. Para texto, mantenha pressionada uma palavra.", com.google.android.material.snackbar.Snackbar.LENGTH_LONG);
            return;
        }
        String[] labels = new String[actions.size()];
        for (int i = 0; i < labels.length; i++) labels[i] = actions.get(i).label;
        boolean image = element.type == GeckoSession.ContentDelegate.ContextElement.TYPE_IMAGE;
        String title = image ? (element.linkUri == null ? "Imagem" : "Link e imagem") : "Link";
        androidx.appcompat.app.AlertDialog dialog = SnavSnackbar.dialogBuilder(this)
            .setTitle(title).setItems(labels, (window, index) -> {
                if (!valid.getAsBoolean()) { showFeedback("A página mudou. Abra o menu novamente.", null, null); return; }
                WebContextActions.Action action = actions.get(index);
                switch (action.kind) {
                    case OPEN_LINK: createBrowserTab(action.value, privateMode); break;
                    case OPEN_PRIVATE: createBrowserTab(action.value, true); break;
                    case COPY_LINK: copyContextText("Endereço", action.value); break;
                    case SHARE_LINK: shareContextAddress(action.value); break;
                    case VIEW_IMAGE: createBrowserTab(action.value, privateMode); break;
                    case DOWNLOAD_IMAGE: downloadShortcut(action.value, privateMode, valid); break;
                    case COPY_IMAGE: exportContextImage(action.value, true, privateMode, valid); break;
                    case SHARE_IMAGE: exportContextImage(action.value, false, privateMode, valid); break;
                    case COPY_TEXT: copyContextText("Texto", action.value); break;
                    case SHARE_TEXT: shareContextAddress(action.value); break;
                }
            }).setNegativeButton("Fechar", null).create();
        webContextMenu = dialog;
        dialog.setOnDismissListener(ignored -> { if (webContextMenu == dialog) webContextMenu = null; });
        dialog.show();
        if (image && !WebContextActions.secure(element.srcUri))
            showFeedback("A imagem usa um endereço local ou não suportado; suas ações não estão disponíveis.", com.google.android.material.snackbar.Snackbar.LENGTH_LONG);
    }

    private void copyContextAddress(String value) { copyContextText("Endereço", value); }

    private void copyContextText(String label, String value) {
        try {
            ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (clipboard == null) throw new IllegalStateException("Área de transferência indisponível");
            clipboard.setPrimaryClip(ClipData.newPlainText(label, value));
            showFeedback(label + " copiado", null, null);
        } catch (RuntimeException error) { showFeedback("Não foi possível copiar", null, null); }
    }

    private void shareContextAddress(String value) {
        Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, value);
        try { startActivity(Intent.createChooser(send, "Compartilhar")); }
        catch (RuntimeException error) { showFeedback("Não foi possível compartilhar o conteúdo com outro aplicativo", null, null); }
    }

    private static int contextFetchFlags(boolean privateMode) {
        return GeckoWebExecutor.FETCH_FLAGS_NO_REDIRECTS | (privateMode ? GeckoWebExecutor.FETCH_FLAGS_PRIVATE : 0);
    }

    private void exportContextImage(String url, boolean copy, boolean privateMode, java.util.function.BooleanSupplier valid) {
        if (!WebContextActions.secure(url) || !valid.getAsBoolean()) return;
        if (contextImageBusy) { showFeedback("Aguarde a imagem em andamento", null, null); return; }
        contextImageBusy = true;
        showFeedback("Obtendo imagem…", null, null);
        try {
            WebRequest.Builder request = new WebRequest.Builder(url);
            if (Dados.getBoolean("do_not_track", false)) request.header("DNT", "1");
            new GeckoWebExecutor(GeckoEngineController.getRuntime()).fetch(request.build(), contextFetchFlags(privateMode)).accept(response -> {
                if (!valid.getAsBoolean()) { contextImageBusy = false; closeResponseBody(response); return; }
                String type = responseHeader(response, "Content-Type");
                final String mime = type == null ? "" : type.split(";")[0].trim().toLowerCase(Locale.ROOT);
                if (response == null || response.body == null || !response.isSecure || !WebContextActions.secure(response.uri)
                    || response.statusCode < 200 || response.statusCode >= 300 || !mime.startsWith("image/")) {
                    contextImageBusy = false; closeResponseBody(response);
                    showFeedback("Imagem indisponível: resposta inválida, acesso negado ou redirecionamento não suportado.", com.google.android.material.snackbar.Snackbar.LENGTH_LONG); return;
                }
                response.setReadTimeoutMillis(30000);
                if (privateMode) privateDownloadResponses.add(response);
                try {
                    downloadExecutor.execute(() -> {
                        File file = null;
                        try { file = ContextImageStore.stage(getCacheDir(), response.body, mime, privateMode); }
                        catch (IOException | RuntimeException ignored) { closeResponseBody(response); }
                        privateDownloadResponses.remove(response);
                        final File ready = file;
                        runOnUiThread(() -> {
                            contextImageBusy = false;
                            if (!valid.getAsBoolean()) { if (ready != null) ready.delete(); return; }
                            if (ready == null) { showFeedback("Não foi possível obter a imagem. Verifique o acesso e o espaço disponível (limite de 20 MB).", com.google.android.material.snackbar.Snackbar.LENGTH_LONG); return; }
                            deliverContextImage(ready, mime, copy, privateMode);
                        });
                    });
                } catch (java.util.concurrent.RejectedExecutionException error) { contextImageBusy = false; closeResponseBody(response); }
            }, error -> {
                contextImageBusy = false;
                if (valid.getAsBoolean()) showFeedback("Não foi possível acessar a imagem", null, null);
            });
        } catch (RuntimeException error) { contextImageBusy = false; showFeedback("Não foi possível acessar a imagem", null, null); }
    }

    /** Called on the UI thread only after the request's source document was revalidated. */
    private void deliverContextImage(File ready, String mime, boolean copy, boolean privateMode) {
        if (isFinishing() || isDestroyed()) { ready.delete(); return; }
        try {
            Uri content = androidx.core.content.FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", ready);
            if (copy) {
                ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                if (clipboard == null) throw new IllegalStateException("Área de transferência indisponível");
                clipboard.setPrimaryClip(ClipData.newUri(getContentResolver(), "Imagem", content));
                showFeedback("Imagem copiada", null, null);
            } else {
                Intent send = new Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, content)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                send.setClipData(ClipData.newRawUri("Imagem", content));
                startActivity(Intent.createChooser(send, "Compartilhar imagem"));
            }
            if (privateMode) privateImageExports.add(ready);
        } catch (RuntimeException error) { ready.delete(); showFeedback("Não foi possível copiar ou compartilhar a imagem", null, null); }
    }

    private void installSelectionActions(GeckoSession targetSession) {
        if (targetSession == null) return;
        targetSession.setSelectionActionDelegate(new org.mozilla.geckoview.BasicSelectionActionDelegate(this) {
            private static final int SEARCH = 0x534e41;
            private static final int SHARE_TEXT = 0x534e42;
            private java.util.function.BooleanSupplier selectionValid = () -> false;
            @Override public void onShowActionRequest(GeckoSession session, GeckoSession.SelectionActionDelegate.Selection selection) {
                if (geckoEngine == null || session != geckoEngine.getSession() || !activityResumed || activePanel != null) return;
                selectionValid = contextValidity(session);
                // External process-text actions are not governed by Gecko's password guard.
                enableExternalActions((selection.flags & GeckoSession.SelectionActionDelegate.FLAG_IS_PASSWORD) == 0);
                super.onShowActionRequest(session, selection);
            }
            @Override public boolean onPrepareActionMode(android.view.ActionMode mode, android.view.Menu menu) {
                boolean changed = super.onPrepareActionMode(mode, menu);
                boolean canSearch = mSelection != null && !mSelection.text.trim().isEmpty()
                    && mSelection.availableActions.contains(GeckoSession.SelectionActionDelegate.ACTION_COPY)
                    && (mSelection.flags & GeckoSession.SelectionActionDelegate.FLAG_IS_PASSWORD) == 0;
                if (canSearch && menu.findItem(SHARE_TEXT) == null) { menu.add(0, SHARE_TEXT, 999, "Compartilhar texto"); changed = true; }
                if (!canSearch && menu.findItem(SHARE_TEXT) != null) { menu.removeItem(SHARE_TEXT); changed = true; }
                if (canSearch && menu.findItem(SEARCH) == null) { menu.add(0, SEARCH, 1000, "Pesquisar"); changed = true; }
                if (!canSearch && menu.findItem(SEARCH) != null) { menu.removeItem(SEARCH); changed = true; }
                return changed;
            }
            @Override public boolean onActionItemClicked(android.view.ActionMode mode, android.view.MenuItem item) {
                if (!selectionValid.getAsBoolean()) { mode.finish(); return true; }
                if (item.getItemId() == SHARE_TEXT) {
                    if (mSelection != null && mSelection.availableActions.contains(GeckoSession.SelectionActionDelegate.ACTION_COPY)
                        && (mSelection.flags & GeckoSession.SelectionActionDelegate.FLAG_IS_PASSWORD) == 0) {
                        String text = mSelection.text;
                        mode.finish();
                        shareContextAddress(text);
                    }
                    return true;
                }
                if (item.getItemId() == SEARCH) {
                    if (mSelection != null && mSelection.availableActions.contains(GeckoSession.SelectionActionDelegate.ACTION_COPY)
                        && (mSelection.flags & GeckoSession.SelectionActionDelegate.FLAG_IS_PASSWORD) == 0) {
                        String query = mSelection.text;
                        mode.finish();
                        loadUrlWithPrivacyHeaders(buildSearchUrl(query));
                    }
                    return true;
                }
                return super.onActionItemClicked(mode, item);
            }
        });
    }

    private void configureTabSessionDelegates(final GeckoSession targetSession) {
        if (targetSession == null) return;
        if (geckoPrompts != null) {
            geckoPrompts.attachSession(targetSession);
        }
        if (extensionManager != null) {
            extensionManager.attachToSession(targetSession);
        }
        installGeckoPermissionDelegate(targetSession);
        installSelectionActions(targetSession);
        targetSession.setTranslationsSessionDelegate(
            new TranslationsController.SessionTranslation.Delegate() {
                @Override public void onTranslationStateChange(
                    GeckoSession session,
                    TranslationsController.SessionTranslation.TranslationState state
                ) {
                    final long epoch = translationDocumentEpoch;
                    runOnUiThread(() -> {
                        if (epoch != translationDocumentEpoch || isFinishing() || isDestroyed() || geckoEngine == null || !geckoEngine.ownsSession(session)) return;
                        String lang = state == null || state.detectedLanguages == null ? null : state.detectedLanguages.docLangTag;
                        geckoEngine.setDetectedLanguage(session, lang);
                        if (session == geckoEngine.getSession()) detectedPageLanguage = lang;
                        if (translationOffers != null) translationOffers.stateChanged(session, geckoEngine.getCurrentUri(session), state);
                    });
                }
                @Override public void onOfferTranslate(GeckoSession session) { offerTranslation(session); }
                @Override public void onExpectedTranslate(GeckoSession session) { offerTranslation(session); }
            });
    }

    private void offerTranslation(GeckoSession source) {
        final long epoch = translationDocumentEpoch;
        runOnUiThread(() -> {
            if (epoch == translationDocumentEpoch && !isFinishing() && !isDestroyed() && geckoEngine != null && geckoEngine.ownsSession(source)
                && translationOffers != null) translationOffers.offered(source, geckoEngine.getCurrentUri(source));
        });
    }

    private void disposeTabSessionDelegates(GeckoSession targetSession) {
        if (targetSession == null) return;
        if (translationOffers != null) translationOffers.detach(targetSession);
        if (geckoPrompts != null) geckoPrompts.detachSession(targetSession);
        if (extensionManager != null) extensionManager.detachSession(targetSession);
        targetSession.setPermissionDelegate(null);
        targetSession.setSelectionActionDelegate(null);
        targetSession.setTranslationsSessionDelegate(null);
    }

    private void downloadShortcut(final String url) {
        downloadShortcut(url, isPrivateTab(), () -> !isFinishing() && !isDestroyed());
    }

    private void downloadShortcut(final String url, final boolean privateMode, final java.util.function.BooleanSupplier valid) {
        if (!WebContextActions.secure(url) || !valid.getAsBoolean()) return;
        showSnavDecisionSheet("Baixar link?", "O site receberá uma solicitação para baixar este endereço." + (privateMode ? " O arquivo salvo ficará fora da aba privada, na pasta Downloads." : ""),
            "Continuar", "Cancelar", new Runnable() {
                @Override public void run() {
                    if (!valid.getAsBoolean()) return;
                    showFeedback("Solicitando arquivo…", null, null);
                    try {
                        WebRequest.Builder builder = new WebRequest.Builder(url);
                        if (Dados.getBoolean("do_not_track", false)) builder.header("DNT", "1");
                        new GeckoWebExecutor(GeckoEngineController.getRuntime())
                            .fetch(builder.build(), contextFetchFlags(privateMode)).accept(
                                new GeckoResult.Consumer<WebResponse>() {
                                    @Override public void accept(WebResponse response) {
                                        if (!valid.getAsBoolean()) { closeResponseBody(response); return; }
                                        handleGeckoDownload(response, privateMode);
                                    }
                                }, new GeckoResult.Consumer<Throwable>() {
                                    @Override public void accept(Throwable error) {
                                        if (!isFinishing() && !isDestroyed())
                                            showFeedback("Não foi possível baixar o link", com.google.android.material.snackbar.Snackbar.LENGTH_LONG);
                                    }
                                });
                    } catch (IllegalArgumentException | IllegalStateException error) {
                        showFeedback("Não foi possível baixar o link", com.google.android.material.snackbar.Snackbar.LENGTH_LONG);
                    }
                }
            }, null);
    }

    // Request only the visited origin's conventional icon, without cookies or redirects.
    // A Material symbol remains visible when a site has no decodable icon.
    private void bindFavicon(final ImageView image, String pageUrl) {
        for (BrowserTab tab : browserTabs) if (tab.privateMode && java.util.Objects.equals(tab.url, pageUrl)) return;
        if (!isSecureOrigin(pageUrl)) return;
        Uri page = Uri.parse(pageUrl);
        final String iconUrl = new Uri.Builder().scheme("https").encodedAuthority(page.getEncodedAuthority()).path("/favicon.ico").build().toString();
        image.setTag(iconUrl);
        Bitmap cached = faviconCache.get(iconUrl);
        if (cached != null) { image.setImageTintList(null); image.setImageBitmap(cached); return; }
        if (faviconRequests.contains(iconUrl) || faviconAttempted.contains(iconUrl) || faviconExecutor.isShutdown()) return;
        faviconRequests.add(iconUrl);
        faviconExecutor.execute(new Runnable() {
            @Override public void run() {
                Bitmap result = null;
                java.net.HttpURLConnection connection = null;
                try {
                    connection = (java.net.HttpURLConnection) new java.net.URL(iconUrl).openConnection();
                    connection.setInstanceFollowRedirects(false);
                    connection.setConnectTimeout(3000);
                    connection.setReadTimeout(3000);
                    connection.setUseCaches(false);
                    connection.setRequestProperty("Cookie", "");
                    if (Dados.getBoolean("do_not_track", false)) connection.setRequestProperty("DNT", "1");
                    if (connection.getResponseCode() == 200 && connection.getContentLength() <= 262144) {
                        try (InputStream input = connection.getInputStream(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                            byte[] buffer = new byte[4096]; int count, total = 0;
                            while ((count = input.read(buffer)) != -1 && (total += count) <= 262144) output.write(buffer, 0, count);
                            if (total <= 262144) {
                                byte[] bytes = extractFaviconImage(output.toByteArray());
                                BitmapFactory.Options bounds = new BitmapFactory.Options(); bounds.inJustDecodeBounds = true;
                                BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
                                if (bounds.outWidth > 0 && bounds.outHeight > 0 && bounds.outWidth <= 1024 && bounds.outHeight <= 1024) {
                                    BitmapFactory.Options options = new BitmapFactory.Options();
                                    options.inSampleSize = Math.max(1, Math.max(bounds.outWidth, bounds.outHeight) / 64);
                                    result = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
                                }
                            }
                        }
                    }
                } catch (IOException | RuntimeException ignored) {
                } finally { if (connection != null) connection.disconnect(); }
                final Bitmap icon = result;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        faviconRequests.remove(iconUrl);
                        faviconAttempted.add(iconUrl);
                        if (isFinishing() || isDestroyed()) { if (icon != null) icon.recycle(); return; }
                        if (icon != null) {
                            faviconCache.put(iconUrl, icon);
                            if (iconUrl.equals(image.getTag())) {
                                image.setImageTintList(null);
                                image.setImageBitmap(icon);
                            }
                            for (java.util.Map.Entry<BrowserTab, TabCardViews> entry : visibleTabCards.entrySet()) {
                                entry.getValue().iconUrl = null;
                                updateTabCard(entry.getKey(), entry.getValue());
                            }
                            refreshHomeShortcuts();
                        }
                    }
                });
            }
        });
    }

    private byte[] extractFaviconImage(byte[] bytes) {
        // Android may not decode ICO containers; use an embedded PNG when present.
        if (bytes.length < 6 || bytes[0] != 0 || bytes[1] != 0 || bytes[2] != 1 || bytes[3] != 0) return bytes;
        int count = (bytes[4] & 255) | ((bytes[5] & 255) << 8);
        for (int i = 0; i < count && 6 + i * 16 + 16 <= bytes.length; i++) {
            int entry = 6 + i * 16;
            long size = littleEndianInt(bytes, entry + 8);
            long offset = littleEndianInt(bytes, entry + 12);
            if (size >= 8 && offset >= 0 && offset + size <= bytes.length
                && (bytes[(int) offset] & 255) == 0x89 && bytes[(int) offset + 1] == 'P'
                && bytes[(int) offset + 2] == 'N' && bytes[(int) offset + 3] == 'G') {
                return Arrays.copyOfRange(bytes, (int) offset, (int) (offset + size));
            }
        }
        return bytes;
    }

    private long littleEndianInt(byte[] data, int offset) {
        return (data[offset] & 255L) | ((data[offset + 1] & 255L) << 8)
            | ((data[offset + 2] & 255L) << 16) | ((data[offset + 3] & 255L) << 24);
    }

    private void restorePersistedBrowserTabs() {
        if (!browserTabs.isEmpty() || Dados == null) return;
        try {
            JSONArray saved = new JSONArray(Dados.getString("browser_tabs_v1", "[]"));
            for (int i = 0; i < saved.length() && browserTabs.size() < 12; i++) {
                JSONObject item = saved.optJSONObject(i);
                if (item == null || item.optBoolean("private_mode", false)) continue;
                String url = item.optString("url", "");
                if (!TabStateStore.restorableUrl(url)) continue;
                BrowserTab tab = new BrowserTab(item.optString("title", "Nova aba"),
                    url.isEmpty() ? null : url, null);
                tab.id = restoredTabId(item.optString("id"));
                tab.restorePending = true;
                tab.needsRestore = true;
                tab.desktopMode = item.optBoolean("desktop_mode", false);
                browserTabs.add(tab);
            }
            if (!browserTabs.isEmpty()) {
                activeBrowserTab = Math.max(0, Math.min(Dados.getInt("browser_active_tab_v1", 0), browserTabs.size() - 1));
                String selectedId = Dados.getString("browser_active_tab_id_v2", "");
                for (int i = 0; i < browserTabs.size(); i++) if (browserTabs.get(i).id.equals(selectedId)) activeBrowserTab = i;
            }
        } catch (JSONException error) {
            logDiagnostic("Não foi possível restaurar as abas salvas");
            browserTabs.clear();
        }
    }

    private void persistBrowserTabs() {
        if (Dados == null || browserTabs.isEmpty()) return;
        JSONArray saved = new JSONArray();
        int savedActive = 0;
        for (int i = 0; i < browserTabs.size(); i++) {
            BrowserTab tab = browserTabs.get(i);
            if (tab.privateMode) continue;
            if (i == activeBrowserTab) savedActive = saved.length();
            JSONObject item = new JSONObject();
            try {
                item.put("id", tab.id);
                item.put("title", tab.title == null ? "Nova aba" : tab.title);
                item.put("url", tab.url == null ? "" : tab.url);
                item.put("desktop_mode", tab.desktopMode);
                saved.put(item);
            } catch (JSONException ignored) {}
        }
        Dados.edit().putString("browser_tabs_v1", saved.toString())
            .putInt("browser_active_tab_v1", savedActive)
            .putString("browser_active_tab_id_v2", saved.length() == 0 ? "" : saved.optJSONObject(savedActive).optString("id")).apply();
        tabCheckpointHandler.removeCallbacks(tabCheckpoint);
        tabCheckpointHandler.postDelayed(tabCheckpoint, 400);
    }

    private String restoredTabId(String savedId) {
        try {
            String id = java.util.UUID.fromString(savedId).toString();
            for (BrowserTab tab : browserTabs) if (id.equals(tab.id)) return java.util.UUID.randomUUID().toString();
            return id;
        } catch (RuntimeException error) { return java.util.UUID.randomUUID().toString(); }
    }

    private void checkpointBrowserTabs() {
        if (geckoEngine == null) return;
        for (BrowserTab tab : browserTabs) {
            if (!tab.privateMode && geckoEngine.ownsSession(tab.geckoSession)) geckoEngine.flushSessionState(tab.geckoSession);
        }
        persistBrowserTabs();
        tabCheckpointHandler.removeCallbacks(tabCheckpoint);
        persistTabStatesNow();
    }

    private void persistTabStatesNow() {
        if (tabStateStore == null) return;
        ArrayList<TabStateStore.Entry> entries = new ArrayList<>();
        for (BrowserTab tab : browserTabs) {
            if (tab.privateMode) continue;
            GeckoSession.SessionState state = tab.state;
            if (!tab.restorePending && !tab.needsRestore && geckoEngine != null && geckoEngine.ownsSession(tab.geckoSession)) {
                GeckoSession.SessionState latest = geckoEngine.getSessionState(tab.geckoSession);
                if (latest != null) state = latest;
            }
            entries.add(new TabStateStore.Entry(tab.id, tab.url, state));
        }
        tabStateStore.save(entries);
    }

    private void restoreBrowserTabStates() {
        tabStateStore.load(states -> {
            if (isFinishing() || isDestroyed() || geckoEngine == null) return;
            for (BrowserTab tab : browserTabs) {
                if (tab.privateMode || !tab.restorePending) continue;
                TabStateStore.Entry entry = states.get(tab.id);
                if (entry != null && java.util.Objects.equals(tab.url, entry.url)) tab.state = entry.state;
                tab.restorePending = false;
                if (browserTabs.get(activeBrowserTab) == tab) {
                    loadRestoredBrowserTab(tab);
                    currentPageTitle = tab.title;
                    updateAddressBarDisplay(tab.url);
                    boolean page = tab.url != null && !tab.url.isEmpty() && !"about:blank".equals(tab.url);
                    vazio.setVisibility(page ? View.GONE : View.VISIBLE);
                    if (activePanel == null && !isSearchScreenVisible() && tela3.getVisibility() != View.VISIBLE)
                        showScreen(page ? 2 : 1);
                }
            }
        });
    }

    private void loadRestoredBrowserTab(BrowserTab tab) {
        if (tab.restorePending) return;
        tab.needsRestore = false;
        if (TabStateStore.matches(tab.state, tab.url)) geckoEngine.restoreState(tab.state, tab.url);
        else if (tab.url != null && tab.url.startsWith("https://")) loadUrlWithPrivacyHeaders(tab.url);
    }

    private Runnable activeTabsRefreshCallback;

    private boolean isPrivateTab() {
        return activeBrowserTab >= 0 && activeBrowserTab < browserTabs.size() && browserTabs.get(activeBrowserTab).privateMode;
    }

    private boolean hasPrivateTabs() {
        for (BrowserTab tab : browserTabs) if (tab.privateMode) return true;
        return false;
    }

    private boolean preparePrivateBrowsing(String url) {
        if (!activityResumed || isFinishing() || isDestroyed()) return false;
        if (!PrivateBrowsingService.canNotify(this)) {
            if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                    != android.content.pm.PackageManager.PERMISSION_GRANTED && !pendingPrivateRequest) {
                pendingPrivateRequest = true; pendingPrivateUrl = url;
                requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, REQUEST_PRIVATE_NOTIFICATIONS);
            } else {
                showSnavDecisionSheet("Notificação da sessão anônima",
                    "Permita notificações no Android para manter disponível a ação de encerrar todas as abas anônimas. Nenhuma sessão foi iniciada.",
                    "Configurações", "Cancelar", () -> startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName())), null);
            }
            return false;
        }
        if (!privateNotificationStarted) {
            try {
                PrivateBrowsingService.start(this, this);
                privateNotificationStarted = true;
            } catch (RuntimeException error) {
                showFeedback("Não foi possível iniciar a notificação da sessão anônima", com.google.android.material.snackbar.Snackbar.LENGTH_LONG);
                return false;
            }
        }
        return true;
    }

    private <T extends android.app.Dialog> T trackPrivateDialog(T dialog) {
        if (isPrivateTab()) {
            privateDialogs.removeIf(reference -> reference.get() == null);
            privateDialogs.add(new java.lang.ref.WeakReference<>(dialog));
        }
        return dialog;
    }

    private void clearPrivateArtifacts() {
        ArrayList<java.lang.ref.WeakReference<android.app.Dialog>> dialogs = new ArrayList<>(privateDialogs);
        privateDialogs.clear();
        for (java.lang.ref.WeakReference<android.app.Dialog> reference : dialogs) {
            android.app.Dialog dialog = reference.get();
            if (dialog != null && dialog.isShowing()) dialog.cancel();
        }
        for (File file : new ArrayList<>(privateImageExports)) {
            try {
                Uri uri = androidx.core.content.FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", file);
                revokeUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            } catch (RuntimeException ignored) { }
            file.delete();
        }
        privateImageExports.clear();
        ContextImageStore.clearPrivate(getCacheDir());
        if (geckoPrompts != null) geckoPrompts.clearPrivateFiles();
        synchronized (privateDownloadResponses) {
            for (WebResponse response : privateDownloadResponses) closeResponseBody(response);
            privateDownloadResponses.clear();
        }
        confirmedPrivateDownloads.clear();
        if (pendingGeckoDownload != null && pendingGeckoDownloadPrivate) {
            closeResponseBody(pendingGeckoDownload); pendingGeckoDownload = null;
            pendingGeckoDownloadName = null; pendingGeckoDownloadPrivate = false;
        }
    }

    /** Idempotent endpoint shared by UI, notification, task removal and destruction. */
    @Override public void closePrivateBrowsing() {
        if (closingPrivateBrowsing) return;
        closingPrivateBrowsing = true;
        try {
            pendingPrivateRequest = false; pendingPrivateUrl = null;
            privateBrowsingEpoch++;
            ArrayList<BrowserTab> removed = new ArrayList<>();
            for (BrowserTab tab : browserTabs) if (tab.privateMode) removed.add(tab);
            if (removed.isEmpty()) { clearPrivateArtifacts(); return; }
            dismissWebContextMenu();
            clearTransientPermissionConsent();
            if (pendingAndroidPermissionSession != null && pendingAndroidPermissionSession.getSettings().getUsePrivateMode()) {
                if (pendingAndroidPermissionCallback != null) pendingAndroidPermissionCallback.reject();
                pendingAndroidPermissionCallback = null; pendingAndroidPermissionSession = null;
                pendingAndroidPermissionOrigin = null; pendingAndroidPermissions = null;
            }
            if (pendingMediaPermissionCallback != null) { pendingMediaPermissionCallback.reject(); pendingMediaPermissionCallback = null; }
            for (GeckoResult<Integer> permission : new ArrayList<>(pendingContentPermissions)) finishContentPermission(permission, false);
            if (activeMenuSheet != null) activeMenuSheet.dismiss();
            if (activePanel != null) activePanel.dismiss();
            boolean wasPrivate = isPrivateTab();
            BrowserTab selected = wasPrivate ? null : browserTabs.get(activeBrowserTab);
            browserTabs.removeAll(removed);
            if (browserTabs.isEmpty()) browserTabs.add(new BrowserTab("Nova aba", null, null));
            activeBrowserTab = selected == null ? 0 : browserTabs.indexOf(selected);
            if (geckoEngine != null && wasPrivate) {
                clearTransientPermissionConsent();
                edittext1.setText("");
                if (searchSuggestionsContainer != null) searchSuggestionsContainer.removeAllViews();
                activateSelectedBrowserTab(browserTabs.get(activeBrowserTab));
            }
            for (BrowserTab tab : removed) {
                if (geckoEngine != null && tab.geckoSession != null) geckoEngine.closeTabSession(tab.geckoSession);
                releaseTabThumbnail(tab);
                tab.geckoSession = null; tab.state = null; tab.url = null; tab.title = null;
            }
            clearPrivateArtifacts();
            updateTabCounter(); persistBrowserTabs(); updateTopBar();
        } finally {
            privateNotificationStarted = false;
            PrivateBrowsingService.stop(this);
            closingPrivateBrowsing = false;
        }
    }

    private void syncPrivateWindow() {
        boolean anyPrivate = hasPrivateTabs();
        privateDiagnostics = anyPrivate;
        TextView privateNotice = findViewById(R.id.private_browsing_notice);
        if (privateNotice != null) privateNotice.setVisibility(isPrivateTab() ? View.VISIBLE : View.GONE);
        if (text_icon != null) text_icon.setText(isPrivateTab() ? "Anônimo" : getString(R.string.app_name));
        if (Build.VERSION.SDK_INT >= 26 && geckoView != null) geckoView.setImportantForAutofill(isPrivateTab()
            ? View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS : View.IMPORTANT_FOR_AUTOFILL_AUTO);
        if (Build.VERSION.SDK_INT >= 30 && geckoView != null) geckoView.setImportantForContentCapture(isPrivateTab()
            ? View.IMPORTANT_FOR_CONTENT_CAPTURE_NO_EXCLUDE_DESCENDANTS : View.IMPORTANT_FOR_CONTENT_CAPTURE_AUTO);
        if (anyPrivate) getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        else {
            getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
            if (privateNotificationStarted) {
                clearPrivateArtifacts();
                privateBrowsingEpoch++;
                privateNotificationStarted = false;
                PrivateBrowsingService.stop(this);
            }
        }
    }

    private void updateTabCounter() {
        syncPrivateWindow();
        int count = Math.max(1, browserTabs.size());
        String countText = String.valueOf(count);
        String description = count == 1
            ? "Abrir abas, 1 aba aberta"
            : "Abrir abas, " + count + " abas abertas";
        if (tabCounterButton != null) {
            tabCounterButton.setText(countText);
            applyTabBadgeStyle(tabCounterButton);
        }
        if (toolbarTabCounterButton != null) {
            toolbarTabCounterButton.setText(countText);
            applyTabBadgeStyle(toolbarTabCounterButton);
        }
        if (homeTabsButton != null) {
            homeTabsButton.setContentDescription(description);
        }
        if (toolbarTabsButton != null) {
            toolbarTabsButton.setContentDescription(description);
        }
    }

    private void applyTabBadgeStyle(TextView badgeView) {
        if (badgeView == null) return;
        int strokeColor = themeColor(
            com.google.android.material.R.attr.colorOnSurface, R.color.snav_on_surface);
        GradientDrawable badge = new GradientDrawable();
        badge.setShape(GradientDrawable.RECTANGLE);
        badge.setCornerRadius(dp(6));
        badge.setColor(Color.TRANSPARENT);
        int strokePx = Math.max(2, Math.round(1.6f * getResources().getDisplayMetrics().density));
        badge.setStroke(strokePx, strokeColor);
        badgeView.setBackground(badge);
        badgeView.setTextColor(strokeColor);
    }

    private void cleanupLegacyWallpaperStorage() {
        if (Dados != null && Dados.contains("wallpaper_enabled")) {
            Dados.edit().remove("wallpaper_enabled").apply();
        }
        getSharedPreferences("unsplash_wallpaper", MODE_PRIVATE).edit().clear().apply();
        File legacyDir = new File(getFilesDir(), "unsplash_wallpapers");
        if (legacyDir.exists()) {
            File[] files = legacyDir.listFiles();
            if (files != null) {
                for (File f : files) f.delete();
            }
            legacyDir.delete();
        }
    }

    private void updateHomePrivacyPill() {
        if (homePrivacyButton == null || Dados == null) return;
        homePrivacyButton.setText("Proteção contra rastreamento · " + TrackingProtectionPolicy.label(Dados));
        homePrivacyButton.setIconTint(android.content.res.ColorStateList.valueOf(
            themeColor(androidx.appcompat.R.attr.colorPrimary, R.color.snav_primary)));
        homePrivacyButton.setContentDescription("Proteção contra rastreamento · " + TrackingProtectionPolicy.label(Dados)
            + ". Toque para abrir configurações de privacidade");
    }

    private void openPrivacyToolsPanel() {
        LinearLayout tools = findViewById(R.id.linear33);
        LinearLayout privacy = findViewById(R.id.tools_privacy);
        if (tools == null || privacy == null) return;
        openToolDestinationPanel(tools, privacy, "Privacidade");
    }

    private void dismissHomeSearchKeyboard() {
        if (edittext1 == null) return;
        edittext1.clearFocus();
        android.view.inputmethod.InputMethodManager keyboard =
            (android.view.inputmethod.InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (keyboard != null) {
            keyboard.hideSoftInputFromWindow(edittext1.getWindowToken(), 0);
        }
    }

    private void captureActiveTabState() {
        if (geckoEngine == null || browserTabs.isEmpty()
            || activeBrowserTab < 0 || activeBrowserTab >= browserTabs.size()) return;
        geckoEngine.flushSessionState();
        BrowserTab active = browserTabs.get(activeBrowserTab);
        GeckoSession.SessionState state = geckoEngine.getSessionState();
        String currentUri = geckoEngine.getCurrentUri();
        if (currentUri != null && !currentUri.isEmpty() && !"about:blank".equals(currentUri)) {
            if (state != null) active.state = new GeckoSession.SessionState(state);
            boolean sameUrl = currentUri.equals(active.url);
            active.url = currentUri;
            if (currentPageTitle != null && !currentPageTitle.trim().isEmpty()) active.title = currentPageTitle;
            else if (!sameUrl || active.title == null || active.title.trim().isEmpty() || "Nova aba".equals(active.title))
                active.title = domainForAddressBar(currentUri);
        }
    }

    private BrowserTab tabForSession(GeckoSession source) {
        for (BrowserTab tab : browserTabs) if (tab.geckoSession == source) return tab;
        return null;
    }

    private boolean validThumbnailSource(BrowserTab tab, GeckoSession source, String url, long revision) {
        return !isFinishing() && !isDestroyed() && activityResumed && browserTabs.contains(tab)
            && !tab.privateMode && tab.geckoSession == source && tab.thumbnailRevision == revision
            && geckoEngine != null && geckoEngine.ownsSession(source) && geckoEngine.getSession() == source
            && geckoView != null && geckoView.getSession() == source && !readerMode
            && !geckoEngine.needsContentRecovery(source) && !geckoEngine.isPageLoading(source)
            && java.util.Objects.equals(url, tab.url) && java.util.Objects.equals(url, geckoEngine.getCurrentUri(source));
    }

    private void scheduleTabThumbnail() {
        thumbnailHandler.removeCallbacks(thumbnailRequest);
        if (activityResumed) thumbnailHandler.postDelayed(thumbnailRequest, 150);
    }

    private void finishThumbnailCapture() {
        thumbnailCapturePending = false;
        if (thumbnailCaptureAgain) {
            thumbnailCaptureAgain = false;
            scheduleTabThumbnail(); // Coalesce an event that arrived in flight, never a polling loop.
        }
    }

    private void captureActiveTabThumbnail(final Runnable onUpdated) {
        if (thumbnailCapturePending) { thumbnailCaptureAgain = true; return; }
        if (thumbnailExecutor.isShutdown() || geckoEngine == null
            || activeBrowserTab < 0 || activeBrowserTab >= browserTabs.size()) return;
        final BrowserTab tab = browserTabs.get(activeBrowserTab);
        final GeckoSession source = tab.geckoSession;
        final String url = tab.url;
        final long revision = tab.thumbnailRevision;
        if (tab.privateMode || !isSecureOrigin(url) || !validThumbnailSource(tab, source, url, revision)
            || !geckoView.isShown() || geckoView.getWidth() <= 0 || geckoView.getHeight() <= 0
            || (tab.thumbnail != null && tab.capturedThumbnailRevision == revision)) return;
        thumbnailCapturePending = true; // One native Bitmap/resize job at a time, even across rapid tab switches.
        try {
            geckoView.capturePixels().accept(raw -> {
                if (raw == null || raw.isRecycled()) { finishThumbnailCapture(); return; }
                if (!validThumbnailSource(tab, source, url, revision)) {
                    raw.recycle(); finishThumbnailCapture(); return;
                }
                try {
                    thumbnailExecutor.execute(() -> {
                        Bitmap result = null;
                        try { result = createTabThumbnail(raw); }
                        catch (RuntimeException | OutOfMemoryError ignored) { }
                        finally { raw.recycle(); }
                        final Bitmap compact = result;
                        thumbnailHandler.post(() -> {
                            if (compact == null) { finishThumbnailCapture(); return; }
                            if (!validThumbnailSource(tab, source, url, revision)) { compact.recycle(); finishThumbnailCapture(); return; }
                            // Published Bitmaps may be referenced by Android's RenderThread.
                            // Detach/release old references; never recycle a still-drawn Bitmap.
                            tab.thumbnail = compact;
                            tab.capturedThumbnailRevision = revision;
                            refreshTabCard(tab, false);
                            if (onUpdated != null) onUpdated.run();
                            finishThumbnailCapture();
                        });
                    });
                } catch (java.util.concurrent.RejectedExecutionException error) {
                    raw.recycle(); finishThumbnailCapture();
                }
            }, error -> finishThumbnailCapture());
        } catch (RuntimeException | OutOfMemoryError ignored) { finishThumbnailCapture(); }
    }

    private void releaseTabThumbnail(BrowserTab tab) {
        tab.thumbnailRevision++;
        tab.capturedThumbnailRevision = -1;
        tab.thumbnail = null;
        TabCardViews views = visibleTabCards.remove(tab);
        if (views != null) { views.preview.setImageDrawable(null); views.bitmap = null; }
    }

    private void clearTabCardBindings() {
        for (TabCardViews views : visibleTabCards.values()) { views.preview.setImageDrawable(null); views.bitmap = null; }
        visibleTabCards.clear();
    }

    private static Bitmap createTabThumbnail(Bitmap raw) {
        int srcW = raw.getWidth();
        int srcH = raw.getHeight();
        if (srcW <= 0 || srcH <= 0) return null;
        int cropH = Math.min(srcH, Math.max(1, Math.round(srcW * 1.15f)));
        int dstW = Math.min(360, srcW);
        int dstH = Math.max(1, Math.round((float) cropH * dstW / (float) srcW));
        Bitmap out = Bitmap.createBitmap(dstW, dstH, Bitmap.Config.RGB_565);
        Canvas canvas = new Canvas(out);
        Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
        canvas.drawBitmap(raw, new Rect(0, 0, srcW, cropH), new Rect(0, 0, dstW, dstH), paint);
        return out;
    }

    private void switchBrowserTab(int index) {
        dismissWebContextMenu();
        if (geckoEngine == null || index < 0 || index >= browserTabs.size()) return;
        if (isInBrowserFullScreenOrPip()) exitBrowserFullScreen();
        if (index == activeBrowserTab) {
            BrowserTab same = browserTabs.get(index);
            if (same.needsRestore || same.geckoSession == null || !geckoEngine.ownsSession(same.geckoSession)) {
                activateSelectedBrowserTab(same);
                return;
            }
            showScreen(same.url == null || "about:blank".equals(same.url) ? 1 : 2);
            return;
        }
        captureActiveTabState();
        activeBrowserTab = index;
        activateSelectedBrowserTab(browserTabs.get(index));
    }

    private void activateSelectedBrowserTab(BrowserTab target) {
        if (geckoEngine == null || target == null) return;
        boolean newlyCreatedSession = false;
        if (target.geckoSession == null || !geckoEngine.ownsSession(target.geckoSession)) {
            target.geckoSession = geckoEngine.createTabSession(target.privateMode);
            newlyCreatedSession = true;
        }
        if (geckoEngine.getSession().getSettings().getUsePrivateMode() != target.privateMode) {
            edittext1.setText("");
            if (searchSuggestionsContainer != null) searchSuggestionsContainer.removeAllViews();
        }
        if (isSearchScreenVisible()) closeSearchScreen(false);
        geckoEngine.selectSession(target.geckoSession);
        geckoEngine.setDesktopMode(target.desktopMode);
        clearTransientPermissionConsent();
        if (geckoPrompts != null) geckoPrompts.setActiveSession(target.geckoSession);
        if (extensionManager != null) extensionManager.setActiveSession(target.geckoSession);

        exitReaderMode();
        readerCheckId++;
        stoppedByUser = false;
        failedPageUrl = null;
        if (pageErrorView != null) pageErrorView.setVisibility(View.GONE);

        if (newlyCreatedSession || target.needsRestore) loadRestoredBrowserTab(target);

        String sessionUri = geckoEngine.getCurrentUri(target.geckoSession);
        String effectiveUrl = (sessionUri != null && !sessionUri.isEmpty()) ? sessionUri : target.url;
        boolean isBlank = effectiveUrl == null || effectiveUrl.isEmpty() || "about:blank".equals(effectiveUrl);

        currentPageTitle = target.title;
        geckoScrollY = geckoEngine.getScrollY(target.geckoSession);
        detectedPageLanguage = geckoEngine.getDetectedLanguage(target.geckoSession);
        currentPageReaderable = !isBlank && (target.readerable || geckoEngine.isReaderable(target.geckoSession));

        if (geckoEngine.isPageLoading(target.geckoSession)) {
            loadingPageUrl = effectiveUrl;
            beginPageProgress();
        } else {
            loadingPageUrl = null;
            finishPageProgress();
        }

        updateAddressBarDisplay(isBlank ? null : effectiveUrl);
        vazio.setVisibility(isBlank ? View.VISIBLE : View.GONE);
        updateTabCounter();
        persistBrowserTabs();
        showScreen(isBlank ? 1 : 2);
        if (!isBlank && geckoEngine.needsContentRecovery(target.geckoSession)) showContentRecovery();
        if (!isBlank && !pageLoading && !currentPageReaderable) {
            scheduleReaderabilityCheck();
        }
    }

    private void createBrowserTab() { createBrowserTab(null, false); }

    private void createBrowserTab(String url) { createBrowserTab(url, isPrivateTab()); }

    private void createBrowserTab(String url, boolean privateMode) {
        if (browserTabs.size() >= 12) { showFeedback("Você pode abrir até 12 abas", com.google.android.material.snackbar.Snackbar.LENGTH_SHORT); return; }
        if (privateMode && !preparePrivateBrowsing(url)) return;
        BrowserTab created = new BrowserTab(privateMode ? "Nova aba anônima" : "Nova aba", url, null);
        created.privateMode = privateMode;
        browserTabs.add(created);
        updateTabCounter();
        int next = browserTabs.size() - 1;
        switchBrowserTab(next);
    }

    /** Copy only metadata/native in-memory state; no live session or Bitmap is shared. */
    private BrowserTab copyBrowserTab(BrowserTab source) {
        GeckoSession.SessionState state = source.state;
        String url = source.url;
        if (geckoEngine != null && geckoEngine.ownsSession(source.geckoSession)) {
            GeckoSession.SessionState latest = geckoEngine.getSessionState(source.geckoSession);
            if (latest != null) state = latest;
            String current = geckoEngine.getCurrentUri(source.geckoSession);
            if (current != null && !current.isEmpty()) url = current;
        }
        // Gecko reports state asynchronously. Never restore an older document
        // over the URL the user actually duplicated/closed; use the URL fallback.
        if (state != null) {
            int currentIndex = state.isEmpty() ? -1 : state.getCurrentIndex();
            if (currentIndex < 0 || currentIndex >= state.size()
                || !java.util.Objects.equals(url, state.get(currentIndex).getUri())) state = null;
        }
        BrowserTab copy = new BrowserTab(source.title, url,
            state == null ? null : new GeckoSession.SessionState(state));
        copy.desktopMode = source.desktopMode;
        copy.privateMode = source.privateMode;
        return copy;
    }

    private void rememberClosedBrowserTab(BrowserTab tab) {
        if (tab.privateMode) return;
        recentlyClosedTabs.add(copyBrowserTab(tab));
        if (recentlyClosedTabs.size() > 12) recentlyClosedTabs.remove(0);
    }

    private void duplicateBrowserTab(int index) {
        if (index < 0 || index >= browserTabs.size() || geckoEngine == null) return;
        if (browserTabs.size() >= 12) {
            showFeedback("Você pode abrir até 12 abas", com.google.android.material.snackbar.Snackbar.LENGTH_SHORT);
            return;
        }
        BrowserTab source = browserTabs.get(index);
        if (source.privateMode && !preparePrivateBrowsing(source.url)) return;
        BrowserTab copy = copyBrowserTab(source);
        browserTabs.add(copy);
        switchBrowserTab(browserTabs.size() - 1);
        if (activeTabsRefreshCallback != null) activeTabsRefreshCallback.run();
    }

    private void reopenClosedBrowserTab() {
        if (recentlyClosedTabs.isEmpty() || geckoEngine == null) return;
        if (browserTabs.size() >= 12) {
            showFeedback("Você pode abrir até 12 abas", com.google.android.material.snackbar.Snackbar.LENGTH_SHORT);
            return; // Do not consume the snapshot when the limit prevents reopening.
        }
        BrowserTab restored = recentlyClosedTabs.remove(recentlyClosedTabs.size() - 1);
        browserTabs.add(restored);
        switchBrowserTab(browserTabs.size() - 1);
        if (activeTabsRefreshCallback != null) activeTabsRefreshCallback.run();
    }

    private boolean moveBrowserTab(int from, int to) {
        if (from < 0 || to < 0 || from >= browserTabs.size() || to >= browserTabs.size() || from == to) return false;
        BrowserTab selected = browserTabs.get(activeBrowserTab);
        BrowserTab moved = browserTabs.remove(from);
        browserTabs.add(to, moved);
        activeBrowserTab = browserTabs.indexOf(selected);
        // Reorder identities, not session state. No select/restore/load operation is needed.
        persistBrowserTabs();
        if (activeTabsRefreshCallback != null) activeTabsRefreshCallback.run();
        return true;
    }

    private void closeOtherBrowserTabs(int index) {
        if (index < 0 || index >= browserTabs.size() || browserTabs.size() <= 1) return;
        BrowserTab keep = browserTabs.get(index);
        switchBrowserTab(index);
        for (int i = browserTabs.size() - 1; i >= 0; i--) {
            BrowserTab removed = browserTabs.get(i);
            if (removed == keep) continue;
            rememberClosedBrowserTab(removed);
            browserTabs.remove(i);
            activeBrowserTab = browserTabs.indexOf(keep);
            if (geckoEngine != null && removed.geckoSession != null) geckoEngine.closeTabSession(removed.geckoSession);
            removed.geckoSession = null;
            removed.state = null;
            releaseTabThumbnail(removed);
        }
        updateTabCounter();
        persistBrowserTabs();
        updateTopBar();
        if (activeTabsRefreshCallback != null) activeTabsRefreshCallback.run();
    }

    private void closeBrowserTab(int index) {
        if (index < 0 || index >= browserTabs.size()) return;
        rememberClosedBrowserTab(browserTabs.get(index));
        if (isInBrowserFullScreenOrPip()) exitBrowserFullScreen();
        if (browserTabs.size() <= 1) {
            if (isPrivateTab()) {
                edittext1.setText("");
                if (searchSuggestionsContainer != null) searchSuggestionsContainer.removeAllViews();
            }
            exitReaderMode();
            readerCheckId++;
            currentPageReaderable = false;
            detectedPageLanguage = null;
            geckoScrollY = 0;
            loadingPageUrl = null;
            finishPageProgress();
            if (pageErrorView != null) pageErrorView.setVisibility(View.GONE);
            BrowserTab only = browserTabs.get(0);
            only.id = java.util.UUID.randomUUID().toString();
            only.restorePending = false;
            only.needsRestore = false;
            only.title = "Nova aba";
            only.url = null;
            only.state = null;
            releaseTabThumbnail(only);
            only.readerable = false;
            only.desktopMode = false;
            only.privateMode = false;
            currentPageTitle = null;
            activeBrowserTab = 0;
            if (geckoEngine != null) {
                only.geckoSession = geckoEngine.replaceActiveWithFreshSession();
                clearTransientPermissionConsent();
                if (geckoPrompts != null) geckoPrompts.setActiveSession(only.geckoSession);
                if (extensionManager != null) extensionManager.setActiveSession(only.geckoSession);
            }
            updateAddressBarDisplay(null);
            vazio.setVisibility(View.VISIBLE);
            showScreen(1);
        } else {
            boolean closingActive = index == activeBrowserTab;
            BrowserTab removed = browserTabs.remove(index);
            if (removed != null) {
                releaseTabThumbnail(removed);
            }
            if (index < activeBrowserTab) {
                activeBrowserTab--;
            } else if (closingActive) {
                activeBrowserTab = Math.min(index, browserTabs.size() - 1);
            }
            if (closingActive) {
                BrowserTab selected = browserTabs.get(activeBrowserTab);
                activateSelectedBrowserTab(selected);
            }
            if (removed != null && removed.geckoSession != null && geckoEngine != null) {
                geckoEngine.closeTabSession(removed.geckoSession);
                removed.geckoSession = null;
            }
        }
        updateTabCounter();
        persistBrowserTabs();
        updateTopBar();
        if (activeTabsRefreshCallback != null) {
            activeTabsRefreshCallback.run();
        } else {
            showTabsBottomSheet();
        }
    }

    private void closeAllBrowserTabs() {
        if (isInBrowserFullScreenOrPip()) exitBrowserFullScreen();
        exitReaderMode();
        readerCheckId++;
        currentPageReaderable = false;
        detectedPageLanguage = null;
        geckoScrollY = 0;
        loadingPageUrl = null;
        finishPageProgress();
        if (pageErrorView != null) pageErrorView.setVisibility(View.GONE);
        for (BrowserTab tab : browserTabs) rememberClosedBrowserTab(tab);
        GeckoSession freshSession = geckoEngine == null ? null : geckoEngine.replaceActiveWithFreshSession();
        for (BrowserTab tab : browserTabs) {
            releaseTabThumbnail(tab);
            if (tab.geckoSession != null && tab.geckoSession != freshSession && geckoEngine != null) {
                geckoEngine.closeTabSession(tab.geckoSession);
            }
            tab.geckoSession = null;
        }
        browserTabs.clear();
        BrowserTab freshTab = new BrowserTab("Nova aba", null, null);
        freshTab.geckoSession = freshSession;
        browserTabs.add(freshTab);
        if (freshSession != null) {
            clearTransientPermissionConsent();
            if (geckoPrompts != null) geckoPrompts.setActiveSession(freshSession);
            if (extensionManager != null) extensionManager.setActiveSession(freshSession);
        }
        currentPageTitle = null;
        activeBrowserTab = 0;
        updateAddressBarDisplay(null);
        vazio.setVisibility(View.VISIBLE);
        updateTabCounter();
        persistBrowserTabs();
        showScreen(1);
        if (activePanel != null) activePanel.dismiss();
        showFeedback("Todas as abas foram fechadas", null, null);
    }

    private void performLoadStop() {
        if (pageLoading && geckoEngine != null) {
            stoppedByUser = true;
            loadingPageUrl = null;
            geckoEngine.stop();
            finishPageProgress();
            updateTopBar();
        } else if (geckoEngine != null && geckoEngine.getCurrentUri() != null && !geckoEngine.getCurrentUri().equals("about:blank")) {
            if (readerMode) exitReaderMode();
            geckoEngine.reload();
        } else {
            openSearchScreen();
        }
    }

    private BottomSheetDialog activeMenuSheet;

    private void showMenuBottomSheet() {
        if (isFinishing() || isDestroyed()) return;
        if (activeMenuSheet != null && activeMenuSheet.isShowing()) activeMenuSheet.dismiss();
        final BottomSheetDialog sheet = trackPrivateDialog(SnavSnackbar.track(new BottomSheetDialog(this)));
        activeMenuSheet = sheet;
        sheet.setOnDismissListener(dialog -> {
            if (activeMenuSheet == sheet) activeMenuSheet = null;
        });

        final int surfaceColor = themeColor(com.google.android.material.R.attr.colorSurface, R.color.snav_surface);
        final int surfaceVariantColor = themeColor(com.google.android.material.R.attr.colorSurfaceVariant, R.color.snav_outline);
        final int onSurfaceColor = themeColor(com.google.android.material.R.attr.colorOnSurface, R.color.snav_on_surface);
        final int onSurfaceVariantColor = themeColor(com.google.android.material.R.attr.colorOnSurfaceVariant, R.color.snav_on_surface_variant);
        final int outlineVariantColor = themeColor(com.google.android.material.R.attr.colorOutlineVariant, R.color.snav_outline);
        final int primaryContainerColor = themeColor(com.google.android.material.R.attr.colorPrimaryContainer, R.color.snav_switch_primary_container);
        final int onPrimaryContainerColor = themeColor(com.google.android.material.R.attr.colorOnPrimaryContainer, R.color.snav_on_surface);
        final int cardSurfaceColor = androidx.core.graphics.ColorUtils.blendARGB(surfaceColor, surfaceVariantColor, 0.35f);
        final int inactiveBadgeColor = androidx.core.graphics.ColorUtils.blendARGB(cardSurfaceColor, surfaceVariantColor, 0.6f);
        final int dividerColor = androidx.core.graphics.ColorUtils.setAlphaComponent(outlineVariantColor, 108);
        final int rippleColor = themeColor(android.R.attr.colorControlHighlight, R.color.colorControlHighlight);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(4), dp(16), dp(24));
        root.addView(new BottomSheetDragHandleView(this), new LinearLayout.LayoutParams(-1, dp(36)));

        final boolean browserVisible = tela2.getVisibility() == View.VISIBLE;
        final boolean pageAvailable = hasPageForActions();
        final boolean canStop = browserVisible && pageLoading && isSecureOrigin(loadingPageUrl);
        final String currentUrl = geckoEngine == null ? null : geckoEngine.getCurrentUri();

        if (browserVisible) {
            LinearLayout topActions = new LinearLayout(this);
            topActions.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams topActionsParams = new LinearLayout.LayoutParams(-1, -2);
            topActionsParams.bottomMargin = dp(12);
            root.addView(topActions, topActionsParams);

            boolean canBack = (geckoEngine != null && geckoEngine.canGoBack()) || readerMode;
            boolean canForward = geckoEngine != null && !readerMode && geckoEngine.canGoForward();
            addMenuTopAction(topActions, R.drawable.ms_arrow_back, "Voltar", "Voltar",
                canBack, onSurfaceColor, rippleColor, () -> {
                    sheet.dismiss();
                    if (readerMode) exitReaderMode();
                    else if (geckoEngine != null && geckoEngine.canGoBack()) geckoEngine.goBack();
                });
            addMenuTopAction(topActions, R.drawable.ms_arrow_forward, "Avançar", "Avançar",
                canForward, onSurfaceColor, rippleColor, () -> {
                    sheet.dismiss();
                    if (geckoEngine != null && geckoEngine.canGoForward()) geckoEngine.goForward();
                });
            addMenuTopAction(topActions, R.drawable.ms_share, "Compartilhar", "Compartilhar página",
                pageAvailable, onSurfaceColor, rippleColor, () -> {
                    sheet.dismiss();
                    if (hasPageForActions() && currentUrl != null && currentUrl.equals(geckoEngine.getCurrentUri())) {
                        shareContextAddress(currentUrl);
                    }
                });
            addMenuTopAction(topActions,
                pageLoading ? R.drawable.ms_stop : R.drawable.ms_refresh,
                pageLoading ? "Parar" : "Atualizar",
                pageLoading ? "Interromper carregamento" : "Recarregar página",
                pageAvailable || canStop, onSurfaceColor, rippleColor, () -> {
                    sheet.dismiss();
                    performLoadStop();
                });

            boolean pinned = false;
            if (currentUrl != null && browserLibraryStore != null) {
                for (BrowserLibraryStore.Entry entry : browserLibraryStore.getPinned()) {
                    if (entry.url.equals(currentUrl)) { pinned = true; break; }
                }
            }
            final boolean alreadyPinned = pinned;

            LinearLayout pageCard = addMenuGroupCard(root, cardSurfaceColor, 12);
            addMenuCardRow(pageCard, R.drawable.ms_bookmark_add, "Salvar nos favoritos", null,
                null, false, 0, pageAvailable, onSurfaceColor, onSurfaceVariantColor,
                primaryContainerColor, onPrimaryContainerColor, inactiveBadgeColor, () -> {
                    sheet.dismiss();
                    if (!hasPageForActions() || currentUrl == null || !currentUrl.equals(geckoEngine.getCurrentUri())) return;
                    if (browserLibraryStore.addBookmark(currentPageTitle, currentUrl))
                        showFeedback("Salvo nos favoritos", null, null);
                    else showFeedback("Não foi possível salvar nos favoritos", com.google.android.material.snackbar.Snackbar.LENGTH_SHORT);
                });
            addMenuCardDivider(pageCard, dividerColor);
            addMenuCardRow(pageCard, R.drawable.ic_site_info_round, "Informações do site", null,
                null, false, 0, pageAvailable, onSurfaceColor, onSurfaceVariantColor,
                primaryContainerColor, onPrimaryContainerColor, inactiveBadgeColor, () -> {
                    sheet.dismiss();
                    if (hasPageForActions()) showSiteInfoBottomSheet();
                });
            addMenuCardDivider(pageCard, dividerColor);
            addMenuCardRow(pageCard, R.drawable.ms_text_snippet, "Modo de leitura", null,
                readerMode ? "Ativado" : "Desativado", readerMode, 0, pageAvailable,
                onSurfaceColor, onSurfaceVariantColor, primaryContainerColor, onPrimaryContainerColor,
                inactiveBadgeColor, () -> {
                    sheet.dismiss();
                    if (hasPageForActions()) showReaderOptionsBottomSheet();
                });
            addMenuCardDivider(pageCard, dividerColor);

            final BrowserTab currentTab = browserTabs.isEmpty() ? null : browserTabs.get(activeBrowserTab);
            final GeckoSession currentSession = geckoEngine == null ? null : geckoEngine.getSession();
            LinearLayout desktopRow = new LinearLayout(this);
            desktopRow.setOrientation(LinearLayout.HORIZONTAL);
            desktopRow.setGravity(Gravity.CENTER_VERTICAL);
            desktopRow.setMinimumHeight(dp(52));
            desktopRow.setPadding(dp(16), dp(2), dp(16), dp(2));
            ImageView desktopIcon = new ImageView(this);
            desktopIcon.setImageResource(R.drawable.ms_desktop_windows);
            desktopIcon.setImageTintList(ColorStateList.valueOf(onSurfaceVariantColor));
            desktopIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            desktopRow.addView(desktopIcon, new LinearLayout.LayoutParams(dp(24), dp(24)));
            MaterialSwitch desktopSwitch = new MaterialSwitch(this);
            desktopSwitch.setText("Site de computador");
            desktopSwitch.setTextSize(15);
            desktopSwitch.setTextColor(onSurfaceColor);
            desktopSwitch.setMinHeight(dp(48));
            desktopSwitch.setChecked(currentTab != null && currentTab.desktopMode);
            desktopSwitch.setEnabled(pageAvailable && currentTab != null && currentSession != null);
            if (!desktopSwitch.isEnabled()) {
                desktopRow.setAlpha(0.38f);
                desktopSwitch.setContentDescription("Site de computador. Abra uma página para usar esta ação");
            }
            LinearLayout.LayoutParams desktopParams = new LinearLayout.LayoutParams(0, -2, 1f);
            desktopParams.setMarginStart(dp(16));
            desktopRow.addView(desktopSwitch, desktopParams);
            pageCard.addView(desktopRow, new LinearLayout.LayoutParams(-1, -2));
            desktopSwitch.setOnCheckedChangeListener((button, checked) -> {
                if (!hasPageForActions() || geckoEngine == null || currentUrl == null
                    || currentSession != geckoEngine.getSession() || browserTabs.isEmpty()
                    || activeBrowserTab < 0 || activeBrowserTab >= browserTabs.size()
                    || currentTab != browserTabs.get(activeBrowserTab)
                    || !currentUrl.equals(geckoEngine.getCurrentUri())) {
                    // Ignore a stale menu instead of changing the wrong tab or page.
                    button.setOnCheckedChangeListener(null);
                    button.setChecked(currentTab != null && currentTab.desktopMode);
                    sheet.dismiss();
                    return;
                }
                currentTab.desktopMode = checked;
                geckoEngine.setDesktopMode(checked);
                persistBrowserTabs();
                sheet.dismiss();
                // Fetch the version for the new user agent even when a site omits Vary.
                geckoEngine.reloadBypassingCache();
            });
            addMenuCardDivider(pageCard, dividerColor);

            final int enabledExtCount = extensionManager == null ? 0 : extensionManager.enabledCount();
            final String extSubtitle = enabledExtCount == 0
                ? "Gerenciar complementos"
                : (enabledExtCount == 1 ? "1 extensão ativada" : enabledExtCount + " extensões ativadas");
            final ImageView[] extChevronHolder = new ImageView[1];
            final LinearLayout extExpanded = new LinearLayout(this);
            extExpanded.setOrientation(LinearLayout.VERTICAL);
            extExpanded.setVisibility(View.GONE);

            final LinearLayout extHeaderRow = createMenuCardRowView(
                R.drawable.ms_extension, "Extensões", extSubtitle, null, false,
                R.drawable.ms_expand_more, true, onSurfaceColor, onSurfaceVariantColor,
                primaryContainerColor, onPrimaryContainerColor, inactiveBadgeColor, extChevronHolder, null);
            extHeaderRow.setContentDescription("Extensões. " + extSubtitle + ". Recolhido");
            pageCard.addView(extHeaderRow, new LinearLayout.LayoutParams(-1, -2));

            List<ExtensionManager.MenuEntry> extItems = extensionManager == null
                ? Collections.emptyList() : extensionManager.menuEntries(pageAvailable);
            for (final ExtensionManager.MenuEntry extItem : extItems) {
                addMenuCardDivider(extExpanded, dividerColor);
                final ImageView[] leadingHolder = new ImageView[1];
                LinearLayout extRow = createMenuCardRowView(
                    R.drawable.ms_extension, extItem.title, extItem.subtitle, null, false,
                    extItem.hasAction ? R.drawable.ms_bolt : R.drawable.ms_settings,
                    true, onSurfaceColor, onSurfaceVariantColor,
                    primaryContainerColor, onPrimaryContainerColor, inactiveBadgeColor, null, leadingHolder);
                extRow.setOnClickListener(v -> {
                    sheet.dismiss();
                    if (extensionManager != null) extensionManager.triggerMenuEntry(extItem.extension, hasPageForActions());
                });
                extExpanded.addView(extRow, new LinearLayout.LayoutParams(-1, -2));
                if (extItem.extension != null && extItem.extension.metaData != null
                    && extItem.extension.metaData.icon != null && leadingHolder[0] != null) {
                    final ImageView targetIcon = leadingHolder[0];
                    extItem.extension.metaData.icon.getBitmap(dp(24)).accept(bitmap -> {
                        if (bitmap != null && !isFinishing() && !isDestroyed() && sheet.isShowing()) {
                            targetIcon.setImageTintList(null);
                            targetIcon.setImageBitmap(bitmap);
                        }
                    }, error -> { });
                }
            }
            addMenuCardDivider(extExpanded, dividerColor);
            LinearLayout manageExtensionsRow = new LinearLayout(this);
            manageExtensionsRow.setOrientation(LinearLayout.HORIZONTAL);
            manageExtensionsRow.setGravity(Gravity.CENTER_VERTICAL);
            manageExtensionsRow.setMinimumHeight(dp(50));
            manageExtensionsRow.setPadding(dp(56), dp(12), dp(16), dp(12));
            applyMenuRowRipple(manageExtensionsRow);
            TextView manageExtLabel = new TextView(this);
            manageExtLabel.setText("Gerenciar extensões");
            manageExtLabel.setTextSize(14);
            manageExtLabel.setTextColor(onSurfaceColor);
            manageExtLabel.setMaxLines(1);
            manageExtLabel.setEllipsize(TextUtils.TruncateAt.END);
            manageExtensionsRow.addView(manageExtLabel, new LinearLayout.LayoutParams(0, -2, 1f));
            ImageView manageExtTrailing = new ImageView(this);
            manageExtTrailing.setImageResource(R.drawable.ms_settings);
            manageExtTrailing.setImageTintList(ColorStateList.valueOf(onSurfaceVariantColor));
            manageExtTrailing.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams manageTrailingParams = new LinearLayout.LayoutParams(dp(22), dp(22));
            manageTrailingParams.setMarginStart(dp(12));
            manageExtensionsRow.addView(manageExtTrailing, manageTrailingParams);
            manageExtensionsRow.setClickable(true);
            manageExtensionsRow.setFocusable(true);
            manageExtensionsRow.setOnClickListener(v -> {
                sheet.dismiss();
                if (extensionManager != null) extensionManager.show();
            });
            extExpanded.addView(manageExtensionsRow, new LinearLayout.LayoutParams(-1, -2));
            pageCard.addView(extExpanded, new LinearLayout.LayoutParams(-1, -2));

            extHeaderRow.setOnClickListener(v -> {
                boolean opening = extExpanded.getVisibility() != View.VISIBLE;
                extExpanded.setVisibility(opening ? View.VISIBLE : View.GONE);
                if (extChevronHolder[0] != null) {
                    extChevronHolder[0].setImageResource(opening ? R.drawable.ms_expand_less : R.drawable.ms_expand_more);
                }
                extHeaderRow.setContentDescription("Extensões. " + extSubtitle + (opening ? ". Expandido" : ". Recolhido"));
            });

            final View maisDivider = addMenuCardDivider(pageCard, dividerColor);
            final LinearLayout maisExpanded = new LinearLayout(this);
            maisExpanded.setOrientation(LinearLayout.VERTICAL);
            maisExpanded.setVisibility(View.GONE);

            final LinearLayout maisRow = createMenuCardRowView(
                R.drawable.ms_more_horiz, "Mais", null, null, false,
                R.drawable.ms_expand_more, true, onSurfaceColor, onSurfaceVariantColor,
                primaryContainerColor, onPrimaryContainerColor, inactiveBadgeColor, null, null);
            maisRow.setContentDescription("Mais ações da página");
            pageCard.addView(maisRow, new LinearLayout.LayoutParams(-1, -2));

            addMenuCardDivider(maisExpanded, dividerColor);
            addMenuCardRow(maisExpanded, R.drawable.ms_translate, "Traduzir página", null,
                null, false, 0, pageAvailable, onSurfaceColor, onSurfaceVariantColor,
                primaryContainerColor, onPrimaryContainerColor, inactiveBadgeColor, () -> {
                    sheet.dismiss();
                    if (hasPageForActions()) showTranslationBottomSheet();
                });
            addMenuCardDivider(maisExpanded, dividerColor);
            addMenuCardRow(maisExpanded, R.drawable.ms_content_copy, "Copiar link", null,
                null, false, 0, pageAvailable, onSurfaceColor, onSurfaceVariantColor,
                primaryContainerColor, onPrimaryContainerColor, inactiveBadgeColor, () -> {
                    sheet.dismiss();
                    if (!hasPageForActions() || currentUrl == null || !currentUrl.equals(geckoEngine.getCurrentUri())) return;
                    ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    if (clipboard != null) {
                        clipboard.setPrimaryClip(ClipData.newPlainText("Link", currentUrl));
                        showFeedback("Link copiado", null, null);
                    }
                });
            addMenuCardDivider(maisExpanded, dividerColor);
            addMenuCardRow(maisExpanded, alreadyPinned ? R.drawable.ms_keep_off : R.drawable.ms_keep,
                alreadyPinned ? "Desafixar da tela inicial" : "Fixar na tela inicial", null,
                null, false, 0, pageAvailable, onSurfaceColor, onSurfaceVariantColor,
                primaryContainerColor, onPrimaryContainerColor, inactiveBadgeColor, () -> {
                    sheet.dismiss();
                    if (!hasPageForActions() || currentUrl == null || !currentUrl.equals(geckoEngine.getCurrentUri())) return;
                    if (alreadyPinned) browserLibraryStore.unpin(currentUrl);
                    else if (!browserLibraryStore.pin(currentPageTitle, currentUrl)) {
                        showFeedback("Fixe até 4 páginas", com.google.android.material.snackbar.Snackbar.LENGTH_SHORT);
                        return;
                    }
                    refreshHomeShortcuts();
                    showFeedback(alreadyPinned ? "Página desafixada" : "Página fixada", com.google.android.material.snackbar.Snackbar.LENGTH_SHORT);
                });
            addMenuCardDivider(maisExpanded, dividerColor);
            addMenuCardRow(maisExpanded, R.drawable.ms_open_in_browser, "Abrir em outro navegador", null,
                null, false, 0, pageAvailable, onSurfaceColor, onSurfaceVariantColor,
                primaryContainerColor, onPrimaryContainerColor, inactiveBadgeColor, () -> {
                    sheet.dismiss();
                    if (!hasPageForActions() || currentUrl == null || !currentUrl.equals(geckoEngine.getCurrentUri())) return;
                    Intent external = new Intent(Intent.ACTION_VIEW, Uri.parse(currentUrl))
                        .addCategory(Intent.CATEGORY_BROWSABLE);
                    Intent chooser = Intent.createChooser(external, "Abrir em outro navegador");
                    chooser.putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS,
                        new ComponentName[] { getComponentName() });
                    try { startActivity(chooser); }
                    catch (ActivityNotFoundException error) { showFeedback("Nenhum navegador disponível", com.google.android.material.snackbar.Snackbar.LENGTH_SHORT); }
                });
            pageCard.addView(maisExpanded, new LinearLayout.LayoutParams(-1, -2));

            maisRow.setOnClickListener(v -> {
                maisDivider.setVisibility(View.GONE);
                maisRow.setVisibility(View.GONE);
                maisExpanded.setVisibility(View.VISIBLE);
            });
        } else {
            LinearLayout homeExtCard = addMenuGroupCard(root, cardSurfaceColor, 12);
            addMenuCardRow(homeExtCard, R.drawable.ms_extension, "Extensões", null,
                null, false, 0, true, onSurfaceColor, onSurfaceVariantColor,
                primaryContainerColor, onPrimaryContainerColor, inactiveBadgeColor, () -> {
                    sheet.dismiss();
                    if (extensionManager != null) extensionManager.show();
                });
        }

        LinearLayout privateActions = addMenuGroupCard(root, cardSurfaceColor, 12);
        addMenuCardRow(privateActions, R.drawable.ms_domino_mask, "Nova aba anônima", null,
            null, false, 0, true, onSurfaceColor, onSurfaceVariantColor,
            primaryContainerColor, onPrimaryContainerColor, inactiveBadgeColor, () -> {
                sheet.dismiss();
                createBrowserTab(null, true);
            });
        if (hasPrivateTabs()) {
            addMenuCardDivider(privateActions, dividerColor);
            addMenuCardRow(privateActions, R.drawable.ms_close, "Encerrar navegação anônima", null,
                null, false, 0, true, onSurfaceColor, onSurfaceVariantColor,
                primaryContainerColor, onPrimaryContainerColor, inactiveBadgeColor, () -> {
                    sheet.dismiss(); closePrivateBrowsing();
                });
        }

        LinearLayout quickTiles = new LinearLayout(this);
        quickTiles.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams quickTilesParams = new LinearLayout.LayoutParams(-1, -2);
        quickTilesParams.bottomMargin = dp(12);
        root.addView(quickTiles, quickTilesParams);

        addMenuQuickTile(quickTiles, R.drawable.ms_history, "Histórico", "Abrir histórico",
            cardSurfaceColor, onSurfaceColor, onSurfaceVariantColor, rippleColor, true, () -> {
                sheet.dismiss();
                showHistoryScreen();
            });
        addMenuQuickTile(quickTiles, R.drawable.ms_bookmark, "Favoritos", "Abrir favoritos",
            cardSurfaceColor, onSurfaceColor, onSurfaceVariantColor, rippleColor, true, () -> {
                sheet.dismiss();
                showBookmarksScreen();
            });
        addMenuQuickTile(quickTiles, R.drawable.ms_download, "Downloads", "Abrir downloads",
            cardSurfaceColor, onSurfaceColor, onSurfaceVariantColor, rippleColor, true, () -> {
                sheet.dismiss();
                showDownloadsBottomSheet();
            });
        int openTabs = Math.max(1, browserTabs.size());
        addMenuQuickTile(quickTiles, R.drawable.ms_tab, "Abas",
            "Gerenciar abas, " + openTabs + (openTabs == 1 ? " aba aberta" : " abas abertas"),
            cardSurfaceColor, onSurfaceColor, onSurfaceVariantColor, rippleColor, false, () -> {
                sheet.dismiss();
                showTabsBottomSheet();
            });

        LinearLayout settingsCard = addMenuGroupCard(root, cardSurfaceColor, 0);
        if (!browserVisible) {
            addMenuCardRow(settingsCard, R.drawable.ms_edit_square, "Configurar atalhos", null,
                null, false, 0, true, onSurfaceColor, onSurfaceVariantColor,
                primaryContainerColor, onPrimaryContainerColor, inactiveBadgeColor, () -> {
                    sheet.dismiss();
                    showShortcutMenu(null, false);
                });
            addMenuCardDivider(settingsCard, dividerColor);
        }
        addMenuCardRow(settingsCard, R.drawable.ms_settings, "Configurações", null,
            null, false, 0, true, onSurfaceColor, onSurfaceVariantColor,
            primaryContainerColor, onPrimaryContainerColor, inactiveBadgeColor, () -> {
                sheet.dismiss();
                toolsOpenedFromBrowser = browserVisible;
                showScreen(3);
            });

        NestedScrollView scroll = new NestedScrollView(this);
        scroll.setFillViewport(false);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(root, new FrameLayout.LayoutParams(-1, -2));
        sheet.setContentView(scroll);
        sheet.show();
        View sheetSurface = sheet.findViewById(com.google.android.material.R.id.design_bottom_sheet);
        if (sheetSurface != null) {
            sheetSurface.setBackgroundTintList(ColorStateList.valueOf(surfaceColor));
        }
        sheet.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        sheet.getBehavior().setSkipCollapsed(true);
    }

    private LinearLayout addMenuGroupCard(LinearLayout parent, int cardSurfaceColor, int bottomMarginDp) {
        MaterialCardView card = new MaterialCardView(this);
        card.setRadius(dp(16));
        card.setCardElevation(0f);
        card.setMaxCardElevation(0f);
        card.setStrokeWidth(0);
        card.setCardBackgroundColor(cardSurfaceColor);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        card.addView(content, new FrameLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = dp(bottomMarginDp);
        parent.addView(card, params);
        return content;
    }

    private View addMenuCardDivider(LinearLayout parent, int dividerColor) {
        View divider = new View(this);
        divider.setBackgroundColor(dividerColor);
        parent.addView(divider, new LinearLayout.LayoutParams(-1, Math.max(1, dp(0.75f))));
        return divider;
    }

    private void applyMenuRowRipple(View target) {
        TypedValue ripple = new TypedValue();
        if (getTheme().resolveAttribute(android.R.attr.selectableItemBackground, ripple, true)) {
            target.setBackgroundResource(ripple.resourceId);
        }
    }

    private void addMenuTopAction(LinearLayout parent, int iconRes, String label, String description,
        boolean enabled, int onSurfaceColor, int rippleColor, final Runnable action) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER);
        item.setMinimumHeight(dp(56));
        item.setPadding(dp(4), dp(8), dp(4), dp(8));
        if (enabled) {
            GradientDrawable mask = new GradientDrawable();
            mask.setShape(GradientDrawable.RECTANGLE);
            mask.setCornerRadius(dp(12));
            mask.setColor(Color.WHITE);
            item.setBackground(new RippleDrawable(ColorStateList.valueOf(rippleColor), null, mask));
            item.setClickable(true);
            item.setFocusable(true);
            item.setContentDescription(description);
            item.setOnClickListener(v -> action.run());
        } else {
            item.setEnabled(false);
            item.setAlpha(0.38f);
            item.setContentDescription(description + ". Indisponível");
        }
        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setImageTintList(ColorStateList.valueOf(onSurfaceColor));
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        item.addView(icon, new LinearLayout.LayoutParams(dp(24), dp(24)));

        TextView text = new TextView(this);
        text.setText(label);
        text.setTextSize(12);
        text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        text.setTextColor(onSurfaceColor);
        text.setGravity(Gravity.CENTER);
        text.setMaxLines(1);
        text.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(-1, -2);
        textParams.topMargin = dp(4);
        item.addView(text, textParams);

        parent.addView(item, new LinearLayout.LayoutParams(0, -2, 1f));
    }

    private void addMenuQuickTile(LinearLayout parent, int iconRes, String label, String description,
        int cardSurfaceColor, int onSurfaceColor, int onSurfaceVariantColor, int rippleColor,
        boolean addEndGap, final Runnable action) {
        MaterialCardView tile = new MaterialCardView(this);
        tile.setRadius(dp(12));
        tile.setCardElevation(0f);
        tile.setMaxCardElevation(0f);
        tile.setStrokeWidth(0);
        tile.setCardBackgroundColor(cardSurfaceColor);
        tile.setRippleColor(ColorStateList.valueOf(rippleColor));
        tile.setClickable(true);
        tile.setFocusable(true);
        tile.setContentDescription(description);
        tile.setOnClickListener(v -> action.run());

        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setGravity(Gravity.CENTER);
        inner.setMinimumHeight(dp(72));
        inner.setPadding(dp(4), dp(12), dp(4), dp(12));

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setImageTintList(ColorStateList.valueOf(onSurfaceVariantColor));
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        inner.addView(icon, new LinearLayout.LayoutParams(dp(24), dp(24)));

        TextView text = new TextView(this);
        text.setText(label);
        text.setTextSize(12);
        text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        text.setTextColor(onSurfaceColor);
        text.setGravity(Gravity.CENTER);
        text.setMaxLines(1);
        text.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(-1, -2);
        textParams.topMargin = dp(6);
        inner.addView(text, textParams);

        tile.addView(inner, new FrameLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams tileParams = new LinearLayout.LayoutParams(0, -2, 1f);
        if (addEndGap) tileParams.setMarginEnd(dp(8));
        parent.addView(tile, tileParams);
    }

    private void addMenuCardRow(LinearLayout parent, int iconRes, String title, String subtitle,
        String badgeText, boolean badgeActive, int trailingIconRes, boolean enabled,
        int onSurfaceColor, int onSurfaceVariantColor, int primaryContainerColor,
        int onPrimaryContainerColor, int inactiveBadgeColor, final Runnable action) {
        LinearLayout row = createMenuCardRowView(iconRes, title, subtitle, badgeText, badgeActive,
            trailingIconRes, enabled, onSurfaceColor, onSurfaceVariantColor,
            primaryContainerColor, onPrimaryContainerColor, inactiveBadgeColor, null, null);
        if (enabled && action != null) {
            row.setOnClickListener(v -> action.run());
        }
        parent.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }

    private LinearLayout createMenuCardRowView(int iconRes, String title, String subtitle,
        String badgeText, boolean badgeActive, int trailingIconRes, boolean enabled,
        int onSurfaceColor, int onSurfaceVariantColor, int primaryContainerColor,
        int onPrimaryContainerColor, int inactiveBadgeColor, ImageView[] trailingOut, ImageView[] leadingOut) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(subtitle == null ? 52 : 58));
        row.setPadding(dp(16), dp(12), dp(16), dp(12));
        if (enabled) {
            applyMenuRowRipple(row);
            row.setClickable(true);
            row.setFocusable(true);
        } else {
            row.setEnabled(false);
            row.setAlpha(0.38f);
            row.setContentDescription(title + ". Abra uma página para usar esta ação");
        }

        ImageView leading = new ImageView(this);
        leading.setImageResource(iconRes);
        leading.setImageTintList(ColorStateList.valueOf(onSurfaceVariantColor));
        leading.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(leading, new LinearLayout.LayoutParams(dp(24), dp(24)));
        if (leadingOut != null && leadingOut.length > 0) leadingOut[0] = leading;

        LinearLayout textBox = new LinearLayout(this);
        textBox.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams textBoxParams = new LinearLayout.LayoutParams(0, -2, 1f);
        textBoxParams.setMarginStart(dp(16));
        TextView titleView = new TextView(this);
        titleView.setText(title);
        titleView.setTextSize(15);
        titleView.setTextColor(onSurfaceColor);
        titleView.setMaxLines(1);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        textBox.addView(titleView, new LinearLayout.LayoutParams(-1, -2));
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView subView = new TextView(this);
            subView.setText(subtitle);
            subView.setTextSize(12);
            subView.setTextColor(onSurfaceVariantColor);
            subView.setMaxLines(1);
            subView.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams subParams = new LinearLayout.LayoutParams(-1, -2);
            subParams.topMargin = dp(2);
            textBox.addView(subView, subParams);
        }
        row.addView(textBox, textBoxParams);

        if (badgeText != null && !badgeText.isEmpty()) {
            TextView badge = new TextView(this);
            badge.setText(badgeText);
            badge.setTextSize(12);
            badge.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            badge.setTextColor(badgeActive ? onPrimaryContainerColor : onSurfaceVariantColor);
            badge.setPadding(dp(10), dp(4), dp(10), dp(4));
            GradientDrawable badgeBg = new GradientDrawable();
            badgeBg.setShape(GradientDrawable.RECTANGLE);
            badgeBg.setCornerRadius(dp(8));
            badgeBg.setColor(badgeActive ? primaryContainerColor : inactiveBadgeColor);
            badge.setBackground(badgeBg);
            LinearLayout.LayoutParams badgeParams = new LinearLayout.LayoutParams(-2, -2);
            badgeParams.setMarginStart(dp(12));
            row.addView(badge, badgeParams);
        }

        if (trailingIconRes != 0) {
            ImageView trailing = new ImageView(this);
            trailing.setImageResource(trailingIconRes);
            trailing.setImageTintList(ColorStateList.valueOf(onSurfaceVariantColor));
            trailing.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams trailingParams = new LinearLayout.LayoutParams(dp(22), dp(22));
            trailingParams.setMarginStart(dp(12));
            row.addView(trailing, trailingParams);
            if (trailingOut != null && trailingOut.length > 0) trailingOut[0] = trailing;
        }

        return row;
    }

    private void addMenuSheetRow(LinearLayout parent, int iconRes, String label, boolean enabled, final Runnable action) {
        MaterialButton row = new MaterialButton(this, null,
            com.google.android.material.R.attr.materialButtonOutlinedStyle);
        row.setAllCaps(false);
        row.setText(label);
        row.setTextSize(14);
        row.setTextColor(themeColor(com.google.android.material.R.attr.colorOnSurface, R.color.snav_on_surface));
        row.setIconResource(iconRes);
        row.setIconTint(android.content.res.ColorStateList.valueOf(themeColor(com.google.android.material.R.attr.colorOnSurfaceVariant, R.color.snav_on_surface_variant)));
        row.setIconGravity(MaterialButton.ICON_GRAVITY_START);
        row.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        row.setStrokeWidth(0);
        row.setCornerRadius(dp(16));
        row.setBackgroundTintList(android.content.res.ColorStateList.valueOf(themeColor(com.google.android.material.R.attr.colorSurface, R.color.snav_surface)));
        row.setEnabled(enabled);
        row.setAlpha(enabled ? 1f : 0.38f);
        if (!enabled) row.setContentDescription(label + (label.contains("privada") ? ". Indisponível" : ". Abra uma página para usar esta ação"));
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { action.run(); }
        });
        parent.addView(row, new LinearLayout.LayoutParams(-1, dp(56)));
    }

    private void setupAdaptiveWidths() {
        linear1.addOnLayoutChangeListener((view, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            if (right - left <= 0) return;
            int homeWidth = Math.max(1, Math.min(dp(600), right - left - dp(32)));
            if (homeTopBar != null) resizeCentered(homeTopBar, homeWidth);
            resizeCentered((View) homeShortcuts.getParent(), homeWidth);
            int searchWidth = Math.max(1, Math.min(dp(640), right - left));
            if (searchTopBar != null) resizeCentered(searchTopBar, searchWidth);
            if (searchSuggestionsContainer != null) resizeCentered(searchSuggestionsContainer, searchWidth);
            View tools = findViewById(R.id.linear33);
            android.view.ViewGroup.LayoutParams params = tools.getLayoutParams();
            int toolsWidth = Math.min(dp(720), right - left);
            if (params.width != toolsWidth) {
                params.width = toolsWidth;
                if (params instanceof FrameLayout.LayoutParams) ((FrameLayout.LayoutParams) params).gravity = Gravity.CENTER_HORIZONTAL;
                tools.setLayoutParams(params);
            }
        });
    }

    private void resizeCentered(View view, int width) {
        android.view.ViewGroup.LayoutParams params = view.getLayoutParams();
        if (params.width != width) { params.width = width; view.setLayoutParams(params); }
    }

    private void setupSettingsSearch() {
        settingsSearch = new SettingsSearchController(this, findViewById(R.id.settings_search_bar),
            findViewById(R.id.settings_search_view), findViewById(R.id.settings_search_results), this::settingsSearchEntries);
    }

    private List<SettingsSearchController.Entry> settingsSearchEntries() {
        List<SettingsSearchController.Entry> entries = new ArrayList<>();
        LinearLayout parent = findViewById(R.id.linear33);
        if (parent == null || isFinishing() || isDestroyed()) return entries;
        for (java.util.Map.Entry<String, LinearLayout> destination : settingsCategories.entrySet()) {
            LinearLayout contents = destination.getValue();
            String title = destination.getKey();
            entries.add(new SettingsSearchController.Entry(title, "Configurações", "",
                () -> openToolDestinationPanel(parent, contents, title)));
            collectSettingsSearchEntries(contents, title, "", entries, target -> {
                openToolDestinationPanel(parent, contents, title);
                focusSettingSearchResult(target);
            }, true);
        }
        collectSettingsSearchEntries(parent, "Configurações", "", entries, this::focusSettingSearchResult, true);
        java.util.LinkedHashMap<String, SettingsSearchController.Entry> unique = new java.util.LinkedHashMap<>();
        for (SettingsSearchController.Entry entry : entries) unique.putIfAbsent(entry.title, entry);
        return new ArrayList<>(unique.values());
    }

    private void collectSettingsSearchEntries(View view, String section, String context,
            List<SettingsSearchController.Entry> entries, java.util.function.Consumer<View> navigate, boolean root) {
        if (view == null || (!root && view.getVisibility() != View.VISIBLE)) return;
        if (view.getId() == R.id.settings_toolbar) return;
        if (view.isEnabled() && (view.hasOnClickListeners() || view instanceof android.widget.CompoundButton)) {
            ArrayList<String> labels = new ArrayList<>();
            collectSettingLabels(view, labels);
            if (!labels.isEmpty()) entries.add(new SettingsSearchController.Entry(labels.get(0), section,
                context + " " + android.text.TextUtils.join(" ", labels), () -> navigate.accept(view)));
            return;
        }
        if (view instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) view;
            if (group.getChildCount() > 0 && group.getChildAt(0) instanceof TextView && !group.getChildAt(0).isClickable())
                context += " " + ((TextView) group.getChildAt(0)).getText();
            for (int i = 0; i < group.getChildCount(); i++)
                collectSettingsSearchEntries(group.getChildAt(i), section, context, entries, navigate, false);
        }
    }

    private void collectSettingLabels(View view, List<String> labels) {
        if (view instanceof TextView && ((TextView) view).getText().length() > 0) labels.add(((TextView) view).getText().toString());
        if (view instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) collectSettingLabels(group.getChildAt(i), labels);
        }
    }

    private void focusSettingSearchResult(View target) {
        target.post(() -> {
            android.graphics.Rect rectangle = new android.graphics.Rect(0, 0, target.getWidth(), target.getHeight());
            target.requestRectangleOnScreen(rectangle, false);
            target.setFocusableInTouchMode(true);
            target.requestFocus();
        });
    }

    private Locale userTranslationLocale() {
        return getResources().getConfiguration().getLocales().isEmpty() ? Locale.getDefault()
            : getResources().getConfiguration().getLocales().get(0);
    }

    private void refreshTranslationOffer() {
        if (translationOffers == null || geckoEngine == null || isDestroyed()) return;
        translationOffers.sync(geckoEngine.getSession(), geckoEngine.getCurrentUri(),
            !isPrivateTab() && activityResumed && activePanel == null && tela2.getVisibility() == View.VISIBLE
                && !isSearchScreenVisible() && !isInBrowserFullScreenOrPip()
                && !readerMode && !readerModePending && hasUsablePage());
    }

    private void setupTranslationOffers() {
        translationOffers = new TranslationOfferController(this, findViewById(R.id.translation_offer_host), Dados,
            this::userTranslationLocale, new TranslationOfferController.Backend() {
                @Override public void languages(java.util.function.Consumer<TranslationsController.RuntimeTranslation.TranslationSupport> success, Runnable failure) {
                    ensureTranslationThread();
                    translationHandler.post(() -> TranslationsController.RuntimeTranslation.listSupportedLanguages().accept(
                        result -> runOnUiThread(() -> success.accept(result)), error -> runOnUiThread(failure)));
                }
                @Override public void translate(GeckoSession source, String from, String to, java.util.function.BooleanSupplier valid, Runnable success, Runnable failure) {
                    ensureTranslationThread();
                    translationHandler.post(() -> {
                        if (!valid.getAsBoolean()) return;
                        try {
                            source.getSessionTranslation().translate(from, to,
                                new TranslationsController.SessionTranslation.TranslationOptions.Builder().downloadModel(true).build()).accept(
                                    result -> runOnUiThread(success), error -> runOnUiThread(failure));
                        } catch (RuntimeException error) { runOnUiThread(failure); }
                    });
                }
            });
    }

    private void setupToolDestinations() {
        LinearLayout tools = findViewById(R.id.linear33);
        LinearLayout appearance = findViewById(R.id.tools_appearance);
        LinearLayout privacy = findViewById(R.id.tools_privacy);
        View defaultBrowser = findViewById(R.id.button_default_browser);
        View defaultStatus = findViewById(R.id.default_browser_status);
        View extensions = findViewById(R.id.button_extensions);
        for (View retained : new View[]{appearance, privacy, defaultBrowser, defaultStatus, extensions})
            ((android.view.ViewGroup) retained.getParent()).removeView(retained);
        tools.removeAllViews();

        LinearLayout general = addSettingsCategory(tools, "Geral", "Navegador padrão e página inicial", R.drawable.ms_home, null);
        general.addView(defaultBrowser); general.addView(defaultStatus);
        addPreferenceRow(general, R.drawable.ms_home, "Página inicial", "A tela inicial do Snav reúne pesquisa e atalhos. Configure os atalhos na própria tela inicial.", null);
        addSettingsCategory(tools, "Aparência", "Escurecimento e cores do dispositivo", R.drawable.ms_palette, appearance);
        View searchPreference = createPreferenceRow(R.drawable.ms_search, "Pesquisa",
            "Mecanismo padrão: " + SearchEngine.fromId(Dados.getString(SearchEngine.PREFERENCE, "google")).label, this::chooseSearchEngine);
        searchEngineSummary = searchPreference.findViewWithTag("preference_summary");
        tools.addView(searchPreference, new LinearLayout.LayoutParams(-1, -2));
        addSettingsCategory(tools, "Privacidade", "Rastreamento, cookies e dados de navegação", R.drawable.ms_privacy_tip, privacy);
        privacy.addView(createNavigationPreferenceRow(R.drawable.ms_shield, "Proteção aprimorada contra rastreamento",
            "Normal, Rigoroso ou Personalizado · cookies, exceções e estatísticas", this::showTrackingProtectionSettings), 0);
        LinearLayout security = addSettingsCategory(tools, "Segurança", "Proteções e permissões de sites", R.drawable.ms_shield, null);
        addPreferenceRow(security, R.drawable.ms_lock, "Conexões HTTPS", "Conexões HTTP e certificados inválidos não podem ser ignorados.", null);
        LinearLayout permissions = (LinearLayout) privacy.findViewWithTag("snav_permissions");
        privacy.removeView(permissions);
        security.addView(permissions);
        tools.addView(createNavigationPreferenceRow(R.drawable.ms_download, "Downloads", "Gerenciar arquivos baixados e armazenamento", this::showDownloadsBottomSheet), new LinearLayout.LayoutParams(-1, -2));
        LinearLayout notifications = addSettingsCategory(tools, "Notificações", "Solicitações de notificações dos sites", R.drawable.ms_notifications, null);
        // Move the existing, persisted gate. It does not grant site or Android consent.
        for (int i = permissions.getChildCount() - 1; i >= 0; i--) {
            View child = permissions.getChildAt(i);
            if ("allow_site_notifications".equals(child.getTag())) {
                permissions.removeView(child); notifications.addView(child);
            }
        }
        addPreferenceRow(notifications, R.drawable.ms_info, "Consentimento por site", "Ativar solicitações não concede notificações automaticamente. Cada site ainda exige confirmação e permissão do Android.", null);
        LinearLayout advanced = addSettingsCategory(tools, "Avançado", "JavaScript, extensões e diagnóstico", R.drawable.ms_build, null);
        View javascript = privacy.findViewById(R.id.linear_JavaScript);
        privacy.removeView(javascript); advanced.addView(javascript);
        advanced.addView(extensions);
        LinearLayout about = addSettingsCategory(tools, "Sobre o Snav", "Versão, informações e créditos", R.drawable.ms_info, null);
        String version;
        try { version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; }
        catch (android.content.pm.PackageManager.NameNotFoundException error) { version = "Indisponível"; }
        addPreferenceRow(about, R.drawable.ms_info, "Snav Browser", "Versão " + version, null);
        addPreferenceRow(about, R.drawable.ms_web, "GeckoView", "Motor de navegação da Mozilla · licenças dos componentes em seus respectivos projetos.", null);
        addPreferenceRow(about, R.drawable.ms_palette, "Material Components e Material Symbols", "Componentes e ícones do Google · Apache License 2.0.", null);
        // These attribution labels need no repeated glyphs. Retain the original
        // ImageViews and their measured slots so text alignment/spacing does not move.
        for (int i = 0; i < about.getChildCount(); i++) {
            View leading = ((ViewGroup) about.getChildAt(i)).getChildAt(0);
            if (leading instanceof ImageView) ((ImageView) leading).setImageDrawable(null);
        }
        defaultBrowser.setOnClickListener(v -> requestDefaultBrowser());
        updateDefaultBrowserStatus();
        normalizeSettingsControls(appearance);
        normalizeSettingsControls(privacy);
        normalizeSettingsControls(security);
        normalizeSettingsControls(notifications);
        normalizeSettingsControls(advanced);
    }

    private LinearLayout addSettingsCategory(LinearLayout tools, String title, String summary, int icon, LinearLayout contents) {
        if (contents == null) {
            contents = new LinearLayout(this);
            contents.setOrientation(LinearLayout.VERTICAL);
        }
        contents.setVisibility(View.GONE);
        tools.addView(contents, new LinearLayout.LayoutParams(-1, -2));
        settingsCategories.put(title, contents);
        addToolDestination(tools, contents, title, summary, icon, tools);
        return contents;
    }

    private void normalizeSettingsControls(View view) {
        android.view.ViewGroup.LayoutParams params = view.getLayoutParams();
        if (view.isClickable()) {
            view.setMinimumHeight(Math.max(view.getMinimumHeight(), dp(56)));
            if (params != null && params.height > 0) { params.height = -2; view.setLayoutParams(params); }
        }
        if (params != null && params.height > 0 && view instanceof android.view.ViewGroup) {
            params.height = -2; view.setLayoutParams(params);
        }
        if (view instanceof MaterialSwitch) {
            MaterialSwitch toggle = (MaterialSwitch) view;
            toggle.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyLarge);
            toggle.setMinHeight(dp(56));
            if (params != null) { params.height = -2; view.setLayoutParams(params); }
        }
        if (view instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) normalizeSettingsControls(group.getChildAt(i));
        }
    }

    private void hideSettingHeading(LinearLayout parent, View contents) {
        int index = parent.indexOfChild(contents);
        if (index > 0 && parent.getChildAt(index - 1) instanceof TextView) {
            parent.getChildAt(index - 1).setVisibility(View.GONE);
        }
    }

    private boolean isDefaultBrowser() {
        if (Build.VERSION.SDK_INT >= 29) {
            android.app.role.RoleManager roles = getSystemService(android.app.role.RoleManager.class);
            if (roles != null && roles.isRoleAvailable(android.app.role.RoleManager.ROLE_BROWSER)) {
                return roles.isRoleHeld(android.app.role.RoleManager.ROLE_BROWSER);
            }
        }
        Intent probe = new Intent(Intent.ACTION_VIEW, Uri.parse("http://example.com/"))
            .addCategory(Intent.CATEGORY_BROWSABLE);
        android.content.pm.ResolveInfo resolved = getPackageManager().resolveActivity(
            probe, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
        return resolved != null && resolved.activityInfo != null
            && getPackageName().equals(resolved.activityInfo.packageName);
    }

    private void updateDefaultBrowserStatus() {
        TextView status = findViewById(R.id.default_browser_status);
        MaterialButton button = findViewById(R.id.button_default_browser);
        if (status == null || button == null) return;
        boolean selected = isDefaultBrowser();
        status.setText(selected ? "O Snav é o navegador padrão deste dispositivo."
            : "O Snav não está definido como navegador padrão.");
        button.setText(selected ? "Alterar navegador padrão" : "Definir navegador padrão");
    }

    private void requestDefaultBrowser() {
        try {
            if (Build.VERSION.SDK_INT >= 29 && !isDefaultBrowser()) {
                android.app.role.RoleManager roles = getSystemService(android.app.role.RoleManager.class);
                if (roles != null && roles.isRoleAvailable(android.app.role.RoleManager.ROLE_BROWSER)) {
                    startActivityForResult(roles.createRequestRoleIntent(android.app.role.RoleManager.ROLE_BROWSER), REQUEST_DEFAULT_BROWSER);
                    return;
                }
            }
            // Android 8/9 and devices without the browser role use system settings.
            startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS));
        } catch (ActivityNotFoundException | SecurityException e) {
            showFeedback("Abra as configurações do Android para escolher o navegador padrão.", com.google.android.material.snackbar.Snackbar.LENGTH_LONG);
        }
    }

    private void addToolDestination(LinearLayout parent, LinearLayout contents, String title,
                                    String summary, int icon, LinearLayout group) {
        int index = parent.indexOfChild(contents);
        if (index < 0) return;
        hideSettingHeading(parent, contents);
        contents.setVisibility(View.GONE);
        View row = createNavigationPreferenceRow(icon, title, summary,
            () -> openToolDestinationPanel(parent, contents, title));
        group.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }

    /** Flat MD3 list item. A null action is informational, never a fake setting. */
    View createPreferenceRow(int icon, String title, String summary, Runnable action) {
        return createPreferenceRow(icon, title, summary, action, null);
    }

    View createPreferenceRow(int icon, String title, String summary, Runnable action, ImageView[] leadingOut) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(summary == null ? 56 : 72));
        row.setPadding(dp(16), dp(12), dp(16), dp(12));
        if (icon != 0) {
            ImageView leading = new ImageView(this);
            leading.setImageResource(icon);
            leading.setImageTintList(ColorStateList.valueOf(themeColor(
                com.google.android.material.R.attr.colorOnSurfaceVariant, R.color.snav_on_surface_variant)));
            leading.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(24), dp(24));
            iconParams.setMarginEnd(dp(16));
            row.addView(leading, iconParams);
            if (leadingOut != null && leadingOut.length > 0) leadingOut[0] = leading;
        }
        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        TextView headline = new com.google.android.material.textview.MaterialTextView(this);
        androidx.core.widget.TextViewCompat.setTextAppearance(headline,
            com.google.android.material.R.style.TextAppearance_Material3_BodyLarge);
        headline.setText(title);
        headline.setTextColor(themeColor(com.google.android.material.R.attr.colorOnSurface, R.color.snav_on_surface));
        labels.addView(headline, new LinearLayout.LayoutParams(-1, -2));
        if (summary != null) {
            TextView supporting = new com.google.android.material.textview.MaterialTextView(this);
            androidx.core.widget.TextViewCompat.setTextAppearance(supporting,
                com.google.android.material.R.style.TextAppearance_Material3_BodyMedium);
            supporting.setTag("preference_summary");
            supporting.setText(summary);
            supporting.setTextColor(themeColor(com.google.android.material.R.attr.colorOnSurfaceVariant,
                R.color.snav_on_surface_variant));
            labels.addView(supporting, new LinearLayout.LayoutParams(-1, -2));
        }
        row.addView(labels, new LinearLayout.LayoutParams(0, -2, 1f));
        if (action != null) {
            applyMenuRowRipple(row);
            row.setFocusable(true);
            row.setOnClickListener(v -> action.run());

        }
        return row;
    }

    private View createNavigationPreferenceRow(int icon, String title, String summary, Runnable action) {
        LinearLayout row = (LinearLayout) createPreferenceRow(icon, title, summary, action);
            ImageView trailing = new ImageView(this);
            trailing.setImageResource(R.drawable.ms_chevron_right);
            trailing.setImageTintList(ColorStateList.valueOf(themeColor(com.google.android.material.R.attr.colorOnSurfaceVariant, R.color.snav_on_surface_variant)));
            trailing.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams trailingParams = new LinearLayout.LayoutParams(dp(24), dp(24));
            trailingParams.setMarginStart(dp(16));
            row.addView(trailing, trailingParams);
        return row;
    }

    void addPreferenceRow(LinearLayout parent, int icon, String title, String summary, Runnable action) {
        parent.addView(createPreferenceRow(icon, title, summary, action), new LinearLayout.LayoutParams(-1, -2));
    }

    void addPreferenceHeading(LinearLayout parent, String title) {
        TextView heading = new TextView(this);
        androidx.core.widget.TextViewCompat.setTextAppearance(heading,
            com.google.android.material.R.style.TextAppearance_Material3_TitleSmall);
        heading.setText(title);
        heading.setTextColor(themeColor(androidx.appcompat.R.attr.colorPrimary, R.color.snav_accent));
        heading.setPadding(dp(16), dp(24), dp(16), dp(8));
        androidx.core.view.ViewCompat.setAccessibilityHeading(heading, true);
        parent.addView(heading, new LinearLayout.LayoutParams(-1, -2));
    }

    View createEmptyState(int icon, String title, String summary) {
        LinearLayout empty = new LinearLayout(this);
        empty.setOrientation(LinearLayout.VERTICAL);
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(dp(24), dp(32), dp(24), dp(32));
        ImageView image = new ImageView(this);
        image.setImageResource(icon);
        image.setImageTintList(ColorStateList.valueOf(themeColor(
            com.google.android.material.R.attr.colorOnSurfaceVariant, R.color.snav_on_surface_variant)));
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        empty.addView(image, new LinearLayout.LayoutParams(dp(48), dp(48)));
        TextView headline = new TextView(this);
        androidx.core.widget.TextViewCompat.setTextAppearance(headline,
            com.google.android.material.R.style.TextAppearance_Material3_TitleMedium);
        headline.setText(title);
        headline.setGravity(Gravity.CENTER);
        headline.setTextColor(themeColor(com.google.android.material.R.attr.colorOnSurface, R.color.snav_on_surface));
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(-1, -2);
        titleParams.topMargin = dp(16);
        empty.addView(headline, titleParams);
        TextView supporting = new TextView(this);
        androidx.core.widget.TextViewCompat.setTextAppearance(supporting,
            com.google.android.material.R.style.TextAppearance_Material3_BodyMedium);
        supporting.setText(summary);
        supporting.setGravity(Gravity.CENTER);
        supporting.setTextColor(themeColor(com.google.android.material.R.attr.colorOnSurfaceVariant,
            R.color.snav_on_surface_variant));
        LinearLayout.LayoutParams summaryParams = new LinearLayout.LayoutParams(-1, -2);
        summaryParams.topMargin = dp(8);
        empty.addView(supporting, summaryParams);
        return empty;
    }

    private void openToolDestinationPanel(LinearLayout parent, LinearLayout contents, String title) {
        if (activePanel != null) {
            activePanel.dismiss();
        }
        int originalIndex = parent.indexOfChild(contents);
        if (originalIndex < 0) return;
        parent.removeView(contents);
        contents.setVisibility(View.VISIBLE);
        BrowserPanel panel = new BrowserPanel(title);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(false);
        contents.setPadding(dp(8), dp(8), dp(8), dp(24));
        scroll.addView(contents, new ScrollView.LayoutParams(-1, -2));
        panel.setContentView(scroll);
        panel.setOnDismissListener(ignored -> {
            scroll.removeView(contents);
            contents.setVisibility(View.GONE);
            parent.addView(contents, Math.min(originalIndex, parent.getChildCount()));
            updateHomePrivacyPill();
        });
        panel.show();
    }

    private BrowserPanel activePanel;

    /** A normal in-activity destination, preserving the Gecko session beneath it. */
    final class BrowserPanel {
        final LinearLayout frame = new LinearLayout(MainActivity.this);
        final com.google.android.material.appbar.MaterialToolbar toolbar;
        Runnable onDismiss;
        java.util.function.BooleanSupplier backHandler;
        BrowserPanel(String title) {
            frame.setOrientation(LinearLayout.VERTICAL);
            frame.setBackgroundColor(themeColor(com.google.android.material.R.attr.colorSurface, R.color.snav_surface));
            frame.setClickable(true);
            toolbar = new com.google.android.material.appbar.MaterialToolbar(MainActivity.this);
            toolbar.setTitle(title);
            toolbar.setNavigationIcon(R.drawable.ms_arrow_back);
            toolbar.setNavigationIconTint(themeColor(com.google.android.material.R.attr.colorOnSurface, R.color.snav_on_surface));
            toolbar.setNavigationContentDescription("Voltar");
            toolbar.setNavigationOnClickListener(v -> dismiss());
            toolbar.setMinimumHeight(dp(56));
            frame.addView(toolbar, new LinearLayout.LayoutParams(-1, -2));
        }
        void setContentView(View content) {
            FrameLayout container = new FrameLayout(MainActivity.this);
            FrameLayout.LayoutParams contentParams = new FrameLayout.LayoutParams(-1, -1, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
            container.addView(content, contentParams);
            container.addOnLayoutChangeListener((view, l, t, r, b, ol, ot, oright, ob) -> {
                int width = Math.min(dp(720), r - l);
                if (width > 0 && contentParams.width != width) { contentParams.width = width; content.setLayoutParams(contentParams); }
            });
            frame.addView(container, new LinearLayout.LayoutParams(-1, 0, 1));
        }
        void setOnDismissListener(android.content.DialogInterface.OnDismissListener listener) {
            onDismiss = () -> listener.onDismiss(null);
        }
        void setBackHandler(java.util.function.BooleanSupplier handler) {
            backHandler = handler;
        }
        boolean handleBack() {
            return backHandler != null && backHandler.getAsBoolean();
        }
        void show() {
            if (isInBrowserFullScreenOrPip()) exitBrowserFullScreen();
            if (activePanel != null) activePanel.dismiss();
            activePanel = this;
            updateBrowserActivity();
            android.view.ViewGroup host = findViewById(R.id.snav_snackbar_host);
            if (host.getChildCount() > 0) host.getChildAt(0).setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            host.addView(frame,
                new android.view.ViewGroup.LayoutParams(-1, -1));
            frame.setFocusableInTouchMode(true);
            frame.requestFocus();
        }
        boolean isShowing() { return activePanel == this; }
        void dismiss() {
            if (activePanel != this) return;
            activePanel = null;
            if (frame.getParent() instanceof android.view.ViewGroup) {
                android.view.ViewGroup host = (android.view.ViewGroup) frame.getParent();
                host.removeView(frame);
                if (host.getChildCount() > 0) host.getChildAt(0).setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
            }
            if (onDismiss != null) onDismiss.run();
            updateBrowserActivity();
        }
    }

    private void showTabsBottomSheet() {
        if (isFinishing() || isDestroyed()) return;
        if (browserTabs.isEmpty()) {
            browserTabs.add(new BrowserTab("Nova aba", null, null));
            activeBrowserTab = 0;
        }

        captureActiveTabState();
        captureActiveTabThumbnail(null);

        final int surfaceColor = themeColor(com.google.android.material.R.attr.colorSurface, R.color.snav_surface);
        final int surfaceVariantColor = themeColor(com.google.android.material.R.attr.colorSurfaceVariant, R.color.snav_outline);
        final int onSurfaceColor = themeColor(com.google.android.material.R.attr.colorOnSurface, R.color.snav_on_surface);
        final int onSurfaceVariantColor = themeColor(com.google.android.material.R.attr.colorOnSurfaceVariant, R.color.snav_on_surface_variant);
        final int outlineVariantColor = themeColor(com.google.android.material.R.attr.colorOutlineVariant, R.color.snav_outline);
        final int primaryColor = themeColor(androidx.appcompat.R.attr.colorPrimary, R.color.snav_accent);
        final int onPrimaryColor = themeColor(com.google.android.material.R.attr.colorOnPrimary, R.color.snav_on_surface);
        final int primaryContainerColor = themeColor(com.google.android.material.R.attr.colorPrimaryContainer, R.color.snav_switch_primary_container);
        final int onPrimaryContainerColor = themeColor(com.google.android.material.R.attr.colorOnPrimaryContainer, R.color.snav_on_surface);
        final int errorColor = themeColor(androidx.appcompat.R.attr.colorError, R.color.snav_error);
        final int cardSurfaceColor = androidx.core.graphics.ColorUtils.blendARGB(surfaceColor, surfaceVariantColor, 0.35f);
        final int activeCardSurfaceColor = androidx.core.graphics.ColorUtils.blendARGB(cardSurfaceColor, primaryContainerColor, 0.45f);
        final int previewSurfaceColor = androidx.core.graphics.ColorUtils.blendARGB(surfaceColor, surfaceVariantColor, 0.16f);
        final int menuCardSurfaceColor = androidx.core.graphics.ColorUtils.blendARGB(surfaceColor, surfaceVariantColor, 0.42f);
        final int inactiveStrokeColor = androidx.core.graphics.ColorUtils.setAlphaComponent(outlineVariantColor, 148);
        final int dividerColor = androidx.core.graphics.ColorUtils.setAlphaComponent(outlineVariantColor, 108);
        final int rippleColor = themeColor(android.R.attr.colorControlHighlight, R.color.colorControlHighlight);

        final BrowserPanel sheet = new BrowserPanel("Abas");

        final TextView countBadge = new TextView(this);
        countBadge.setGravity(Gravity.CENTER);
        countBadge.setMinWidth(dp(28));
        countBadge.setMinHeight(dp(26));
        countBadge.setPadding(dp(8), dp(2), dp(8), dp(2));
        countBadge.setTextSize(12);
        countBadge.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        countBadge.setTextColor(onPrimaryContainerColor);
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setShape(GradientDrawable.RECTANGLE);
        badgeBg.setCornerRadius(dp(8));
        badgeBg.setColor(primaryContainerColor);
        badgeBg.setStroke(Math.max(1, dp(1)), androidx.core.graphics.ColorUtils.setAlphaComponent(primaryColor, 110));
        countBadge.setBackground(badgeBg);
        androidx.appcompat.widget.Toolbar.LayoutParams badgeParams =
            new androidx.appcompat.widget.Toolbar.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(26), Gravity.END | Gravity.CENTER_VERTICAL);
        badgeParams.setMarginEnd(dp(16));
        sheet.toolbar.addView(countBadge, badgeParams);

        final boolean[] searchMode = new boolean[]{false};
        final int[] columnCount = new int[]{2};

        final FrameLayout panelRoot = new FrameLayout(this);
        final LinearLayout mainColumn = new LinearLayout(this);
        mainColumn.setOrientation(LinearLayout.VERTICAL);
        panelRoot.addView(mainColumn, new FrameLayout.LayoutParams(-1, -1));

        final LinearLayout searchBarWrap = new LinearLayout(this);
        searchBarWrap.setOrientation(LinearLayout.VERTICAL);
        searchBarWrap.setPadding(dp(16), dp(10), dp(16), dp(8));
        searchBarWrap.setVisibility(View.GONE);

        MaterialCardView searchCard = new MaterialCardView(this);
        searchCard.setRadius(dp(28));
        searchCard.setCardElevation(0f);
        searchCard.setMaxCardElevation(0f);
        searchCard.setStrokeWidth(Math.max(1, dp(1)));
        searchCard.setStrokeColor(inactiveStrokeColor);
        searchCard.setCardBackgroundColor(cardSurfaceColor);

        LinearLayout searchRow = new LinearLayout(this);
        searchRow.setOrientation(LinearLayout.HORIZONTAL);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        searchRow.setMinimumHeight(dp(52));
        searchRow.setPadding(dp(4), 0, dp(4), 0);

        final ImageButton searchBackButton = createTabsIconButton(
            R.drawable.ms_arrow_back, "Sair da pesquisa em abas", onSurfaceColor, rippleColor);
        searchRow.addView(searchBackButton, new LinearLayout.LayoutParams(dp(48), dp(48)));

        final EditText searchInput = new EditText(this);
        searchInput.setHint("Pesquisar em abas");
        searchInput.setHintTextColor(onSurfaceVariantColor);
        searchInput.setTextColor(onSurfaceColor);
        searchInput.setTextSize(16);
        searchInput.setSingleLine(true);
        searchInput.setBackground(null);
        searchInput.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        searchInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        searchInput.setPadding(dp(4), 0, dp(4), 0);
        searchRow.addView(searchInput, new LinearLayout.LayoutParams(0, dp(48), 1f));

        final ImageButton clearSearchButton = createTabsIconButton(
            R.drawable.ms_close, "Limpar pesquisa", onSurfaceVariantColor, rippleColor);
        clearSearchButton.setVisibility(View.GONE);
        searchRow.addView(clearSearchButton, new LinearLayout.LayoutParams(dp(48), dp(48)));

        searchCard.addView(searchRow, new FrameLayout.LayoutParams(-1, -2));
        searchBarWrap.addView(searchCard, new LinearLayout.LayoutParams(-1, -2));
        mainColumn.addView(searchBarWrap, new LinearLayout.LayoutParams(-1, -2));

        final NestedScrollView scroll = new NestedScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setPadding(dp(16), dp(12), dp(16), dp(96));

        final FrameLayout scrollBody = new FrameLayout(this);
        final LinearLayout gridContainer = new LinearLayout(this);
        gridContainer.setOrientation(LinearLayout.VERTICAL);
        scrollBody.addView(gridContainer, new FrameLayout.LayoutParams(-1, -2));

        final LinearLayout emptySearchState = new LinearLayout(this);
        emptySearchState.setOrientation(LinearLayout.VERTICAL);
        emptySearchState.setGravity(Gravity.CENTER);
        emptySearchState.setPadding(dp(24), dp(48), dp(24), dp(48));
        emptySearchState.setVisibility(View.GONE);

        ImageView emptyIcon = new ImageView(this);
        emptyIcon.setImageResource(R.drawable.ms_search);
        emptyIcon.setImageTintList(ColorStateList.valueOf(onSurfaceVariantColor));
        emptyIcon.setAlpha(0.75f);
        emptyIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        emptySearchState.addView(emptyIcon, new LinearLayout.LayoutParams(dp(40), dp(40)));

        TextView emptyTitle = new TextView(this);
        emptyTitle.setText("Nenhum resultado encontrado.");
        emptyTitle.setTextSize(16);
        emptyTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        emptyTitle.setTextColor(onSurfaceColor);
        emptyTitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams emptyTitleParams = new LinearLayout.LayoutParams(-1, -2);
        emptyTitleParams.topMargin = dp(14);
        emptySearchState.addView(emptyTitle, emptyTitleParams);

        TextView emptySubtitle = new TextView(this);
        emptySubtitle.setText("Tente outra pesquisa!");
        emptySubtitle.setTextSize(14);
        emptySubtitle.setTextColor(onSurfaceVariantColor);
        emptySubtitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams emptySubParams = new LinearLayout.LayoutParams(-1, -2);
        emptySubParams.topMargin = dp(4);
        emptySearchState.addView(emptySubtitle, emptySubParams);

        scrollBody.addView(emptySearchState, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        scroll.addView(scrollBody, new FrameLayout.LayoutParams(-1, -1));
        scroll.setOnDragListener((view, event) -> {
            if (!(event.getLocalState() instanceof BrowserTab) || searchMode[0]) return false;
            if (event.getAction() == android.view.DragEvent.ACTION_DRAG_LOCATION) {
                scrollTabsForDrag(scroll, event.getY());
            }
            return true;
        });
        mainColumn.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        final LinearLayout bottomBar = new LinearLayout(this);
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setGravity(Gravity.CENTER_VERTICAL);
        bottomBar.setPadding(dp(16), dp(10), dp(16), dp(16));
        bottomBar.setClipToPadding(false);

        MaterialCardView bottomToolsCard = new MaterialCardView(this);
        bottomToolsCard.setRadius(dp(16));
        bottomToolsCard.setCardElevation(dp(2));
        bottomToolsCard.setMaxCardElevation(dp(2));
        bottomToolsCard.setStrokeWidth(Math.max(1, dp(1)));
        bottomToolsCard.setStrokeColor(inactiveStrokeColor);
        bottomToolsCard.setCardBackgroundColor(cardSurfaceColor);

        LinearLayout bottomToolsRow = new LinearLayout(this);
        bottomToolsRow.setOrientation(LinearLayout.HORIZONTAL);
        bottomToolsRow.setGravity(Gravity.CENTER_VERTICAL);
        bottomToolsRow.setPadding(dp(4), dp(2), dp(4), dp(2));

        final ImageButton searchTabsButton = createTabsIconButton(
            R.drawable.ms_search, "Pesquisar em abas", onSurfaceColor, rippleColor);
        bottomToolsRow.addView(searchTabsButton, new LinearLayout.LayoutParams(dp(48), dp(48)));

        View toolsDivider = new View(this);
        toolsDivider.setBackgroundColor(dividerColor);
        LinearLayout.LayoutParams toolsDivParams = new LinearLayout.LayoutParams(Math.max(1, dp(1)), dp(24));
        toolsDivParams.setMargins(dp(2), 0, dp(2), 0);
        bottomToolsRow.addView(toolsDivider, toolsDivParams);

        final ImageButton moreTabsButton = createTabsIconButton(
            R.drawable.ms_more_vert, "Mais opções de abas", onSurfaceColor, rippleColor);
        bottomToolsRow.addView(moreTabsButton, new LinearLayout.LayoutParams(dp(48), dp(48)));

        bottomToolsCard.addView(bottomToolsRow, new FrameLayout.LayoutParams(-2, -2));
        bottomBar.addView(bottomToolsCard, new LinearLayout.LayoutParams(-2, -2));

        View bottomSpacer = new View(this);
        bottomSpacer.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        bottomBar.addView(bottomSpacer, new LinearLayout.LayoutParams(0, 1, 1f));

        final FloatingActionButton newTabFab = new FloatingActionButton(this);
        newTabFab.setImageResource(R.drawable.ms_add);
        newTabFab.setCustomSize(dp(56));
        newTabFab.setBackgroundTintList(ColorStateList.valueOf(primaryColor));
        newTabFab.setImageTintList(ColorStateList.valueOf(onPrimaryColor));
        newTabFab.setRippleColor(ColorStateList.valueOf(rippleColor));
        newTabFab.setCompatElevation(dp(3));
        newTabFab.setContentDescription("Nova aba");
        bottomBar.addView(newTabFab, new LinearLayout.LayoutParams(-2, -2));

        FrameLayout.LayoutParams bottomBarParams = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        panelRoot.addView(bottomBar, bottomBarParams);

        final FrameLayout overflowOverlay = new FrameLayout(this);
        overflowOverlay.setVisibility(View.GONE);
        overflowOverlay.setClickable(true);
        overflowOverlay.setFocusable(true);
        overflowOverlay.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        overflowOverlay.setOnClickListener(v -> overflowOverlay.setVisibility(View.GONE));

        final MaterialCardView overflowMenuCard = new MaterialCardView(this);
        overflowMenuCard.setRadius(dp(16));
        overflowMenuCard.setCardElevation(dp(6));
        overflowMenuCard.setMaxCardElevation(dp(6));
        overflowMenuCard.setStrokeWidth(Math.max(1, dp(1)));
        overflowMenuCard.setStrokeColor(inactiveStrokeColor);
        overflowMenuCard.setCardBackgroundColor(menuCardSurfaceColor);
        overflowMenuCard.setClickable(true);

        final LinearLayout overflowMenuList = new LinearLayout(this);
        overflowMenuList.setOrientation(LinearLayout.VERTICAL);
        overflowMenuList.setMinimumWidth(dp(224));
        overflowMenuList.setPadding(0, dp(6), 0, dp(6));
        ScrollView overflowMenuScroll = new ScrollView(this);
        overflowMenuScroll.addView(overflowMenuList, new ScrollView.LayoutParams(-1, -2));
        overflowMenuCard.addView(overflowMenuScroll, new FrameLayout.LayoutParams(-1, -2));

        FrameLayout.LayoutParams overflowCardParams =
            new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.START);
        overflowCardParams.setMarginStart(dp(16));
        overflowCardParams.bottomMargin = dp(80);
        overflowCardParams.topMargin = dp(16);
        overflowOverlay.addView(overflowMenuCard, overflowCardParams);
        panelRoot.addView(overflowOverlay, new FrameLayout.LayoutParams(-1, -1));

        final Runnable hideKeyboard = () -> {
            searchInput.clearFocus();
            android.view.inputmethod.InputMethodManager imm =
                (android.view.inputmethod.InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(searchInput.getWindowToken(), 0);
        };

        final Runnable triggerNewTab = () -> {
            overflowOverlay.setVisibility(View.GONE);
            if (browserTabs.size() >= 12) {
                showFeedback("Você pode abrir até 12 abas", com.google.android.material.snackbar.Snackbar.LENGTH_SHORT);
                return;
            }
            hideKeyboard.run();
            sheet.dismiss();
            createBrowserTab();
        };

        final Runnable renderTabs = () -> {
            if (isFinishing() || isDestroyed()) return;
            int totalTabs = Math.max(1, browserTabs.size());
            countBadge.setText(String.valueOf(totalTabs));
            countBadge.setContentDescription(totalTabs == 1 ? "1 aba aberta" : totalTabs + " abas abertas");

            String rawQuery = searchInput.getText() == null ? "" : searchInput.getText().toString();
            clearSearchButton.setVisibility(searchMode[0] && rawQuery.length() > 0 ? View.VISIBLE : View.GONE);

            clearTabCardBindings();
            gridContainer.removeAllViews();

            if (searchMode[0]) {
                String query = rawQuery.trim().toLowerCase(Locale.ROOT);
                if (query.isEmpty()) {
                    emptySearchState.setVisibility(View.GONE);
                    return;
                }
                List<Integer> matchedIndices = new ArrayList<>();
                for (int i = 0; i < browserTabs.size(); i++) {
                    BrowserTab tab = browserTabs.get(i);
                    String titleText = tabDisplayTitle(tab).toLowerCase(Locale.ROOT);
                    String rawUrl = tab.url == null ? "" : tab.url.toLowerCase(Locale.ROOT);
                    String domainText = tabDisplaySubtitle(tab).toLowerCase(Locale.ROOT);
                    if (titleText.contains(query) || rawUrl.contains(query) || domainText.contains(query)) {
                        matchedIndices.add(i);
                    }
                }
                if (matchedIndices.isEmpty()) {
                    emptySearchState.setVisibility(View.VISIBLE);
                    return;
                }
                emptySearchState.setVisibility(View.GONE);
                populateTabCardsGrid(gridContainer, matchedIndices, columnCount[0], false,
                    cardSurfaceColor, activeCardSurfaceColor, previewSurfaceColor,
                    primaryColor, inactiveStrokeColor, onSurfaceColor, onSurfaceVariantColor,
                    rippleColor, index -> {
                        hideKeyboard.run();
                        sheet.dismiss();
                        switchBrowserTab(index);
                    });
            } else {
                emptySearchState.setVisibility(View.GONE);
                List<Integer> allIndices = new ArrayList<>(browserTabs.size());
                for (int i = 0; i < browserTabs.size(); i++) {
                    allIndices.add(i);
                }
                populateTabCardsGrid(gridContainer, allIndices, columnCount[0], true,
                    cardSurfaceColor, activeCardSurfaceColor, previewSurfaceColor,
                    primaryColor, inactiveStrokeColor, onSurfaceColor, onSurfaceVariantColor,
                    rippleColor, index -> {
                        sheet.dismiss();
                        switchBrowserTab(index);
                    });
            }
        };


        final Runnable enterSearchMode = () -> {
            overflowOverlay.setVisibility(View.GONE);
            searchMode[0] = true;
            sheet.toolbar.setVisibility(View.GONE);
            bottomBar.setVisibility(View.GONE);
            scroll.setPadding(dp(16), dp(8), dp(16), dp(24));
            searchBarWrap.setVisibility(View.VISIBLE);
            searchInput.setText("");
            renderTabs.run();
            searchInput.requestFocus();
            searchInput.post(() -> {
                if (isFinishing() || isDestroyed() || !searchInput.isShown()) return;
                android.view.inputmethod.InputMethodManager imm =
                    (android.view.inputmethod.InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
                if (imm != null) {
                    imm.showSoftInput(searchInput, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
                }
            });
        };

        final Runnable exitSearchMode = () -> {
            if (!searchMode[0]) return;
            searchMode[0] = false;
            hideKeyboard.run();
            searchInput.setText("");
            searchBarWrap.setVisibility(View.GONE);
            sheet.toolbar.setVisibility(View.VISIBLE);
            bottomBar.setVisibility(View.VISIBLE);
            scroll.setPadding(dp(16), dp(12), dp(16), dp(96));
            renderTabs.run();
        };

        searchTabsButton.setOnClickListener(v -> enterSearchMode.run());
        searchBackButton.setOnClickListener(v -> exitSearchMode.run());
        clearSearchButton.setOnClickListener(v -> {
            searchInput.setText("");
            searchInput.requestFocus();
        });
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                if (searchMode[0]) renderTabs.run();
            }
        });
        searchInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) {
                hideKeyboard.run();
                return true;
            }
            return false;
        });

        newTabFab.setOnClickListener(v -> triggerNewTab.run());

        moreTabsButton.setOnClickListener(v -> {
            if (overflowOverlay.getVisibility() == View.VISIBLE) {
                overflowOverlay.setVisibility(View.GONE);
                return;
            }
            overflowMenuList.removeAllViews();
            addTabsOverflowRow(overflowMenuList, R.drawable.ms_add, "Nova aba",
                onSurfaceColor, onSurfaceVariantColor, rippleColor, triggerNewTab);
            addMenuCardDivider(overflowMenuList, dividerColor);
            addTabsOverflowRow(overflowMenuList, R.drawable.ms_domino_mask, "Nova aba anônima",
                onSurfaceColor, onSurfaceVariantColor, rippleColor, () -> {
                    overflowOverlay.setVisibility(View.GONE);
                    hideKeyboard.run(); sheet.dismiss(); createBrowserTab(null, true);
                });
            addMenuCardDivider(overflowMenuList, dividerColor);
            addTabsOverflowRow(overflowMenuList, R.drawable.ms_tab_duplicate, "Duplicar aba atual",
                onSurfaceColor, onSurfaceVariantColor, rippleColor, () -> {
                    overflowOverlay.setVisibility(View.GONE);
                    duplicateBrowserTab(activeBrowserTab);
                });
            if (!recentlyClosedTabs.isEmpty()) {
                addMenuCardDivider(overflowMenuList, dividerColor);
                addTabsOverflowRow(overflowMenuList, R.drawable.ms_tab, "Reabrir última aba fechada",
                    onSurfaceColor, onSurfaceVariantColor, rippleColor, () -> {
                        overflowOverlay.setVisibility(View.GONE);
                        reopenClosedBrowserTab();
                    });
            }
            if (browserTabs.size() > 1) {
                addMenuCardDivider(overflowMenuList, dividerColor);
                addTabsOverflowRow(overflowMenuList, R.drawable.ms_close, "Fechar outras abas",
                    onSurfaceColor, onSurfaceVariantColor, rippleColor, () -> {
                        overflowOverlay.setVisibility(View.GONE);
                        closeOtherBrowserTabs(activeBrowserTab);
                    });
                addMenuCardDivider(overflowMenuList, dividerColor);
                addTabsOverflowRow(overflowMenuList, R.drawable.ms_close, "Fechar aba atual",
                    onSurfaceColor, onSurfaceVariantColor, rippleColor, () -> {
                        overflowOverlay.setVisibility(View.GONE);
                        closeBrowserTab(activeBrowserTab);
                    });
            }
            addMenuCardDivider(overflowMenuList, dividerColor);
            addTabsOverflowRow(overflowMenuList, R.drawable.ms_close, "Fechar todas as abas",
                errorColor, errorColor, rippleColor, () -> {
                    overflowOverlay.setVisibility(View.GONE);
                    hideKeyboard.run();
                    closeAllBrowserTabs();
                });
            overflowOverlay.setVisibility(View.VISIBLE);
        });

        panelRoot.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            int availableWidth = right - left;
            if (availableWidth <= 0) return;
            int desiredColumns = availableWidth >= dp(560) ? 3 : 2;
            if (desiredColumns != columnCount[0]) {
                columnCount[0] = desiredColumns;
                renderTabs.run();
            }
        });

        final Runnable refreshCallback = renderTabs;
        activeTabsRefreshCallback = refreshCallback;
        activeTabSearchRefresh = () -> { if (searchMode[0]) renderTabs.run(); };

        sheet.setBackHandler(() -> {
            if (overflowOverlay.getVisibility() == View.VISIBLE) {
                overflowOverlay.setVisibility(View.GONE);
                return true;
            }
            if (searchMode[0]) {
                exitSearchMode.run();
                return true;
            }
            return false;
        });
        sheet.setOnDismissListener(dialog -> {
            if (activeTabsRefreshCallback == refreshCallback) {
                activeTabsRefreshCallback = null;
                activeTabSearchRefresh = null;
                clearTabCardBindings();
            }
            hideKeyboard.run();
        });

        renderTabs.run();
        sheet.setContentView(panelRoot);
        sheet.show();
    }

    private interface IntConsumerAction {
        void accept(int index);
    }

    private static String tabDisplayTitle(BrowserTab tab) {
        if (tab == null || tab.title == null || tab.title.trim().isEmpty()) {
            return "Nova aba";
        }
        return tab.title.trim();
    }

    private String tabDisplaySubtitle(BrowserTab tab) {
        if (tab == null || tab.url == null || tab.url.isEmpty() || "about:blank".equals(tab.url)) {
            return "Nova aba";
        }
        return domainForAddressBar(tab.url);
    }

    private ImageButton createTabsIconButton(int iconRes, String contentDesc, int tintColor, int rippleColor) {
        ImageButton button = new ImageButton(this);
        button.setImageResource(iconRes);
        button.setImageTintList(ColorStateList.valueOf(tintColor));
        button.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        button.setPadding(dp(12), dp(12), dp(12), dp(12));
        button.setContentDescription(contentDesc);
        GradientDrawable mask = new GradientDrawable();
        mask.setShape(GradientDrawable.OVAL);
        mask.setColor(Color.WHITE);
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(rippleColor), null, mask));
        return button;
    }

    private void addTabsOverflowRow(LinearLayout parent, int iconRes, String label,
        int labelColor, int iconColor, int rippleColor, final Runnable action) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(48));
        row.setPadding(dp(16), dp(12), dp(20), dp(12));
        GradientDrawable mask = new GradientDrawable();
        mask.setShape(GradientDrawable.RECTANGLE);
        mask.setColor(Color.WHITE);
        row.setBackground(new RippleDrawable(ColorStateList.valueOf(rippleColor), null, mask));
        row.setClickable(true);
        row.setFocusable(true);
        row.setContentDescription(label);
        row.setOnClickListener(v -> action.run());

        ImageView icon = new ImageView(this);
        if (iconRes != 0) {
            icon.setImageResource(iconRes);
            icon.setImageTintList(ColorStateList.valueOf(iconColor));
        } else {
            icon.setImageDrawable(null);
        }
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(icon, new LinearLayout.LayoutParams(dp(20), dp(20)));

        TextView text = new TextView(this);
        text.setText(label);
        text.setTextSize(14);
        text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        text.setTextColor(labelColor);
        text.setMaxLines(1);
        text.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(0, -2, 1f);
        textParams.setMarginStart(dp(14));
        row.addView(text, textParams);

        parent.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }

    private void populateTabCardsGrid(LinearLayout gridContainer, List<Integer> tabIndices, int columns, boolean allowReorder,
        int cardSurfaceColor, int activeCardSurfaceColor, int previewSurfaceColor,
        int primaryColor, int inactiveStrokeColor, int onSurfaceColor, int onSurfaceVariantColor,
        int rippleColor, final IntConsumerAction onSelectTab) {
        int safeColumns = Math.max(2, columns);
        int gap = dp(12);
        for (int pos = 0; pos < tabIndices.size(); pos += safeColumns) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
            if (pos + safeColumns < tabIndices.size()) {
                rowParams.bottomMargin = gap;
            }
            for (int col = 0; col < safeColumns; col++) {
                LinearLayout.LayoutParams cellParams = new LinearLayout.LayoutParams(0, -2, 1f);
                if (col > 0) cellParams.setMarginStart(gap);
                int itemIdx = pos + col;
                if (itemIdx < tabIndices.size()) {
                    int tabIndex = tabIndices.get(itemIdx);
                    MaterialCardView card = createTabCardView(tabIndex, cardSurfaceColor,
                        activeCardSurfaceColor, previewSurfaceColor, primaryColor,
                        inactiveStrokeColor, onSurfaceColor, onSurfaceVariantColor,
                        rippleColor, onSelectTab);
                    if (allowReorder) bindTabReordering(card, browserTabs.get(tabIndex));
                    row.addView(card, cellParams);
                } else {
                    View spacer = new View(this);
                    spacer.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                    row.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));
                    if (col > 0) {
                        ((LinearLayout.LayoutParams) spacer.getLayoutParams()).setMarginStart(gap);
                    }
                }
            }
            gridContainer.addView(row, rowParams);
        }
    }

    private void scrollTabsForDrag(View target, float localY) {
        View ancestor = target;
        while (!(ancestor instanceof ScrollView) && ancestor.getParent() instanceof View) {
            ancestor = (View) ancestor.getParent();
        }
        if (!(ancestor instanceof ScrollView)) return;
        ScrollView scroll = (ScrollView) ancestor;
        int[] origin = new int[2], viewport = new int[2];
        target.getLocationOnScreen(origin);
        scroll.getLocationOnScreen(viewport);
        float y = localY + origin[1] - viewport[1];
        int edge = dp(64);
        if (y < edge) scroll.scrollBy(0, -dp(24));
        else if (y > scroll.getHeight() - edge) scroll.scrollBy(0, dp(24));
    }

    private void bindTabReordering(MaterialCardView card, BrowserTab tab) {
        card.setOnLongClickListener(view -> browserTabs.contains(tab) && view.startDragAndDrop(
            android.content.ClipData.newPlainText("", ""), new View.DragShadowBuilder(view), tab, 0));
        card.setOnDragListener((view, event) -> {
            if (!(event.getLocalState() instanceof BrowserTab) || !browserTabs.contains(tab)
                || !browserTabs.contains(event.getLocalState())) return false;
            switch (event.getAction()) {
                case android.view.DragEvent.ACTION_DRAG_LOCATION:
                    scrollTabsForDrag(view, event.getY()); break;
                case android.view.DragEvent.ACTION_DRAG_ENTERED: view.setAlpha(0.65f); break;
                case android.view.DragEvent.ACTION_DRAG_EXITED:
                case android.view.DragEvent.ACTION_DRAG_ENDED: view.setAlpha(1f); break;
                case android.view.DragEvent.ACTION_DROP:
                    view.setAlpha(1f);
                    return moveBrowserTab(browserTabs.indexOf(event.getLocalState()), browserTabs.indexOf(tab));
                default: break;
            }
            return true;
        });
        // Equivalent operations for TalkBack/keyboard accessibility, without extra visual controls.
        androidx.core.view.ViewCompat.addAccessibilityAction(card, "Mover aba para antes", (view, args) -> {
            int index = browserTabs.indexOf(tab);
            return moveBrowserTab(index, index - 1);
        });
        androidx.core.view.ViewCompat.addAccessibilityAction(card, "Mover aba para depois", (view, args) -> {
            int index = browserTabs.indexOf(tab);
            return moveBrowserTab(index, index + 1);
        });
    }

    /** Bindings exist only while this panel is visible; progress never rebuilds the grid. */
    private static final class TabCardViews {
        MaterialCardView card;
        ImageView favicon, preview;
        TextView title, domain, imageDomain;
        ImageButton close;
        View placeholder;
        com.google.android.material.progressindicator.CircularProgressIndicator loading;
        String iconUrl;
        Bitmap bitmap;
        int iconColor, primaryColor;
    }

    private void refreshTabCard(BrowserTab tab, boolean metadataChanged) {
        TabCardViews views = visibleTabCards.get(tab);
        if (views != null) updateTabCard(tab, views);
        if (metadataChanged && activeTabSearchRefresh != null) activeTabSearchRefresh.run();
    }

    private void updateTabCard(BrowserTab tab, TabCardViews views) {
        boolean loading = geckoEngine != null && geckoEngine.isPageLoading(tab.geckoSession);
        boolean active = !browserTabs.isEmpty() && browserTabs.get(activeBrowserTab) == tab;
        boolean blank = tab.url == null || tab.url.isEmpty() || "about:blank".equals(tab.url);
        String title = (tab.privateMode ? "Anônima · " : "") + tabDisplayTitle(tab);
        String domain = tabDisplaySubtitle(tab);
        views.title.setText(title);
        views.domain.setText(domain);
        views.imageDomain.setText(domain);
        views.close.setContentDescription("Fechar " + title);
        views.card.setContentDescription((active ? "Aba atual, " : "Aba, ") + title + ", " + domain);
        androidx.core.view.ViewCompat.setStateDescription(views.card, loading ? "Carregando" : null);
        views.loading.setVisibility(loading ? View.VISIBLE : View.GONE);
        views.favicon.setVisibility(loading ? View.INVISIBLE : View.VISIBLE);
        if (loading) views.loading.setProgressCompat(geckoEngine.getLoadProgress(tab.geckoSession), false);
        String iconUrl = tab.privateMode ? "private" : tab.url == null ? "" : tab.url;
        if (!iconUrl.equals(views.iconUrl)) {
            views.iconUrl = iconUrl;
            views.favicon.setImageResource(tab.privateMode ? R.drawable.ms_domino_mask : blank ? R.drawable.ms_tab : R.drawable.ms_language);
            views.favicon.setImageTintList(ColorStateList.valueOf(blank && active ? views.primaryColor : views.iconColor));
            if (!tab.privateMode && !blank) bindFavicon(views.favicon, tab.url);
        }
        Bitmap bitmap = !tab.privateMode && !blank && tab.thumbnail != null && !tab.thumbnail.isRecycled() ? tab.thumbnail : null;
        if (views.bitmap != bitmap) { views.preview.setImageBitmap(bitmap); views.bitmap = bitmap; }
        views.preview.setVisibility(bitmap == null ? View.GONE : View.VISIBLE);
        views.imageDomain.setVisibility(bitmap == null ? View.GONE : View.VISIBLE);
        views.placeholder.setVisibility(bitmap == null ? View.VISIBLE : View.GONE);
    }

    private MaterialCardView createTabCardView(final int tabIndex, int cardSurfaceColor,
        int activeCardSurfaceColor, int previewSurfaceColor, int primaryColor,
        int inactiveStrokeColor, int onSurfaceColor, int onSurfaceVariantColor,
        int rippleColor, final IntConsumerAction onSelectTab) {
        final BrowserTab tab = browserTabs.get(tabIndex);
        final boolean isActive = tabIndex == activeBrowserTab;
        final boolean isBlankTab = tab.url == null || tab.url.isEmpty() || "about:blank".equals(tab.url);
        final String displayTitle = (tab.privateMode ? "Anônima · " : "") + tabDisplayTitle(tab);
        final String displaySubtitle = tabDisplaySubtitle(tab);

        MaterialCardView card = new MaterialCardView(this);
        card.setRadius(dp(16));
        card.setCardElevation(0f);
        card.setMaxCardElevation(0f);
        card.setStrokeWidth(isActive ? dp(2) : Math.max(1, dp(1)));
        card.setStrokeColor(isActive ? primaryColor : inactiveStrokeColor);
        card.setCardBackgroundColor(isActive ? activeCardSurfaceColor : cardSurfaceColor);
        card.setRippleColor(ColorStateList.valueOf(rippleColor));
        card.setClickable(true);
        card.setFocusable(true);
        card.setContentDescription((isActive ? "Aba atual, " : "Aba, ") + displayTitle + ", " + displaySubtitle);
        card.setOnClickListener(v -> {
            int currentIndex = browserTabs.indexOf(tab);
            if (currentIndex >= 0) onSelectTab.accept(currentIndex);
        });

        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setMinimumHeight(dp(48));
        header.setPadding(dp(12), 0, 0, 0);

        ImageView favicon = new ImageView(this);
        favicon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        favicon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        if (tab.privateMode) {
            favicon.setImageResource(R.drawable.ms_domino_mask);
            favicon.setImageTintList(ColorStateList.valueOf(onSurfaceVariantColor));
        } else if (isBlankTab) {
            favicon.setImageResource(R.drawable.ms_tab);
            favicon.setImageTintList(ColorStateList.valueOf(isActive ? primaryColor : onSurfaceVariantColor));
        } else {
            favicon.setImageResource(R.drawable.ms_language);
            favicon.setImageTintList(ColorStateList.valueOf(onSurfaceVariantColor));
        }
        FrameLayout iconSlot = new FrameLayout(this);
        iconSlot.addView(favicon, new FrameLayout.LayoutParams(-1, -1));
        com.google.android.material.progressindicator.CircularProgressIndicator loading =
            new com.google.android.material.progressindicator.CircularProgressIndicator(this);
        loading.setIndicatorSize(dp(18));
        loading.setTrackThickness(dp(2));
        loading.setIndicatorInset(0);
        loading.setIndeterminate(false);
        loading.setMax(100);
        loading.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        iconSlot.addView(loading, new FrameLayout.LayoutParams(-1, -1));
        header.addView(iconSlot, new LinearLayout.LayoutParams(dp(18), dp(18)));

        TextView titleView = new TextView(this);
        titleView.setText(displayTitle);
        titleView.setTextSize(13);
        titleView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        titleView.setTextColor(onSurfaceColor);
        titleView.setMaxLines(1);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(0, -2, 1f);
        titleParams.setMarginStart(dp(8));
        header.addView(titleView, titleParams);

        ImageButton closeBtn = new ImageButton(this);
        closeBtn.setImageResource(R.drawable.ms_close);
        closeBtn.setImageTintList(ColorStateList.valueOf(onSurfaceVariantColor));
        closeBtn.setScaleType(ImageView.ScaleType.FIT_CENTER);
        closeBtn.setPadding(dp(15), dp(15), dp(15), dp(15));
        closeBtn.setContentDescription("Fechar " + displayTitle);
        GradientDrawable closeMask = new GradientDrawable();
        closeMask.setShape(GradientDrawable.OVAL);
        closeMask.setColor(Color.WHITE);
        closeBtn.setBackground(new RippleDrawable(ColorStateList.valueOf(rippleColor), null, closeMask));
        closeBtn.setOnClickListener(v -> closeBrowserTab(browserTabs.indexOf(tab)));
        header.addView(closeBtn, new LinearLayout.LayoutParams(dp(48), dp(48)));

        inner.addView(header, new LinearLayout.LayoutParams(-1, -2));

        MaterialCardView previewFrame = new MaterialCardView(this);
        previewFrame.setRadius(dp(12));
        previewFrame.setCardElevation(0f);
        previewFrame.setMaxCardElevation(0f);
        previewFrame.setStrokeWidth(0);
        previewFrame.setCardBackgroundColor(previewSurfaceColor);
        previewFrame.setClickable(false);
        previewFrame.setFocusable(false);
        previewFrame.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);

        LinearLayout placeholder = new LinearLayout(this);
        placeholder.setOrientation(LinearLayout.VERTICAL);
        placeholder.setGravity(Gravity.CENTER);
        placeholder.setPadding(dp(12), dp(12), dp(12), dp(12));
        ImageView previewIcon = new ImageView(this);
        previewIcon.setImageResource(tab.privateMode ? R.drawable.ms_domino_mask : isBlankTab ? R.drawable.ms_tab : R.drawable.ms_language);
        previewIcon.setImageTintList(ColorStateList.valueOf(onSurfaceVariantColor));
        previewIcon.setAlpha(0.72f);
        placeholder.addView(previewIcon, new LinearLayout.LayoutParams(dp(28), dp(28)));
        TextView domainLabel = new TextView(this);
        domainLabel.setText(displaySubtitle);
        domainLabel.setTextSize(12);
        domainLabel.setTextColor(onSurfaceVariantColor);
        domainLabel.setGravity(Gravity.CENTER);
        domainLabel.setMaxLines(1);
        domainLabel.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams domainParams = new LinearLayout.LayoutParams(-1, -2);
        domainParams.topMargin = dp(8);
        placeholder.addView(domainLabel, domainParams);
        previewFrame.addView(placeholder, new FrameLayout.LayoutParams(-1, -1));

        ImageView previewImg = new ImageView(this);
        previewImg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        previewFrame.addView(previewImg, new FrameLayout.LayoutParams(-1, -1));
        TextView imageDomain = new TextView(this);
        imageDomain.setTextSize(12);
        imageDomain.setTextColor(onSurfaceVariantColor);
        imageDomain.setBackgroundColor(previewSurfaceColor);
        imageDomain.setPadding(dp(8), dp(4), dp(8), dp(4));
        imageDomain.setMaxLines(1);
        imageDomain.setEllipsize(TextUtils.TruncateAt.END);
        previewFrame.addView(imageDomain, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));

        TabCardViews binding = new TabCardViews();
        binding.card = card; binding.favicon = favicon; binding.loading = loading;
        binding.title = titleView; binding.domain = domainLabel; binding.imageDomain = imageDomain;
        binding.close = closeBtn; binding.preview = previewImg; binding.placeholder = placeholder;
        binding.iconColor = onSurfaceVariantColor; binding.primaryColor = primaryColor;
        visibleTabCards.put(tab, binding);
        updateTabCard(tab, binding);

        LinearLayout.LayoutParams previewParams = new LinearLayout.LayoutParams(-1, dp(138));
        previewParams.setMargins(dp(4), 0, dp(4), dp(4));
        inner.addView(previewFrame, previewParams);

        card.addView(inner, new FrameLayout.LayoutParams(-1, -2));
        return card;
    }

    private void addLibraryAction(LinearLayout parent, String label, final Runnable action) {
        TextView button = new TextView(this);
        button.setText(label);
        button.setTextColor(themeColor(com.google.android.material.R.attr.colorSecondary, R.color.snav_primary));
        button.setTextSize(15);
        button.setGravity(Gravity.CENTER_VERTICAL);
        button.setMinHeight(dp(52));
        button.setPadding(dp(8), dp(8), dp(8), dp(8));
        button.setBackgroundResource(android.R.drawable.list_selector_background);
        button.setClickable(true);
        button.setFocusable(true);
        parent.addView(button, new LinearLayout.LayoutParams(-1, -2));
        button.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { action.run(); }
        });
    }

    private Runnable activeBookmarksRefreshCallback;

    private String historyDateLabel(long timestamp) {
        Calendar target = Calendar.getInstance(); target.setTimeInMillis(timestamp);
        Calendar today = Calendar.getInstance();
        if (target.get(Calendar.YEAR) == today.get(Calendar.YEAR)
            && target.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR)) return "Hoje";
        today.add(Calendar.DAY_OF_YEAR, -1);
        if (target.get(Calendar.YEAR) == today.get(Calendar.YEAR)
            && target.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR)) return "Ontem";
        String formatted = new SimpleDateFormat("d 'de' MMMM 'de' yyyy", Locale.getDefault())
            .format(new Date(timestamp));
        return formatted;
    }

    private void showBrowserLibraryBottomSheet(final boolean historyMode) {
        if (historyMode) {
            showHistoryScreen();
        } else {
            showBookmarksScreen();
        }
    }

    static List<BrowserLibraryStore.Entry> sortBookmarks(
            List<BrowserLibraryStore.Entry> source, String sortMode) {
        if (source == null || source.isEmpty()) return Collections.emptyList();
        final String mode = sortMode == null ? "recent" : sortMode;
        final List<Integer> order = new ArrayList<>(source.size());
        for (int i = 0; i < source.size(); i++) order.add(i);
        final Collator collator = Collator.getInstance(Locale.getDefault());
        collator.setStrength(Collator.PRIMARY);
        Collections.sort(order, (idxA, idxB) -> {
            BrowserLibraryStore.Entry a = source.get(idxA);
            BrowserLibraryStore.Entry b = source.get(idxB);
            if ("oldest".equals(mode)) {
                int cmp = Long.compare(a.visitedAt, b.visitedAt);
                return cmp != 0 ? cmp : Integer.compare(idxA, idxB);
            }
            if ("az".equals(mode)) {
                String ta = (a.title == null || a.title.trim().isEmpty()) ? a.url : a.title.trim();
                String tb = (b.title == null || b.title.trim().isEmpty()) ? b.url : b.title.trim();
                int cmp = collator.compare(ta, tb);
                return cmp != 0 ? cmp : Integer.compare(idxA, idxB);
            }
            if ("za".equals(mode)) {
                String ta = (a.title == null || a.title.trim().isEmpty()) ? a.url : a.title.trim();
                String tb = (b.title == null || b.title.trim().isEmpty()) ? b.url : b.title.trim();
                int cmp = collator.compare(tb, ta);
                return cmp != 0 ? cmp : Integer.compare(idxA, idxB);
            }
            int cmp = Long.compare(b.visitedAt, a.visitedAt);
            return cmp != 0 ? cmp : Integer.compare(idxB, idxA);
        });
        List<BrowserLibraryStore.Entry> sorted = new ArrayList<>(source.size());
        for (int idx : order) sorted.add(source.get(idx));
        return sorted;
    }

    private static String bookmarkSortLabel(String mode) {
        if ("oldest".equals(mode)) return "Mais antigos";
        if ("az".equals(mode)) return "De A a Z";
        if ("za".equals(mode)) return "De Z a A";
        return "Mais recentes";
    }

    private void showBookmarksScreen() {
        if (isFinishing() || isDestroyed() || browserLibraryStore == null) return;

        final int surfaceColor = themeColor(com.google.android.material.R.attr.colorSurface, R.color.snav_surface);
        final int surfaceVariantColor = themeColor(com.google.android.material.R.attr.colorSurfaceVariant, R.color.snav_outline);
        final int onSurfaceColor = themeColor(com.google.android.material.R.attr.colorOnSurface, R.color.snav_on_surface);
        final int onSurfaceVariantColor = themeColor(com.google.android.material.R.attr.colorOnSurfaceVariant, R.color.snav_on_surface_variant);
        final int outlineVariantColor = themeColor(com.google.android.material.R.attr.colorOutlineVariant, R.color.snav_outline);
        final int primaryColor = themeColor(androidx.appcompat.R.attr.colorPrimary, R.color.snav_primary);
        final int primaryContainerColor = themeColor(com.google.android.material.R.attr.colorPrimaryContainer, R.color.snav_switch_primary_container);
        final int onPrimaryContainerColor = themeColor(com.google.android.material.R.attr.colorOnPrimaryContainer, R.color.snav_on_surface);
        final int cardSurfaceColor = androidx.core.graphics.ColorUtils.blendARGB(surfaceColor, surfaceVariantColor, 0.30f);
        final int menuCardSurfaceColor = androidx.core.graphics.ColorUtils.blendARGB(surfaceColor, surfaceVariantColor, 0.42f);
        final int inactiveStrokeColor = androidx.core.graphics.ColorUtils.setAlphaComponent(outlineVariantColor, 148);
        final int dividerColor = androidx.core.graphics.ColorUtils.setAlphaComponent(outlineVariantColor, 108);
        final int rippleColor = themeColor(android.R.attr.colorControlHighlight, R.color.colorControlHighlight);

        final BrowserPanel sheet = new BrowserPanel("Favoritos");

        LinearLayout toolbarActions = new LinearLayout(this);
        toolbarActions.setOrientation(LinearLayout.HORIZONTAL);
        toolbarActions.setGravity(Gravity.CENTER_VERTICAL);

        final ImageButton searchBtn = createTabsIconButton(
            R.drawable.ms_search, "Pesquisar nos favoritos", onSurfaceColor, rippleColor);
        final ImageButton sortBtn = createTabsIconButton(
            R.drawable.ms_sort, "Ordenar favoritos", onSurfaceColor, rippleColor);
        final ImageButton moreBtn = createTabsIconButton(
            R.drawable.ms_more_vert, "Mais opções de favoritos", onSurfaceColor, rippleColor);

        toolbarActions.addView(searchBtn, new LinearLayout.LayoutParams(dp(48), dp(48)));
        toolbarActions.addView(sortBtn, new LinearLayout.LayoutParams(dp(48), dp(48)));
        toolbarActions.addView(moreBtn, new LinearLayout.LayoutParams(dp(48), dp(48)));

        androidx.appcompat.widget.Toolbar.LayoutParams actionsParams =
            new androidx.appcompat.widget.Toolbar.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(48), Gravity.END | Gravity.CENTER_VERTICAL);
        actionsParams.setMarginEnd(dp(4));
        sheet.toolbar.addView(toolbarActions, actionsParams);

        final boolean[] searchMode = new boolean[]{false};
        final String[] sortMode = new String[]{
            Dados == null ? "recent" : Dados.getString("bookmarks_sort_mode", "recent")
        };

        final FrameLayout panelRoot = new FrameLayout(this);
        final LinearLayout mainColumn = new LinearLayout(this);
        mainColumn.setOrientation(LinearLayout.VERTICAL);
        panelRoot.addView(mainColumn, new FrameLayout.LayoutParams(-1, -1));

        final LinearLayout searchBarWrap = new LinearLayout(this);
        searchBarWrap.setOrientation(LinearLayout.VERTICAL);
        searchBarWrap.setPadding(dp(16), dp(10), dp(16), dp(8));
        searchBarWrap.setVisibility(View.GONE);

        MaterialCardView searchCard = new MaterialCardView(this);
        searchCard.setRadius(dp(28));
        searchCard.setCardElevation(0f);
        searchCard.setMaxCardElevation(0f);
        searchCard.setStrokeWidth(Math.max(1, dp(1)));
        searchCard.setStrokeColor(inactiveStrokeColor);
        searchCard.setCardBackgroundColor(cardSurfaceColor);

        LinearLayout searchRow = new LinearLayout(this);
        searchRow.setOrientation(LinearLayout.HORIZONTAL);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        searchRow.setMinimumHeight(dp(52));
        searchRow.setPadding(dp(4), 0, dp(4), 0);

        final ImageButton searchBackBtn = createTabsIconButton(
            R.drawable.ms_arrow_back, "Sair da pesquisa nos favoritos", onSurfaceColor, rippleColor);
        searchRow.addView(searchBackBtn, new LinearLayout.LayoutParams(dp(48), dp(48)));

        final EditText searchInput = new EditText(this);
        searchInput.setHint("Pesquisar nos favoritos");
        searchInput.setHintTextColor(onSurfaceVariantColor);
        searchInput.setTextColor(onSurfaceColor);
        searchInput.setTextSize(16);
        searchInput.setSingleLine(true);
        searchInput.setBackground(null);
        searchInput.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        searchInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        searchInput.setPadding(dp(4), 0, dp(4), 0);
        searchRow.addView(searchInput, new LinearLayout.LayoutParams(0, dp(48), 1f));

        final ImageButton clearSearchBtn = createTabsIconButton(
            R.drawable.ms_close, "Limpar pesquisa", onSurfaceVariantColor, rippleColor);
        clearSearchBtn.setVisibility(View.GONE);
        searchRow.addView(clearSearchBtn, new LinearLayout.LayoutParams(dp(48), dp(48)));

        searchCard.addView(searchRow, new FrameLayout.LayoutParams(-1, -2));
        searchBarWrap.addView(searchCard, new LinearLayout.LayoutParams(-1, -2));
        mainColumn.addView(searchBarWrap, new LinearLayout.LayoutParams(-1, -2));

        final NestedScrollView scroll = new NestedScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setPadding(dp(16), dp(8), dp(16), dp(28));

        final LinearLayout contentColumn = new LinearLayout(this);
        contentColumn.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(contentColumn, new FrameLayout.LayoutParams(-1, -2));
        mainColumn.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        final FrameLayout menuOverlay = new FrameLayout(this);
        menuOverlay.setVisibility(View.GONE);
        menuOverlay.setClickable(true);
        menuOverlay.setFocusable(true);
        menuOverlay.setOnClickListener(v -> menuOverlay.setVisibility(View.GONE));

        final MaterialCardView menuCard = new MaterialCardView(this);
        menuCard.setRadius(dp(18));
        menuCard.setCardElevation(dp(6));
        menuCard.setMaxCardElevation(dp(8));
        menuCard.setStrokeWidth(Math.max(1, dp(1)));
        menuCard.setStrokeColor(inactiveStrokeColor);
        menuCard.setCardBackgroundColor(menuCardSurfaceColor);
        menuCard.setClickable(true);

        final LinearLayout menuList = new LinearLayout(this);
        menuList.setOrientation(LinearLayout.VERTICAL);
        menuList.setMinimumWidth(dp(236));
        menuList.setPadding(0, dp(6), 0, dp(6));
        menuCard.addView(menuList, new FrameLayout.LayoutParams(-1, -2));

        FrameLayout.LayoutParams menuCardParams =
            new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
        menuCardParams.setMarginEnd(dp(12));
        menuCardParams.topMargin = dp(4);
        menuOverlay.addView(menuCard, menuCardParams);
        panelRoot.addView(menuOverlay, new FrameLayout.LayoutParams(-1, -1));

        final Runnable hideKeyboard = () -> {
            searchInput.clearFocus();
            android.view.inputmethod.InputMethodManager imm =
                (android.view.inputmethod.InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(searchInput.getWindowToken(), 0);
        };

        final Runnable[] renderHolder = new Runnable[1];
        final Runnable renderBookmarks = () -> {
            if (isFinishing() || isDestroyed()) return;
            contentColumn.removeAllViews();

            List<BrowserLibraryStore.Entry> rawBookmarks = browserLibraryStore.getBookmarks();
            String rawQuery = searchInput.getText() == null ? "" : searchInput.getText().toString();
            clearSearchBtn.setVisibility(searchMode[0] && !rawQuery.isEmpty() ? View.VISIBLE : View.GONE);

            boolean hasBookmarks = !rawBookmarks.isEmpty();
            searchBtn.setEnabled(hasBookmarks);
            searchBtn.setAlpha(hasBookmarks ? 1f : 0.45f);

            List<BrowserLibraryStore.Entry> sorted = sortBookmarks(rawBookmarks, sortMode[0]);
            String query = searchMode[0] ? rawQuery.trim().toLowerCase(Locale.ROOT) : "";
            List<BrowserLibraryStore.Entry> filtered = new ArrayList<>();
            for (BrowserLibraryStore.Entry entry : sorted) {
                if (query.isEmpty() || matchesEntry(entry, query)) {
                    filtered.add(entry);
                }
            }

            if (rawBookmarks.isEmpty()) {
                LinearLayout emptyBox = buildLibraryEmptyState(
                    R.drawable.ms_bookmark,
                    "Nenhum favorito salvo",
                    "Salve páginas HTTPS pelo menu do navegador ou importe um arquivo HTML de favoritos.",
                    primaryContainerColor, onPrimaryContainerColor, onSurfaceColor, onSurfaceVariantColor);

                String activeUrl = (geckoEngine != null && hasUsablePage()) ? geckoEngine.getCurrentUri() : null;
                if (activeUrl != null) {
                    MaterialButton saveCurrentBtn = new MaterialButton(
                        this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
                    saveCurrentBtn.setAllCaps(false);
                    saveCurrentBtn.setText("Salvar página atual");
                    saveCurrentBtn.setTextSize(14);
                    saveCurrentBtn.setMinHeight(dp(48));
                    saveCurrentBtn.setCornerRadius(dp(24));
                    saveCurrentBtn.setStrokeWidth(0);
                    saveCurrentBtn.setBackgroundTintList(ColorStateList.valueOf(primaryContainerColor));
                    saveCurrentBtn.setTextColor(onPrimaryContainerColor);
                    saveCurrentBtn.setIconResource(R.drawable.ms_bookmark_add);
                    saveCurrentBtn.setIconTint(ColorStateList.valueOf(onPrimaryContainerColor));
                    saveCurrentBtn.setIconPadding(dp(8));
                    saveCurrentBtn.setOnClickListener(v -> {
                        if (browserLibraryStore.addBookmark(currentPageTitle, activeUrl)) {
                            renderHolder[0].run();
                            showFeedback("Página salva nos favoritos", null, null);
                        }
                    });
                    LinearLayout.LayoutParams saveParams = new LinearLayout.LayoutParams(-2, -2);
                    saveParams.topMargin = dp(20);
                    emptyBox.addView(saveCurrentBtn, saveParams);
                }

                MaterialButton importBtn = new MaterialButton(
                    this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
                importBtn.setAllCaps(false);
                importBtn.setText("Importar favoritos");
                importBtn.setTextSize(14);
                importBtn.setMinHeight(dp(48));
                importBtn.setCornerRadius(dp(24));
                importBtn.setStrokeWidth(Math.max(1, dp(1)));
                importBtn.setStrokeColor(ColorStateList.valueOf(outlineVariantColor));
                importBtn.setTextColor(primaryColor);
                importBtn.setIconResource(R.drawable.ms_file_open);
                importBtn.setIconTint(ColorStateList.valueOf(primaryColor));
                importBtn.setIconPadding(dp(8));
                importBtn.setOnClickListener(v -> importBookmarks());
                LinearLayout.LayoutParams importParams = new LinearLayout.LayoutParams(-2, -2);
                importParams.topMargin = activeUrl != null ? dp(10) : dp(20);
                emptyBox.addView(importBtn, importParams);

                contentColumn.addView(emptyBox, new LinearLayout.LayoutParams(-1, -2));
                return;
            }

            if (filtered.isEmpty()) {
                LinearLayout noMatchBox = buildLibraryEmptyState(
                    R.drawable.ms_search,
                    "Nenhum favorito encontrado",
                    "Tente outro termo para filtrar seus favoritos salvos.",
                    primaryContainerColor, onPrimaryContainerColor, onSurfaceColor, onSurfaceVariantColor);
                contentColumn.addView(noMatchBox, new LinearLayout.LayoutParams(-1, -2));
                return;
            }

            TextView summary = new TextView(this);
            String countLabel = filtered.size() == 1 ? "1 favorito" : (filtered.size() + " favoritos");
            summary.setText(countLabel + " · " + bookmarkSortLabel(sortMode[0]));
            summary.setTextSize(12);
            summary.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            summary.setTextColor(onSurfaceVariantColor);
            summary.setPadding(dp(6), dp(4), dp(6), dp(8));
            contentColumn.addView(summary, new LinearLayout.LayoutParams(-1, -2));

            MaterialCardView groupCard = createLibraryGroupCard(cardSurfaceColor, inactiveStrokeColor);
            LinearLayout groupRows = new LinearLayout(this);
            groupRows.setOrientation(LinearLayout.VERTICAL);

            for (int i = 0; i < filtered.size(); i++) {
                final BrowserLibraryStore.Entry item = filtered.get(i);
                if (i > 0) addMenuCardDivider(groupRows, dividerColor);
                String displayTitle = (item.title == null || item.title.trim().isEmpty())
                    ? domainForAddressBar(item.url) : item.title.trim();

                LinearLayout row = buildLibraryEntryRow(
                    item, displayTitle, R.drawable.ms_bookmark, R.drawable.ms_more_vert,
                    "Opções do favorito: " + displayTitle,
                    surfaceColor, onSurfaceColor, onSurfaceVariantColor, outlineVariantColor, rippleColor,
                    () -> {
                        hideKeyboard.run();
                        sheet.dismiss();
                        if (geckoEngine != null) {
                            loadUrlWithPrivacyHeaders(item.url);
                            showScreen(2);
                            vazio.setVisibility(View.GONE);
                        }
                    },
                    () -> showLibraryEntryActionsSheet(item, false, sheet, renderHolder[0]));
                row.setOnLongClickListener(v -> {
                    showLibraryEntryActionsSheet(item, false, sheet, renderHolder[0]);
                    return true;
                });
                groupRows.addView(row, new LinearLayout.LayoutParams(-1, -2));
            }

            groupCard.addView(groupRows, new FrameLayout.LayoutParams(-1, -2));
            contentColumn.addView(groupCard, new LinearLayout.LayoutParams(-1, -2));
        };
        renderHolder[0] = renderBookmarks;
        activeBookmarksRefreshCallback = renderBookmarks;

        final Runnable enterSearchMode = () -> {
            if (browserLibraryStore.getBookmarks().isEmpty()) return;
            menuOverlay.setVisibility(View.GONE);
            searchMode[0] = true;
            sheet.toolbar.setVisibility(View.GONE);
            searchBarWrap.setVisibility(View.VISIBLE);
            searchInput.setText("");
            renderBookmarks.run();
            searchInput.requestFocus();
            searchInput.post(() -> {
                if (isFinishing() || isDestroyed() || !searchMode[0]
                    || !searchInput.isShown() || !searchInput.hasFocus()) return;
                android.view.inputmethod.InputMethodManager imm =
                    (android.view.inputmethod.InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
                if (imm != null) imm.showSoftInput(searchInput, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
            });
        };

        final Runnable exitSearchMode = () -> {
            if (!searchMode[0]) return;
            searchMode[0] = false;
            hideKeyboard.run();
            searchInput.setText("");
            searchBarWrap.setVisibility(View.GONE);
            sheet.toolbar.setVisibility(View.VISIBLE);
            renderBookmarks.run();
        };

        searchBtn.setOnClickListener(v -> enterSearchMode.run());
        searchBackBtn.setOnClickListener(v -> exitSearchMode.run());
        clearSearchBtn.setOnClickListener(v -> {
            searchInput.setText("");
            searchInput.requestFocus();
        });
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                if (searchMode[0]) renderBookmarks.run();
            }
        });
        searchInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) {
                hideKeyboard.run();
                return true;
            }
            return false;
        });

        sortBtn.setOnClickListener(v -> {
            if (menuOverlay.getVisibility() == View.VISIBLE && "sort".equals(menuOverlay.getTag())) {
                menuOverlay.setVisibility(View.GONE);
                return;
            }
            menuOverlay.setTag("sort");
            menuList.removeAllViews();
            String[][] options = new String[][]{
                {"recent", "Ordenar por mais recentes"},
                {"oldest", "Ordenar por mais antigos"},
                {"az", "Ordenar de A a Z"},
                {"za", "Ordenar de Z a A"}
            };
            for (int i = 0; i < options.length; i++) {
                final String key = options[i][0];
                final String label = options[i][1];
                if (i > 0) addMenuCardDivider(menuList, dividerColor);
                boolean selected = key.equals(sortMode[0]);
                addTabsOverflowRow(menuList,
                    selected ? R.drawable.ms_check : 0,
                    label,
                    selected ? primaryColor : onSurfaceColor,
                    primaryColor,
                    rippleColor,
                    () -> {
                        menuOverlay.setVisibility(View.GONE);
                        sortMode[0] = key;
                        if (Dados != null) Dados.edit().putString("bookmarks_sort_mode", key).apply();
                        renderBookmarks.run();
                    });
            }
            menuOverlay.setVisibility(View.VISIBLE);
        });

        moreBtn.setOnClickListener(v -> {
            if (menuOverlay.getVisibility() == View.VISIBLE && "more".equals(menuOverlay.getTag())) {
                menuOverlay.setVisibility(View.GONE);
                return;
            }
            menuOverlay.setTag("more");
            menuList.removeAllViews();
            int rowCount = 0;

            String activeUrl = (geckoEngine != null && hasUsablePage()) ? geckoEngine.getCurrentUri() : null;
            boolean alreadySaved = false;
            if (activeUrl != null) {
                for (BrowserLibraryStore.Entry existing : browserLibraryStore.getBookmarks()) {
                    if (activeUrl.equals(existing.url)) {
                        alreadySaved = true;
                        break;
                    }
                }
            }
            if (activeUrl != null && !alreadySaved) {
                addTabsOverflowRow(menuList, R.drawable.ms_bookmark_add, "Salvar página atual",
                    onSurfaceColor, onSurfaceVariantColor, rippleColor, () -> {
                        menuOverlay.setVisibility(View.GONE);
                        if (browserLibraryStore.addBookmark(currentPageTitle, activeUrl)) {
                            renderBookmarks.run();
                            showFeedback("Página salva nos favoritos", null, null);
                        }
                    });
                rowCount++;
            }

            if (rowCount > 0) addMenuCardDivider(menuList, dividerColor);
            addTabsOverflowRow(menuList, R.drawable.ms_file_open, "Importar favoritos",
                onSurfaceColor, onSurfaceVariantColor, rippleColor, () -> {
                    menuOverlay.setVisibility(View.GONE);
                    importBookmarks();
                });
            rowCount++;

            if (!browserLibraryStore.getBookmarks().isEmpty()) {
                if (rowCount > 0) addMenuCardDivider(menuList, dividerColor);
                addTabsOverflowRow(menuList, R.drawable.ms_file_export, "Exportar favoritos",
                    onSurfaceColor, onSurfaceVariantColor, rippleColor, () -> {
                        menuOverlay.setVisibility(View.GONE);
                        exportBookmarks();
                    });
            }
            menuOverlay.setVisibility(View.VISIBLE);
        });

        sheet.toolbar.setNavigationOnClickListener(v -> {
            if (menuOverlay.getVisibility() == View.VISIBLE) {
                menuOverlay.setVisibility(View.GONE);
                return;
            }
            if (searchMode[0]) {
                exitSearchMode.run();
                return;
            }
            hideKeyboard.run();
            sheet.dismiss();
        });
        sheet.setBackHandler(() -> {
            if (menuOverlay.getVisibility() == View.VISIBLE) {
                menuOverlay.setVisibility(View.GONE);
                return true;
            }
            if (searchMode[0]) {
                exitSearchMode.run();
                return true;
            }
            hideKeyboard.run();
            return false;
        });
        sheet.setOnDismissListener(ignored -> {
            hideKeyboard.run();
            if (activeBookmarksRefreshCallback == renderBookmarks) {
                activeBookmarksRefreshCallback = null;
            }
        });

        renderBookmarks.run();
        sheet.setContentView(panelRoot);
        sheet.show();
    }

    private void showHistoryScreen() {
        if (isFinishing() || isDestroyed() || browserLibraryStore == null) return;

        final int surfaceColor = themeColor(com.google.android.material.R.attr.colorSurface, R.color.snav_surface);
        final int surfaceVariantColor = themeColor(com.google.android.material.R.attr.colorSurfaceVariant, R.color.snav_outline);
        final int onSurfaceColor = themeColor(com.google.android.material.R.attr.colorOnSurface, R.color.snav_on_surface);
        final int onSurfaceVariantColor = themeColor(com.google.android.material.R.attr.colorOnSurfaceVariant, R.color.snav_on_surface_variant);
        final int outlineVariantColor = themeColor(com.google.android.material.R.attr.colorOutlineVariant, R.color.snav_outline);
        final int primaryColor = themeColor(androidx.appcompat.R.attr.colorPrimary, R.color.snav_primary);
        final int primaryContainerColor = themeColor(com.google.android.material.R.attr.colorPrimaryContainer, R.color.snav_switch_primary_container);
        final int onPrimaryContainerColor = themeColor(com.google.android.material.R.attr.colorOnPrimaryContainer, R.color.snav_on_surface);
        final int cardSurfaceColor = androidx.core.graphics.ColorUtils.blendARGB(surfaceColor, surfaceVariantColor, 0.30f);
        final int inactiveStrokeColor = androidx.core.graphics.ColorUtils.setAlphaComponent(outlineVariantColor, 148);
        final int dividerColor = androidx.core.graphics.ColorUtils.setAlphaComponent(outlineVariantColor, 108);
        final int rippleColor = themeColor(android.R.attr.colorControlHighlight, R.color.colorControlHighlight);

        final BrowserPanel sheet = new BrowserPanel("Histórico");

        LinearLayout toolbarActions = new LinearLayout(this);
        toolbarActions.setOrientation(LinearLayout.HORIZONTAL);
        toolbarActions.setGravity(Gravity.CENTER_VERTICAL);

        final ImageButton searchBtn = createTabsIconButton(
            R.drawable.ms_search, "Pesquisar no histórico", onSurfaceColor, rippleColor);
        final ImageButton clearHistoryBtn = createTabsIconButton(
            R.drawable.ms_delete, "Limpar histórico", onSurfaceColor, rippleColor);

        toolbarActions.addView(searchBtn, new LinearLayout.LayoutParams(dp(48), dp(48)));
        toolbarActions.addView(clearHistoryBtn, new LinearLayout.LayoutParams(dp(48), dp(48)));

        androidx.appcompat.widget.Toolbar.LayoutParams actionsParams =
            new androidx.appcompat.widget.Toolbar.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(48), Gravity.END | Gravity.CENTER_VERTICAL);
        actionsParams.setMarginEnd(dp(4));
        sheet.toolbar.addView(toolbarActions, actionsParams);

        final boolean[] searchMode = new boolean[]{false};

        final LinearLayout mainColumn = new LinearLayout(this);
        mainColumn.setOrientation(LinearLayout.VERTICAL);

        final LinearLayout searchBarWrap = new LinearLayout(this);
        searchBarWrap.setOrientation(LinearLayout.VERTICAL);
        searchBarWrap.setPadding(dp(16), dp(10), dp(16), dp(8));
        searchBarWrap.setVisibility(View.GONE);

        MaterialCardView searchCard = new MaterialCardView(this);
        searchCard.setRadius(dp(28));
        searchCard.setCardElevation(0f);
        searchCard.setMaxCardElevation(0f);
        searchCard.setStrokeWidth(Math.max(1, dp(1)));
        searchCard.setStrokeColor(inactiveStrokeColor);
        searchCard.setCardBackgroundColor(cardSurfaceColor);

        LinearLayout searchRow = new LinearLayout(this);
        searchRow.setOrientation(LinearLayout.HORIZONTAL);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        searchRow.setMinimumHeight(dp(52));
        searchRow.setPadding(dp(4), 0, dp(4), 0);

        final ImageButton searchBackBtn = createTabsIconButton(
            R.drawable.ms_arrow_back, "Sair da pesquisa no histórico", onSurfaceColor, rippleColor);
        searchRow.addView(searchBackBtn, new LinearLayout.LayoutParams(dp(48), dp(48)));

        final EditText searchInput = new EditText(this);
        searchInput.setHint("Pesquisar no histórico");
        searchInput.setHintTextColor(onSurfaceVariantColor);
        searchInput.setTextColor(onSurfaceColor);
        searchInput.setTextSize(16);
        searchInput.setSingleLine(true);
        searchInput.setBackground(null);
        searchInput.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        searchInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        searchInput.setPadding(dp(4), 0, dp(4), 0);
        searchRow.addView(searchInput, new LinearLayout.LayoutParams(0, dp(48), 1f));

        final ImageButton clearSearchBtn = createTabsIconButton(
            R.drawable.ms_close, "Limpar pesquisa", onSurfaceVariantColor, rippleColor);
        clearSearchBtn.setVisibility(View.GONE);
        searchRow.addView(clearSearchBtn, new LinearLayout.LayoutParams(dp(48), dp(48)));

        searchCard.addView(searchRow, new FrameLayout.LayoutParams(-1, -2));
        searchBarWrap.addView(searchCard, new LinearLayout.LayoutParams(-1, -2));
        mainColumn.addView(searchBarWrap, new LinearLayout.LayoutParams(-1, -2));

        final NestedScrollView scroll = new NestedScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setPadding(dp(16), dp(8), dp(16), dp(28));

        final LinearLayout contentColumn = new LinearLayout(this);
        contentColumn.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(contentColumn, new FrameLayout.LayoutParams(-1, -2));
        mainColumn.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        final Runnable hideKeyboard = () -> {
            searchInput.clearFocus();
            android.view.inputmethod.InputMethodManager imm =
                (android.view.inputmethod.InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(searchInput.getWindowToken(), 0);
        };

        final Runnable[] renderHolder = new Runnable[1];
        final Runnable renderHistory = () -> {
            if (isFinishing() || isDestroyed()) return;
            contentColumn.removeAllViews();

            List<BrowserLibraryStore.Entry> rawHistory = browserLibraryStore.getHistory();
            String rawQuery = searchInput.getText() == null ? "" : searchInput.getText().toString();
            clearSearchBtn.setVisibility(searchMode[0] && !rawQuery.isEmpty() ? View.VISIBLE : View.GONE);

            boolean hasHistory = !rawHistory.isEmpty();
            searchBtn.setEnabled(hasHistory);
            searchBtn.setAlpha(hasHistory ? 1f : 0.45f);
            clearHistoryBtn.setEnabled(hasHistory);
            clearHistoryBtn.setAlpha(hasHistory ? 1f : 0.45f);

            if (!hasHistory) {
                LinearLayout emptyBox = buildLibraryEmptyState(
                    R.drawable.ms_history,
                    "Seu histórico está vazio",
                    "As páginas HTTPS visitadas aparecerão aqui organizadas por data.",
                    primaryContainerColor, onPrimaryContainerColor, onSurfaceColor, onSurfaceVariantColor);
                contentColumn.addView(emptyBox, new LinearLayout.LayoutParams(-1, -2));
                return;
            }

            String query = searchMode[0] ? rawQuery.trim().toLowerCase(Locale.ROOT) : "";
            List<BrowserLibraryStore.Entry> filtered = new ArrayList<>();
            for (BrowserLibraryStore.Entry entry : rawHistory) {
                if (query.isEmpty() || matchesEntry(entry, query)) {
                    filtered.add(entry);
                }
            }

            if (filtered.isEmpty()) {
                LinearLayout noMatchBox = buildLibraryEmptyState(
                    R.drawable.ms_search,
                    "Nenhum registro encontrado",
                    "Tente outro termo para filtrar seu histórico de navegação.",
                    primaryContainerColor, onPrimaryContainerColor, onSurfaceColor, onSurfaceVariantColor);
                contentColumn.addView(noMatchBox, new LinearLayout.LayoutParams(-1, -2));
                return;
            }

            SimpleDateFormat groupKeyFormat = new SimpleDateFormat("yyyyMMdd", Locale.getDefault());
            String currentGroupKey = null;
            LinearLayout currentGroupRows = null;

            for (final BrowserLibraryStore.Entry item : filtered) {
                String dayKey = groupKeyFormat.format(new Date(item.visitedAt));
                if (!dayKey.equals(currentGroupKey) || currentGroupRows == null) {
                    currentGroupKey = dayKey;

                    TextView dateHeader = new TextView(this);
                    dateHeader.setText(historyDateLabel(item.visitedAt));
                    dateHeader.setTextColor(primaryColor);
                    dateHeader.setTextSize(13);
                    dateHeader.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
                    dateHeader.setPadding(dp(6), contentColumn.getChildCount() == 0 ? dp(4) : dp(16), dp(6), dp(8));
                    contentColumn.addView(dateHeader, new LinearLayout.LayoutParams(-1, -2));

                    MaterialCardView groupCard = createLibraryGroupCard(cardSurfaceColor, inactiveStrokeColor);
                    currentGroupRows = new LinearLayout(this);
                    currentGroupRows.setOrientation(LinearLayout.VERTICAL);
                    groupCard.addView(currentGroupRows, new FrameLayout.LayoutParams(-1, -2));
                    contentColumn.addView(groupCard, new LinearLayout.LayoutParams(-1, -2));
                } else {
                    addMenuCardDivider(currentGroupRows, dividerColor);
                }

                final String displayTitle = (item.title == null || item.title.trim().isEmpty())
                    ? domainForAddressBar(item.url) : item.title.trim();

                LinearLayout row = buildLibraryEntryRow(
                    item, displayTitle, R.drawable.ms_language, R.drawable.ms_delete,
                    "Remover do histórico: " + displayTitle,
                    surfaceColor, onSurfaceColor, onSurfaceVariantColor, outlineVariantColor, rippleColor,
                    () -> {
                        hideKeyboard.run();
                        sheet.dismiss();
                        if (geckoEngine != null) {
                            loadUrlWithPrivacyHeaders(item.url);
                            showScreen(2);
                            vazio.setVisibility(View.GONE);
                        }
                    },
                    () -> {
                        if (browserLibraryStore.removeHistory(item.url)) {
                            refreshHomeShortcuts();
                            renderHolder[0].run();
                            showFeedback("Página removida do histórico", null, null);
                        }
                    });
                row.setOnLongClickListener(v -> {
                    showLibraryEntryActionsSheet(item, true, sheet, renderHolder[0]);
                    return true;
                });
                currentGroupRows.addView(row, new LinearLayout.LayoutParams(-1, -2));
            }
        };
        renderHolder[0] = renderHistory;

        final Runnable enterSearchMode = () -> {
            if (browserLibraryStore.getHistory().isEmpty()) return;
            searchMode[0] = true;
            sheet.toolbar.setVisibility(View.GONE);
            searchBarWrap.setVisibility(View.VISIBLE);
            searchInput.setText("");
            renderHistory.run();
            searchInput.requestFocus();
            searchInput.post(() -> {
                if (isFinishing() || isDestroyed() || !searchMode[0]
                    || !searchInput.isShown() || !searchInput.hasFocus()) return;
                android.view.inputmethod.InputMethodManager imm =
                    (android.view.inputmethod.InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
                if (imm != null) imm.showSoftInput(searchInput, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
            });
        };

        final Runnable exitSearchMode = () -> {
            if (!searchMode[0]) return;
            searchMode[0] = false;
            hideKeyboard.run();
            searchInput.setText("");
            searchBarWrap.setVisibility(View.GONE);
            sheet.toolbar.setVisibility(View.VISIBLE);
            renderHistory.run();
        };

        searchBtn.setOnClickListener(v -> enterSearchMode.run());
        searchBackBtn.setOnClickListener(v -> exitSearchMode.run());
        clearSearchBtn.setOnClickListener(v -> {
            searchInput.setText("");
            searchInput.requestFocus();
        });
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                if (searchMode[0]) renderHistory.run();
            }
        });
        searchInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) {
                hideKeyboard.run();
                return true;
            }
            return false;
        });

        clearHistoryBtn.setOnClickListener(v -> {
            if (browserLibraryStore.getHistory().isEmpty()) return;
            showSnavDecisionSheet(
                "Limpar histórico?",
                "Todas as páginas visitadas e pesquisas recentes serão removidas.",
                "Limpar",
                "Cancelar",
                () -> {
                    browserLibraryStore.clearHistory();
                    refreshHomeShortcuts();
                    if (searchMode[0]) exitSearchMode.run();
                    else renderHistory.run();
                    showFeedback("Histórico limpo", null, null);
                },
                null);
        });

        sheet.toolbar.setNavigationOnClickListener(v -> {
            if (searchMode[0]) {
                exitSearchMode.run();
                return;
            }
            hideKeyboard.run();
            sheet.dismiss();
        });
        sheet.setBackHandler(() -> {
            if (searchMode[0]) {
                exitSearchMode.run();
                return true;
            }
            hideKeyboard.run();
            return false;
        });
        sheet.setOnDismissListener(ignored -> hideKeyboard.run());

        renderHistory.run();
        sheet.setContentView(mainColumn);
        sheet.show();
    }

    private MaterialCardView createLibraryGroupCard(int cardSurfaceColor, int strokeColor) {
        MaterialCardView card = new MaterialCardView(this);
        card.setRadius(dp(20));
        card.setCardElevation(0f);
        card.setMaxCardElevation(0f);
        card.setStrokeWidth(Math.max(1, dp(1)));
        card.setStrokeColor(strokeColor);
        card.setCardBackgroundColor(cardSurfaceColor);
        return card;
    }

    private LinearLayout buildLibraryEmptyState(int iconRes, String headline, String subtitle,
            int badgeBgColor, int badgeIconColor, int onSurfaceColor, int onSurfaceVariantColor) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(dp(28), dp(64), dp(28), dp(48));

        FrameLayout iconContainer = new FrameLayout(this);
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setShape(GradientDrawable.RECTANGLE);
        badgeBg.setCornerRadius(dp(20));
        badgeBg.setColor(badgeBgColor);
        iconContainer.setBackground(badgeBg);

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setImageTintList(ColorStateList.valueOf(badgeIconColor));
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        iconContainer.addView(icon, new FrameLayout.LayoutParams(dp(28), dp(28), Gravity.CENTER));
        box.addView(iconContainer, new LinearLayout.LayoutParams(dp(64), dp(64)));

        TextView titleView = new TextView(this);
        titleView.setText(headline);
        titleView.setTextSize(18);
        titleView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        titleView.setTextColor(onSurfaceColor);
        titleView.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(-1, -2);
        titleParams.topMargin = dp(18);
        box.addView(titleView, titleParams);

        TextView subtitleView = new TextView(this);
        subtitleView.setText(subtitle);
        subtitleView.setTextSize(14);
        subtitleView.setTextColor(onSurfaceVariantColor);
        subtitleView.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams subParams = new LinearLayout.LayoutParams(-1, -2);
        subParams.topMargin = dp(8);
        box.addView(subtitleView, subParams);

        return box;
    }

    private LinearLayout buildLibraryEntryRow(final BrowserLibraryStore.Entry item, String displayTitle,
            int fallbackIconRes, int trailingIconRes, String trailingDescription,
            int surfaceColor, int onSurfaceColor, int onSurfaceVariantColor,
            int outlineVariantColor, int rippleColor,
            final Runnable onRowClick, final Runnable onTrailingClick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(64));
        row.setPadding(dp(14), dp(8), dp(6), dp(8));

        GradientDrawable mask = new GradientDrawable();
        mask.setShape(GradientDrawable.RECTANGLE);
        mask.setCornerRadius(dp(14));
        mask.setColor(Color.WHITE);
        row.setBackground(new RippleDrawable(ColorStateList.valueOf(rippleColor), null, mask));
        row.setClickable(true);
        row.setFocusable(true);

        FrameLayout iconBox = new FrameLayout(this);
        GradientDrawable boxBg = new GradientDrawable();
        boxBg.setShape(GradientDrawable.RECTANGLE);
        boxBg.setCornerRadius(dp(12));
        boxBg.setColor(com.google.android.material.color.MaterialColors.layer(surfaceColor, onSurfaceColor, 0.06f));
        boxBg.setStroke(dp(1), androidx.core.graphics.ColorUtils.setAlphaComponent(outlineVariantColor, 140));
        iconBox.setBackground(boxBg);

        ImageView icon = new ImageView(this);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        icon.setImageResource(fallbackIconRes);
        icon.setImageTintList(ColorStateList.valueOf(onSurfaceVariantColor));
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        bindFavicon(icon, item.url);
        iconBox.addView(icon, new FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER));
        row.addView(iconBox, new LinearLayout.LayoutParams(dp(40), dp(40)));

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);

        TextView name = new TextView(this);
        name.setText(displayTitle);
        name.setTextColor(onSurfaceColor);
        name.setTextSize(15);
        name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        name.setMaxLines(1);
        name.setEllipsize(TextUtils.TruncateAt.END);
        textCol.addView(name, new LinearLayout.LayoutParams(-1, -2));

        TextView address = new TextView(this);
        address.setText(item.url);
        address.setTextColor(onSurfaceVariantColor);
        address.setTextSize(12);
        address.setMaxLines(1);
        address.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams addressParams = new LinearLayout.LayoutParams(-1, -2);
        addressParams.topMargin = dp(2);
        textCol.addView(address, addressParams);

        LinearLayout.LayoutParams colParams = new LinearLayout.LayoutParams(0, -2, 1f);
        colParams.setMarginStart(dp(12));
        colParams.setMarginEnd(dp(4));
        row.addView(textCol, colParams);

        ImageButton trailingBtn = createTabsIconButton(
            trailingIconRes, trailingDescription, onSurfaceVariantColor, rippleColor);
        trailingBtn.setPadding(dp(13), dp(13), dp(13), dp(13));
        trailingBtn.setOnClickListener(v -> onTrailingClick.run());
        row.addView(trailingBtn, new LinearLayout.LayoutParams(dp(48), dp(48)));

        row.setOnClickListener(v -> onRowClick.run());
        return row;
    }

    private void showLibraryEntryActionsSheet(final BrowserLibraryStore.Entry item,
            final boolean historyEntry, final BrowserPanel parentSheet, final Runnable refreshList) {
        if (isFinishing() || isDestroyed() || item == null) return;
        final int surfaceColor = themeColor(com.google.android.material.R.attr.colorSurface, R.color.snav_surface);
        final int surfaceVariantColor = themeColor(com.google.android.material.R.attr.colorSurfaceVariant, R.color.snav_outline);
        final int onSurfaceColor = themeColor(com.google.android.material.R.attr.colorOnSurface, R.color.snav_on_surface);
        final int onSurfaceVariantColor = themeColor(com.google.android.material.R.attr.colorOnSurfaceVariant, R.color.snav_on_surface_variant);
        final int outlineVariantColor = themeColor(com.google.android.material.R.attr.colorOutlineVariant, R.color.snav_outline);
        final int primaryContainerColor = themeColor(com.google.android.material.R.attr.colorPrimaryContainer, R.color.snav_switch_primary_container);
        final int onPrimaryContainerColor = themeColor(com.google.android.material.R.attr.colorOnPrimaryContainer, R.color.snav_on_surface);
        final int errorColor = themeColor(androidx.appcompat.R.attr.colorError, R.color.snav_error);
        final int cardSurfaceColor = androidx.core.graphics.ColorUtils.blendARGB(surfaceColor, surfaceVariantColor, 0.35f);
        final int dividerColor = androidx.core.graphics.ColorUtils.setAlphaComponent(outlineVariantColor, 108);

        final BottomSheetDialog dialog = SnavSnackbar.track(new BottomSheetDialog(this));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(8), dp(16), dp(24));

        BottomSheetDragHandleView handle = new BottomSheetDragHandleView(this);
        root.addView(handle, new LinearLayout.LayoutParams(-1, -2));

        String displayTitle = (item.title == null || item.title.trim().isEmpty())
            ? domainForAddressBar(item.url) : item.title.trim();

        TextView headerTitle = new TextView(this);
        headerTitle.setText(displayTitle);
        headerTitle.setTextSize(16);
        headerTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        headerTitle.setTextColor(onSurfaceColor);
        headerTitle.setMaxLines(1);
        headerTitle.setEllipsize(TextUtils.TruncateAt.END);
        headerTitle.setPadding(dp(8), 0, dp(8), dp(2));
        root.addView(headerTitle, new LinearLayout.LayoutParams(-1, -2));

        TextView headerUrl = new TextView(this);
        headerUrl.setText(item.url);
        headerUrl.setTextSize(12);
        headerUrl.setTextColor(onSurfaceVariantColor);
        headerUrl.setMaxLines(1);
        headerUrl.setEllipsize(TextUtils.TruncateAt.END);
        headerUrl.setPadding(dp(8), 0, dp(8), dp(14));
        root.addView(headerUrl, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout actionsCard = addMenuGroupCard(root, cardSurfaceColor, 12);
        addMenuCardRow(actionsCard, R.drawable.ms_open_in_browser, "Abrir", null,
            null, false, 0, true, onSurfaceColor, onSurfaceVariantColor,
            primaryContainerColor, onPrimaryContainerColor, dividerColor, () -> {
                dialog.dismiss();
                if (parentSheet != null) parentSheet.dismiss();
                if (geckoEngine != null) {
                    loadUrlWithPrivacyHeaders(item.url);
                    showScreen(2);
                    vazio.setVisibility(View.GONE);
                }
            });
        addMenuCardDivider(actionsCard, dividerColor);
        addMenuCardRow(actionsCard, R.drawable.ms_tab_duplicate, "Abrir em nova aba", null,
            null, false, 0, true, onSurfaceColor, onSurfaceVariantColor,
            primaryContainerColor, onPrimaryContainerColor, dividerColor, () -> {
                dialog.dismiss();
                if (parentSheet != null) parentSheet.dismiss();
                createBrowserTab(item.url);
            });

        if (historyEntry) {
            boolean alreadyBookmarked = false;
            for (BrowserLibraryStore.Entry bm : browserLibraryStore.getBookmarks()) {
                if (item.url.equals(bm.url)) {
                    alreadyBookmarked = true;
                    break;
                }
            }
            if (!alreadyBookmarked) {
                addMenuCardDivider(actionsCard, dividerColor);
                addMenuCardRow(actionsCard, R.drawable.ms_bookmark_add, "Salvar nos favoritos", null,
                    null, false, 0, true, onSurfaceColor, onSurfaceVariantColor,
                    primaryContainerColor, onPrimaryContainerColor, dividerColor, () -> {
                        dialog.dismiss();
                        if (browserLibraryStore.addBookmark(item.title, item.url)) {
                            showFeedback("Página salva nos favoritos", null, null);
                        }
                    });
            }
        } else {
            boolean isPinned = false;
            for (BrowserLibraryStore.Entry pinned : browserLibraryStore.getPinned()) {
                if (item.url.equals(pinned.url)) {
                    isPinned = true;
                    break;
                }
            }
            final boolean currentlyPinned = isPinned;
            addMenuCardDivider(actionsCard, dividerColor);
            addMenuCardRow(actionsCard,
                currentlyPinned ? R.drawable.ms_keep_off : R.drawable.ms_keep,
                currentlyPinned ? "Desafixar dos atalhos" : "Fixar nos atalhos",
                null, null, false, 0, true, onSurfaceColor, onSurfaceVariantColor,
                primaryContainerColor, onPrimaryContainerColor, dividerColor, () -> {
                    dialog.dismiss();
                    if (currentlyPinned) {
                        if (browserLibraryStore.unpin(item.url)) {
                            refreshHomeShortcuts();
                            showFeedback("Página desafixada", null, null);
                        }
                    } else {
                        if (browserLibraryStore.pin(item.title, item.url)) {
                            refreshHomeShortcuts();
                            showFeedback("Página fixada nos atalhos", null, null);
                        } else {
                            showFeedback("Você pode fixar até 4 atalhos", com.google.android.material.snackbar.Snackbar.LENGTH_SHORT);
                        }
                    }
                });
        }

        addMenuCardDivider(actionsCard, dividerColor);
        addMenuCardRow(actionsCard, R.drawable.ms_content_copy, "Copiar endereço", null,
            null, false, 0, true, onSurfaceColor, onSurfaceVariantColor,
            primaryContainerColor, onPrimaryContainerColor, dividerColor, () -> {
                dialog.dismiss();
                copyContextAddress(item.url);
            });
        addMenuCardDivider(actionsCard, dividerColor);
        addMenuCardRow(actionsCard, R.drawable.ms_share, "Compartilhar", null,
            null, false, 0, true, onSurfaceColor, onSurfaceVariantColor,
            primaryContainerColor, onPrimaryContainerColor, dividerColor, () -> {
                dialog.dismiss();
                shareContextAddress(item.url);
            });

        LinearLayout dangerCard = addMenuGroupCard(root, cardSurfaceColor, 0);
        addMenuCardRow(dangerCard, R.drawable.ms_delete,
            historyEntry ? "Remover do histórico" : "Remover dos favoritos",
            null, null, false, 0, true, errorColor, errorColor,
            primaryContainerColor, onPrimaryContainerColor, dividerColor, () -> {
                dialog.dismiss();
                if (historyEntry) {
                    if (browserLibraryStore.removeHistory(item.url)) {
                        refreshHomeShortcuts();
                        if (refreshList != null) refreshList.run();
                        showFeedback("Página removida do histórico", null, null);
                    }
                } else {
                    if (browserLibraryStore.removeBookmark(item.url)) {
                        if (refreshList != null) refreshList.run();
                        showFeedback("Favorito removido", "Desfazer", () -> {
                            browserLibraryStore.addBookmark(item.title, item.url);
                            if (activeBookmarksRefreshCallback != null) {
                                activeBookmarksRefreshCallback.run();
                            }
                        });
                    }
                }
            });

        NestedScrollView scroll = new NestedScrollView(this);
        scroll.addView(root, new FrameLayout.LayoutParams(-1, -2));
        dialog.setContentView(scroll);
        dialog.show();
        View sheetSurface = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
        if (sheetSurface != null) {
            sheetSurface.setBackgroundTintList(ColorStateList.valueOf(surfaceColor));
        }
    }

    private void showDownloadsBottomSheet() {
        final BrowserPanel sheet = new BrowserPanel("Downloads");
        sheet.toolbar.getMenu().add("Informações de downloads")
            .setIcon(R.drawable.ms_info)
            .setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_ALWAYS);
        sheet.toolbar.setOnMenuItemClickListener(item -> {
            showDownloadInformation();
            return true;
        });
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(0, dp(8), 0, dp(16));
        final TextView progress = new TextView(this);
        progress.setTextColor(themeColor(com.google.android.material.R.attr.colorOnSurfaceVariant, R.color.snav_on_surface_variant));
        progress.setTextSize(14);
        progress.setPadding(dp(16), dp(8), dp(16), dp(8));
        root.addView(progress, new LinearLayout.LayoutParams(-1, -2));
        final Handler progressHandler = new Handler(Looper.getMainLooper());
        final Runnable[] updateProgress = new Runnable[1];
        updateProgress[0] = () -> {
            StringBuilder text = new StringBuilder();
            for (DownloadStatus status : ACTIVE_DOWNLOADS.values()) {
                if (text.length() > 0) text.append("\n");
                text.append(status.name).append(" · ");
                if (status.total > 0) text.append(Math.min(100, (int) (status.bytes * 100.0 / status.total))).append("%");
                else text.append(android.text.format.Formatter.formatShortFileSize(this, status.bytes));
            }
            progress.setText(text);
            progress.setVisibility(text.length() == 0 ? View.GONE : View.VISIBLE);
            if (sheet.isShowing()) progressHandler.postDelayed(updateProgress[0], 500);
        };
        sheet.setOnDismissListener(dialog -> progressHandler.removeCallbacks(updateProgress[0]));
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        if (Build.VERSION.SDK_INT >= 29) {
            android.database.Cursor cursor = null;
            try {
                String[] projection = {
                    MediaStore.MediaColumns._ID,
                    MediaStore.MediaColumns.DISPLAY_NAME,
                    MediaStore.MediaColumns.SIZE,
                    MediaStore.MediaColumns.DATE_MODIFIED
                };
                cursor = getContentResolver().query(MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    projection, null, null, MediaStore.MediaColumns.DATE_MODIFIED + " DESC");
                if (cursor == null) {
                    addDownloadReadError(list);
                } else {
                    int idColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID);
                    int nameColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME);
                    int sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE);
                    while (cursor.moveToNext()) {
                        final Uri itemUri = ContentUris.withAppendedId(
                            MediaStore.Downloads.EXTERNAL_CONTENT_URI, cursor.getLong(idColumn));
                        String name = cursor.getString(nameColumn);
                        long size = cursor.getLong(sizeColumn);
                        addDownloadFileRow(list, itemUri, name, size);
                    }
                }
            } catch (Exception error) {
                logDiagnostic("Falha ao consultar downloads: " + error.getClass().getSimpleName());
                addDownloadReadError(list);
            } finally {
                if (cursor != null) cursor.close();
            }
        } else if (checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            android.database.Cursor legacyCursor = null;
            try {
                Uri filesUri = MediaStore.Files.getContentUri("external");
                String[] projection = { MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME,
                    MediaStore.MediaColumns.SIZE, MediaStore.MediaColumns.DATA };
                String selection = MediaStore.MediaColumns.DATA + " LIKE ?";
                String[] selectionArgs = { "%" + java.io.File.separator + Environment.DIRECTORY_DOWNLOADS + java.io.File.separator + "%" };
                legacyCursor = getContentResolver().query(filesUri, projection, selection, selectionArgs,
                    MediaStore.MediaColumns.DATE_MODIFIED + " DESC");
                if (legacyCursor == null) {
                    addDownloadReadError(list);
                } else {
                    int idColumn = legacyCursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID);
                    int nameColumn = legacyCursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME);
                    int sizeColumn = legacyCursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE);
                    while (legacyCursor.moveToNext()) {
                        Uri itemUri = ContentUris.withAppendedId(filesUri, legacyCursor.getLong(idColumn));
                        addDownloadFileRow(list, itemUri, legacyCursor.getString(nameColumn), legacyCursor.getLong(sizeColumn));
                    }
                }
            } catch (Exception error) {
                logDiagnostic("Falha ao consultar downloads legados: " + error.getClass().getSimpleName());
                addDownloadReadError(list);
            } finally {
                if (legacyCursor != null) legacyCursor.close();
            }
        } else {
            addPreferenceRow(list, R.drawable.ms_folder, "Acesso aos arquivos",
                "Toque para permitir a leitura dos downloads neste Android", () -> {
                    sheet.dismiss();
                    requestPermissions(new String[] { android.Manifest.permission.WRITE_EXTERNAL_STORAGE }, 4105);
                });
        }
        if (list.getChildCount() == 0) addDownloadsEmptyState(list);
        sheet.setContentView(root);
        sheet.show();
        updateProgress[0].run();
    }

    private void showDownloadInformation() {
        BrowserPanel panel = new BrowserPanel("Informações de downloads");
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, 0, 0, dp(24));
        addPreferenceHeading(content, "Armazenamento");
        addPreferenceRow(content, R.drawable.ms_folder, "Local dos arquivos",
            "Pasta Downloads do dispositivo. O Snav usa esse local fixo.", null);
        addPreferenceHeading(content, "Ações disponíveis");
        addPreferenceRow(content, R.drawable.ms_open_in_new, "Abrir arquivo",
            "Toque em um download para abri-lo com um aplicativo compatível.", null);
        addPreferenceRow(content, R.drawable.ms_delete, "Excluir do dispositivo",
            "Mantenha um arquivo pressionado. O Snav sempre pede confirmação antes de excluir o arquivo.", null);
        addPreferenceRow(content, R.drawable.ms_info, "Sobre esta lista",
            "Mostra os arquivos acessíveis ao Snav na pasta Downloads, não um histórico separado. A disponibilidade depende da versão e das permissões do Android.", null);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(content);
        panel.setContentView(scroll);
        panel.setBackHandler(() -> { showDownloadsBottomSheet(); return true; });
        panel.toolbar.setNavigationOnClickListener(v -> showDownloadsBottomSheet());
        panel.show();
    }

    private void addDownloadReadError(LinearLayout list) {
        list.addView(createEmptyState(R.drawable.ms_error, "Não foi possível ler os downloads",
            "O Android pode limitar o acesso aos arquivos. Volte e tente novamente."),
            new LinearLayout.LayoutParams(-1, -2));
    }

    private void addDownloadsEmptyState(LinearLayout list) {
        list.addView(createEmptyState(R.drawable.ms_download, "Nenhum arquivo disponível",
            "Os arquivos baixados e acessíveis ao Snav aparecem aqui."),
            new LinearLayout.LayoutParams(-1, -1));
    }

    private void addDownloadFileRow(final LinearLayout list, final Uri itemUri, String name, long size) {
        final View item = createPreferenceRow(R.drawable.ms_description,
            name == null ? "Arquivo" : name,
            android.text.format.Formatter.formatShortFileSize(this, size), () -> { });
        item.setContentDescription((name == null ? "Arquivo" : name)
            + ". " + android.text.format.Formatter.formatShortFileSize(this, size)
            + ". Toque para abrir ou mantenha pressionado para excluir");
        item.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                try {
                    Intent open = new Intent(Intent.ACTION_VIEW);
                    open.setDataAndType(itemUri, getContentResolver().getType(itemUri));
                    open.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivity(open);
                } catch (ActivityNotFoundException error) {
                    showFeedback("Nenhum aplicativo disponível para abrir este arquivo", com.google.android.material.snackbar.Snackbar.LENGTH_LONG);
                } catch (SecurityException error) {
                    showFeedback("O Android não autorizou o acesso a este arquivo", null, null);
                }
            }
        });
        item.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View view) {
                SnavSnackbar.dialogBuilder(MainActivity.this)
                    .setTitle("Excluir download?")
                    .setMessage("O arquivo será removido da pasta Downloads")
                    .setNegativeButton("Cancelar", null)
                    .setPositiveButton("Excluir", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface dialog, int which) {
                            try {
                                int deleted = getContentResolver().delete(itemUri, null, null);
                                if (deleted > 0) {
                                    list.removeView(item);
                                    if (list.getChildCount() == 0) {
                                        addDownloadsEmptyState(list);
                                    }
                                    showFeedback("Download excluído", com.google.android.material.snackbar.Snackbar.LENGTH_SHORT);
                                } else showFeedback("Não foi possível excluir o arquivo", com.google.android.material.snackbar.Snackbar.LENGTH_LONG);
                            } catch (SecurityException error) {
                                showFeedback("O Android não autorizou a exclusão deste arquivo", com.google.android.material.snackbar.Snackbar.LENGTH_LONG);
                            }
                        }
                    }).show();
                return true;
            }
        });
        list.addView(item, new LinearLayout.LayoutParams(-1, -2));
    }

    private static final int REQUEST_IMPORT_BOOKMARKS = 6121;
    private static final int REQUEST_EXPORT_BOOKMARKS = 6122;
    private void importBookmarks() {
        Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        picker.addCategory(Intent.CATEGORY_OPENABLE);
        picker.setType("text/html");
        try { startActivityForResult(picker, REQUEST_IMPORT_BOOKMARKS); }
        catch (ActivityNotFoundException error) { showFeedback("Não foi possível abrir o seletor de arquivos", com.google.android.material.snackbar.Snackbar.LENGTH_LONG); }
    }

    private void exportBookmarks() {
        Intent picker = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        picker.addCategory(Intent.CATEGORY_OPENABLE);
        picker.setType("text/html");
        picker.putExtra(Intent.EXTRA_TITLE, "snav-bookmarks.html");
        try { startActivityForResult(picker, REQUEST_EXPORT_BOOKMARKS); }
        catch (ActivityNotFoundException error) { showFeedback("Não foi possível abrir o seletor de arquivos", com.google.android.material.snackbar.Snackbar.LENGTH_LONG); }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (geckoPrompts != null && geckoPrompts.onActivityResult(requestCode, resultCode, data)) return;
        if (extensionManager != null && extensionManager.onActivityResult(requestCode, resultCode, data)) return;
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (requestCode == ExtensionManager.REQUEST_XPI) {
            pendingExtensionFile = uri;
            return;
        }
        if (browserLibraryStore == null) return;
        try {
            if (requestCode == REQUEST_IMPORT_BOOKMARKS) {
                StringBuilder html = new StringBuilder();
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(getContentResolver().openInputStream(uri), "UTF-8"))) {
                    String line;
                    while ((line = reader.readLine()) != null && html.length() <= 2_000_000) html.append(line).append('\n');
                }
                int count = browserLibraryStore.importBookmarks(html.toString());
                if (activeBookmarksRefreshCallback != null) {
                    activeBookmarksRefreshCallback.run();
                }
                showFeedback(count + " favoritos importados ou já existentes", com.google.android.material.snackbar.Snackbar.LENGTH_LONG);
            } else if (requestCode == REQUEST_EXPORT_BOOKMARKS) {
                try (OutputStream output = getContentResolver().openOutputStream(uri)) {
                    if (output == null) throw new IOException("Destino indisponível");
                    output.write(browserLibraryStore.exportBookmarksHtml().getBytes("UTF-8"));
                    output.flush();
                }
                showFeedback("Favoritos exportados", com.google.android.material.snackbar.Snackbar.LENGTH_LONG);
            }
        } catch (Exception error) {
            logDiagnostic("Falha na importação/exportação de favoritos: " + error.getClass().getSimpleName());
            showFeedback("Não foi possível processar o arquivo", com.google.android.material.snackbar.Snackbar.LENGTH_LONG);
        }
    }

	private void showSiteInfoBottomSheet() {
		final String currentUrl = geckoEngine == null ? null : geckoEngine.getCurrentUri();
		final Uri pageUri = currentUrl == null ? null : Uri.parse(currentUrl);
		final String scheme = pageUri == null ? null : pageUri.getScheme();
		final String host = pageUri == null ? null : pageUri.getHost();
		final BottomSheetDialog sheet = trackPrivateDialog(SnavSnackbar.track(new BottomSheetDialog(this)));
		LinearLayout content = new LinearLayout(this);
		content.setOrientation(LinearLayout.VERTICAL);
		content.setPadding(siteInfoDp(24), siteInfoDp(22), siteInfoDp(24), siteInfoDp(28));
		BottomSheetDragHandleView handle = new BottomSheetDragHandleView(this);
		content.addView(handle, new LinearLayout.LayoutParams(-1, dp(48)));

		TextView title = new TextView(this);
		title.setText("Informações do site");
		title.setTextColor(themeColor(com.google.android.material.R.attr.colorOnSurface, R.color.snav_on_surface));
		title.setTextSize(20);
		title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
		title.setPadding(0, 0, 0, siteInfoDp(18));
		content.addView(title);
		addSiteInfoRow(content, "Endereço completo", currentUrl == null ? "Nenhum endereço aberto" : currentUrl);

		addSiteInfoRow(content, "Conexão", "https".equalsIgnoreCase(scheme) ? "HTTPS — conexão criptografada" : "about".equalsIgnoreCase(scheme) ? "Página interna do GeckoView" : "Não disponível");
        addSiteInfoRow(content, "Proteção", "GeckoView · " + TrackingProtectionPolicy.label(Dados) + ". Consulte a proteção deste site para verificar exceções.");
        if (isSecureOrigin(currentUrl)) addLibraryAction(content, "Proteção contra rastreamento deste site", () -> {
            sheet.dismiss(); showCurrentSiteTrackingProtection();
        });
		addSiteInfoRow(content, "Permissões", "Câmera, microfone e localização exigem autorização para o site e, quando necessário, para o aplicativo no Android");
        if (isSecureOrigin(currentUrl)) {
            addLibraryAction(content, "Gerenciar permissões do site", () -> {
                sheet.dismiss();
                showSitePermissions(currentUrl);
            });
        }
		addSiteInfoRow(content, "JavaScript", javaScriptEnabled ? "Ativado para o navegador" : "Desativado para o navegador");

		TextView clearData = new TextView(this);
        final boolean privateSite = isPrivateTab();
		clearData.setText(privateSite ? "Encerrar sessão anônima" : "Limpar dados deste site");
		clearData.setTextColor(themeColor(com.google.android.material.R.attr.colorOnPrimary, android.R.color.white));
		clearData.setTextSize(14);
		clearData.setGravity(Gravity.CENTER);
		clearData.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
		clearData.setMinHeight(siteInfoDp(48));
		clearData.setPadding(siteInfoDp(16), siteInfoDp(10), siteInfoDp(16), siteInfoDp(10));
		clearData.setBackgroundResource(R.drawable.snav_accent_ripple);
		clearData.setClickable(true);
		clearData.setFocusable(true);
		LinearLayout.LayoutParams clearDataParams = new LinearLayout.LayoutParams(-1, dp(48));
		clearDataParams.topMargin = siteInfoDp(12);
		content.addView(clearData, clearDataParams);
		clearData.setOnClickListener(new View.OnClickListener() {
			@Override public void onClick(View view) {
                if (privateSite) {
                    sheet.dismiss();
                    showSnavDecisionSheet("Encerrar navegação anônima?", "Todas as abas anônimas serão fechadas. Os dados das abas normais não serão apagados.",
                        "Encerrar", "Cancelar", MainActivity.this::closePrivateBrowsing, null);
                    return;
                }
				if (host == null || geckoEngine == null) {
					showFeedback("Abra um site para limpar os dados", com.google.android.material.snackbar.Snackbar.LENGTH_SHORT);
					return;
				}
				sheet.dismiss();
				showSnavDecisionSheet("Limpar dados do site?",
					"Remover cookies, armazenamento e permissões associados a " + host + "? A página atual será encerrada para evitar recriação imediata dos dados.",
					"Limpar", "Cancelar", new Runnable() {
						@Override public void run() {
							if (geckoEngine == null) return;
						geckoEngine.clearSiteData(host).accept(
							new GeckoResult.Consumer<Void>() {
								@Override public void accept(Void ignored) {
									if (!isFinishing() && !isDestroyed()) showFeedback("Dados do site removidos", com.google.android.material.snackbar.Snackbar.LENGTH_SHORT);
								}
							},
							new GeckoResult.Consumer<Throwable>() {
								@Override public void accept(Throwable error) {
									logDiagnostic("Falha ao limpar dados do site: " + error.getClass().getSimpleName());
									if (!isFinishing() && !isDestroyed()) showFeedback("Não foi possível limpar os dados do site", com.google.android.material.snackbar.Snackbar.LENGTH_LONG);
								}
							}
						);
						}
					}, null);
			}
		});
		TextView managePermissions = new TextView(this);
		managePermissions.setText("Gerenciar permissões do aplicativo");
		managePermissions.setTextColor(themeColor(com.google.android.material.R.attr.colorOnPrimary, android.R.color.white));
		managePermissions.setTextSize(14);
		managePermissions.setGravity(Gravity.CENTER);
		managePermissions.setMinHeight(siteInfoDp(48));
		managePermissions.setPadding(siteInfoDp(16), siteInfoDp(10), siteInfoDp(16), siteInfoDp(10));
		managePermissions.setBackgroundResource(R.drawable.snav_accent_ripple);
		managePermissions.setClickable(true);
		managePermissions.setFocusable(true);
		LinearLayout.LayoutParams managePermissionsParams = new LinearLayout.LayoutParams(-1, dp(48));
		managePermissionsParams.topMargin = siteInfoDp(10);
		content.addView(managePermissions, managePermissionsParams);
		managePermissions.setOnClickListener(new View.OnClickListener() {
			@Override public void onClick(View view) {
				sheet.dismiss();
				Intent settings = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()));
				try { startActivity(settings); }
				catch (ActivityNotFoundException error) { showFeedback("Não foi possível abrir as configurações do aplicativo", com.google.android.material.snackbar.Snackbar.LENGTH_SHORT); }
			}
		});
		ScrollView scroll = new ScrollView(this);
		scroll.setFillViewport(true);
		scroll.setClipToPadding(false);
		scroll.addView(content, new ScrollView.LayoutParams(-1, -2));
		sheet.setContentView(scroll);
		sheet.setCancelable(true);
		sheet.show();
		sheet.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
		sheet.getBehavior().setSkipCollapsed(true);
		if (sheet.getWindow() != null) sheet.getWindow().setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
	}



			@Override
	public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
		super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_PRIVATE_NOTIFICATIONS) {
            boolean requested = pendingPrivateRequest;
            String url = pendingPrivateUrl;
            pendingPrivateRequest = false; pendingPrivateUrl = null;
            if (requested && PrivateBrowsingService.canNotify(this)) createBrowserTab(url, true);
            else showFeedback("A navegação anônima não foi iniciada: permita a notificação de sessão nas configurações do Android.", com.google.android.material.snackbar.Snackbar.LENGTH_LONG);
            return;
        }
        if (geckoPrompts != null && geckoPrompts.onRequestPermissionsResult(requestCode)) return;
        if (extensionManager != null && extensionManager.onRequestPermissionsResult(requestCode)) return;
		if (requestCode == 4103) {
			String[] requested = pendingAndroidPermissions;
			GeckoSession.PermissionDelegate.Callback callback = pendingAndroidPermissionCallback;
			String origin = pendingAndroidPermissionOrigin;
            GeckoSession requestingSession = pendingAndroidPermissionSession;
            pendingAndroidPermissionSession = null;
			pendingAndroidPermissionCallback = null;
			pendingAndroidPermissionOrigin = null;
			pendingAndroidPermissions = null;
			boolean permissionsGranted = areAndroidPermissionsGranted(requested);
			if (!permissionsGranted && Build.VERSION.SDK_INT >= 23 && requested != null) {
				boolean locationAvailable = checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
					|| checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED;
				for (String permission : requested) {
					boolean locationPermission = android.Manifest.permission.ACCESS_FINE_LOCATION.equals(permission)
						|| android.Manifest.permission.ACCESS_COARSE_LOCATION.equals(permission);
					if (locationPermission && locationAvailable) continue;
					if (checkSelfPermission(permission) != android.content.pm.PackageManager.PERMISSION_GRANTED
						&& !shouldShowRequestPermissionRationale(permission)) {
                        if (requestingSession == null || !requestingSession.getSettings().getUsePrivateMode())
						    Dados.edit().putBoolean(permissionDenialKey(permission), true).apply();
					}
				}
			}
			boolean sameOrigin = geckoEngine != null && requestingSession == geckoEngine.getSession() && pendingAndroidPermissionEpoch == permissionDocumentEpoch
                && isSameOrigin(origin, geckoEngine.getCurrentUri());
			if (callback != null) {
				if (permissionsGranted && sameOrigin) callback.grant(); else callback.reject();
			}
			GeckoSession.PermissionDelegate.MediaCallback media = pendingMediaPermissionCallback;
			if (media != null) {
				String mediaOrigin = pendingMediaPermissionOrigin;
				GeckoSession.PermissionDelegate.MediaSource[] video = pendingVideoSources;
				GeckoSession.PermissionDelegate.MediaSource[] audio = pendingAudioSources;
				pendingMediaPermissionCallback = null;
				pendingMediaPermissionOrigin = null;
				pendingVideoSources = null;
				pendingAudioSources = null;
				if (permissionsGranted && sameOrigin && isSameOrigin(mediaOrigin, geckoEngine.getCurrentUri())) {
                    geckoEngine.getSession().getPermissionDelegate().onMediaPermissionRequest(
                        geckoEngine.getSession(), mediaOrigin, video, audio, media);
				} else {
					media.reject();
				}
			}
        } else if (requestCode == 4106) {
            pendingDownloadNotificationPermission = false;
        } else if (requestCode == 4107) {
            GeckoResult<Integer> result = pendingNotificationPermission;
            String origin = pendingNotificationOrigin;
            pendingNotificationPermission = null;
            pendingNotificationOrigin = null;
            if (result != null) finishContentPermission(result, grantResults != null && grantResults.length > 0
                && grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED
                && geckoEngine != null && pendingNotificationSession == geckoEngine.getSession()
                && pendingNotificationEpoch == permissionDocumentEpoch && isSameOrigin(origin, geckoEngine.getCurrentUri())
                && WebNotificationBridge.areEnabled(this));
		} else if (requestCode == 4105) {
            boolean granted = grantResults != null && grantResults.length > 0
                && grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED;
            if (granted) showDownloadsBottomSheet();
            else showFeedback("Permita o acesso aos arquivos para ver os downloads", com.google.android.material.snackbar.Snackbar.LENGTH_LONG);
        } else if (requestCode == 4104) {
			boolean granted = grantResults != null && grantResults.length > 0
				&& grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED;
			WebResponse response = pendingGeckoDownload;
			String name = pendingGeckoDownloadName;
			pendingGeckoDownload = null;
			pendingGeckoDownloadName = null;
			if (response != null) {
				if (granted) saveGeckoDownload(response, name);
				else {
					closeResponseBody(response);
					showFeedback("Download cancelado. Permita o acesso aos arquivos para baixar.", com.google.android.material.snackbar.Snackbar.LENGTH_LONG);
				}
			}
		}
	}

    private int themeColor(int attribute, int fallback) {
        return com.google.android.material.color.MaterialColors.getColor(this, attribute, getColor(fallback));
    }

    // Material handles accessibility-adjusted duration and swipe dismissal.
    void showFeedback(String message, String action, Runnable onAction) {
        SnavSnackbar.show(this, message, action == null
            ? com.google.android.material.snackbar.Snackbar.LENGTH_SHORT
            : com.google.android.material.snackbar.Snackbar.LENGTH_LONG, action, onAction);
    }

    void showFeedback(String message, int duration) {
        SnavSnackbar.show(this, message, duration);
    }

    private void addDynamicColorPreference() {
        if (linear33 == null || linear33.findViewWithTag("snav_dynamic_color") != null) return;
        LinearLayout row = new LinearLayout(this);
        row.setTag("snav_dynamic_color");
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(dp(8), dp(8), dp(8), dp(8));
        MaterialSwitch toggle = new MaterialSwitch(this);
        toggle.setText("Cores dinâmicas");
        toggle.setTextColor(themeColor(com.google.android.material.R.attr.colorOnSurface, R.color.snav_on_surface));
        boolean available = com.google.android.material.color.DynamicColors.isDynamicColorAvailable();
        toggle.setChecked(available && Dados.getBoolean("dynamic_color", true));
        toggle.setEnabled(available);
        row.addView(toggle);
        TextView summary = new TextView(this);
        summary.setText(available ? "Usar as cores do dispositivo. Desative para usar as cores do Snav."
            : "Indisponível neste dispositivo. O Snav usa suas próprias cores.");
        summary.setTextColor(themeColor(com.google.android.material.R.attr.colorOnSurfaceVariant, R.color.snav_on_surface_variant));
        summary.setTextSize(14);
        row.addView(summary);
        LinearLayout appearance = findViewById(R.id.tools_appearance);
        appearance.addView(row);
        toggle.setOnCheckedChangeListener((button, checked) -> {
            Dados.edit().putBoolean("dynamic_color", checked).apply();
            recreate();
        });
    }

    private void showTrackingProtectionSettings() {
        if (geckoEngine == null || isFinishing() || isDestroyed()) return;
        BrowserPanel panel = new BrowserPanel("Rastreamento");
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, 0, 0, dp(24));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(content, new ScrollView.LayoutParams(-1, -2));
        panel.setContentView(scroll);
        Runnable back = () -> { panel.dismiss(); openPrivacyToolsPanel(); };
        panel.toolbar.setNavigationOnClickListener(v -> back.run());
        panel.setBackHandler(() -> { back.run(); return true; });
        renderTrackingProtection(content, panel);
        panel.show();
    }

    private void applyTrackingPreference() {
        if (geckoEngine != null) geckoEngine.applyTrackingProtection();
        updateHomePrivacyPill();
        showFeedback("Proteção atualizada em todas as abas. Recarregue páginas já abertas para aplicar ao conteúdo existente.",
            com.google.android.material.snackbar.Snackbar.LENGTH_LONG);
    }

    private void addTrackingToggle(LinearLayout parent, String title, String summary, String key, boolean checked) {
        LinearLayout row = (LinearLayout) createPreferenceRow(0, title, summary, null);
        MaterialSwitch toggle = new MaterialSwitch(this);
        toggle.setContentDescription(title);
        toggle.setTag(key);
        toggle.setMinimumHeight(dp(48));
        toggle.setChecked(checked);
        row.addView(toggle, new LinearLayout.LayoutParams(-2, -2));
        applyMenuRowRipple(row);
        row.setOnClickListener(v -> toggle.setChecked(!toggle.isChecked()));
        toggle.setOnCheckedChangeListener((button, value) -> {
            Dados.edit().putBoolean(key, value).apply();
            applyTrackingPreference();
        });
        parent.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }

    private void renderTrackingProtection(LinearLayout content, BrowserPanel panel) {
        content.removeAllViews();
        addPreferenceRow(content, R.drawable.ms_shield, "Proteção aprimorada contra rastreamento",
            "Reduz rastreamento com recursos nativos do GeckoView e listas da Mozilla. Não bloqueia todos os anúncios nem garante anonimato. Mudanças valem para abas normais e anônimas; páginas abertas precisam ser recarregadas.", null);
        addPreferenceRow(content, 0, "Nível de proteção", TrackingProtectionPolicy.label(Dados), () -> {
            String[] modes = {TrackingProtectionPolicy.NORMAL, TrackingProtectionPolicy.STRICT, TrackingProtectionPolicy.CUSTOM};
            String selected = TrackingProtectionPolicy.mode(Dados);
            int index = java.util.Arrays.asList(modes).indexOf(selected);
            SnavSnackbar.dialogBuilder(this).setTitle("Nível de proteção")
                .setSingleChoiceItems(new String[]{"Normal (padrão)", "Rigoroso", "Personalizado"}, index, (dialog, choice) -> {
                    Dados.edit().putString(TrackingProtectionPolicy.MODE, modes[choice]).apply();
                    applyTrackingPreference(); dialog.dismiss();
                    if (panel.isShowing()) renderTrackingProtection(content, panel);
                }).setNegativeButton("Cancelar", null).show();
        });
        String mode = TrackingProtectionPolicy.mode(Dados);
        addPreferenceRow(content, 0, "Como funciona", TrackingProtectionPolicy.STRICT.equals(mode)
            ? "Listas rigorosas, rastreadores de conteúdo/e-mail, mitigação reforçada de fingerprinting e remoção de dados de rastreadores por redirecionamento. Alguns sites podem deixar de funcionar."
            : TrackingProtectionPolicy.CUSTOM.equals(mode) ? "Escolha os mecanismos abaixo. As listas continuam sendo fornecidas pelo Gecko; desativar um mecanismo pode reduzir sua privacidade."
            : "Listas padrão de anúncios, análise e redes sociais, bloqueio de criptomineradores e fingerprinting conhecidos, mitigação básica nativa e isolamento de cookies entre sites.", null);
        if (TrackingProtectionPolicy.CUSTOM.equals(mode)) {
            addPreferenceHeading(content, "Proteção personalizada");
            for (int i = 0; i < TrackingProtectionPolicy.KEYS.length; i++)
                addTrackingToggle(content, TrackingProtectionPolicy.LABELS[i], TrackingProtectionPolicy.SUMMARIES[i],
                    TrackingProtectionPolicy.key(TrackingProtectionPolicy.KEYS[i]), TrackingProtectionPolicy.custom(Dados, i));
        }
        addPreferenceHeading(content, "Cookies e privacidade adicional");
        TrackingProtectionPolicy policy = new TrackingProtectionPolicy(Dados);
        addPreferenceRow(content, R.drawable.ms_cookie, "Isolamento de cookies",
            policy.cookieBehavior == org.mozilla.geckoview.ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS
                ? "Ativo nas abas normais e anônimas. Cookies de terceiros são separados por site."
                : "Sem isolamento. Cookies de rastreadores conhecidos continuam rejeitados. Configure no modo Personalizado.", null);
        addTrackingToggle(content, "Global Privacy Control (GPC)",
            "Sinalizar que você não deseja a venda ou o compartilhamento dos seus dados. Sites podem não respeitar o sinal. O Gecko sempre o ativa em abas anônimas.",
            TrackingProtectionPolicy.GPC, Dados.getBoolean(TrackingProtectionPolicy.GPC, false));
        addPreferenceHeading(content, "Corrigir problemas em sites");
        addTrackingToggle(content, "Corrigir problemas principais",
            "Usar a lista nativa de compatibilidade da Mozilla para falhas importantes conhecidas. A lista vale para o navegador e permite somente as exceções previstas nela; não desativa toda a proteção.",
            TrackingProtectionPolicy.FIX_MAJOR, policy.fixMajor);
        addTrackingToggle(content, "Corrigir problemas adicionais",
            "Usar a lista nativa de compatibilidade para recursos opcionais, como avaliações. Pode permitir alguns rastreadores previstos na lista; não é uma segunda exceção granular por site.",
            TrackingProtectionPolicy.FIX_ADDITIONAL, policy.fixAdditional);
        addPreferenceRow(content, 0, "Desativar proteção para o site aberto",
            "Criar ou remover uma exceção manual somente para este site, após confirmação. Não muda a proteção dos outros sites.", this::showCurrentSiteTrackingProtection);
        content.addView(createNavigationPreferenceRow(0, "Exceções", "Consultar e remover exceções normais salvas pelo Gecko. Exceções anônimas expiram com a sessão.", this::showTrackingExceptions));
        addPreferenceHeading(content, "Estatísticas de bloqueios");
        addTrackingToggle(content, "Registrar estatísticas locais", "Usar o banco nativo de bloqueios do Gecko. Desativar interrompe novos registros; apagar remove os registros anteriores.",
            TrackingProtectionPolicy.STATS, Dados.getBoolean(TrackingProtectionPolicy.STATS, true));
        addPreferenceRow(content, 0, "Consultar estatísticas", "Totais agregados registrados pelo Gecko, não uma contagem de pessoas ou de todos os rastreadores existentes.", this::showTrackingStatistics);
        addPreferenceRow(content, 0, "Apagar estatísticas", "Remove apenas o banco de estatísticas; não apaga cookies, histórico ou exceções.", () -> {
            SnavSnackbar.dialogBuilder(this).setTitle("Apagar estatísticas?")
                .setMessage("Os totais locais de bloqueios serão removidos.")
                .setPositiveButton("Apagar", (dialog, which) -> {
                    if (geckoEngine != null) geckoEngine.clearTrackingStatistics().accept(
                        ignored -> { if (!isFinishing() && !isDestroyed()) showFeedback("Estatísticas apagadas", null, null); },
                        error -> { if (!isFinishing() && !isDestroyed()) showFeedback("Não foi possível apagar as estatísticas", null, null); });
                }).setNegativeButton("Cancelar", null).show();
        });
    }

    private void showCurrentSiteTrackingProtection() {
        if (geckoEngine == null || !isSecureOrigin(geckoEngine.getCurrentUri())) {
            showFeedback("Abra um site HTTPS para gerenciar sua proteção", null, null); return;
        }
        final GeckoSession source = geckoEngine.getSession();
        final GeckoSession.PermissionDelegate.ContentPermission permission = geckoEngine.getTrackingPermission(source);
        if (permission == null) {
            showFeedback("O Gecko ainda não informou a permissão de proteção deste documento. Recarregue a página.", null, null); return;
        }
        final boolean excepted = permission.value == GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW;
        final boolean privateMode = source.getSettings().getUsePrivateMode();
        String host = Uri.parse(permission.uri).getHost();
        androidx.appcompat.app.AlertDialog dialog = SnavSnackbar.dialogBuilder(this)
            .setTitle(excepted ? "Reativar proteção neste site?" : "Desativar proteção neste site?")
            .setMessage(host + (excepted ? " voltará a usar a proteção do navegador."
                : " poderá carregar rastreadores e acessar cookies conforme a exceção nativa do Gecko. Isso pode corrigir recursos do site, mas reduz sua privacidade.")
                + (privateMode ? " A exceção vale somente nesta sessão anônima." : " A preferência deste site será salva pelo Gecko.")
                + " A página será recarregada; alterações não enviadas em formulários podem ser perdidas. Outras abas deste site precisam ser recarregadas.")
            .setPositiveButton(excepted ? "Reativar e recarregar" : "Desativar e recarregar", (d, which) -> {
                if (geckoEngine == null || geckoEngine.getSession() != source) return;
                try { geckoEngine.setTrackingException(source, permission, !excepted); geckoEngine.reload(); }
                catch (IllegalStateException error) { showFeedback("A página mudou. Abra a proteção do site novamente.", null, null); }
            }).setNegativeButton("Cancelar", null).create();
        if (privateMode) trackPrivateDialog(dialog);
        dialog.show();
    }

    private void showTrackingExceptions() {
        if (geckoEngine == null) return;
        final BrowserPanel requestedPanel = activePanel;
        geckoEngine.getTrackingExceptions().accept(permissions -> {
            if (isFinishing() || isDestroyed() || !activityResumed || geckoEngine == null || activePanel != requestedPanel) return;
            if (permissions.isEmpty()) { showFeedback("Nenhuma exceção normal salva", null, null); return; }
            String[] labels = new String[permissions.size()];
            for (int i = 0; i < labels.length; i++) labels[i] = permissions.get(i).uri;
            SnavSnackbar.dialogBuilder(this).setTitle("Exceções de proteção")
                .setItems(labels, (dialog, index) -> SnavSnackbar.dialogBuilder(this).setTitle("Remover exceção?")
                    .setMessage(labels[index] + " voltará a usar a proteção. Recarregue as abas desse site.")
                    .setPositiveButton("Remover", (d, which) -> {
                        if (geckoEngine == null) return;
                        geckoEngine.setSitePermission(permissions.get(index), GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY);
                        showFeedback("Proteção reativada para o site. Recarregue suas abas.", null, null);
                    }).setNegativeButton("Cancelar", null).show())
                .setNegativeButton("Fechar", null).show();
        }, error -> { if (!isFinishing() && !isDestroyed()) showFeedback("Não foi possível consultar as exceções", null, null); });
    }

    private void showTrackingStatistics() {
        if (geckoEngine == null) return;
        final BrowserPanel requestedPanel = activePanel;
        geckoEngine.getTrackingStatistics().accept(total -> {
            if (isFinishing() || isDestroyed() || !activityResumed || activePanel != requestedPanel) return;
            SnavSnackbar.dialogBuilder(this).setTitle("Estatísticas de bloqueios")
                .setMessage("Eventos registrados pelo Gecko: " + total + ".\n\nContagem agregada do banco nativo, sem URLs nesta tela. Pode haver atraso nos registros. Cookies particionados não equivalem necessariamente a requisições bloqueadas.")
                .setPositiveButton("Fechar", null).show();
        }, error -> { if (!isFinishing() && !isDestroyed()) showFeedback("Estatísticas nativas indisponíveis no momento", null, null); });
    }


	private void addDoNotTrackPreference(boolean enabled) {
		if (linear33 == null || linear33.findViewWithTag("snav_dnt_preference") != null) return;
		LinearLayout row = new LinearLayout(this);
		row.setTag("snav_dnt_preference");
		row.setOrientation(LinearLayout.VERTICAL);
		row.setPadding(dp(8), dp(8), dp(8), dp(8));
		MaterialSwitch toggle = new MaterialSwitch(this);
		toggle.setText("Do Not Track");
		toggle.setTextColor(themeColor(com.google.android.material.R.attr.colorOnSurface, R.color.snav_on_surface));
		toggle.setTextSize(14);
		toggle.setChecked(enabled);
		TextView summary = new TextView(this);
		summary.setText("Envia Do Not Track nas navegações iniciadas pelo Snav; os sites podem ignorar essa solicitação");
		summary.setTextColor(themeColor(com.google.android.material.R.attr.colorOnSurfaceVariant, R.color.snav_on_surface_variant));
		summary.setTextSize(12);
		summary.setPadding(dp(40), 0, dp(8), 0);
		row.addView(toggle, new LinearLayout.LayoutParams(-1, -2));
		row.addView(summary, new LinearLayout.LayoutParams(-1, -2));
		toggle.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
			@Override public void onCheckedChanged(CompoundButton button, boolean checked) {
				Dados.edit().putBoolean("do_not_track", checked).apply();
                showFeedback(checked ? "Do Not Track ativado" : "Do Not Track desativado",
                    com.google.android.material.snackbar.Snackbar.LENGTH_SHORT);
			}
		});
        LinearLayout privacy = findViewById(R.id.tools_privacy);
        int insertAt = Math.max(0, privacy.getChildCount() - 1);
        privacy.addView(row, insertAt, new LinearLayout.LayoutParams(-1, -2));
	}

	private String domainForAddressBar(String uri) {
		if (uri == null || uri.trim().isEmpty()) return "Snav Browser";
		String candidate = uri;
		if (uri.regionMatches(true, 0, "about:reader?", 0, 13)) {
			if (readerOriginalUri != null) candidate = readerOriginalUri;
			else {
				int queryStart = uri.indexOf('?');
				if (queryStart >= 0) {
					for (String parameter : uri.substring(queryStart + 1).split("&")) {
						int separator = parameter.indexOf('=');
						if (separator > 0 && "url".equals(Uri.decode(parameter.substring(0, separator)))) {
							candidate = Uri.decode(parameter.substring(separator + 1).replace("+", "%20"));
							break;
						}
					}
				}
			}
		}
		try {
			String host = Uri.parse(candidate).getHost();
			return host == null || host.trim().isEmpty() ? "Snav Browser" : host;
		} catch (RuntimeException ignored) {
			return "Snav Browser";
		}
	}

	private void loadUrlWithPrivacyHeaders(String url) {
		if (geckoEngine == null || url == null) return;
        // A user request wins immediately, even before Gecko emits onPageStart.
        if (!browserTabs.isEmpty() && (browserTabs.get(activeBrowserTab).restorePending || browserTabs.get(activeBrowserTab).needsRestore)) {
            browserTabs.get(activeBrowserTab).restorePending = false;
            browserTabs.get(activeBrowserTab).needsRestore = false;
            browserTabs.get(activeBrowserTab).state = null;
        }
        try {
            if (isSecureOrigin(url)) {
                vazio.setVisibility(View.GONE);
                if (pageErrorView != null) pageErrorView.setVisibility(View.GONE);
            }
            geckoEngine.loadUri(url, Dados.getBoolean("do_not_track", false));
        }
		catch (IllegalArgumentException | SecurityException error) {
			logDiagnostic("Navegação recusada: " + error.getClass().getSimpleName());
			showFeedback("Endereço não permitido. O Snav exige HTTPS.", com.google.android.material.snackbar.Snackbar.LENGTH_LONG);
		}
	}

					private BottomSheetDialog showSnavDecisionSheet(String titleText, String messageText,
		String positiveText, String negativeText, final Runnable positiveAction,
		final Runnable negativeAction) {
		final BottomSheetDialog sheet = trackPrivateDialog(SnavSnackbar.track(new BottomSheetDialog(this)));
		LinearLayout content = new LinearLayout(this);
		content.setOrientation(LinearLayout.VERTICAL);
		content.setPadding(dp(24), dp(8), dp(24), dp(24));

		BottomSheetDragHandleView handle = new BottomSheetDragHandleView(this);
		content.addView(handle, new LinearLayout.LayoutParams(-1, dp(40)));

		TextView title = new TextView(this);
		title.setText(titleText);
		title.setTextColor(themeColor(com.google.android.material.R.attr.colorOnSurface, R.color.snav_on_surface));
		title.setTextSize(20);
		title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
		LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(-1, -2);
		titleParams.bottomMargin = dp(12);
		content.addView(title, titleParams);

		View divider = new View(this);
		divider.setBackgroundColor(themeColor(com.google.android.material.R.attr.colorOutlineVariant, R.color.snav_outline));
		content.addView(divider, new LinearLayout.LayoutParams(-1, dp(1)));

		TextView message = new TextView(this);
		message.setText(messageText);
		message.setTextColor(themeColor(com.google.android.material.R.attr.colorOnSurfaceVariant, R.color.snav_on_surface_variant));
		message.setTextSize(14);
		message.setLineSpacing(dp(3), 1f);
		LinearLayout.LayoutParams messageParams = new LinearLayout.LayoutParams(-1, -2);
		messageParams.topMargin = dp(16);
		messageParams.bottomMargin = dp(24);
		content.addView(message, messageParams);

		LinearLayout actions = new LinearLayout(this);
		actions.setOrientation(LinearLayout.HORIZONTAL);
		actions.setGravity(Gravity.CENTER_VERTICAL);
		MaterialButton negative = new MaterialButton(this);
		negative.setText(negativeText);
		negative.setAllCaps(false);
		negative.setTextColor(themeColor(com.google.android.material.R.attr.colorOnSurface, R.color.snav_on_surface));
		negative.setBackgroundTintList(android.content.res.ColorStateList.valueOf(themeColor(com.google.android.material.R.attr.colorSurface, R.color.snav_surface)));
		negative.setStrokeColor(android.content.res.ColorStateList.valueOf(themeColor(com.google.android.material.R.attr.colorOutlineVariant, R.color.snav_outline)));
		negative.setStrokeWidth(dp(1));
		negative.setCornerRadius(dp(20));
		MaterialButton positive = new MaterialButton(this);
		positive.setText(positiveText);
		positive.setAllCaps(false);
		positive.setTextColor(themeColor(com.google.android.material.R.attr.colorOnPrimary, android.R.color.white));
		positive.setBackgroundTintList(android.content.res.ColorStateList.valueOf(themeColor(androidx.appcompat.R.attr.colorPrimary, R.color.snav_accent)));
		positive.setCornerRadius(dp(20));
		LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(0, dp(48), 1f);
		actions.addView(negative, buttonParams);
		LinearLayout.LayoutParams positiveParams = new LinearLayout.LayoutParams(0, dp(48), 1f);
		positiveParams.leftMargin = dp(12);
		actions.addView(positive, positiveParams);
		content.addView(actions);

		sheet.setContentView(content);
		final boolean[] handled = new boolean[] { false };
		negative.setOnClickListener(new View.OnClickListener() {
			@Override public void onClick(View view) {
				if (handled[0]) return;
				handled[0] = true;
				sheet.dismiss();
				if (negativeAction != null) negativeAction.run();
			}
		});
		positive.setOnClickListener(new View.OnClickListener() {
			@Override public void onClick(View view) {
				if (handled[0]) return;
				handled[0] = true;
				sheet.dismiss();
				if (positiveAction != null) positiveAction.run();
			}
		});
		sheet.setOnCancelListener(new DialogInterface.OnCancelListener() {
			@Override public void onCancel(DialogInterface dialog) {
				if (handled[0]) return;
				handled[0] = true;
				if (negativeAction != null) negativeAction.run();
			}
		});
		sheet.show();
		sheet.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
		sheet.getBehavior().setSkipCollapsed(true);
        return sheet;
	}

	private int dp(float value) {
		return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
	}

	private void showInsecureConnectionDialog(final String url) {
        showInsecureConnectionDialog(url, secureUrl -> {
            loadUrlWithPrivacyHeaders(secureUrl);
            showScreen(2);
            vazio.setVisibility(View.GONE);
        }, null);
    }

    private BottomSheetDialog showInsecureConnectionDialog(final String url,
            java.util.function.Consumer<String> onAccept, Runnable onCancel) {
		final Uri parsed = Uri.parse(url);
		if (parsed.getHost() == null || parsed.getUserInfo() != null) return null;
		final String host = parsed.getHost();
		Uri.Builder secureBuilder = parsed.buildUpon().scheme("https");
		if (parsed.getPort() == 80) {
			String authority = parsed.getEncodedAuthority();
			int portSeparator = authority == null ? -1 : authority.lastIndexOf(':');
			if (portSeparator > 0) secureBuilder.encodedAuthority(authority.substring(0, portSeparator));
		}
		final String secureUrl = secureBuilder.build().toString();
		return showSnavDecisionSheet("HTTP bloqueado",
			"A conexão com " + host + " não é criptografada. O Snav permite apenas conexões HTTPS. Tentar abrir a versão segura?",
			"Tentar HTTPS", "Cancelar", new Runnable() {
				@Override public void run() { onAccept.accept(secureUrl); }
			}, onCancel);
	}



	private boolean isSecureOrigin(String uri) {
		if (uri == null) return false;
		Uri parsed = Uri.parse(uri);
		return "https".equalsIgnoreCase(parsed.getScheme()) && parsed.getHost() != null && parsed.getUserInfo() == null;
	}

    private void showSitePermissionDialog(String title, String message, String positive, String negative,
            Runnable allow, Runnable deny) {
        if (!activityResumed || isFinishing() || isDestroyed()) { deny.run(); return; }
        final boolean[] decided = {false};
        final long documentEpoch = permissionDocumentEpoch;
        final GeckoSession requestingSession = geckoEngine == null ? null : geckoEngine.getSession();
        androidx.appcompat.app.AlertDialog dialog = SnavSnackbar.dialogBuilder(this)
            .setTitle(title).setMessage(message)
            .setPositiveButton(positive, (window, which) -> {
                if (!decided[0]) {
                    decided[0] = true;
                    if (documentEpoch == permissionDocumentEpoch && geckoEngine != null
                        && requestingSession == geckoEngine.getSession()) allow.run();
                    else deny.run();
                }
            }).setNegativeButton(negative, (window, which) -> {
                if (!decided[0]) { decided[0] = true; deny.run(); }
            }).create();
        sitePermissionDialogs.add(dialog);
        dialog.setOnDismissListener(window -> {
            sitePermissionDialogs.remove(dialog);
            if (!decided[0]) { decided[0] = true; deny.run(); }
        });
        dialog.show();
    }

    private static String permissionsLabel(String[] permissions) {
        java.util.ArrayList<String> labels = new java.util.ArrayList<>();
        for (String permission : permissions) {
            if (android.Manifest.permission.CAMERA.equals(permission)) labels.add("câmera");
            else if (android.Manifest.permission.RECORD_AUDIO.equals(permission)) labels.add("microfone");
            else if (!labels.contains("localização")) labels.add("localização");
        }
        return android.text.TextUtils.join(" e ", labels);
    }

    private void clearTransientPermissionConsent() {
        permissionDocumentEpoch++;
        for (androidx.appcompat.app.AlertDialog dialog : new java.util.ArrayList<>(sitePermissionDialogs)) dialog.dismiss();
        mediaConsentSession = null;
        mediaConsentOrigin = null;
        mediaConsentPermissions.clear();
        if (androidConsentDialog != null) androidConsentDialog.dismiss();
        androidConsentDialog = null;
    }

    private void requestSiteAndroidPermissions(GeckoSession session, String[] permissions,
            GeckoSession.PermissionDelegate.Callback callback, boolean siteApproved) {
        if (geckoEngine == null || session != geckoEngine.getSession()) {
            callback.reject();
            return;
        }
        String origin = geckoEngine.getCurrentUri();
        if (!activityResumed || !isSecureOrigin(origin) || tela2.getVisibility() != View.VISIBLE || activePanel != null) {
            callback.reject();
            return;
        }
        if (permissions == null || permissions.length == 0) {
            callback.grant();
            return;
        }
        java.util.ArrayList<String> missing = new java.util.ArrayList<String>();
        for (String permission : permissions) {
            if ((android.Manifest.permission.CAMERA.equals(permission) && !Dados.getBoolean("allow_camera", true))
                || (android.Manifest.permission.RECORD_AUDIO.equals(permission) && !Dados.getBoolean("allow_microphone", true))
                || ((android.Manifest.permission.ACCESS_FINE_LOCATION.equals(permission) || android.Manifest.permission.ACCESS_COARSE_LOCATION.equals(permission))
                    && !Dados.getBoolean("allow_location", true))) { callback.reject(); return; }
            if (!android.Manifest.permission.CAMERA.equals(permission)
                && !android.Manifest.permission.RECORD_AUDIO.equals(permission)
                && !android.Manifest.permission.ACCESS_FINE_LOCATION.equals(permission)
                && !android.Manifest.permission.ACCESS_COARSE_LOCATION.equals(permission)) {
                callback.reject();
                return;
            }
            if (Build.VERSION.SDK_INT < 23 || checkSelfPermission(permission) == android.content.pm.PackageManager.PERMISSION_GRANTED) continue;
            if (android.Manifest.permission.ACCESS_FINE_LOCATION.equals(permission)
                && checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED) continue;
            if (android.Manifest.permission.ACCESS_COARSE_LOCATION.equals(permission)
                && checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED) continue;
            if (isPermissionPermanentlyDenied(permission)) {
                showFeedback("Permissão bloqueada no Android", "Configurar", () -> startActivity(new Intent(
                    android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))));
                callback.reject();
                return;
            }
            missing.add(permission);
        }
        if (missing.isEmpty() || Build.VERSION.SDK_INT < 23) {
            callback.grant();
            return;
        }
        if (pendingAndroidPermissionCallback != null || pendingNotificationPermission != null || pendingDownloadNotificationPermission) {
            callback.reject();
            return;
        }
        if (!siteApproved) {
            if (androidConsentDialog != null) { callback.reject(); return; }
            final boolean[] decided = {false};
            String resources = permissionsLabel(permissions);
            final long documentEpoch = permissionDocumentEpoch;
            androidx.appcompat.app.AlertDialog consent = SnavSnackbar.dialogBuilder(this)
                .setTitle("Permitir " + resources + "?")
                .setMessage("O site " + Uri.parse(origin).getHost() + " solicita " + resources
                    + ". A autorização do Android será solicitada somente se você permitir.")
                .setNegativeButton("Recusar", (dialog, which) -> {
                    if (!decided[0]) { decided[0] = true; callback.reject(); }
                })
                .setPositiveButton("Permitir", (dialog, which) -> {
                    if (decided[0]) return;
                    decided[0] = true;
                    androidConsentDialog = null;
                    if (documentEpoch != permissionDocumentEpoch || geckoEngine == null || session != geckoEngine.getSession()
                        || !isSameOrigin(origin, geckoEngine.getCurrentUri())) { callback.reject(); return; }
                    requestSiteAndroidPermissions(session, permissions, new GeckoSession.PermissionDelegate.Callback() {
                        @Override public void grant() {
                            mediaConsentSession = session;
                            mediaConsentOrigin = origin;
                            mediaConsentPermissions.clear();
                            for (String permission : permissions)
                                if (android.Manifest.permission.CAMERA.equals(permission)
                                    || android.Manifest.permission.RECORD_AUDIO.equals(permission)) mediaConsentPermissions.add(permission);
                            mediaConsentDeadline = android.os.SystemClock.elapsedRealtime() + 30_000;
                            callback.grant();
                        }
                        @Override public void reject() { callback.reject(); }
                    }, true);
                }).create();
            androidConsentDialog = consent;
            consent.setOnDismissListener(dialog -> {
                if (androidConsentDialog == consent) androidConsentDialog = null;
                if (!decided[0]) { decided[0] = true; callback.reject(); }
            });
            consent.show();
            return;
        }
        if (missing.contains(android.Manifest.permission.ACCESS_FINE_LOCATION)
            && !missing.contains(android.Manifest.permission.ACCESS_COARSE_LOCATION)) {
            missing.add(android.Manifest.permission.ACCESS_COARSE_LOCATION);
        }
        pendingAndroidPermissionCallback = callback;
        pendingAndroidPermissionOrigin = origin;
        pendingAndroidPermissionSession = session;
        pendingAndroidPermissionEpoch = permissionDocumentEpoch;
        pendingAndroidPermissions = missing.toArray(new String[missing.size()]);
        requestPermissions(pendingAndroidPermissions, 4103);
    }

	private void installGeckoPermissionDelegate(GeckoSession targetSession) {
		if (targetSession == null) return;
		targetSession.setPermissionDelegate(new GeckoSession.PermissionDelegate() {
			@Override
			public void onAndroidPermissionsRequest(GeckoSession session, String[] permissions,
				GeckoSession.PermissionDelegate.Callback callback) {
                requestSiteAndroidPermissions(session, permissions, callback, false);
			}

			@Override
			public GeckoResult<Integer> onContentPermissionRequest(GeckoSession session,
				final GeckoSession.PermissionDelegate.ContentPermission permission) {
                if (geckoEngine == null || session != geckoEngine.getSession()) {
                    return GeckoResult.fromValue(GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY);
                }
                if (session.getSettings().getUsePrivateMode()
                    && (permission.permission == GeckoSession.PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION
                        || permission.permission == GeckoSession.PermissionDelegate.PERMISSION_PERSISTENT_STORAGE))
                    return GeckoResult.fromValue(GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY);
                String label = requestableContentPermissionLabel(permission.permission);
                final String topOrigin = geckoEngine == null ? null : geckoEngine.getCurrentUri();
                if (label == null || !isSecureOrigin(permission.uri) || !isSecureOrigin(topOrigin)
                    || !activityResumed || tela2.getVisibility() != View.VISIBLE || activePanel != null) {
                    return GeckoResult.fromValue(GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY);
                }
                if (permission.thirdPartyOrigin != null && !isSecureOrigin(permission.thirdPartyOrigin)) {
                    return GeckoResult.fromValue(GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY);
                }
                if (!isContentPermissionEnabled(permission.permission)) {
                    return GeckoResult.fromValue(GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY);
                }
                // Muted autoplay is non-sensitive and occurs frequently; never prompt for it.
                if (permission.permission == GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_INAUDIBLE) {
                    return GeckoResult.fromValue(GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW);
                }
                if (permission.value == GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY)
                    return GeckoResult.fromValue(GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY);
                // A routine playback policy check is not a request to access a sensitive device.
                if (permission.permission == GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_AUDIBLE)
                    return GeckoResult.fromValue(permission.value == GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW
                        ? GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW : GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY);
                final GeckoResult<Integer> result = new GeckoResult<>();
                pendingContentPermissions.add(result);
                if (permission.value == GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW) {
                    if (permission.permission == GeckoSession.PermissionDelegate.PERMISSION_GEOLOCATION) requestLocationForContent(result, topOrigin);
                    else if (permission.permission == GeckoSession.PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION) requestSiteNotificationPermission(result, topOrigin);
                    else finishContentPermission(result, true);
                    return result;
                }
                permission.notifyShown();
                String requester = Uri.parse(permission.uri).getHost();
                String thirdParty = permission.thirdPartyOrigin == null ? ""
                    : " Terceiro envolvido: " + Uri.parse(permission.thirdPartyOrigin).getHost() + ".";
                String warning = permission.permission == GeckoSession.PermissionDelegate.PERMISSION_PERSISTENT_STORAGE
                    ? " Após concedida, essa permissão não pode ser revogada individualmente pelo GeckoView." : "";
                showSitePermissionDialog("Permitir " + label + "?",
                    "O site " + requester + " solicita " + label + "." + thirdParty + warning,
                    "Permitir", "Bloquear", () -> {
                        if (geckoEngine == null || !isSameOrigin(topOrigin, geckoEngine.getCurrentUri())) {
                            finishContentPermission(result, false);
                        } else if (permission.permission == GeckoSession.PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION) {
                            requestSiteNotificationPermission(result, topOrigin);
                        } else if (permission.permission == GeckoSession.PermissionDelegate.PERMISSION_GEOLOCATION) {
                            requestLocationForContent(result, topOrigin);
                        } else finishContentPermission(result, true);
                    },
                    () -> finishContentPermission(result, false));
                return result;
			}

			@Override
			public void onMediaPermissionRequest(GeckoSession session, String uri,
				GeckoSession.PermissionDelegate.MediaSource[] video,
				GeckoSession.PermissionDelegate.MediaSource[] audio,
				GeckoSession.PermissionDelegate.MediaCallback callback) {
				if (geckoEngine == null || session != geckoEngine.getSession()) {
					callback.reject();
					return;
				}
				boolean hasVideo = video != null && video.length > 0;
				boolean hasAudio = audio != null && audio.length > 0;
				if (!isSecureOrigin(uri) || (!hasVideo && !hasAudio)
                    || tela2.getVisibility() != View.VISIBLE || activePanel != null
                    || (hasVideo && !Dados.getBoolean("allow_camera", true))
                    || (hasAudio && !Dados.getBoolean("allow_microphone", true))) {
					callback.reject();
					return;
				}
                if (session == mediaConsentSession && isSameOrigin(uri, mediaConsentOrigin)
                    && android.os.SystemClock.elapsedRealtime() <= mediaConsentDeadline
                    && (!hasVideo || mediaConsentPermissions.contains(android.Manifest.permission.CAMERA))
                    && (!hasAudio || mediaConsentPermissions.contains(android.Manifest.permission.RECORD_AUDIO))) {
                    mediaConsentSession = null;
                    mediaConsentPermissions.clear();
                    GeckoSession.PermissionDelegate.MediaSource camera = firstMediaSource(video, GeckoSession.PermissionDelegate.MediaSource.SOURCE_CAMERA);
                    GeckoSession.PermissionDelegate.MediaSource microphone = firstMediaSource(audio, GeckoSession.PermissionDelegate.MediaSource.SOURCE_MICROPHONE);
                    if ((hasVideo && camera == null) || (hasAudio && microphone == null)) callback.reject();
                    else callback.grant(camera, microphone);
                    return;
                }
                mediaConsentSession = null;
                mediaConsentPermissions.clear();
				if (pendingAndroidPermissionCallback != null) {
                    if (pendingMediaPermissionCallback != null) { callback.reject(); return; }
					pendingMediaPermissionCallback = callback;
					pendingVideoSources = video;
					pendingAudioSources = audio;
					pendingMediaPermissionOrigin = uri;
					return;
				}
				showGeckoMediaPermissionPrompt(uri, video, audio, callback);
			}
		});
	}

    private void requestLocationForContent(GeckoResult<Integer> result, String origin) {
        if (geckoEngine == null || !isSameOrigin(origin, geckoEngine.getCurrentUri())) {
            finishContentPermission(result, false);
            return;
        }
        requestSiteAndroidPermissions(geckoEngine.getSession(), new String[] { android.Manifest.permission.ACCESS_FINE_LOCATION,
                android.Manifest.permission.ACCESS_COARSE_LOCATION }, new GeckoSession.PermissionDelegate.Callback() {
                @Override public void grant() { finishContentPermission(result, true); }
                @Override public void reject() { finishContentPermission(result, false); }
            }, true);
    }

    private void requestSiteNotificationPermission(GeckoResult<Integer> result, String origin) {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
            != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            if (pendingNotificationPermission != null || pendingAndroidPermissionCallback != null || pendingDownloadNotificationPermission) {
                finishContentPermission(result, false); return;
            }
            pendingNotificationPermission = result;
            pendingNotificationOrigin = origin;
            pendingNotificationSession = geckoEngine.getSession();
            pendingNotificationEpoch = permissionDocumentEpoch;
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 4107);
        } else {
            finishContentPermission(result, WebNotificationBridge.areEnabled(this));
        }
    }

    private void finishContentPermission(GeckoResult<Integer> result, boolean allow) {
        if (!pendingContentPermissions.remove(result)) return;
        result.complete(allow ? GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW
            : GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY);
    }

    static String requestableContentPermissionLabel(int type) {
        switch (type) {
            case GeckoSession.PermissionDelegate.PERMISSION_GEOLOCATION: return "localização";
            case GeckoSession.PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION: return "notificações";
            case GeckoSession.PermissionDelegate.PERMISSION_PERSISTENT_STORAGE: return "armazenamento persistente";
            case GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_INAUDIBLE: return "reprodução automática sem som";
            case GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_AUDIBLE: return "reprodução automática com som";
            case GeckoSession.PermissionDelegate.PERMISSION_STORAGE_ACCESS: return "acesso a cookies e armazenamento";
            case GeckoSession.PermissionDelegate.PERMISSION_MEDIA_KEY_SYSTEM_ACCESS: return "mídia protegida";
            default: return null; // Do not grant capabilities without a functioning host integration.
        }
    }

    static String contentPermissionPreference(int type) {
        switch (type) {
            case GeckoSession.PermissionDelegate.PERMISSION_GEOLOCATION: return "allow_location";
            case GeckoSession.PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION: return "allow_site_notifications";
            case GeckoSession.PermissionDelegate.PERMISSION_PERSISTENT_STORAGE: return "allow_persistent_storage";
            case GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_INAUDIBLE: return "allow_autoplay_muted";
            case GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_AUDIBLE: return "allow_autoplay_sound";
            case GeckoSession.PermissionDelegate.PERMISSION_STORAGE_ACCESS: return "allow_site_storage";
            case GeckoSession.PermissionDelegate.PERMISSION_MEDIA_KEY_SYSTEM_ACCESS: return "allow_protected_media";
            default: return null;
        }
    }

    private boolean isContentPermissionEnabled(int type) {
        String key = contentPermissionPreference(type);
        return key != null && Dados.getBoolean(key, true);
    }

    private void addSitePermissionPreferences() {
        LinearLayout privacy = findViewById(R.id.tools_privacy);
        if (privacy.findViewWithTag("snav_permissions") != null) return;
        LinearLayout group = new LinearLayout(this);
        group.setTag("snav_permissions");
        group.setOrientation(LinearLayout.VERTICAL);
        TextView heading = new TextView(this);
        heading.setText("Permissões de sites");
        heading.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_TitleSmall);
        heading.setPadding(dp(8), dp(16), dp(8), dp(4));
        group.addView(heading);
        TextView explanation = new TextView(this);
        explanation.setText("Controla novas solicitações. Decisões já armazenadas pelo GeckoView e capturas em andamento podem continuar; revise permissões nas informações do site.");
        explanation.setTextColor(themeColor(com.google.android.material.R.attr.colorOnSurfaceVariant, R.color.snav_on_surface_variant));
        explanation.setPadding(dp(8), 0, dp(8), dp(8));
        group.addView(explanation);
        String[][] settings = {
            {"Localização", "allow_location"}, {"Câmera", "allow_camera"},
            {"Microfone", "allow_microphone"}, {"Notificações de sites", "allow_site_notifications"},
            {"Reprodução automática sem som", "allow_autoplay_muted"},
            {"Reprodução automática com som", "allow_autoplay_sound"},
            {"Armazenamento persistente", "allow_persistent_storage"},
            {"Acesso a cookies e armazenamento", "allow_site_storage"},
            {"Mídia protegida", "allow_protected_media"}
        };
        for (String[] setting : settings) {
            MaterialSwitch toggle = new MaterialSwitch(this);
            toggle.setText(setting[0]);
            toggle.setTag(setting[1]);
            toggle.setMinHeight(dp(48));
            toggle.setPadding(dp(8), 0, dp(8), 0);
            toggle.setChecked(Dados.getBoolean(setting[1], true));
            toggle.setOnCheckedChangeListener((button, checked) -> Dados.edit().putBoolean(setting[1], checked).apply());
            group.addView(toggle, new LinearLayout.LayoutParams(-1, -2));
        }
        privacy.addView(group);
    }

    private static String storedPermissionLabel(int type) {
        String label = requestableContentPermissionLabel(type);
        if (label != null) return label;
        switch (type) {
            case GeckoSession.PermissionDelegate.PERMISSION_XR: return "realidade virtual";
            case GeckoSession.PermissionDelegate.PERMISSION_TRACKING: return "rastreamento";
            case GeckoSession.PermissionDelegate.PERMISSION_LOCAL_DEVICE_ACCESS: return "acesso ao dispositivo local";
            case GeckoSession.PermissionDelegate.PERMISSION_LOCAL_NETWORK_ACCESS: return "acesso à rede local";
            default: return "Permissão " + type;
        }
    }

    private void showSitePermissions(String uri) {
        if (geckoEngine == null || !isSecureOrigin(uri)) return;
        geckoEngine.getSitePermissions(uri).accept(permissions -> {
            if (isFinishing() || isDestroyed() || geckoEngine == null || !isSameOrigin(uri, geckoEngine.getCurrentUri())) return;
            if (permissions == null || permissions.isEmpty()) {
                SnavSnackbar.dialogBuilder(this)
                    .setTitle("Permissões do site")
                    .setMessage("Nenhuma permissão de conteúdo armazenada para este site. Câmera e microfone também dependem das permissões do Android.")
                    .setPositiveButton("Fechar", null).show();
                return;
            }
            String[] labels = new String[permissions.size()];
            for (int i = 0; i < labels.length; i++) {
                GeckoSession.PermissionDelegate.ContentPermission p = permissions.get(i);
                String value = p.value == GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW ? "Permitido"
                    : p.value == GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY ? "Bloqueado" : "Perguntar";
                labels[i] = storedPermissionLabel(p.permission) + " · " + value
                    + (p.thirdPartyOrigin == null ? "" : " · " + p.thirdPartyOrigin);
            }
            SnavSnackbar.dialogBuilder(this).setTitle("Permissões do site")
                .setItems(labels, (dialog, index) -> {
                    GeckoSession.PermissionDelegate.ContentPermission p = permissions.get(index);
                    if (p.permission == GeckoSession.PermissionDelegate.PERMISSION_PERSISTENT_STORAGE
                        && p.value == GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW) {
                        showFeedback("O GeckoView não permite revogar esta permissão individualmente", null, null);
                        return;
                    }
                    String[] actions = p.permission == GeckoSession.PermissionDelegate.PERMISSION_TRACKING
                        ? new String[]{"Bloquear"} : new String[]{"Bloquear", "Perguntar novamente"};
                    SnavSnackbar.dialogBuilder(this)
                        .setTitle(storedPermissionLabel(p.permission)).setItems(actions, (d, action) -> {
                            if (geckoEngine == null || !isSameOrigin(uri, geckoEngine.getCurrentUri())) return;
                            geckoEngine.setSitePermission(p, action == 0
                                ? GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY
                                : GeckoSession.PermissionDelegate.ContentPermission.VALUE_PROMPT);
                            showFeedback("Preferência enviada ao GeckoView", null, null);
                        }).setNegativeButton("Cancelar", null).show();
                }).setNegativeButton("Fechar", null).show();
        }, error -> { if (!isFinishing() && !isDestroyed()) showFeedback("Não foi possível consultar as permissões do site", null, null); });
    }

	private String permissionDenialKey(String permission) {
		return "gecko_permission_permanently_denied_" + permission.replace('.', '_');
	}

	private boolean isPermissionPermanentlyDenied(String permission) {
		if (Build.VERSION.SDK_INT < 23 || Dados == null
			|| checkSelfPermission(permission) == android.content.pm.PackageManager.PERMISSION_GRANTED) return false;
		if (android.Manifest.permission.ACCESS_FINE_LOCATION.equals(permission)
			|| android.Manifest.permission.ACCESS_COARSE_LOCATION.equals(permission)) {
			if (checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
				|| checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED) return false;
		}
		return Dados.getBoolean(permissionDenialKey(permission), false);
	}

	private void clearGrantedPermissionDenials() {
		if (Build.VERSION.SDK_INT < 23 || Dados == null) return;
		String[] permissions = new String[] {
			android.Manifest.permission.CAMERA,
			android.Manifest.permission.RECORD_AUDIO,
			android.Manifest.permission.ACCESS_FINE_LOCATION,
			android.Manifest.permission.ACCESS_COARSE_LOCATION
		};
		for (String permission : permissions) {
			if (checkSelfPermission(permission) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
				Dados.edit().remove(permissionDenialKey(permission)).apply();
			}
		}
	}

	private boolean areAndroidPermissionsGranted(String[] permissions) {
		if (Build.VERSION.SDK_INT < 23 || permissions == null || permissions.length == 0) return true;
		boolean locationRequested = false;
		for (String permission : permissions) {
			if (android.Manifest.permission.CAMERA.equals(permission)
				|| android.Manifest.permission.RECORD_AUDIO.equals(permission)) {
				if (checkSelfPermission(permission) != android.content.pm.PackageManager.PERMISSION_GRANTED) return false;
			} else if (android.Manifest.permission.ACCESS_FINE_LOCATION.equals(permission)
				|| android.Manifest.permission.ACCESS_COARSE_LOCATION.equals(permission)) {
				locationRequested = true;
			} else {
				return false;
			}
		}
		return !locationRequested
			|| checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
			|| checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED;
	}

	private boolean isSameOrigin(String first, String second) {
		if (!isSecureOrigin(first) || !isSecureOrigin(second)) return false;
		Uri a = Uri.parse(first);
		Uri b = Uri.parse(second);
		int firstPort = a.getPort() < 0 ? 443 : a.getPort();
		int secondPort = b.getPort() < 0 ? 443 : b.getPort();
		return a.getHost().equalsIgnoreCase(b.getHost()) && firstPort == secondPort;
	}

    private static GeckoSession.PermissionDelegate.MediaSource firstMediaSource(
        GeckoSession.PermissionDelegate.MediaSource[] sources, int expected) {
        if (sources != null) for (GeckoSession.PermissionDelegate.MediaSource source : sources)
            if (source != null && source.source == expected) return source;
        return null;
    }

	private void showGeckoMediaPermissionPrompt(String uri,
		GeckoSession.PermissionDelegate.MediaSource[] video,
		GeckoSession.PermissionDelegate.MediaSource[] audio,
		final GeckoSession.PermissionDelegate.MediaCallback callback) {
        final GeckoSession.PermissionDelegate.MediaSource camera = firstMediaSource(video, GeckoSession.PermissionDelegate.MediaSource.SOURCE_CAMERA);
        final GeckoSession.PermissionDelegate.MediaSource microphone = firstMediaSource(audio, GeckoSession.PermissionDelegate.MediaSource.SOURCE_MICROPHONE);
        boolean hasVideo = video != null && video.length > 0;
        boolean hasAudio = audio != null && audio.length > 0;
        if ((hasVideo && camera == null) || (hasAudio && microphone == null)) { callback.reject(); return; }
		if (!hasVideo && !hasAudio) {
			callback.reject();
			return;
		}
		String host = Uri.parse(uri).getHost();
		showSitePermissionDialog(hasVideo && hasAudio ? "Permitir câmera e microfone?" : hasVideo ? "Permitir câmera?" : "Permitir microfone?",
            host + (hasVideo && hasAudio ? " solicita acesso à câmera e ao microfone" : hasVideo ? " solicita acesso à câmera" : " solicita acesso ao microfone")
                + ". Permita apenas se você iniciou uma chamada ou gravação.",
			"Permitir", "Bloquear", new Runnable() {
				@Override public void run() {
                    if (geckoEngine == null || !isSameOrigin(uri, geckoEngine.getCurrentUri())) { callback.reject(); return; }
                    ArrayList<String> requested = new ArrayList<>();
                    if (hasVideo) requested.add(android.Manifest.permission.CAMERA);
                    if (hasAudio) requested.add(android.Manifest.permission.RECORD_AUDIO);
                    requestSiteAndroidPermissions(geckoEngine.getSession(), requested.toArray(new String[0]), new GeckoSession.PermissionDelegate.Callback() {
                            @Override public void grant() { callback.grant(camera, microphone); }
                            @Override public void reject() { callback.reject(); }
                        }, true);
                }
			}, new Runnable() {
				@Override public void run() { callback.reject(); }
			});
	}

	private void openExternalUri(String value) {
		if (value == null) return;
		Uri uri = Uri.parse(value);
		String scheme = uri.getScheme();
		if (scheme == null || uri.getUserInfo() != null
			|| "file".equalsIgnoreCase(scheme) || "content".equalsIgnoreCase(scheme)
			|| "javascript".equalsIgnoreCase(scheme) || "data".equalsIgnoreCase(scheme)) {
			return;
		}
		if (!"mailto".equalsIgnoreCase(scheme) && !"tel".equalsIgnoreCase(scheme)
			&& !"sms".equalsIgnoreCase(scheme) && !"geo".equalsIgnoreCase(scheme)) return;
		try {
			startActivity(new Intent(Intent.ACTION_VIEW, uri));
		} catch (ActivityNotFoundException error) {
			showFeedback("Nenhum aplicativo disponível para abrir este endereço", com.google.android.material.snackbar.Snackbar.LENGTH_SHORT);
		}
	}

		private void clearGeckoBrowsingData() {
		if (geckoEngine == null) return;
        if (isPrivateTab()) {
            closePrivateBrowsing();
            showFeedback("Sessão anônima encerrada; dados normais preservados", com.google.android.material.snackbar.Snackbar.LENGTH_LONG);
            return;
        }
		geckoEngine.clearBrowsingData().accept(
			new GeckoResult.Consumer<Void>() {
				@Override public void accept(Void ignored) {
                    browserLibraryStore.clearHistory();
                    exitReaderMode();
                    readerCheckId++;
                    currentPageReaderable = false;
                    currentPageTitle = null;
                    for (BrowserTab tab : browserTabs) {
                        releaseTabThumbnail(tab);
                        tab.geckoSession = null;
                    }
                    browserTabs.clear();
                    recentlyClosedTabs.clear();
                    BrowserTab fresh = new BrowserTab("Nova aba", null, null);
                    if (geckoEngine != null) fresh.geckoSession = geckoEngine.getSession();
                    browserTabs.add(fresh);
                    activeBrowserTab = 0;
                    updateAddressBarDisplay(null);
                    vazio.setVisibility(View.VISIBLE);
                    updateTabCounter();
                    persistBrowserTabs();
                    refreshHomeShortcuts();
                    updateTopBar();
					if (!isFinishing() && !isDestroyed()) showFeedback("Dados de navegação removidos", com.google.android.material.snackbar.Snackbar.LENGTH_SHORT);
				}
			},
			new GeckoResult.Consumer<Throwable>() {
				@Override public void accept(Throwable error) {
					logDiagnostic("Falha ao limpar dados: " + error.getClass().getSimpleName());
					if (!isFinishing() && !isDestroyed()) showFeedback("Não foi possível limpar os dados", com.google.android.material.snackbar.Snackbar.LENGTH_LONG);
				}
			});
	}

	private String responseHeader(WebResponse response, String name) {
		if (response == null || response.headers == null) return null;
		for (java.util.Map.Entry<String, String> entry : response.headers.entrySet()) {
			if (name.equalsIgnoreCase(entry.getKey())) return entry.getValue();
		}
		return null;
	}

	private void closeResponseBody(WebResponse response) {
		if (response != null && response.body != null) {
			try { response.body.close(); } catch (IOException ignored) {}
		}
	}

	private String guessDownloadFileName(String uri, String contentDisposition) {
		String name = null;
		if (contentDisposition != null) {
			java.util.regex.Matcher encoded = java.util.regex.Pattern.compile("(?i)filename\\*\\s*=\\s*UTF-8''([^;]+)").matcher(contentDisposition);
			if (encoded.find()) {
				try { name = java.net.URLDecoder.decode(encoded.group(1).trim(), "UTF-8"); }
				catch (Exception ignored) {}
			}
			if (name == null) {
				java.util.regex.Matcher plain = java.util.regex.Pattern.compile("(?i)filename\\s*=\\s*\"?([^;\"]+)\"?").matcher(contentDisposition);
				if (plain.find()) name = plain.group(1).trim();
			}
		}
		if (name == null || name.trim().isEmpty()) {
			String segment = Uri.parse(uri).getLastPathSegment();
			name = segment == null || segment.trim().isEmpty() ? "download" : segment;
		}
		name = name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_").trim();
		return name.isEmpty() ? "download" : name;
	}

    private void handleGeckoDownload(final WebResponse response) {
        handleGeckoDownload(response, isPrivateTab());
    }

	private void handleGeckoDownload(final WebResponse response, final boolean privateMode) {
		if (response == null || response.body == null || response.uri == null || !response.isSecure
			|| response.statusCode < 200 || response.statusCode >= 300) {
			closeResponseBody(response);
			showFeedback("Download bloqueado: resposta inválida ou conexão não segura", com.google.android.material.snackbar.Snackbar.LENGTH_LONG);
			return;
		}
		Uri uri = Uri.parse(response.uri);
		if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null) {
			closeResponseBody(response);
			showFeedback("Download bloqueado: somente HTTPS é permitido", com.google.android.material.snackbar.Snackbar.LENGTH_LONG);
			return;
		}
        if (privateMode && !hasPrivateTabs()) { closeResponseBody(response); return; }
        final long privateEpoch = privateBrowsingEpoch;
        if (privateMode) privateDownloadResponses.add(response);
		String disposition = responseHeader(response, "Content-Disposition");
		final String name = guessDownloadFileName(response.uri, disposition);
		response.setReadTimeoutMillis(120000);
		showSnavDecisionSheet("Salvar download?",
			"Salvar " + name + " na pasta Downloads" + (privateMode
                ? ". Este arquivo ficará no dispositivo mesmo após encerrar a navegação anônima. Downloads incompletos serão cancelados ao encerrar a sessão." : ""),
			"Baixar", "Cancelar", new Runnable() {
				@Override public void run() {
                    if (privateMode) {
                        if (privateEpoch != privateBrowsingEpoch || !privateDownloadResponses.contains(response)) { closeResponseBody(response); return; }
                        confirmedPrivateDownloads.add(response);
                    }
					if (Build.VERSION.SDK_INT < 29 && Build.VERSION.SDK_INT >= 23
						&& checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
						pendingGeckoDownload = response;
                        pendingGeckoDownloadPrivate = privateMode;
						pendingGeckoDownloadName = name;
						requestPermissions(new String[] { android.Manifest.permission.WRITE_EXTERNAL_STORAGE }, 4104);
					} else {
						saveGeckoDownload(response, name);
					}
				}
			}, new Runnable() {
				@Override public void run() {
                    privateDownloadResponses.remove(response);
                    confirmedPrivateDownloads.remove(response);
                    closeResponseBody(response);
                }
			});
	}

	private java.io.File createUniqueDownloadFile(java.io.File directory, String requestedName) throws IOException {
		java.io.File candidate = new java.io.File(directory, requestedName);
		if (!candidate.exists()) return candidate;
		String base = requestedName;
		String extension = "";
		int dot = requestedName.lastIndexOf('.');
		if (dot > 0) {
			base = requestedName.substring(0, dot);
			extension = requestedName.substring(dot);
		}
		for (int index = 1; index < 10000; index++) {
			candidate = new java.io.File(directory, base + " (" + index + ")" + extension);
			if (!candidate.exists()) return candidate;
		}
		throw new IOException("Não foi possível gerar um nome exclusivo para o download");
	}

    private void updateDownloadNotification(int id, DownloadStatus status, boolean finished, boolean failed) {
        if (status.privateMode) return; // The private-session notification never discloses file names/URLs.
        android.app.NotificationManager manager = (android.app.NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
            != android.content.pm.PackageManager.PERMISSION_GRANTED) return;
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(new android.app.NotificationChannel(DOWNLOAD_CHANNEL, "Downloads", android.app.NotificationManager.IMPORTANCE_LOW));
        }
        Intent open = new Intent(this, MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra("snav_show_downloads", true);
        android.app.PendingIntent pending = android.app.PendingIntent.getActivity(this, id, open,
            android.app.PendingIntent.FLAG_UPDATE_CURRENT | android.app.PendingIntent.FLAG_IMMUTABLE);
        androidx.core.app.NotificationCompat.Builder builder = new androidx.core.app.NotificationCompat.Builder(this, DOWNLOAD_CHANNEL)
            .setSmallIcon(R.drawable.ms_download)
            .setContentTitle(failed ? "Falha no download" : finished ? "Download concluído" : "Baixando")
            .setContentText(status.name).setOnlyAlertOnce(true).setOngoing(!finished && !failed)
            .setAutoCancel(finished || failed).setContentIntent(pending);
        if (!finished && !failed) {
            int percent = status.total > 0 ? Math.min(100, (int) (status.bytes * 100.0 / status.total)) : 0;
            builder.setProgress(100, percent, status.total <= 0);
        }
        try { manager.notify(id, builder.build()); } catch (SecurityException ignored) { }
    }

	private void saveGeckoDownload(final WebResponse response, final String fileName) {
        final boolean privateMode = confirmedPrivateDownloads.remove(response);
        final long privateEpoch = privateBrowsingEpoch;
		if (downloadExecutor == null || downloadExecutor.isShutdown()) {
			closeResponseBody(response);
			return;
		}
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
            != android.content.pm.PackageManager.PERMISSION_GRANTED
            && !privateMode && !Dados.getBoolean("download_notification_asked", false)
            && pendingNotificationPermission == null && pendingAndroidPermissionCallback == null) {
            Dados.edit().putBoolean("download_notification_asked", true).apply();
            pendingDownloadNotificationPermission = true;
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 4106);
        }
        long length = -1;
        try { length = Long.parseLong(responseHeader(response, "Content-Length")); } catch (Exception ignored) { }
        final DownloadStatus status = new DownloadStatus(fileName, length, privateMode);
        final int notificationId = DOWNLOAD_IDS.incrementAndGet();
        if (!privateMode) ACTIVE_DOWNLOADS.put(notificationId, status);
        updateDownloadNotification(notificationId, status, false, false);
		try {
			downloadExecutor.execute(new Runnable() {
			@Override public void run() {
				Uri mediaUri = null;
				java.io.File legacyFile = null;
				try {
                    if (privateMode && !privateDownloadResponses.contains(response)) throw new IOException("Sessão encerrada");
					java.io.OutputStream output;
					if (Build.VERSION.SDK_INT >= 29) {
						android.content.ContentValues values = new android.content.ContentValues();
						values.put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, fileName);
						String mime = responseHeader(response, "Content-Type");
						values.put(android.provider.MediaStore.MediaColumns.MIME_TYPE, mime == null ? "application/octet-stream" : mime.split(";")[0].trim());
						values.put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
						values.put(android.provider.MediaStore.MediaColumns.IS_PENDING, 1);
						mediaUri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
						if (mediaUri == null) throw new IOException("Não foi possível criar o arquivo de download");
						output = getContentResolver().openOutputStream(mediaUri);
					} else {
						java.io.File directory = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
						if (!directory.exists() && !directory.mkdirs()) throw new IOException("Não foi possível criar a pasta Downloads");
						legacyFile = createUniqueDownloadFile(directory, fileName);
						output = new java.io.FileOutputStream(legacyFile);
					}
					if (output == null) throw new IOException("Destino de download indisponível");
					try (java.io.InputStream input = response.body; java.io.OutputStream stream = output) {
						byte[] buffer = new byte[32768];
						int read;
                        long lastUpdate = 0;
                        while ((read = input.read(buffer)) != -1) {
                            if (privateMode && !privateDownloadResponses.contains(response)) throw new IOException("Sessão encerrada");
                            stream.write(buffer, 0, read);
                            status.bytes += read;
                            long now = android.os.SystemClock.elapsedRealtime();
                            if (now - lastUpdate >= 500) {
                                updateDownloadNotification(notificationId, status, false, false);
                                lastUpdate = now;
                            }
                        }
						stream.flush();
					}
                    synchronized (privateDownloadResponses) {
                        if (privateMode && !privateDownloadResponses.contains(response)) throw new IOException("Sessão encerrada");
					if (Build.VERSION.SDK_INT >= 29 && mediaUri != null) {
						android.content.ContentValues ready = new android.content.ContentValues();
						ready.put(android.provider.MediaStore.MediaColumns.IS_PENDING, 0);
						getContentResolver().update(mediaUri, ready, null, null);
					} else if (legacyFile != null) {
						android.media.MediaScannerConnection.scanFile(getApplicationContext(),
							new String[] { legacyFile.getAbsolutePath() }, null, null);
					}
                        privateDownloadResponses.remove(response);
                    }
                    ACTIVE_DOWNLOADS.remove(notificationId);
                    updateDownloadNotification(notificationId, status, true, false);
					runOnUiThread(new Runnable() {
						@Override public void run() {
							if (!isFinishing() && !isDestroyed() && (!privateMode || privateEpoch == privateBrowsingEpoch)) showFeedback("Download salvo na pasta Downloads", com.google.android.material.snackbar.Snackbar.LENGTH_LONG);
						}
					});
				} catch (final Exception error) {
                    ACTIVE_DOWNLOADS.remove(notificationId);
                    updateDownloadNotification(notificationId, status, false, true);
					if (mediaUri != null) getContentResolver().delete(mediaUri, null, null);
					if (legacyFile != null && legacyFile.exists()) legacyFile.delete();
					closeResponseBody(response);
					logDiagnostic("Falha ao salvar download Gecko: " + error.getClass().getSimpleName());
					runOnUiThread(new Runnable() {
						@Override public void run() {
							if (!isFinishing() && !isDestroyed() && (!privateMode || privateEpoch == privateBrowsingEpoch)) showFeedback("Não foi possível salvar o download", com.google.android.material.snackbar.Snackbar.LENGTH_LONG);
						}
					});
				} finally { privateDownloadResponses.remove(response); }
			}
			});
		} catch (java.util.concurrent.RejectedExecutionException error) {
            privateDownloadResponses.remove(response);
            ACTIVE_DOWNLOADS.remove(notificationId);
            updateDownloadNotification(notificationId, status, false, true);
			closeResponseBody(response);
		}
	}

    private void setupPullToRefresh() {
        if (!(geckoView instanceof RefreshAwareGeckoView) || browserContentContainer == null) return;
        final RefreshAwareGeckoView browser = (RefreshAwareGeckoView) geckoView;
        browser.setEligiblePage(() -> geckoScrollY <= 0 && !readerMode
            && !isInBrowserFullScreenOrPip() && hasPageForActions()
            && (browserToolbar == null || browserToolbar.isExpanded())
            ? geckoEngine.getCurrentUri() : null);
        refreshHost = new RefreshComposeHost(this, browserContentContainer, browser, new Runnable() {
            @Override public void run() {
                String confirmedPage = browser.consumeConfirmedRefresh();
                if (confirmedPage == null || isInBrowserFullScreenOrPip() || !hasPageForActions()
                    || !confirmedPage.equals(geckoEngine.getCurrentUri())) return;
                beginPageProgress(); // block duplicate reloads before Gecko's start callback
                refreshHost.setRefreshing(true);
                geckoEngine.reload();
            }
        });
    }



	private void initializeLogic() {
		_armazenamento();
		_open_sans();
		_interfaces();
		_internet();
		_gone();
	}
	
	@Override
	public void onBackPressed() {
        if (settingsSearch != null && settingsSearch.handleBack()) return;
        if (isSearchScreenVisible()) {
            closeSearchScreen(true);
            return;
        }
        if (activePanel != null) {
            if (activePanel.handleBack()) return;
            activePanel.dismiss();
            return;
        }
        if (browserFullScreen || (fullScreenController != null && fullScreenController.isFullScreen())) {
            exitBrowserFullScreen();
            return;
        }
        if (tela3.getVisibility() == View.VISIBLE) {
            returnFromTools();
            return;
        }
		if (readerMode) {
			exitReaderMode();
			return;
		}
		if (readerModePending) {
			readerRequestId++;
			readerModePending = false;
			readerOriginalUri = null;
			return;
		}
		if (geckoEngine == null) {
			handleBackNavigationFallback();
			return;
		}
		geckoEngine.processBackPressed().accept(
			new GeckoResult.Consumer<Boolean>() {
				@Override public void accept(Boolean handled) {
					if (!Boolean.TRUE.equals(handled)) handleBackNavigationFallback();
				}
			},
			new GeckoResult.Consumer<Throwable>() {
				@Override public void accept(Throwable error) { handleBackNavigationFallback(); }
			});
	}

	private void handleBackNavigationFallback() {
		if (geckoEngine != null && geckoEngine.canGoBack()) {
			geckoEngine.goBack();
			return;
		}
        if (geckoEngine != null && externalReturnSession != null
            && externalReturnSession == geckoEngine.getSession()) {
            externalReturnSession = null;
            finish();
            return;
        }
        showScreen(1);
		toque++;
		if (toque == 1) {
			time = new TimerTask() {
				@Override public void run() {
					runOnUiThread(new Runnable() {
						@Override public void run() { toque = 0; }
					});
				}
			};
			_timer.schedule(time, 2000);
		} else {
			finish();
		}
	}
	public void _gone() {
        showScreen(1);
	}
	
	
	public void _open_sans() {
		Typeface openRegular = Typeface.createFromAsset(getAssets(), "fonts/open_regular.ttf");
		//fonte
		text_barra.setTypeface(openRegular, 0);
		edittext1.setTypeface(openRegular, 0);
		TextView homeSearchHint = findViewById(R.id.text_home_search_hint);
		if (homeSearchHint != null) homeSearchHint.setTypeface(openRegular, 0);
		text_icon.setTypeface(Typeface.createFromAsset(getAssets(),"fonts/open_sans_bold.ttf"), 0);
		//text
		text1.setTypeface(openRegular, 0);
		text2.setTypeface(openRegular, 0);
		text5.setTypeface(openRegular, 0);

		//checkbox
		checkbox_javascript2.setTypeface(openRegular, 0);
		checkbox_brilho.setTypeface(openRegular, 0);
	}
	
	
	public void _interfaces() {
		// A barra mantém o RippleDrawable definido no XML.
		linear_barra_pesquisa.setElevation(0);
		
		// vscroll1
		vscroll1.setVerticalScrollBarEnabled(false); vscroll1.setHorizontalScrollBarEnabled(false);
	}
	
	
	public void _internet() {
        prog.setVisibility(View.GONE);
        prog.setAlpha(1f);
        prog.setProgress(0);
        prog.setIndeterminate(true);
        TrackingProtectionPolicy.migrate(Dados);
        updateHomePrivacyPill();
        addDoNotTrackPreference(Dados.getBoolean("do_not_track", false));
        addDynamicColorPreference();
        addSitePermissionPreferences();
        setupToolDestinations();
        javaScriptEnabled = !"desativado".equals(Dados.getString("java", "ativado"));
        restorePersistedBrowserTabs();
        geckoView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        geckoEngine = new GeckoEngineController(this, geckoView,
            new GeckoEngineController.Listener() {
                @Override public void onSessionStateChanged(GeckoSession source, GeckoSession.SessionState state) {
                    for (BrowserTab tab : browserTabs) {
                        if (tab.geckoSession == source && !tab.privateMode && !tab.restorePending && !tab.needsRestore) {
                            tab.state = state == null ? null : new GeckoSession.SessionState(state);
                            persistBrowserTabs();
                            break;
                        }
                    }
                }
                @Override public void onTabLoadChanged(GeckoSession source) {
                    BrowserTab tab = tabForSession(source);
                    if (tab != null) refreshTabCard(tab, false);
                }
                @Override public void onTabPainted(GeckoSession source) {
                    BrowserTab tab = tabForSession(source);
                    if (tab != null) {
                        tab.thumbnailRevision++;
                        if (source == geckoEngine.getSession()) scheduleTabThumbnail();
                    }
                }
                @Override public void onDocumentStarted(GeckoSession source, String uri) {
                    BrowserTab previewTab = tabForSession(source);
                    if (previewTab != null) previewTab.thumbnailRevision++;

                    if (!"about:blank".equals(uri)) for (BrowserTab tab : browserTabs)
                        if (tab.geckoSession == source) { tab.restorePending = false; tab.needsRestore = false; }
                    if (geckoEngine != null && source == geckoEngine.getSession()) dismissWebContextMenu();
                    translationDocumentEpoch++;
                    if (translationOffers != null) translationOffers.navigationStarted(source, uri);
                }
                @Override public void onPageStarted(String uri) {
                    clearTransientPermissionConsent();
                    detectedPageLanguage = null;
                    browserToolbar.reset(tela2.getVisibility() == View.VISIBLE && !isInBrowserFullScreenOrPip());
                    logDiagnostic(isPrivateTab() ? "Navegação privada iniciada" : "Navegação Gecko iniciada: " + safeHostForDiagnostics(uri));
                    loadingPageUrl = uri;
                    readerCheckId++;
                    currentPageReaderable = false;
                    if (!browserTabs.isEmpty() && activeBrowserTab >= 0 && activeBrowserTab < browserTabs.size()) {
                        browserTabs.get(activeBrowserTab).readerable = false;
                    }
                    beginPageProgress();
                    vazio.setVisibility(View.GONE);
                    stoppedByUser = false;
                    failedPageUrl = null;
                    if (pageErrorView != null) pageErrorView.setVisibility(View.GONE);
                    updateTopBar();
                }
                @Override public void onPageStopped(boolean success) {
                    browserToolbar.syncScroll(geckoScrollY);
                    loadingPageUrl = null;
                    finishPageProgress();
                    stoppedByUser = false;
                    updateTopBar();
                    if (success && hasUsablePage()) {
                        scheduleReaderabilityCheck();
                        BrowserTab tab = tabForSession(geckoEngine.getSession());
                        if (tab != null) tab.thumbnailRevision++;
                        scheduleTabThumbnail();
                    }
                    // A stop can belong to an interrupted load; it must not decide
                    // whether the current tab is empty or replace its content.
                }
                @Override public void onPageLoadError(String uri) {
                    if (stoppedByUser || !isSecureOrigin(uri)) return;
                    logDiagnostic(isPrivateTab() ? "Falha de carregamento privado" : "Falha de carregamento Gecko: " + safeHostForDiagnostics(uri));
                    readerCheckId++;
                    currentPageReaderable = false;
                    failedPageUrl = uri;
                    if (pageErrorView != null) {
                        TextView message = pageErrorView.findViewWithTag("page_error_message");
                        if (message != null) message.setText("Não foi possível carregar a página. Verifique a conexão e tente novamente.");
                    }
                    vazio.setVisibility(View.GONE);
                    if (pageErrorView != null) pageErrorView.setVisibility(View.VISIBLE);
                    updateTopBar();
                }
                @Override public void onProgressChanged(int value) {
                    if (!pageLoading) beginPageProgress();
                    if (value > 0) {
                        prog.setIndeterminate(false);
                        if (progressAnimator != null) progressAnimator.cancel();
                        progressAnimator = ObjectAnimator.ofInt(prog, "progress", prog.getProgress(), Math.min(100, value));
                        progressAnimator.setDuration(100);
                        progressAnimator.start();
                    }
                }
                @Override public void onLocationChanged(String uri) {
                    if (!browserTabs.isEmpty() && browserTabs.get(activeBrowserTab).restorePending
                        && (uri == null || "about:blank".equals(uri))) return;
                    if (extensionManager != null) extensionManager.onPageChanged();
                    String previousTabUrl = (!browserTabs.isEmpty() && activeBrowserTab >= 0 && activeBrowserTab < browserTabs.size())
                        ? browserTabs.get(activeBrowserTab).url : null;
                    if (uri == null || !uri.equals(previousTabUrl)) {
                        readerCheckId++;
                        currentPageReaderable = false;
                        if (!browserTabs.isEmpty() && activeBrowserTab >= 0 && activeBrowserTab < browserTabs.size()) {
                            browserTabs.get(activeBrowserTab).readerable = false;
                        }
                    }
                    if (uri != null && readerOriginalUri != null && !uri.equals(readerOriginalUri)) {
                        if (readerModePending) {
                            readerRequestId++;
                            readerModePending = false;
                            readerOriginalUri = null;
                        } else if (readerMode) {
                            exitReaderMode();
                        }
                    }
                    updateAddressBarDisplay(uri);
                    updateTopBar();
                    if (!browserTabs.isEmpty()) {
                        BrowserTab tab = browserTabs.get(activeBrowserTab);
                        tab.url = uri; persistBrowserTabs(); refreshTabCard(tab, true);
                    }
                    if (!isPrivateTab() && browserLibraryStore != null && uri != null && uri.startsWith("https://")) {
                        currentPageTitle = null;
                        browserLibraryStore.addVisit(null, uri);
                        refreshHomeShortcuts();
                    }
                }
                @Override public void onTitleChanged(String title) {
                    if (!browserTabs.isEmpty() && browserTabs.get(activeBrowserTab).restorePending) return;
                    currentPageTitle = title;
                    if (!browserTabs.isEmpty()) {
                        BrowserTab tab = browserTabs.get(activeBrowserTab);
                        tab.title = title; persistBrowserTabs(); refreshTabCard(tab, true);
                    }
                    String activeUri = geckoEngine == null ? null : geckoEngine.getCurrentUri();
                    if (!isPrivateTab() && browserLibraryStore != null && activeUri != null && activeUri.startsWith("https://")) {
                        browserLibraryStore.addVisit(title, activeUri);
                        refreshHomeShortcuts();
                    }
                    // The address bar intentionally displays the domain, never the page title.
                }
                @Override public void onBackgroundTabUpdated(
                    GeckoSession tabSession,
                    String uri,
                    String title,
                    GeckoSession.SessionState state
                ) {
                    if (tabSession == null) return;
                    boolean changed = false;
                    for (BrowserTab tab : browserTabs) {
                        if (tab.geckoSession == tabSession) {
                            if (tab.restorePending || tab.needsRestore) break;
                            if (uri != null && !uri.isEmpty() && !"about:blank".equals(uri) && !uri.equals(tab.url)) {
                                tab.url = uri;
                                changed = true;
                            }
                            if (title != null && !title.trim().isEmpty() && !title.equals(tab.title)) {
                                tab.title = title;
                                changed = true;
                            }
                            if (state != null) {
                                tab.state = new GeckoSession.SessionState(state);
                            }
                            refreshTabCard(tab, changed);
                            break;
                        }
                    }
                    if (changed) persistBrowserTabs();
                }
                @Override public void onInsecureNavigationBlocked(String uri, String source) {
                    showInsecureConnectionDialog(uri);
                }
                @Override public void onExternalNavigationRequested(String uri) {
                    openExternalUri(uri);
                }
                @Override public void onExtensionInstallRequested(final String uri) {
                    if (isPrivateTab()) { showFeedback("Instale extensões em uma aba normal", com.google.android.material.snackbar.Snackbar.LENGTH_LONG); return; }
                    if (extensionManager != null) extensionManager.installFromPage(uri);
                }
                @Override public void onNewTabRequested(final String uri) {
                    final boolean privateMode = isPrivateTab();
                    final long epoch = privateBrowsingEpoch;
                    new Handler(Looper.getMainLooper()).post(new Runnable() {
                        @Override public void run() {
                            if (geckoEngine == null || isFinishing() || isDestroyed()
                                || (privateMode && epoch != privateBrowsingEpoch)) return;
                            Uri requested = Uri.parse(uri);
                            if (!"https".equalsIgnoreCase(requested.getScheme()) || requested.getHost() == null || requested.getUserInfo() != null) return;
                            if (browserTabs.size() >= 12) {
                                showFeedback("Você pode abrir até 12 abas", com.google.android.material.snackbar.Snackbar.LENGTH_SHORT);
                                return;
                            }
                            createBrowserTab(uri, privateMode);
                        }
                    });
                }
                @Override public void onContextMenu(int x, int y, GeckoSession.ContentDelegate.ContextElement element) {
                    showWebContextMenu(x, y, element);
                }
                @Override public void onExternalResponse(WebResponse response) {
                    handleGeckoDownload(response);
                }
                @Override public void onFullScreenChanged(boolean fullScreen) {
                    if (fullScreenController != null) {
                        fullScreenController.onContentFullScreenChanged(fullScreen);
                    } else {
                        browserFullScreen = fullScreen;
                        syncFullScreenUiState();
                    }
                }
                @Override public void onMetaViewportFitChanged(String viewportFit) {
                    if (fullScreenController != null) {
                        fullScreenController.onMetaViewportFitChanged(viewportFit);
                    }
                }
                @Override public void onMediaFullscreenChanged(boolean enabled, org.mozilla.geckoview.MediaSession.ElementMetadata metadata) {
                    if (fullScreenController != null) {
                        fullScreenController.onMediaFullscreenChanged(enabled, metadata);
                    }
                }
                @Override public void onMediaPlaybackStateChanged(boolean playing) {
                    if (fullScreenController != null) {
                        fullScreenController.onMediaPlaybackStateChanged(playing);
                    }
                }
                @Override public void onContentProcessCrashed() {
                    dismissWebContextMenu();
                    logDiagnostic("Processo de conteúdo Gecko interrompido");
                    showContentRecovery();
                }
                @Override public void onScrollChanged(int scrollY) {
                    BrowserTab tab = geckoEngine == null ? null : tabForSession(geckoEngine.getSession());
                    if (tab != null && geckoScrollY != Math.max(0, scrollY)) tab.thumbnailRevision++;
                    geckoScrollY = Math.max(0, scrollY);
                    if (activityResumed && tela2.getVisibility() == View.VISIBLE
                        && activePanel == null && !isInBrowserFullScreenOrPip() && !pageLoading)
                        browserToolbar.onScroll(geckoScrollY);
                }
            },
            javaScriptEnabled,
            true);
        extensionManager = new ExtensionManager(this, GeckoEngineController.getRuntime(),
            geckoEngine.getSession(), url -> createBrowserTab(url));
        geckoPrompts = new GeckoPromptController(this, geckoEngine.getSession(),
            () -> geckoEngine == null ? null : geckoEngine.getCurrentUri(),
            () -> activityResumed && tela2.getVisibility() == View.VISIBLE && activePanel == null);
        setupTranslationOffers();
        geckoEngine.setSessionConfigurer(
            this::configureTabSessionDelegates,
            this::disposeTabSessionDelegates);
        updateBrowserActivity();
        if (browserTabs.isEmpty()) browserTabs.add(new BrowserTab("Nova aba", null, null));
        browserTabs.get(activeBrowserTab).geckoSession = geckoEngine.getSession();
        // Apply the restored mode before Gecko restores or loads the selected tab.
        geckoEngine.setDesktopMode(browserTabs.get(activeBrowserTab).desktopMode);
        persistBrowserTabs();
        updateTabCounter();
        tabStateStore = new TabStateStore(this);
        restoreBrowserTabStates();
        BrowserTab selected = browserTabs.get(activeBrowserTab);
        if (!selected.restorePending) loadRestoredBrowserTab(selected);
        setupPullToRefresh();
    }
	
	
	public void _armazenamento() {
		boolean dimmed = "ativado".equals(Dados.getString("brilho", ""));
		checkbox_brilho.setChecked(dimmed);
		applyPageDimming(dimmed);
		javaScriptEnabled = !"desativado".equals(Dados.getString("java", "ativado"));
		checkbox_javascript2.setChecked(javaScriptEnabled);
		if (geckoEngine != null) geckoEngine.setJavaScriptEnabled(javaScriptEnabled);
		vazio.setVisibility(View.VISIBLE);
	}
	
}
