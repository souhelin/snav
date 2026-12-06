package io.github.souhelin.snav;

import static org.junit.Assert.*;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.material.materialswitch.MaterialSwitch;
import java.util.HashMap;
import java.util.Map;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mozilla.geckoview.ContentBlocking;
import org.mozilla.geckoview.GeckoRuntimeSettings;
import org.mozilla.geckoview.GeckoSession;

/** Checks the actual attached Gecko settings, not UI labels as evidence of protection. */
@RunWith(AndroidJUnit4.class)
public class TrackingProtectionTest {
    private SharedPreferences prefs;
    private final Map<String, Object> saved = new HashMap<>();
    private static boolean owned(String key) { return key.startsWith("etp_") || key.equals("tracker_blocking"); }
    @Before public void before() {
        prefs = InstrumentationRegistry.getInstrumentation().getTargetContext().getSharedPreferences("Dados", Context.MODE_PRIVATE);
        SharedPreferences.Editor edit = prefs.edit();
        for (Map.Entry<String, ?> entry : prefs.getAll().entrySet()) if (owned(entry.getKey())) {
            saved.put(entry.getKey(), entry.getValue()); edit.remove(entry.getKey());
        }
        edit.commit();
    }
    @After public void after() {
        SharedPreferences.Editor edit = prefs.edit();
        for (String key : prefs.getAll().keySet()) if (owned(key)) edit.remove(key);
        for (Map.Entry<String, Object> entry : saved.entrySet()) {
            if (entry.getValue() instanceof Boolean) edit.putBoolean(entry.getKey(), (Boolean) entry.getValue());
            else if (entry.getValue() instanceof String) edit.putString(entry.getKey(), (String) entry.getValue());
        }
        edit.commit();
        // Restore the shared runtime as well as the preference file for later test classes.
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            try { new TrackingProtectionPolicy(prefs).apply(GeckoEngineController.getRuntime().getSettings()); }
            catch (IllegalStateException ignored) { /* Runtime not created in migration-only test. */ }
        });
    }
    static GeckoEngineController engine(MainActivity activity) { return PrivateBrowsingTest.engine(activity); }

    @Test public void migrationPreservesExplicitLegacyOptOutWithoutASecondMasterSwitch() {
        prefs.edit().putBoolean("tracker_blocking", false).commit();
        TrackingProtectionPolicy.migrate(prefs);
        TrackingProtectionPolicy policy = new TrackingProtectionPolicy(prefs);
        assertEquals(TrackingProtectionPolicy.CUSTOM, policy.mode);
        assertEquals(ContentBlocking.AntiTracking.NONE, policy.antiTracking);
        assertEquals(ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS, policy.cookieBehavior);
        prefs.edit().putString(TrackingProtectionPolicy.MODE, TrackingProtectionPolicy.STRICT).commit();
        TrackingProtectionPolicy.migrate(prefs);
        assertEquals(TrackingProtectionPolicy.STRICT, TrackingProtectionPolicy.mode(prefs));
    }

    @Test public void everyModeAppliesNativeSettingsAndAllTabsKeepTheirPrivateIdentity() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                GeckoEngineController engine = engine(activity);
                GeckoSession normal = engine.getSession(), background = engine.createTabSession(false), privateTab = engine.createTabSession(true);
                try {
                    String context = privateTab.getSettings().getContextId();
                    for (String mode : new String[]{TrackingProtectionPolicy.NORMAL, TrackingProtectionPolicy.STRICT, TrackingProtectionPolicy.CUSTOM}) {
                        prefs.edit().putString(TrackingProtectionPolicy.MODE, mode).commit();
                        engine.applyTrackingProtection();
                        TrackingProtectionPolicy expected = new TrackingProtectionPolicy(prefs);
                        GeckoRuntimeSettings runtime = GeckoEngineController.getRuntime().getSettings();
                        ContentBlocking.Settings cb = runtime.getContentBlocking();
                        assertEquals(expected.antiTracking, cb.getAntiTrackingCategories());
                        assertEquals(expected.level, cb.getEnhancedTrackingProtectionLevel());
                        assertEquals(expected.category, cb.getEnhancedTrackingProtectionCategory());
                        assertEquals(expected.cookieBehavior, cb.getCookieBehavior());
                        assertEquals(expected.cookieBehavior, cb.getCookieBehaviorPrivateMode());
                        assertEquals(expected.bounceMode, cb.getBounceTrackingProtectionMode());
                        assertEquals(expected.fingerprinting, runtime.getFingerprintingProtection());
                        assertEquals(expected.baselineFingerprinting, runtime.getBaselineFingerprintingProtection());
                        assertEquals(expected.fixMajor, cb.getAllowListBaselineTrackingProtection());
                        assertEquals(expected.fixAdditional, cb.getAllowListConvenienceTrackingProtection());
                        assertTrue(cb.getCookiePurging());
                        assertEquals(ContentBlocking.SafeBrowsing.DEFAULT, cb.getSafeBrowsingCategories());
                        for (GeckoSession tab : new GeckoSession[]{normal, background, privateTab}) assertTrue(tab.getSettings().getUseTrackingProtection());
                        assertTrue(privateTab.getSettings().getUsePrivateMode());
                        assertEquals(context, privateTab.getSettings().getContextId());
                        assertFalse(normal.getSettings().getUsePrivateMode());
                    }
                    prefs.edit().putString(TrackingProtectionPolicy.MODE, TrackingProtectionPolicy.CUSTOM)
                        .putBoolean(TrackingProtectionPolicy.key("isolate"), false).putBoolean(TrackingProtectionPolicy.key("query"), false)
                        .putBoolean(TrackingProtectionPolicy.key("bounce"), true).putBoolean(TrackingProtectionPolicy.GPC, true).commit();
                    engine.applyTrackingProtection();
                    ContentBlocking.Settings cb = GeckoEngineController.getRuntime().getSettings().getContentBlocking();
                    assertEquals(ContentBlocking.CookieBehavior.ACCEPT_NON_TRACKERS, cb.getCookieBehavior());
                    assertFalse(cb.getQueryParameterStrippingEnabled()); assertFalse(cb.getQueryParameterStrippingPrivateBrowsingEnabled());
                    assertTrue(GeckoEngineController.getRuntime().getSettings().getGlobalPrivacyControl());
                    // A caller cannot fabricate or reuse an unrelated permission to add an exception.
                    try { engine.setTrackingException(normal, null, true); fail("Accepted a fabricated exception"); }
                    catch (IllegalStateException expected) { }
                } finally { engine.closeTabSession(background); engine.closeTabSession(privateTab); }
            });
        }
    }

    @Test public void eachCustomCategoryChangesItsActualNativeFlag() {
        int[] flags = {ContentBlocking.AntiTracking.AD, ContentBlocking.AntiTracking.ANALYTIC,
            ContentBlocking.AntiTracking.SOCIAL | ContentBlocking.AntiTracking.STP, ContentBlocking.AntiTracking.CONTENT,
            ContentBlocking.AntiTracking.CRYPTOMINING, ContentBlocking.AntiTracking.FINGERPRINTING, ContentBlocking.AntiTracking.EMAIL};
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                prefs.edit().putString(TrackingProtectionPolicy.MODE, TrackingProtectionPolicy.CUSTOM).commit();
                for (int i = 0; i < TrackingProtectionPolicy.KEYS.length; i++) {
                    for (boolean enabled : new boolean[]{false, true}) {
                        prefs.edit().putBoolean(TrackingProtectionPolicy.key(TrackingProtectionPolicy.KEYS[i]), enabled).commit();
                        engine(activity).applyTrackingProtection();
                        ContentBlocking.Settings cb = GeckoEngineController.getRuntime().getSettings().getContentBlocking();
                        if (i < flags.length) assertEquals(enabled ? flags[i] : 0, cb.getAntiTrackingCategories() & flags[i]);
                        if (i == 2) assertEquals(enabled, cb.getStrictSocialTrackingProtection());
                        if (i == 5) assertEquals(enabled, GeckoEngineController.getRuntime().getSettings().getFingerprintingProtection());
                        if (i == 6) assertEquals(enabled, cb.getEmailTrackerBlockingPrivateBrowsingEnabled());
                        if (i == 7) assertEquals(enabled ? ContentBlocking.BounceTrackingProtectionMode.BOUNCE_TRACKING_PROTECTION_MODE_ENABLED
                            : ContentBlocking.BounceTrackingProtectionMode.BOUNCE_TRACKING_PROTECTION_MODE_DISABLED, cb.getBounceTrackingProtectionMode());
                        if (i == 8) assertEquals(enabled ? ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS
                            : ContentBlocking.CookieBehavior.ACCEPT_NON_TRACKERS, cb.getCookieBehavior());
                        if (i == 9) { assertEquals(enabled, cb.getQueryParameterStrippingEnabled()); assertEquals(enabled, cb.getQueryParameterStrippingPrivateBrowsingEnabled()); }
                    }
                }
            });
        }
    }

    @Test public void customControlsAreRealAndPreferencesReapplyAfterActivityRecreation() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                prefs.edit().putString(TrackingProtectionPolicy.MODE, TrackingProtectionPolicy.CUSTOM).commit();
                PrivateBrowsingTest.invoke(activity, "showTrackingProtectionSettings", new Class<?>[0]);
                View root = activity.findViewById(R.id.snav_snackbar_host);
                MaterialSwitch toggle = root.findViewWithTag(TrackingProtectionPolicy.key("query"));
                assertNotNull(toggle); toggle.setChecked(false);
                MaterialSwitch gpc = root.findViewWithTag(TrackingProtectionPolicy.GPC);
                assertNotNull(gpc); gpc.setChecked(true);
                assertFalse(GeckoEngineController.getRuntime().getSettings().getContentBlocking().getQueryParameterStrippingEnabled());
                assertTrue(GeckoEngineController.getRuntime().getSettings().getGlobalPrivacyControl());
            });
            scenario.recreate();
            scenario.onActivity(activity -> {
                assertEquals(TrackingProtectionPolicy.CUSTOM, TrackingProtectionPolicy.mode(prefs));
                assertFalse(GeckoEngineController.getRuntime().getSettings().getContentBlocking().getQueryParameterStrippingEnabled());
                assertTrue(GeckoEngineController.getRuntime().getSettings().getGlobalPrivacyControl());
                PrivateBrowsingTest.invoke(activity, "showTrackingProtectionSettings", new Class<?>[0]);
                assertNotNull(findText(activity.findViewById(R.id.snav_snackbar_host), "Proteção aprimorada contra rastreamento"));
            });
        }
    }
    private static View findText(View root, String text) {
        if (root instanceof TextView && text.contentEquals(((TextView) root).getText())) return root;
        if (root instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) root).getChildCount(); i++) {
            View match = findText(((ViewGroup) root).getChildAt(i), text); if (match != null) return match;
        }
        return null;
    }
}
