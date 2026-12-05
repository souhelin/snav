package io.github.souhelin.snav;

import android.app.Activity;
import android.content.SharedPreferences;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import androidx.coordinatorlayout.widget.CoordinatorLayout;
import com.google.android.material.behavior.SwipeDismissBehavior;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textview.MaterialTextView;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.mozilla.geckoview.GeckoSession;
import org.mozilla.geckoview.TranslationsController;

/** In-app MD3 offer, not an Android notification or a remote translation service. Main thread only. */
final class TranslationOfferController {
    interface Backend {
        void languages(Consumer<TranslationsController.RuntimeTranslation.TranslationSupport> success, Runnable failure);
        void translate(GeckoSession session, String from, String to, java.util.function.BooleanSupplier valid, Runnable success, Runnable failure);
    }
    private static final String DISMISSED_SITES = "translation_offer_dismissed_sites";
    private final Activity activity;
    private final CoordinatorLayout host;
    private final SharedPreferences preferences;
    private final Supplier<Locale> locale;
    private final Backend backend;
    private final Map<GeckoSession, Page> pages = new IdentityHashMap<>();
    private TranslationsController.RuntimeTranslation.TranslationSupport support;
    private boolean loadingSupport, supportFailed;
    private volatile boolean foreground, closed;
    private volatile GeckoSession activeSession;
    private volatile String activeUri;
    private Page displayed;

    private static final class Page {
        final GeckoSession session;
        final String uri;
        TranslationsController.SessionTranslation.TranslationState state;
        boolean offered, dismissed;
        volatile boolean invalidated;
        Page(GeckoSession session, String uri) { this.session = session; this.uri = documentUri(uri); }
    }

    TranslationOfferController(Activity activity, CoordinatorLayout host, SharedPreferences preferences,
            Supplier<Locale> locale, Backend backend) {
        this.activity = activity; this.host = host; this.preferences = preferences;
        this.locale = locale; this.backend = backend;
    }

    void navigationStarted(GeckoSession session, String uri) {
        Page previous = pages.put(session, new Page(session, uri));
        if (previous != null) previous.invalidated = true;
        supportFailed = false;
        if (session == activeSession) hide();
    }

    void stateChanged(GeckoSession session, String uri,
            TranslationsController.SessionTranslation.TranslationState state) {
        Page page = page(session, uri);
        page.state = state;
        refresh();
    }

    void offered(GeckoSession session, String uri) {
        page(session, uri).offered = true;
        refresh();
    }

    private Page page(GeckoSession session, String uri) {
        Page page = pages.get(session);
        if (page == null || !page.uri.equals(documentUri(uri))) {
            if (page != null) page.invalidated = true;
            page = new Page(session, uri);
            pages.put(session, page);
        }
        return page;
    }

    void sync(GeckoSession session, String uri, boolean foreground) {
        activeSession = session; activeUri = documentUri(uri); this.foreground = foreground;
        refresh();
    }

    void detach(GeckoSession session) {
        Page previous = pages.remove(session);
        if (previous != null) previous.invalidated = true;
        if (session == activeSession) hide();
    }

    static String language(String tag) {
        if (tag == null) return "";
        String code = Locale.forLanguageTag(tag.replace('_', '-')).getLanguage();
        return "und".equals(code) || "zxx".equals(code) || "mul".equals(code) ? "" : code;
    }

    private static String documentUri(String uri) {
        return uri == null ? "" : Uri.parse(uri).buildUpon().fragment(null).build().toString();
    }

    static String siteKey(String uri) {
        if (uri == null) return null;
        Uri site = Uri.parse(uri);
        if (!"https".equalsIgnoreCase(site.getScheme()) || site.getHost() == null || site.getUserInfo() != null) return null;
        String origin = "https://" + site.getHost().toLowerCase(Locale.ROOT) + ":" + (site.getPort() == -1 ? 443 : site.getPort());
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(origin.getBytes(StandardCharsets.UTF_8));
            StringBuilder key = new StringBuilder();
            for (byte value : digest) key.append(String.format(Locale.ROOT, "%02x", value & 0xff));
            return key.toString();
        } catch (java.security.NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }

    private boolean current(Page page) {
        return !closed && foreground && page != null && page.session == activeSession
            && page == pages.get(activeSession) && page.uri.equals(activeUri)
            && !activity.isFinishing() && !activity.isDestroyed();
    }

    private void refresh() {
        Page page = pages.get(activeSession);
        String user = language(locale.get().toLanguageTag());
        TranslationsController.SessionTranslation.TranslationState state = page == null ? null : page.state;
        String source = state == null || state.detectedLanguages == null ? "" : language(state.detectedLanguages.docLangTag);
        String key = page == null ? null : siteKey(page.uri);
        if (!current(page) || !page.offered || page.dismissed || key == null || source.isEmpty()
            || user.isEmpty() || user.equals(source) || state.error != null
            || state.requestedTranslationPair != null || Boolean.TRUE.equals(state.hasVisibleChange)
            || !Boolean.TRUE.equals(state.detectedLanguages.isDocLangTagSupported)
            || preferences.getStringSet(DISMISSED_SITES, java.util.Collections.emptySet()).contains(key)) {
            hide(); return;
        }
        if (support == null) {
            hide();
            if (!loadingSupport && !supportFailed) {
                loadingSupport = true;
                backend.languages(languages -> {
                    if (closed) return;
                    loadingSupport = false; support = languages; supportFailed = languages == null;
                    refresh();
                }, () -> { if (!closed) { loadingSupport = false; supportFailed = true; hide(); } });
            }
            return;
        }
        String from = supported(support.fromLanguages, source), to = supported(support.toLanguages, user);
        if (from == null || to == null || language(from).equals(language(to))) { hide(); return; }
        if (displayed == page && host.getVisibility() == View.VISIBLE
                && (from + ">" + to).equals(host.getTag())) return;
        render(page, from, to);
    }

    static String supported(List<TranslationsController.Language> languages, String requested) {
        if (languages == null) return null;
        for (TranslationsController.Language candidate : languages)
            if (candidate.code.equalsIgnoreCase(requested)) return candidate.code;
        for (TranslationsController.Language candidate : languages)
            if (language(candidate.code).equals(language(requested))) return candidate.code;
        return null;
    }

    private int dp(int value) { return Math.round(value * activity.getResources().getDisplayMetrics().density); }

    private void render(Page page, String from, String to) {
        host.removeAllViews();
        MaterialCardView card = new MaterialCardView(activity);
        card.setTag("translation_offer_card");
        card.setClickable(true);
        // The component/theme supplies shape, elevation and colors; no imitation of another browser.
        LinearLayout contents = new LinearLayout(activity);
        contents.setOrientation(LinearLayout.VERTICAL);
        contents.setPadding(dp(16), dp(12), dp(16), dp(8));
        LinearLayout headline = new LinearLayout(activity);
        headline.setGravity(Gravity.CENTER_VERTICAL);
        ImageView icon = new ImageView(activity);
        icon.setImageResource(R.drawable.ms_translate);
        icon.setImageTintList(android.content.res.ColorStateList.valueOf(com.google.android.material.color.MaterialColors.getColor(
            activity, com.google.android.material.R.attr.colorOnSurface, 0)));
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        headline.addView(icon, new LinearLayout.LayoutParams(dp(24), dp(24)));
        MaterialTextView title = new MaterialTextView(activity);
        title.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_TitleMedium);
        String targetName = Locale.forLanguageTag(to).getDisplayLanguage(locale.get());
        title.setText("Traduzir esta página para " + targetName + "?");
        title.setPaddingRelative(dp(12), 0, 0, 0);
        headline.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        contents.addView(headline);
        MaterialTextView supporting = new MaterialTextView(activity);
        supporting.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodySmall);
        supporting.setText("Os idiomas podem ser baixados ao traduzir. Deslize para não oferecer neste site.");
        supporting.setPadding(0, dp(8), 0, dp(4));
        contents.addView(supporting);
        LinearLayout actions = new LinearLayout(activity);
        actions.setGravity(Gravity.END);
        MaterialButton cancel = new MaterialButton(new androidx.appcompat.view.ContextThemeWrapper(activity, R.style.SnavTextButtonTheme));
        cancel.setText("Cancelar"); cancel.setTag("translation_offer_cancel");
        cancel.setOnClickListener(v -> { if (current(page)) { page.dismissed = true; hide(); } });
        actions.addView(cancel);
        MaterialButton translate = new MaterialButton(activity);
        translate.setText("Traduzir"); translate.setTag("translation_offer_translate");
        translate.setOnClickListener(v -> {
            if (!current(page) || page.dismissed) return;
            page.dismissed = true;
            hide();
            SnavSnackbar.show(activity, "Preparando tradução…", com.google.android.material.snackbar.Snackbar.LENGTH_SHORT);
            backend.translate(page.session, from, to,
                () -> !closed && foreground && !page.invalidated && activeSession == page.session && page.uri.equals(activeUri),
                () -> { if (current(page)) SnavSnackbar.show(activity, "Tradução iniciada", com.google.android.material.snackbar.Snackbar.LENGTH_SHORT); },
                () -> { if (current(page)) SnavSnackbar.show(activity, "Não foi possível traduzir. Tente a opção no menu.", com.google.android.material.snackbar.Snackbar.LENGTH_LONG); });
        });
        actions.addView(translate);
        contents.addView(actions);
        card.addView(contents);
        CoordinatorLayout.LayoutParams params = new CoordinatorLayout.LayoutParams(-1, -2);
        params.setMargins(dp(12), dp(8), dp(12), dp(8));
        SwipeDismissBehavior<MaterialCardView> swipe = new SwipeDismissBehavior<>();
        swipe.setSwipeDirection(SwipeDismissBehavior.SWIPE_DIRECTION_ANY);
        swipe.setListener(new SwipeDismissBehavior.OnDismissListener() {
            @Override public void onDismiss(View view) {
                if (!current(page)) return;
                String key = siteKey(page.uri);
                if (key == null) return;
                Set<String> sites = new LinkedHashSet<>(preferences.getStringSet(DISMISSED_SITES, java.util.Collections.emptySet()));
                sites.add(key);
                while (sites.size() > 256) sites.remove(sites.iterator().next());
                preferences.edit().putStringSet(DISMISSED_SITES, sites).apply();
                page.dismissed = true;
                hide();
                SnavSnackbar.show(activity, "Tradução não será oferecida neste site", com.google.android.material.snackbar.Snackbar.LENGTH_LONG,
                    "Desfazer", () -> {
                        Set<String> saved = new LinkedHashSet<>(preferences.getStringSet(DISMISSED_SITES, java.util.Collections.emptySet()));
                        saved.remove(key);
                        preferences.edit().putStringSet(DISMISSED_SITES, saved).apply();
                        if (current(page)) { page.dismissed = false; refresh(); }
                    });
            }
            @Override public void onDragStateChanged(int state) {}
        });
        params.setBehavior(swipe);
        host.addView(card, params);
        host.setTag(from + ">" + to);
        displayed = page;
        host.setVisibility(View.VISIBLE);
        androidx.core.view.ViewCompat.setAccessibilityLiveRegion(card, View.ACCESSIBILITY_LIVE_REGION_POLITE);
    }

    private void hide() {
        host.setVisibility(View.GONE);
        displayed = null;
    }

    void close() { closed = true; pages.clear(); hide(); host.removeAllViews(); }
}
