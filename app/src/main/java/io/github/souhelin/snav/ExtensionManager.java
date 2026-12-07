package io.github.souhelin.snav;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.view.ViewGroup;
import androidx.appcompat.app.AlertDialog;
import org.mozilla.geckoview.AllowOrDeny;
import org.mozilla.geckoview.GeckoResult;
import org.mozilla.geckoview.GeckoRuntime;
import org.mozilla.geckoview.GeckoSession;
import org.mozilla.geckoview.GeckoView;
import org.mozilla.geckoview.WebExtension;
import org.mozilla.geckoview.WebExtensionController;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.function.Consumer;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.net.ssl.HttpsURLConnection;

/** Runtime-level extension management. Gecko remains the source of truth. */
final class ExtensionManager implements WebExtensionController.PromptDelegate, WebExtension.ActionDelegate {
    static final int REQUEST_XPI = 6124;
    static final String MOZILLA_CATALOG_URL = "https://addons.mozilla.org/pt-BR/firefox/extensions/";
    private final WeakReference<Activity> activity;
    private final WebExtensionController controller;
    private final GeckoRuntime runtime;
    private GeckoSession browserSession;
    private final java.util.Set<GeckoSession> knownSessions =
        java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
    private final Consumer<String> openPage;
    private final Map<String, WebExtension> registered = new LinkedHashMap<>();
    private final Map<String, WebExtension.Action> browserActions = new LinkedHashMap<>();
    private final Map<String, WebExtension.Action> browserOverrides = new LinkedHashMap<>();
    private final Map<String, WebExtension.Action> pageActions = new LinkedHashMap<>();
    private final Map<String, WebExtension.Action> pageOverrides = new LinkedHashMap<>();
    private com.google.android.material.bottomsheet.BottomSheetDialog popupDialog;
    private String popupId;
    private GeckoPromptController popupPrompts;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<Runnable> pendingDenials = new ArrayList<>();
    private boolean closed;
    private boolean active;
    private boolean installing;
    private Runnable refreshVisibleManager;

    ExtensionManager(Activity owner, GeckoRuntime runtime, GeckoSession browserSession, Consumer<String> openPage) {
        activity = new WeakReference<>(owner);
        this.runtime = runtime;
        this.browserSession = browserSession;
        if (browserSession != null) knownSessions.add(browserSession);
        this.openPage = openPage;
        controller = runtime.getWebExtensionController();
        controller.setPromptDelegate(this);
        controller.list().accept(extensions -> {
            if (!closed) for (WebExtension extension : extensions) attachExtension(extension);
        }, error -> android.util.Log.w("SnavExtensions", "Não foi possível carregar delegates de extensões", error));
    }

    void attachToSession(GeckoSession target) {
        if (closed || target == null) return;
        knownSessions.add(target);
        for (WebExtension ext : registered.values()) {
            target.getWebExtensionController().setActionDelegate(
                ext, ext.metaData.enabled ? this : null);
        }
    }

    void setActiveSession(GeckoSession target) {
        if (closed || target == null) return;
        if (target.getSettings().getUsePrivateMode() && popupDialog != null) popupDialog.dismiss();
        browserSession = target;
        attachToSession(target);
        onPageChanged();
    }

    void detachSession(GeckoSession target) {
        if (target == null) return;
        knownSessions.remove(target);
        for (WebExtension ext : registered.values()) {
            target.getWebExtensionController().setActionDelegate(ext, null);
        }
    }

    void setActive(boolean value) {
        active = value;
        if (!value) {
            denyPending();
            if (popupPrompts != null) popupPrompts.cancelChoicePrompt();
            if (popupDialog != null && (popupPrompts == null || !popupPrompts.hasExternalFileRequest())) popupDialog.dismiss();
        }
    }

    boolean onActivityResult(int requestCode, int resultCode, Intent data) {
        return popupPrompts != null && popupPrompts.onActivityResult(requestCode, resultCode, data);
    }

    boolean onRequestPermissionsResult(int requestCode) {
        return popupPrompts != null && popupPrompts.onRequestPermissionsResult(requestCode);
    }

    void close() {
        closed = true;
        active = false;
        denyPending();
        if (popupDialog != null) popupDialog.dismiss();
        for (WebExtension ext : registered.values()) {
            for (GeckoSession s : knownSessions) {
                s.getWebExtensionController().setActionDelegate(ext, null);
            }
            ext.setActionDelegate(null);
            ext.setTabDelegate(null);
        }
        knownSessions.clear();
        registered.clear();
        if (controller.getPromptDelegate() == this) controller.setPromptDelegate(null);
        worker.shutdown();
        refreshVisibleManager = null;
        activity.clear();
    }

    private Activity owner() {
        Activity value = activity.get();
        return !closed && active && value != null && !value.isFinishing() && !value.isDestroyed() ? value : null;
    }

    private void notifyUser(String message) {
        Activity a = owner();
        if (a != null) SnavSnackbar.show(a, message, com.google.android.material.snackbar.Snackbar.LENGTH_LONG);
    }

    MainActivity.BrowserPanel show() {
        final Activity owner = owner();
        if (!(owner instanceof MainActivity)) return null;
        final MainActivity a = (MainActivity) owner;
        final MainActivity.BrowserPanel panel = a.new BrowserPanel("Extensões");
        android.widget.LinearLayout root = new android.widget.LinearLayout(a);
        root.setOrientation(android.widget.LinearLayout.VERTICAL);
        android.widget.ScrollView scroll = new android.widget.ScrollView(a);
        scroll.setFillViewport(true);
        android.widget.LinearLayout content = new android.widget.LinearLayout(a);
        content.setOrientation(android.widget.LinearLayout.VERTICAL);
        scroll.addView(content);
        root.addView(scroll, new android.widget.LinearLayout.LayoutParams(-1, 0, 1f));
        a.addPreferenceHeading(content, "Instaladas");
        final android.widget.LinearLayout installed = new android.widget.LinearLayout(a);
        installed.setOrientation(android.widget.LinearLayout.VERTICAL);
        a.addPreferenceRow(installed, R.drawable.ms_extension, "Carregando extensões…", null, null);
        content.addView(installed);
        a.addPreferenceHeading(content, "Gerenciar");
        a.addPreferenceRow(content, R.drawable.ms_bolt, "Ações das extensões",
            "Ver as ações disponíveis para a página atual", this::showActions);
        a.addPreferenceRow(content, R.drawable.ms_upload_file, "Instalar arquivo XPI",
            "Selecionar um arquivo e revisar suas permissões", this::pickFile);
        a.addPreferenceRow(content, R.drawable.ms_info, "Sobre a compatibilidade",
            "Conheça os limites das extensões no Snav", this::showCompatibility);
        com.google.android.material.button.MaterialButton catalog =
            new com.google.android.material.button.MaterialButton(a);
        catalog.setText("Catálogo Mozilla");
        catalog.setAllCaps(false);
        catalog.setIconResource(R.drawable.ms_open_in_browser);
        catalog.setMinHeight(dp(a, 48));
        catalog.setOnClickListener(v -> {
            panel.dismiss();
            openPage.accept(MOZILLA_CATALOG_URL);
        });
        android.widget.LinearLayout.LayoutParams catalogParams =
            new android.widget.LinearLayout.LayoutParams(-1, -2);
        catalogParams.setMargins(dp(a, 16), dp(a, 8), dp(a, 16), dp(a, 16));
        root.addView(catalog, catalogParams);
        panel.setContentView(root);
        panel.setOnDismissListener(dialog -> refreshVisibleManager = null);
        panel.show();
        refreshVisibleManager = () -> { if (panel.isShowing()) show(); };
        controller.list().accept(extensions -> {
            if (closed || a.isFinishing() || a.isDestroyed() || !panel.isShowing()) return;
            installed.removeAllViews();
            for (WebExtension extension : extensions) {
                attachExtension(extension);
                String description = extension.metaData.description;
                String status = extension.metaData.enabled ? "Ativada" : "Desativada";
                final android.widget.ImageView[] icon = new android.widget.ImageView[1];
                android.view.View row = a.createPreferenceRow(R.drawable.ms_extension, name(extension),
                    description == null || description.trim().isEmpty() ? status : status + " · " + description,
                    () -> details(extension), icon);
                installed.addView(row, new android.widget.LinearLayout.LayoutParams(-1, -2));
                loadInstalledIcon(a, panel, extension, icon[0]);
            }
            if (extensions.isEmpty()) {
                installed.addView(a.createEmptyState(R.drawable.ms_extension, "Nenhuma extensão instalada",
                    "Use o catálogo Mozilla ou selecione um arquivo XPI para instalar."));
            }
        }, error -> {
            if (closed || a.isFinishing() || a.isDestroyed() || !panel.isShowing()) return;
            installed.removeAllViews();
            a.addPreferenceRow(installed, R.drawable.ms_refresh, "Não foi possível carregar as extensões",
                "Toque para tentar novamente", () -> show());
        });
        return panel;
    }

    private void loadInstalledIcon(MainActivity a, MainActivity.BrowserPanel panel,
                                   WebExtension extension, android.widget.ImageView target) {
        if (target == null) return;
        ViewGroup.LayoutParams params = target.getLayoutParams();
        params.width = dp(a, 40);
        params.height = dp(a, 40);
        target.setLayoutParams(params);
        target.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        if (extension.metaData.icon == null) return;
        try {
            extension.metaData.icon.getBitmap(dp(a, 40)).accept(bitmap -> {
                if (bitmap == null || closed || a.isFinishing() || a.isDestroyed() || !panel.isShowing()) return;
                // Extension artwork keeps its original colors; only the fallback uses the theme tint.
                target.setImageTintList(null);
                target.setImageBitmap(bitmap);
            }, error -> { /* Keep the existing fallback if the icon cannot be decoded. */ });
        } catch (RuntimeException invalidIcon) {
            // An invalid icon must not prevent the user from managing the extension.
        }
    }

    private void showCompatibility() {
        Activity a = owner();
        if (a == null) return;
        SnavSnackbar.dialogBuilder(a).setTitle("Compatibilidade")
            .setMessage("O GeckoView aceita extensões assinadas pela Mozilla. Algumas funções de extensões, incluindo a integração completa de abas e menus de contexto, ainda não estão disponíveis no Snav. A instalação não garante que a extensão funcione.")
            .setPositiveButton("Entendi", null).show();
    }

    void installFromPage(String address) {
        Activity a = owner();
        if (a == null || installing) return;
        final URI uri;
        try { uri = ExtensionDownloadPolicy.parse(address); }
        catch (Exception invalid) { notifyUser("Link de extensão inválido"); return; }
        SnavSnackbar.dialogBuilder(a).setTitle("Baixar extensão?")
            .setMessage("A página solicitou um XPI de " + uri.getHost()
                + ". O servidor e possíveis destinos HTTPS de redirecionamento receberão solicitações. Você verá as permissões antes de instalar.")
            .setNegativeButton("Cancelar", null).setPositiveButton("Baixar", (d, w) -> download(address)).show();
    }

    private void pickFile() {
        Activity a = owner();
        if (a == null || installing) { notifyUser("Aguarde a instalação em andamento"); return; }
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        try { a.startActivityForResult(intent, REQUEST_XPI); }
        catch (android.content.ActivityNotFoundException error) { notifyUser("Não foi possível abrir o seletor de arquivos"); }
    }

    void installFile(final Uri uri) {
        if (owner() == null || installing || uri == null || !"content".equals(uri.getScheme())) return;
        final Activity a = owner();
        SnavSnackbar.dialogBuilder(a).setTitle("Verificar arquivo de extensão?")
            .setMessage("O arquivo será verificado pelo GeckoView. Você verá as permissões antes da instalação.")
            .setNegativeButton("Cancelar", null).setPositiveButton("Continuar", (dialog, which) -> {
                if (owner() == null || installing) return;
                installing = true;
                notifyUser("Verificando extensão…");
                final android.content.ContentResolver resolver = a.getContentResolver();
                final File cacheDir = a.getCacheDir();
                worker.execute(() -> {
                    File staged = null;
                    try {
                        try (InputStream in = resolver.openInputStream(uri)) {
                            if (in == null) throw new IOException("Arquivo indisponível");
                            staged = stage(in, cacheDir);
                        }
                        final List<String> warnings = ExtensionCompatibilityChecker.inspect(staged);
                        final File result = staged;
                        main.post(() -> installStaged(result, WebExtensionController.INSTALLATION_METHOD_FROM_FILE, "Arquivo selecionado", warnings));
                    } catch (Exception error) {
                        if (staged != null) staged.delete();
                        main.post(() -> failed("Não foi possível ler ou validar o arquivo XPI"));
                    }
                });
            }).show();
    }

    private void download(final String address) {
        final Activity a = owner();
        if (a == null || installing) return;
        installing = true;
        final File cacheDir = a.getCacheDir();
        notifyUser("Baixando extensão…");
        worker.execute(() -> {
            File staged = null;
            HttpsURLConnection connection = null;
            try {
                URI target = ExtensionDownloadPolicy.parse(address);
                int redirects = 0;
                while (true) {
                    connection = (HttpsURLConnection) target.toURL().openConnection();
                    connection.setInstanceFollowRedirects(false);
                    connection.setConnectTimeout(15000);
                    connection.setReadTimeout(30000);
                    int status = connection.getResponseCode();
                    if (status >= 300 && status <= 399) {
                        String location = connection.getHeaderField("Location");
                        connection.disconnect(); connection = null;
                        if (++redirects > 5) throw new IOException("Redirecionamentos demais");
                        target = ExtensionDownloadPolicy.redirect(target, location);
                        continue;
                    }
                    if (status != 200 || connection.getContentLengthLong() > ExtensionPackageValidator.MAX_ARCHIVE_BYTES)
                        throw new IOException("Resposta inválida ou arquivo muito grande");
                    try (InputStream in = connection.getInputStream()) { staged = stage(in, cacheDir); }
                    break;
                }
                final String origin = "HTTPS: " + target.getHost();
                final List<String> warnings = ExtensionCompatibilityChecker.inspect(staged);
                final File result = staged;
                main.post(() -> installStaged(result, WebExtensionController.INSTALLATION_METHOD_MANAGER, origin, warnings));
            } catch (Exception error) {
                if (staged != null) staged.delete();
                main.post(() -> failed("Não foi possível baixar ou validar a extensão."));
            } finally { if (connection != null) connection.disconnect(); }
        });
    }

    private static File stage(InputStream input, File directory) throws IOException {
        File file = File.createTempFile("snav-extension-", ".xpi", directory);
        boolean success = false;
        try {
            long size = 0;
            byte[] buffer = new byte[8192];
            try (FileOutputStream output = new FileOutputStream(file)) {
                int read;
                while ((read = input.read(buffer)) != -1) {
                    size += read;
                    if (size > ExtensionPackageValidator.MAX_ARCHIVE_BYTES) throw new IOException("Arquivo muito grande");
                    output.write(buffer, 0, read);
                }
            }
            ExtensionPackageValidator.validate(file);
            success = true;
            return file;
        } finally { if (!success) file.delete(); }
    }

    private void installStaged(final File file, String method, final String origin, List<String> warnings) {
        if (owner() == null) { file.delete(); installing = false; return; }
        StringBuilder text = new StringBuilder("A instalação depende da validação do GeckoView e da sua confirmação das permissões. A análise não garante compatibilidade.");
        for (String warning : warnings) text.append("\n\n• ").append(warning);
        askPermission("Verificação de compatibilidade", text.toString(), allowed -> {
            if (!allowed || owner() == null) { file.delete(); installing = false; return; }
            doInstall(file, method, origin);
        });
    }

    private void doInstall(final File file, String method, final String origin) {
        try {
            controller.install(Uri.fromFile(file).toString(), method).accept(
                extension -> {
                    file.delete(); installing = false;
                    if (!closed) attachExtension(extension);
                    Activity a = activity.get();
                    if (a != null) a.getSharedPreferences("snav_extension_origins", Activity.MODE_PRIVATE)
                        .edit().putString(extension.id, origin).apply();
                    notifyUser("Extensão instalada");
                    if (refreshVisibleManager != null) refreshVisibleManager.run();
                },
                error -> { file.delete(); failed("Não foi possível instalar. Verifique a assinatura e a compatibilidade da extensão."); });
        } catch (RuntimeException error) {
            file.delete(); failed("Não foi possível iniciar a instalação");
        }
    }

    private void failed(String message) { installing = false; notifyUser(message); }
    private static int dp(Activity a, int value) { return Math.round(value * a.getResources().getDisplayMetrics().density); }

    private void list() {
        show();
    }

    private void details(final WebExtension extension) {
        final Activity a = owner();
        if (a == null) return;
        WebExtension.MetaData meta = extension.metaData;
        StringBuilder info = new StringBuilder();
        info.append(meta.description == null ? "Sem descrição" : meta.description);
        info.append("\n\nVersão: ").append(meta.version).append("\nID: ").append(extension.id);
        info.append("\nEstado: ").append(meta.enabled ? "Ativada" : "Desativada");
        String source = a.getSharedPreferences("snav_extension_origins", Activity.MODE_PRIVATE)
            .getString(extension.id, "Indisponível");
        info.append("\nOrigem: ").append(source);
        appendPermissions(info, "Permissões obrigatórias", meta.requiredPermissions);
        appendPermissions(info, "Sites obrigatórios", meta.requiredOrigins);
        appendPermissions(info, "Dados solicitados", meta.requiredDataCollectionPermissions);
        appendPermissions(info, "Permissões opcionais concedidas", meta.grantedOptionalPermissions);
        appendPermissions(info, "Sites opcionais concedidos", meta.grantedOptionalOrigins);
        appendPermissions(info, "Dados opcionais concedidos", meta.grantedOptionalDataCollectionPermissions);
        info.append("\n\nAlgumas APIs e ações da extensão podem não estar disponíveis no Snav.");
        final boolean hasOptions = meta.enabled && isOwnOptionsPage(meta.baseUrl, meta.optionsPageUrl);
        final String[] options = hasOptions
            ? new String[]{"Configurações da extensão", meta.enabled ? "Desativar" : "Ativar", "Verificar atualização", "Revogar permissões opcionais", "Desinstalar"}
            : new String[]{meta.enabled ? "Desativar" : "Ativar", "Verificar atualização", "Revogar permissões opcionais", "Desinstalar"};
        AlertDialog detailsDialog = SnavSnackbar.dialogBuilder(a).setTitle(name(extension)).setMessage(info.toString())
            .setPositiveButton("Ações", (dialog, which) -> SnavSnackbar.dialogBuilder(a).setTitle(name(extension))
                .setItems(options, (d, selected) -> {
                    if (hasOptions && selected == 0) { openOptionsPage(extension); return; }
                    int action = selected - (hasOptions ? 1 : 0);
                    if (action == 0) toggle(extension);
                    else if (action == 1) update(extension);
                    else if (action == 2) revoke(extension);
                    else uninstall(extension);
                }).setNegativeButton("Cancelar", null).show())
            .setNegativeButton("Voltar", (dialog, which) -> list()).create();
        detailsDialog.show();
        if (meta.icon != null) meta.icon.getBitmap(dp(a, 40)).accept(bitmap -> {
            if (bitmap != null && detailsDialog.isShowing() && owner() != null)
                detailsDialog.setIcon(new android.graphics.drawable.BitmapDrawable(a.getResources(), bitmap));
        }, error -> android.util.Log.w("SnavExtensions", "Ícone da extensão indisponível", error));
    }

    private void attachExtension(WebExtension extension) {
        if (closed || extension == null) return;
        registered.put(extension.id, extension);
        if (!extension.metaData.enabled) {
            for (GeckoSession s : knownSessions) {
                s.getWebExtensionController().setActionDelegate(extension, null);
            }
            extension.setActionDelegate(null);
            removeActions(extension.id); return;
        }
        extension.setActionDelegate(this);
        extension.setTabDelegate(new WebExtension.TabDelegate() {
            @Override public void onOpenOptionsPage(WebExtension source) { openOptionsPage(source); }
        });
        for (GeckoSession s : knownSessions) {
            s.getWebExtensionController().setActionDelegate(extension, this);
        }
    }

    private void removeActions(String id) {
        WebExtension old = registered.remove(id);
        if (old != null) {
            for (GeckoSession s : knownSessions) {
                s.getWebExtensionController().setActionDelegate(old, null);
            }
            old.setActionDelegate(null);
            old.setTabDelegate(null);
        }
        browserActions.remove(id); browserOverrides.remove(id);
        pageActions.remove(id); pageOverrides.remove(id);
    }

    @Override public void onBrowserAction(WebExtension extension, GeckoSession session, WebExtension.Action action) {
        if (!closed) (session == null ? browserActions : browserOverrides).put(extension.id, action);
    }

    @Override public void onPageAction(WebExtension extension, GeckoSession session, WebExtension.Action action) {
        if (!closed) (session == null ? pageActions : pageOverrides).put(extension.id, action);
    }

    private static WebExtension.Action resolved(WebExtension.Action base, WebExtension.Action override) {
        return override == null ? base : base == null ? override : override.withDefault(base);
    }

    void onPageChanged() {
        browserOverrides.clear(); pageOverrides.clear();
        if (popupDialog != null) popupDialog.dismiss();
    }

    static final class MenuEntry {
        final WebExtension extension;
        final String title;
        final String subtitle;
        final boolean hasAction;
        MenuEntry(WebExtension extension, String title, String subtitle, boolean hasAction) {
            this.extension = extension;
            this.title = title;
            this.subtitle = subtitle;
            this.hasAction = hasAction;
        }
    }

    private WebExtension.Action activeActionFor(String id) {
        // Private-site data must not be passed through a normal extension popup.
        if (browserSession != null && browserSession.getSettings().getUsePrivateMode()) return null;
        WebExtension.Action browser = resolved(browserActions.get(id), browserOverrides.get(id));
        if (browser != null && Boolean.TRUE.equals(browser.enabled)) return browser;
        WebExtension.Action page = resolved(pageActions.get(id), pageOverrides.get(id));
        if (page != null && Boolean.TRUE.equals(page.enabled)) return page;
        return null;
    }

    int enabledCount() {
        if (closed) return 0;
        int count = 0;
        for (WebExtension ext : registered.values()) {
            if (ext != null && ext.metaData != null && ext.metaData.enabled) count++;
        }
        return count;
    }

    List<MenuEntry> menuEntries(boolean pageAvailable) {
        List<MenuEntry> items = new ArrayList<>();
        if (closed) return items;
        for (Map.Entry<String, WebExtension> item : registered.entrySet()) {
            WebExtension ext = item.getValue();
            if (ext == null || ext.metaData == null || !ext.metaData.enabled) continue;
            WebExtension.Action action = pageAvailable ? activeActionFor(item.getKey()) : null;
            boolean actionable = action != null;
            String extName = name(ext);
            String actionTitle = actionable && action.title != null && !action.title.trim().isEmpty()
                ? action.title.trim() : null;
            String sub = actionable
                ? (actionTitle != null && !actionTitle.equalsIgnoreCase(extName) ? actionTitle : "Executar nesta página")
                : (ext.metaData.description != null && !ext.metaData.description.trim().isEmpty()
                    ? ext.metaData.description.trim() : "Gerenciar extensão");
            items.add(new MenuEntry(ext, extName, sub, actionable));
        }
        return items;
    }

    void triggerMenuEntry(WebExtension extension, boolean pageAvailable) {
        if (closed || owner() == null || extension == null) return;
        if (pageAvailable) {
            WebExtension.Action action = activeActionFor(extension.id);
            if (action != null) {
                action.click();
                return;
            }
        }
        details(extension);
    }

    void showActions() {
        Activity a = owner(); if (a == null) return;
        if (browserSession != null && browserSession.getSettings().getUsePrivateMode()) {
            notifyUser("Ações de extensões estão disponíveis somente em abas normais");
            return;
        }
        List<WebExtension.Action> actions = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (Map.Entry<String, WebExtension> entry : registered.entrySet()) {
            String id = entry.getKey();
            WebExtension.Action browser = resolved(browserActions.get(id), browserOverrides.get(id));
            WebExtension.Action page = resolved(pageActions.get(id), pageOverrides.get(id));
            if (browser != null && Boolean.TRUE.equals(browser.enabled)) {
                actions.add(browser); labels.add(name(entry.getValue()) + (browser.title == null ? "" : " · " + browser.title));
            }
            if (page != null && Boolean.TRUE.equals(page.enabled)) {
                actions.add(page); labels.add(name(entry.getValue()) + (page.title == null ? " · Página" : " · " + page.title));
            }
        }
        if (actions.isEmpty()) {
            SnavSnackbar.dialogBuilder(a).setTitle("Ações das extensões").setMessage("Nenhuma ação disponível nesta página")
                .setPositiveButton("Fechar", null).show(); return;
        }
        SnavSnackbar.dialogBuilder(a).setTitle("Ações das extensões")
            .setItems(labels.toArray(new String[0]), (d, which) -> actions.get(which).click())
            .setNegativeButton("Fechar", null).show();
    }

    @Override public GeckoResult<GeckoSession> onTogglePopup(WebExtension extension, WebExtension.Action action) {
        if (popupDialog != null && popupDialog.isShowing() && extension.id.equals(popupId)) {
            popupDialog.dismiss(); return null;
        }
        return openPopup(extension);
    }

    @Override public GeckoResult<GeckoSession> onOpenPopup(WebExtension extension, WebExtension.Action action) {
        return openPopup(extension);
    }

    static boolean isOwnOptionsPage(String baseUrl, String optionsUrl) {
        if (baseUrl == null || optionsUrl == null) return false;
        Uri base = Uri.parse(baseUrl), page = Uri.parse(optionsUrl);
        return "moz-extension".equalsIgnoreCase(base.getScheme())
            && "moz-extension".equalsIgnoreCase(page.getScheme())
            && base.getHost() != null && base.getHost().equalsIgnoreCase(page.getHost())
            && page.getUserInfo() == null && page.getPort() == -1;
    }

    private void openOptionsPage(WebExtension extension) {
        if (owner() == null || extension == null || !extension.metaData.enabled
            || !isOwnOptionsPage(extension.metaData.baseUrl, extension.metaData.optionsPageUrl)) {
            notifyUser("Configurações indisponíveis para esta extensão");
            return;
        }
        GeckoResult<GeckoSession> result = openPopup(extension);
        if (result != null) result.accept(session -> session.loadUri(extension.metaData.optionsPageUrl),
            error -> notifyUser("Não foi possível abrir as configurações da extensão"));
    }

    private GeckoResult<GeckoSession> openPopup(WebExtension extension) {
        if (browserSession != null && browserSession.getSettings().getUsePrivateMode()) {
            notifyUser("Abra as ações da extensão em uma aba normal");
            return null;
        }
        Activity a = owner();
        if (a == null) return null;
        if (popupDialog != null) popupDialog.dismiss();
        final GeckoSession popup = new GeckoSession();
        final GeckoView view = new GeckoView(a);
        view.setViewBackend(GeckoView.BACKEND_TEXTURE_VIEW);
        final com.google.android.material.bottomsheet.BottomSheetDialog sheet =
            createExtensionWindow(a, view, name(extension));
        popup.setContentDelegate(new GeckoSession.ContentDelegate() {
            @Override public void onCloseRequest(GeckoSession session) { sheet.dismiss(); }
            @Override public void onCrash(GeckoSession session) { sheet.dismiss(); notifyUser("A janela da extensão falhou"); }
        });
        final Uri base = Uri.parse(extension.metaData.baseUrl);
        popup.setNavigationDelegate(new GeckoSession.NavigationDelegate() {
            @Override public GeckoResult<AllowOrDeny> onLoadRequest(GeckoSession session, LoadRequest request) {
                if (request == null || request.uri == null) return GeckoResult.deny();
                Uri target = Uri.parse(request.uri);
                if ("about:blank".equals(request.uri)) return GeckoResult.allow();
                if ("moz-extension".equalsIgnoreCase(target.getScheme()) && target.getHost() != null
                    && target.getHost().equals(base.getHost())) return GeckoResult.allow();
                if (request.hasUserGesture && "https".equalsIgnoreCase(target.getScheme())
                    && target.getHost() != null && target.getUserInfo() == null) openPage.accept(request.uri);
                return GeckoResult.deny();
            }
        });
        final GeckoPromptController prompts = new GeckoPromptController(a, popup,
            () -> extension.metaData.baseUrl, () -> owner() != null && sheet.isShowing(), 4111, 4113);
        popupPrompts = prompts;
        popup.open(runtime);
        view.setSession(popup);
        sheet.setOnDismissListener(ignored -> {
            prompts.close();
            if (popupPrompts == prompts) popupPrompts = null;
            view.releaseSession(); popup.close();
            if (popupDialog == sheet) { popupDialog = null; popupId = null; }
        });
        popupDialog = sheet; popupId = extension.id;
        sheet.show(); popup.setActive(true);
        return GeckoResult.fromValue(popup);
    }

    /** Keep page scrolling separate from dismiss gestures and size it to the real viewport. */
    static com.google.android.material.bottomsheet.BottomSheetDialog createExtensionWindow(
            Activity a, android.view.View content, String title) {
        com.google.android.material.bottomsheet.BottomSheetDialog sheet =
            SnavSnackbar.track(new com.google.android.material.bottomsheet.BottomSheetDialog(a));
        android.widget.LinearLayout root = new android.widget.LinearLayout(a);
        root.setOrientation(android.widget.LinearLayout.VERTICAL);
        com.google.android.material.appbar.MaterialToolbar toolbar =
            new com.google.android.material.appbar.MaterialToolbar(a);
        toolbar.setTitle(title);
        toolbar.setNavigationIcon(R.drawable.ms_close);
        toolbar.setNavigationIconTint(com.google.android.material.color.MaterialColors.getColor(a,
            com.google.android.material.R.attr.colorOnSurface, a.getColor(R.color.snav_on_surface)));
        toolbar.setNavigationContentDescription("Fechar janela da extensão");
        toolbar.setNavigationOnClickListener(v -> sheet.dismiss());
        root.addView(toolbar, new android.widget.LinearLayout.LayoutParams(-1, dp(a, 56)));
        root.addView(content, new android.widget.LinearLayout.LayoutParams(-1, 0, 1f));
        sheet.setContentView(root, new ViewGroup.LayoutParams(-1, -1));
        sheet.setCanceledOnTouchOutside(false);
        sheet.getBehavior().setDraggable(false);
        sheet.getBehavior().setSkipCollapsed(true);
        if (sheet.getWindow() != null) sheet.getWindow().setSoftInputMode(
            android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        android.view.View surface = sheet.findViewById(com.google.android.material.R.id.design_bottom_sheet);
        if (surface != null) {
            ViewGroup.LayoutParams params = surface.getLayoutParams();
            params.height = ViewGroup.LayoutParams.MATCH_PARENT;
            surface.setLayoutParams(params);
        }
        // Configure before the first layout instead of animating from a collapsed, clipped viewport.
        sheet.getBehavior().setState(com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED);
        return sheet;
    }

    private void toggle(WebExtension extension) {
        GeckoResult<WebExtension> result = extension.metaData.enabled
            ? controller.disable(extension, WebExtensionController.EnableSource.USER)
            : controller.enable(extension, WebExtensionController.EnableSource.USER);
        result.accept(updated -> { attachExtension(updated); notifyUser(updated.metaData.enabled ? "Extensão ativada" : "Extensão desativada"); list(); },
            error -> notifyUser("Não foi possível alterar o estado da extensão"));
    }

    private void update(WebExtension extension) {
        Activity a = owner();
        if (a == null) return;
        SnavSnackbar.dialogBuilder(a).setTitle("Verificar atualização?")
            .setMessage("O GeckoView baixará e instalará uma atualização disponível. Novas permissões serão solicitadas.")
            .setNegativeButton("Cancelar", null).setPositiveButton("Verificar", (d, w) -> {
                notifyUser("Verificando atualização…");
                controller.update(extension).accept(updated -> {
                    if (updated != null && !closed) attachExtension(updated);
                    notifyUser(updated == null ? "Nenhuma atualização disponível" : "Extensão atualizada");
                    if (refreshVisibleManager != null) refreshVisibleManager.run();
                }, error -> notifyUser("Não foi possível atualizar a extensão"));
            }).show();
    }

    private void uninstall(WebExtension extension) {
        Activity a = owner();
        if (a == null) return;
        SnavSnackbar.dialogBuilder(a).setTitle("Desinstalar " + name(extension) + "?")
            .setMessage("Os dados da extensão serão removidos.")
            .setNegativeButton("Cancelar", null).setPositiveButton("Desinstalar", (d, w) ->
                controller.uninstall(extension).accept(ignored -> {
                    Activity current = activity.get();
                    if (current != null) current.getSharedPreferences("snav_extension_origins", Activity.MODE_PRIVATE)
                        .edit().remove(extension.id).apply();
                    removeActions(extension.id);
                    notifyUser("Extensão desinstalada"); list();
                },
                    error -> notifyUser("Não foi possível desinstalar a extensão"))).show();
    }

    private void revoke(WebExtension extension) {
        Activity a = owner();
        if (a == null) return;
        WebExtension.MetaData meta = extension.metaData;
        if (meta.grantedOptionalPermissions.length == 0 && meta.grantedOptionalOrigins.length == 0
                && meta.grantedOptionalDataCollectionPermissions.length == 0) {
            notifyUser("Nenhuma permissão opcional concedida"); return;
        }
        SnavSnackbar.dialogBuilder(a).setTitle("Revogar permissões opcionais?")
            .setMessage("Permissões obrigatórias não podem ser revogadas separadamente. A extensão pode deixar de funcionar.")
            .setNegativeButton("Cancelar", null).setPositiveButton("Revogar", (d, w) ->
                controller.removeOptionalPermissions(extension.id, meta.grantedOptionalPermissions,
                    meta.grantedOptionalOrigins, meta.grantedOptionalDataCollectionPermissions).accept(
                    updated -> { notifyUser("Permissões opcionais revogadas"); details(updated); },
                    error -> notifyUser("Não foi possível revogar as permissões"))).show();
    }

    private static String name(WebExtension ext) {
        return ext.metaData.name == null || ext.metaData.name.trim().isEmpty() ? ext.id : ext.metaData.name;
    }

    private static void appendPermissions(StringBuilder text, String heading, String[] values) {
        text.append("\n\n").append(heading).append(":");
        if (values == null || values.length == 0) text.append(" nenhuma");
        else for (String value : values) text.append("\n• ").append(value);
    }

    private String promptText(WebExtension ext, String[] permissions, String[] origins, String[] data) {
        StringBuilder text = new StringBuilder(name(ext));
        appendPermissions(text, "Permissões", permissions);
        appendPermissions(text, "Acesso a sites", origins);
        appendPermissions(text, "Coleta de dados", data);
        text.append("\n\nConceda apenas se você confiar nesta extensão.");
        return text.toString();
    }

    @Override public GeckoResult<WebExtension.PermissionPromptResponse> onInstallPromptRequest(
            WebExtension ext, String[] permissions, String[] origins, String[] data) {
        final GeckoResult<WebExtension.PermissionPromptResponse> result = new GeckoResult<>();
        askPermission("Instalar extensão?", promptText(ext, permissions, origins, data), allowed ->
            result.complete(new WebExtension.PermissionPromptResponse(allowed, false, allowed)));
        return result;
    }

    @Override public GeckoResult<AllowOrDeny> onUpdatePrompt(WebExtension ext, String[] permissions,
            String[] origins, String[] data) {
        return allowPrompt("Permissões para atualização", promptText(ext, permissions, origins, data));
    }

    @Override public GeckoResult<AllowOrDeny> onOptionalPrompt(WebExtension ext, String[] permissions,
            String[] origins, String[] data) {
        return allowPrompt("Permissões adicionais", promptText(ext, permissions, origins, data));
    }

    private GeckoResult<AllowOrDeny> allowPrompt(String title, String text) {
        GeckoResult<AllowOrDeny> result = new GeckoResult<>();
        askPermission(title, text, allowed -> result.complete(allowed ? AllowOrDeny.ALLOW : AllowOrDeny.DENY));
        return result;
    }

    private interface Decision { void resolve(boolean allowed); }

    private void askPermission(String title, String text, Decision decision) {
        Activity a = owner();
        if (a == null) { decision.resolve(false); return; }
        final boolean[] finished = {false};
        final AlertDialog[] dialog = new AlertDialog[1];
        Runnable deny = () -> {
            if (finished[0]) return;
            finished[0] = true;
            decision.resolve(false);
            if (dialog[0] != null) dialog[0].dismiss();
        };
        pendingDenials.add(deny);
        dialog[0] = SnavSnackbar.dialogBuilder(a).setTitle(title).setMessage(text)
            .setNegativeButton("Recusar", (d, w) -> deny.run())
            .setPositiveButton("Permitir", (d, w) -> {
                if (!finished[0]) { finished[0] = true; decision.resolve(true); }
            }).setOnCancelListener(d -> deny.run()).setOnDismissListener(d -> {
                if (!finished[0]) deny.run();
                pendingDenials.remove(deny);
            }).create();
        dialog[0].show();
    }

    private void denyPending() {
        for (Runnable denial : new ArrayList<>(pendingDenials)) denial.run();
        pendingDenials.clear();
    }
}
