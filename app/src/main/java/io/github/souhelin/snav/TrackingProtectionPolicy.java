package io.github.souhelin.snav;

import android.content.SharedPreferences;
import org.mozilla.geckoview.ContentBlocking;
import org.mozilla.geckoview.GeckoRuntimeSettings;

/** App preferences mapped exclusively to public GeckoView 161 APIs. No custom filter lists. */
final class TrackingProtectionPolicy {
    static final String MODE = "etp_mode";
    static final String NORMAL = "normal", STRICT = "strict", CUSTOM = "custom";
    static final String GPC = "etp_gpc", STATS = "etp_statistics";
    static final String FIX_MAJOR = "etp_fix_major", FIX_ADDITIONAL = "etp_fix_additional";
    static final String[] KEYS = {"ad", "analytics", "social", "content", "crypto", "fingerprint", "email", "bounce", "isolate", "query"};
    static final String[] LABELS = {"Rastreadores de anúncios", "Rastreadores analíticos", "Rastreadores sociais", "Rastreadores de conteúdo", "Criptomineradores", "Fingerprinting", "Rastreadores de e-mail", "Rastreamento por redirecionamento", "Isolamento de cookies entre sites", "Remoção de parâmetros de rastreamento"};
    static final String[] SUMMARIES = {
        "Bloquear rastreadores de publicidade conhecidos; não é um bloqueador de todos os anúncios.",
        "Bloquear rastreadores de medição conhecidos pelas listas do Gecko.",
        "Usar as listas de rastreadores sociais e a proteção social nativa.",
        "Bloquear conteúdo rastreador incorporado. Pode impedir vídeos e outros recursos.",
        "Bloquear recursos de mineração conhecidos.",
        "Bloquear rastreadores conhecidos e ativar mitigação nativa de identificação do navegador; não elimina toda identificação.",
        "Bloquear rastreadores de e-mail conhecidos, conforme classificação do Gecko.",
        "Permitir que o Gecko remova dados de rastreadores intermediários após seu período de observação; não bloqueia todo redirecionamento.",
        "Separar cookies de terceiros por site. Desativado: ainda rejeita cookies de rastreadores conhecidos.",
        "Usar as listas nativas do Gecko para remover parâmetros reconhecidos; não modifica arbitrariamente todos os parâmetros da URL."
    };
    private static final boolean[] DEFAULTS = {true, true, true, false, true, true, false, false, true, true};
    final String mode;
    final int antiTracking, level, category, cookieBehavior, bounceMode;
    final boolean fingerprinting, baselineFingerprinting, social, email, query, gpc, statistics, fixMajor, fixAdditional;

    static String key(String name) { return "etp_custom_" + name; }

    /** Preserve an explicitly disabled legacy tracker switch as a custom policy, not a hidden master. */
    static void migrate(SharedPreferences prefs) {
        if (prefs.contains(MODE)) return;
        SharedPreferences.Editor edit = prefs.edit().putString(MODE, NORMAL);
        if (!prefs.getBoolean("tracker_blocking", true)) {
            edit.putString(MODE, CUSTOM);
            for (int i = 0; i < 8; i++) edit.putBoolean(key(KEYS[i]), false);
        }
        edit.apply();
    }

    static String mode(SharedPreferences prefs) {
        String value = prefs.getString(MODE, NORMAL);
        return STRICT.equals(value) || CUSTOM.equals(value) ? value : NORMAL;
    }
    static String label(SharedPreferences prefs) {
        String mode = mode(prefs);
        return STRICT.equals(mode) ? "Rigoroso" : CUSTOM.equals(mode) ? "Personalizado" : "Normal";
    }
    static boolean custom(SharedPreferences prefs, int index) { return prefs.getBoolean(key(KEYS[index]), DEFAULTS[index]); }

    TrackingProtectionPolicy(SharedPreferences prefs) {
        mode = mode(prefs);
        boolean strict = STRICT.equals(mode), custom = CUSTOM.equals(mode);
        int mask = 0;
        int[] flags = {ContentBlocking.AntiTracking.AD, ContentBlocking.AntiTracking.ANALYTIC,
            ContentBlocking.AntiTracking.SOCIAL | ContentBlocking.AntiTracking.STP,
            ContentBlocking.AntiTracking.CONTENT, ContentBlocking.AntiTracking.CRYPTOMINING,
            ContentBlocking.AntiTracking.FINGERPRINTING, ContentBlocking.AntiTracking.EMAIL};
        if (custom) {
            for (int i = 0; i < flags.length; i++) if (custom(prefs, i)) mask |= flags[i];
            // The built-in test category is not a protection category presented as a user control.
            if (custom(prefs, 0) || custom(prefs, 1) || custom(prefs, 2)) mask |= ContentBlocking.AntiTracking.TEST;
        } else {
            mask = (strict ? ContentBlocking.AntiTracking.STRICT : ContentBlocking.AntiTracking.DEFAULT
                | ContentBlocking.AntiTracking.CRYPTOMINING | ContentBlocking.AntiTracking.FINGERPRINTING)
                | ContentBlocking.AntiTracking.STP;
        }
        antiTracking = mask;
        level = strict ? ContentBlocking.EtpLevel.STRICT : ContentBlocking.EtpLevel.DEFAULT;
        category = custom ? ContentBlocking.EtpCategory.CUSTOM : strict ? ContentBlocking.EtpCategory.STRICT : ContentBlocking.EtpCategory.STANDARD;
        cookieBehavior = !custom || custom(prefs, 8)
            ? ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS : ContentBlocking.CookieBehavior.ACCEPT_NON_TRACKERS;
        bounceMode = strict || custom && custom(prefs, 7)
            ? ContentBlocking.BounceTrackingProtectionMode.BOUNCE_TRACKING_PROTECTION_MODE_ENABLED
            : ContentBlocking.BounceTrackingProtectionMode.BOUNCE_TRACKING_PROTECTION_MODE_DISABLED;
        baselineFingerprinting = !custom || custom(prefs, 5);
        fingerprinting = strict || custom && custom(prefs, 5);
        social = !custom || custom(prefs, 2);
        email = strict || custom && custom(prefs, 6);
        query = !custom || custom(prefs, 9);
        gpc = prefs.getBoolean(GPC, false);
        statistics = prefs.getBoolean(STATS, true);
        fixMajor = prefs.getBoolean(FIX_MAJOR, true);
        fixAdditional = prefs.getBoolean(FIX_ADDITIONAL, !strict);
    }

    ContentBlocking.Settings initialSettings() {
        return new ContentBlocking.Settings.Builder()
            .antiTracking(antiTracking).enhancedTrackingProtectionLevel(level).enhancedTrackingProtectionCategory(category)
            .cookieBehavior(cookieBehavior).cookieBehaviorPrivateMode(cookieBehavior)
            .strictSocialTrackingProtection(social).emailTrackerBlockingPrivateMode(email)
            .bounceTrackingProtectionMode(bounceMode).cookiePurging(true)
            .queryParameterStrippingEnabled(query).queryParameterStrippingPrivateBrowsingEnabled(query)
            .allowListBaselineTrackingProtection(fixMajor).allowListConvenienceTrackingProtection(fixAdditional)
            .contentBlockingDatabase(statistics).safeBrowsing(ContentBlocking.SafeBrowsing.DEFAULT).build();
    }

    void apply(GeckoRuntimeSettings settings) {
        ContentBlocking.Settings cb = settings.getContentBlocking();
        cb.setAntiTracking(antiTracking).setEnhancedTrackingProtectionLevel(level).setEnhancedTrackingProtectionCategory(category)
            .setCookieBehavior(cookieBehavior).setCookieBehaviorPrivateMode(cookieBehavior)
            .setStrictSocialTrackingProtection(social).setEmailTrackerBlockingPrivateBrowsing(email)
            .setBounceTrackingProtectionMode(bounceMode).setCookiePurging(true)
            .setQueryParameterStrippingEnabled(query).setQueryParameterStrippingPrivateBrowsingEnabled(query)
            .setAllowListBaselineTrackingProtection(fixMajor).setAllowListConvenienceTrackingProtection(fixAdditional)
            .setContentBlockingDatabaseStatus(statistics);
        settings.setGlobalPrivacyControl(gpc);
        settings.setBaselineFingerprintingProtection(baselineFingerprinting);
        settings.setFingerprintingProtection(fingerprinting);
        settings.setFingerprintingProtectionPrivateBrowsing(baselineFingerprinting);
        // Safe Browsing and HTTPS/certificate checks are not weakened.
        // Compatibility exceptions use only the native Mozilla lists.
    }
}
