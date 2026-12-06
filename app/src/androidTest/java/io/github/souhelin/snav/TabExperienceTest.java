package io.github.souhelin.snav;

import static org.junit.Assert.*;
import static io.github.souhelin.snav.TabPersistenceTest.*;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import java.lang.reflect.Field;
import java.util.Map;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mozilla.geckoview.GeckoSession;

/** Stage 3: real Activity/Gecko compositor, deterministic delegate/lifecycle race checks. */
@RunWith(AndroidJUnit4.class)
public class TabExperienceTest {
    private final PrivateBrowsingTest prefs = new PrivateBrowsingTest();
    @Before public void before() { prefs.notificationsAllowed(); }
    @After public void after() { prefs.restoreTabs(); }
    private static void set(Object object, String name, Object value) {
        try { Field f = object.getClass().getDeclaredField(name); f.setAccessible(true); f.set(object, value); }
        catch (ReflectiveOperationException error) { throw new AssertionError(error); }
    }
    private static Object invoke(MainActivity a, String name, Class<?>[] types, Object... args) {
        return PrivateBrowsingTest.invoke(a, name, types, args);
    }
    private static Map<?, ?> bindings(MainActivity a) { return (Map<?, ?>) field(a, "visibleTabCards"); }
    private static Object binding(MainActivity a, Object tab) {
        Object value = bindings(a).get(tab); assertNotNull(value); return value;
    }
    private static CircularProgressIndicator indicator(Object binding) {
        return (CircularProgressIndicator) field(binding, "loading");
    }
    private static GeckoSession session(Object tab) { return (GeckoSession) field(tab, "geckoSession"); }
    private static void location(GeckoSession session, String uri, String title) {
        session.getNavigationDelegate().onLocationChange(session, uri, java.util.Collections.emptyList(), false);
        session.getContentDelegate().onTitleChange(session, title);
    }
    private static void capture(MainActivity a) {
        invoke(a, "captureActiveTabThumbnail", new Class<?>[]{Runnable.class}, (Object) null);
    }
    private static boolean valid(MainActivity a, Object tab, GeckoSession source, String url, long revision) {
        return (Boolean) invoke(a, "validThumbnailSource", new Class<?>[]{tab.getClass(), GeckoSession.class, String.class, long.class},
            tab, source, url, revision);
    }

    @Test public void activeAndBackgroundProgressUpdateTheSameCardsAndStopIndependently() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(a -> {
                Object first = tabs(a).get(0); GeckoSession one = engine(a).getSession();
                location(one, "https://one.example.test/", "Primeira");
                call(a, "createBrowserTab"); Object second = tabs(a).get(1); GeckoSession two = engine(a).getSession();
                location(two, "https://two.example.test/", "Segunda");
                call(a, "showTabsBottomSheet");
                Object firstBinding = binding(a, first), secondBinding = binding(a, second);
                Object firstCard = field(firstBinding, "card"), secondCard = field(secondBinding, "card");
                one.getProgressDelegate().onPageStart(one, "https://one.example.test/");
                two.getProgressDelegate().onPageStart(two, "https://two.example.test/");
                one.getProgressDelegate().onProgressChange(one, 23);
                two.getProgressDelegate().onProgressChange(two, 67);
                assertEquals(View.VISIBLE, indicator(firstBinding).getVisibility());
                assertEquals(View.VISIBLE, indicator(secondBinding).getVisibility());
                assertEquals(23, indicator(firstBinding).getProgress());
                assertEquals(67, indicator(secondBinding).getProgress());
                assertSame(firstCard, field(binding(a, first), "card"));
                assertSame(secondCard, field(binding(a, second), "card"));
                assertEquals("Carregando", androidx.core.view.ViewCompat.getStateDescription((View) secondCard));
                one.getProgressDelegate().onPageStop(one, false);
                assertEquals(View.GONE, indicator(firstBinding).getVisibility());
                assertEquals(View.VISIBLE, indicator(secondBinding).getVisibility());
                engine(a).stop();
                assertEquals(View.GONE, indicator(secondBinding).getVisibility());
                assertSame(two, engine(a).getSession());
            });
        }
    }

    @Test public void metadataAndDomainUpdateWithoutReplacingTheCardAndImageDoesNotHideDomain() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(a -> {
                Object tab = tabs(a).get(0); GeckoSession source = engine(a).getSession();
                location(source, "https://example.test/first", "Antes");
                Bitmap bitmap = Bitmap.createBitmap(50, 60, Bitmap.Config.RGB_565);
                set(tab, "thumbnail", bitmap);
                call(a, "showTabsBottomSheet");
                Object original = binding(a, tab); Object card = field(original, "card");
                location(source, "https://updated.example.test/second", "Título atualizado");
                assertSame(card, field(binding(a, tab), "card"));
                assertEquals("Título atualizado", ((TextView) field(original, "title")).getText().toString());
                TextView domain = (TextView) field(original, "imageDomain");
                assertEquals(View.VISIBLE, domain.getVisibility());
                assertTrue(domain.getText().toString().contains("updated.example.test"));
                assertNotNull(((ImageView) field(original, "preview")).getDrawable());
                assertTrue(((View) card).getContentDescription().toString().contains("Título atualizado"));
                call(a, "closeAllBrowserTabs");
                assertNull(field(tab, "thumbnail"));
                assertNull(((ImageView) field(original, "preview")).getDrawable());
                assertNull(field(original, "bitmap"));
            });
        }
    }

    @Test public void validationRejectsAnotherSessionEvenAtTheSameUrlNavigationCloseAndPause() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            Object[] tab = new Object[1]; GeckoSession[] source = new GeckoSession[1]; long[] revision = new long[1];
            String url = "https://same.example.test/";
            scenario.onActivity(a -> {
                tab[0] = tabs(a).get(0); source[0] = engine(a).getSession(); location(source[0], url, "Primeira");
                revision[0] = (Long) field(tab[0], "thumbnailRevision");
                assertTrue(valid(a, tab[0], source[0], url, revision[0]));
                call(a, "createBrowserTab"); location(engine(a).getSession(), url, "Outra sessão");
                assertFalse(valid(a, tab[0], source[0], url, revision[0]));
                call(a, "switchBrowserTab", 0);
                assertTrue(valid(a, tab[0], source[0], url, revision[0]));
                source[0].getProgressDelegate().onPageStart(source[0], url); // Same URL, different document/reload.
                assertFalse(valid(a, tab[0], source[0], url, revision[0]));
                source[0].getProgressDelegate().onPageStop(source[0], false);
                revision[0] = (Long) field(tab[0], "thumbnailRevision");
            });
            scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED);
            scenario.onActivity(a -> assertFalse(valid(a, tab[0], source[0], url, revision[0])));
            scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED);
            scenario.onActivity(a -> {
                call(a, "closeBrowserTab", 0);
                assertFalse(valid(a, tab[0], source[0], url, revision[0]));
                assertFalse(source[0].isOpen());
            });
        }
    }

    @Test public void privateSessionNeverStartsCaptureOrDisplaysAManuallySuppliedBitmap() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(a -> {
                PrivateBrowsingTest.open(a);
                Object tab = tabs(a).get(1); GeckoSession source = engine(a).getSession();
                location(source, "https://private.example.test/", "Segredo privado");
                Bitmap injected = Bitmap.createBitmap(10, 10, Bitmap.Config.RGB_565);
                set(tab, "thumbnail", injected); // Defensive UI guard, not a real capture.
                capture(a);
                assertFalse((Boolean) field(a, "thumbnailCapturePending"));
                call(a, "showTabsBottomSheet");
                Object card = binding(a, tab);
                assertNull(((ImageView) field(card, "preview")).getDrawable());
                assertEquals(View.GONE, ((View) field(card, "imageDomain")).getVisibility());
                assertFalse(valid(a, tab, source, (String) field(tab, "url"), (Long) field(tab, "thumbnailRevision")));
                a.closePrivateBrowsing();
                assertNull(field(tab, "thumbnail"));
                assertFalse(source.isOpen());
                injected.recycle(); // Never published to an ImageView.
            });
        }
    }

    @Test public void compactBitmapIsBoundedRgb565AndPreservesPagePixels() {
        Bitmap raw = Bitmap.createBitmap(720, 1800, Bitmap.Config.ARGB_8888);
        raw.eraseColor(Color.rgb(32, 96, 96));
        Bitmap[] compact = new Bitmap[1];
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(a -> compact[0] = (Bitmap) invoke(a, "createTabThumbnail", new Class<?>[]{Bitmap.class}, raw));
            assertEquals(360, compact[0].getWidth()); assertEquals(414, compact[0].getHeight());
            assertEquals(Bitmap.Config.RGB_565, compact[0].getConfig());
            int pixel = compact[0].getPixel(180, 207);
            assertTrue(Math.abs(Color.red(pixel) - 32) < 8);
            assertTrue(Math.abs(Color.green(pixel) - 96) < 8);
            assertTrue(compact[0].getAllocationByteCount() <= 360 * 414 * 2);
        } finally { raw.recycle(); if (compact[0] != null) compact[0].recycle(); }
    }

    @Test public void realGeckoCaptureRefreshesOnceWhenDirtyAndPreservesItsLastThumbnailAcrossSwitches() {
        Object[] original = new Object[1]; Bitmap[] first = new Bitmap[1]; GeckoSession[] source = new GeckoSession[1];
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(a -> { original[0] = tabs(a).get(0); source[0] = engine(a).getSession(); call(a, "showScreen", 2); });
            load(scenario, "https://example.com/#snav-real-tab-thumbnail");
            await(scenario, a -> !engine(a).isPageLoading(source[0]) && a.findViewById(R.id.geckoview).getWidth() > 0,
                "Real page did not finish/layout");
            scenario.onActivity(TabExperienceTest::capture);
            await(scenario, a -> field(original[0], "thumbnail") != null, "Native compositor did not return a thumbnail");
            scenario.onActivity(a -> {
                first[0] = (Bitmap) field(original[0], "thumbnail");
                assertTrue(first[0].getWidth() <= 360); assertTrue(first[0].getHeight() <= 414);
                assertEquals(Bitmap.Config.RGB_565, first[0].getConfig());
                call(a, "showTabsBottomSheet");
                capture(a); capture(a);
                assertFalse("Clean previews must not request more captures", (Boolean) field(a, "thumbnailCapturePending"));
                assertSame(first[0], field(original[0], "thumbnail"));
                source[0].getScrollDelegate().onScrollChanged(source[0], 0, 100);
                capture(a); capture(a); // Only one in-flight capture/resize is permitted.
            });
            await(scenario, a -> field(original[0], "thumbnail") != first[0]
                && !(Boolean) field(a, "thumbnailCapturePending"), "A dirty preview did not replace its previous valid bitmap");
            scenario.onActivity(a -> {
                Bitmap updated = (Bitmap) field(original[0], "thumbnail");
                Object binding = binding(a, original[0]);
                call(a, "createBrowserTab"); call(a, "switchBrowserTab", 0);
                assertSame(source[0], engine(a).getSession()); assertSame(updated, field(original[0], "thumbnail"));
                call(a, "closeBrowserTab", 0);
                assertNull(field(original[0], "thumbnail")); assertNull(((ImageView) field(binding, "preview")).getDrawable());
            });
        }
    }

    @Test public void processLossAndLateClosedSessionProgressCannotResurrectCards() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(a -> {
                Object first = tabs(a).get(0); GeckoSession source = engine(a).getSession();
                location(source, "https://interrupted.example.test/", "Interrompida");
                call(a, "createBrowserTab"); call(a, "showTabsBottomSheet");
                Object before = binding(a, first);
                source.getProgressDelegate().onPageStart(source, "https://interrupted.example.test/");
                assertEquals(View.VISIBLE, indicator(before).getVisibility());
                GeckoSession.ProgressDelegate progress = source.getProgressDelegate();
                GeckoSession.ContentDelegate content = source.getContentDelegate();
                source.close(); content.onKill(source);
                assertEquals(View.GONE, indicator(before).getVisibility());
                assertTrue(engine(a).needsContentRecovery(source));
                call(a, "closeBrowserTab", 0);
                progress.onProgressChange(source, 90); progress.onPageStop(source, true);
                assertEquals(1, tabs(a).size()); assertFalse(bindings(a).containsKey(first));
                assertNull(field(first, "thumbnail"));
            });
        }
    }
}
