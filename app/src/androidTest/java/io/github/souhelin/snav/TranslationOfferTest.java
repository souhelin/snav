package io.github.souhelin.snav;

import static org.junit.Assert.*;

import android.content.SharedPreferences;
import android.view.View;
import android.widget.FrameLayout;
import androidx.coordinatorlayout.widget.CoordinatorLayout;
import androidx.core.view.ViewCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.material.behavior.SwipeDismissBehavior;
import com.google.android.material.card.MaterialCardView;
import java.util.Arrays;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mozilla.geckoview.GeckoSession;
import org.mozilla.geckoview.TranslationsController;

@RunWith(AndroidJUnit4.class)
public class TranslationOfferTest {
    private static final String URL = "https://example.test/article";
    private static final class Backend implements TranslationOfferController.Backend {
        int loads, translations;
        boolean delayed;
        Consumer<TranslationsController.RuntimeTranslation.TranslationSupport> completion;
        GeckoSession translated;
        String from, to;
        BooleanSupplier valid;
        static TranslationsController.RuntimeTranslation.TranslationSupport support() {
            return new TranslationsController.RuntimeTranslation.TranslationSupport(
                Arrays.asList(new TranslationsController.Language("en", "English"), new TranslationsController.Language("fr", "Français"), new TranslationsController.Language("pt", "Português")),
                Arrays.asList(new TranslationsController.Language("en", "English"), new TranslationsController.Language("pt", "Português")));
        }
        @Override public void languages(Consumer<TranslationsController.RuntimeTranslation.TranslationSupport> success, Runnable failure) {
            loads++; completion = success; if (!delayed) success.accept(support());
        }
        @Override public void translate(GeckoSession session, String from, String to, BooleanSupplier valid, Runnable success, Runnable failure) {
            translations++; translated = session; this.from = from; this.to = to; this.valid = valid;
        }
    }
    private static TranslationsController.SessionTranslation.TranslationState state(String language) {
        return new TranslationsController.SessionTranslation.TranslationState(null, null,
            new TranslationsController.SessionTranslation.DetectedLanguages("pt-BR", true, language), false, false);
    }
    private static final class Harness {
        final CoordinatorLayout host;
        final TranslationOfferController controller;
        final GeckoSession session = new GeckoSession();
        final SharedPreferences preferences;
        final FrameLayout root;
        Harness(MainActivity activity, Backend backend) {
            preferences = activity.getSharedPreferences("translation_offer_test", 0);
            preferences.edit().clear().commit();
            host = new CoordinatorLayout(activity);
            root = new FrameLayout(activity);
            root.addView(host, new FrameLayout.LayoutParams(-1, -2));
            ((android.view.ViewGroup) activity.findViewById(android.R.id.content)).addView(root,
                new android.view.ViewGroup.LayoutParams(-1, -1));
            controller = new TranslationOfferController(activity, host, preferences, () -> Locale.forLanguageTag("pt-BR"), backend);
            controller.sync(session, URL, true);
        }
        void offer(String uri, String language) {
            controller.stateChanged(session, uri, state(language));
            controller.offered(session, uri);
            controller.sync(session, uri, true);
        }
        void close() {
            controller.close(); preferences.edit().clear().commit();
            ((android.view.ViewGroup) root.getParent()).removeView(root);
        }
    }

    @Test public void differentLanguageOffersMd3AndOnlyTranslatesAfterExplicitAction() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                Backend backend = new Backend(); Harness harness = new Harness(activity, backend);
                harness.offer(URL, "pt-PT");
                assertEquals(View.GONE, harness.host.getVisibility());
                assertEquals(0, backend.loads);
                harness.offer(URL, "en-US");
                assertEquals(View.VISIBLE, harness.host.getVisibility());
                assertTrue(harness.host.getChildAt(0) instanceof MaterialCardView);
                assertTrue(((CoordinatorLayout.LayoutParams) harness.host.getChildAt(0).getLayoutParams()).getBehavior() instanceof SwipeDismissBehavior);
                assertEquals(0, backend.translations);
                assertEquals(1, backend.loads);
                // A revised language detection must replace the old button's captured source.
                harness.controller.stateChanged(harness.session, URL, state("fr"));
                harness.host.findViewWithTag("translation_offer_translate").performClick();
                assertEquals(1, backend.translations);
                assertSame(harness.session, backend.translated);
                assertEquals("fr", backend.from); assertEquals("pt", backend.to);
                assertTrue(backend.valid.getAsBoolean());
                assertEquals(View.GONE, harness.host.getVisibility());
                harness.controller.navigationStarted(harness.session, "https://example.test/next");
                assertFalse("Worker atrasado não pode traduzir um documento novo", backend.valid.getAsBoolean());
                harness.close();
            });
        }
    }

    @Test public void cancelIsPerDocumentAndAccessibleSwipeDismissIsRememberedPerSite() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            Harness[] harness = new Harness[1];
            scenario.onActivity(activity -> {
                harness[0] = new Harness(activity, new Backend());
                harness[0].offer(URL, "en");
                harness[0].host.findViewWithTag("translation_offer_cancel").performClick();
                harness[0].offer(URL, "en");
                assertEquals(View.GONE, harness[0].host.getVisibility());
                harness[0].controller.navigationStarted(harness[0].session, URL + "2");
                harness[0].offer(URL + "2", "en");
                assertEquals(View.VISIBLE, harness[0].host.getVisibility());
            });
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                View card = harness[0].host.getChildAt(0);
                assertTrue(card.getWidth() > 0);
                assertTrue(ViewCompat.performAccessibilityAction(card,
                    AccessibilityNodeInfoCompat.AccessibilityActionCompat.ACTION_DISMISS.getId(), null));
                assertEquals(View.GONE, harness[0].host.getVisibility());
                assertEquals(1, harness[0].preferences.getAll().size());
                assertFalse(harness[0].preferences.getAll().toString().contains("example.test"));
                harness[0].controller.navigationStarted(harness[0].session, URL + "3");
                harness[0].offer(URL + "3", "en");
                assertEquals(View.GONE, harness[0].host.getVisibility());
                harness[0].controller.navigationStarted(harness[0].session, "https://other.test/");
                harness[0].offer("https://other.test/", "en");
                assertEquals(View.VISIBLE, harness[0].host.getVisibility());
                harness[0].close();
            });
        }
    }

    @Test public void staleSupportCallbacksBackgroundTabsAndUnsupportedTargetsDoNotOffer() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                Backend backend = new Backend(); backend.delayed = true;
                Harness harness = new Harness(activity, backend);
                harness.offer(URL, "en");
                assertEquals(1, backend.loads);
                harness.controller.navigationStarted(harness.session, URL + "2");
                harness.offer(URL + "2", "pt");
                backend.completion.accept(Backend.support());
                assertEquals(View.GONE, harness.host.getVisibility());
                GeckoSession background = new GeckoSession();
                harness.controller.stateChanged(background, "https://other.test", state("en"));
                harness.controller.offered(background, "https://other.test");
                assertEquals(View.GONE, harness.host.getVisibility());
                harness.offer(URL + "2", "en");
                assertEquals(View.VISIBLE, harness.host.getVisibility());
                harness.controller.sync(harness.session, URL + "2", false);
                assertEquals(View.GONE, harness.host.getVisibility());
                harness.controller.sync(harness.session, URL + "2", true);
                assertEquals(View.VISIBLE, harness.host.getVisibility());
                harness.controller.detach(harness.session);
                assertEquals(View.GONE, harness.host.getVisibility());
                harness.close();
                assertNull(TranslationOfferController.supported(Backend.support().toLanguages, "zz"));
                assertNull(TranslationOfferController.siteKey("http://example.test/"));
                assertEquals(TranslationOfferController.siteKey(URL), TranslationOfferController.siteKey("https://EXAMPLE.test:443/other?query=private"));
                assertNotEquals(TranslationOfferController.siteKey(URL), TranslationOfferController.siteKey("https://example.test:444/"));
            });
        }
    }
}
