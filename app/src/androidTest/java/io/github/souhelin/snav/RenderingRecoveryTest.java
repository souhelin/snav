package io.github.souhelin.snav;

import static org.junit.Assert.*;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.SystemClock;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.URLEncoder;
import java.util.Collections;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import org.junit.Before;
import org.junit.After;
import org.junit.runner.RunWith;
import org.mozilla.geckoview.GeckoSession;

@RunWith(AndroidJUnit4.class)
public class RenderingRecoveryTest {
    private android.content.SharedPreferences prefs;
    private java.util.Map<String, ?> saved;
    @Before public void isolateTabs() {
        prefs = InstrumentationRegistry.getInstrumentation().getTargetContext().getSharedPreferences("Dados", 0);
        saved = prefs.getAll();
        prefs.edit().remove("browser_tabs_v1").remove("browser_active_tab_v1").commit();
    }
    @After public void restoreTabs() {
        android.content.SharedPreferences.Editor edit = prefs.edit();
        for (String key : new String[]{"browser_tabs_v1", "browser_active_tab_v1"}) {
            if (!saved.containsKey(key)) edit.remove(key);
            else if (saved.get(key) instanceof Integer) edit.putInt(key, (Integer) saved.get(key));
            else edit.putString(key, (String) saved.get(key));
        }
        edit.commit();
    }

    private static Object field(Object target, String name) {
        try { Field f = target.getClass().getDeclaredField(name); f.setAccessible(true); return f.get(target); }
        catch (Exception error) { throw new AssertionError(error); }
    }
    private static void invoke(MainActivity activity, String name, Class<?>[] types, Object... args) {
        try { Method m = MainActivity.class.getDeclaredMethod(name, types); m.setAccessible(true); m.invoke(activity, args); }
        catch (Exception error) { throw new AssertionError(error); }
    }
    private static boolean hasTexture(View view) {
        if (view instanceof TextureView) return true;
        if (view instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++)
            if (hasTexture(((ViewGroup) view).getChildAt(i))) return true;
        return false;
    }

    @Test public void interruptedActiveAndBackgroundSessionsWaitForExplicitRecovery() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                GeckoEngineController engine = (GeckoEngineController) field(activity, "geckoEngine");
                GeckoSession active = engine.getSession();
                invoke(activity, "showScreen", new Class<?>[]{int.class}, 2);
                active.getNavigationDelegate().onLocationChange(active, "https://example.test/", Collections.emptyList(), false);
                GeckoSession.ContentDelegate delegate = active.getContentDelegate();
                active.close(); // Simulate the documented state delivered with onKill/onCrash.
                delegate.onKill(active);
                assertTrue(engine.needsContentRecovery(active));
                assertFalse("Não deve reabrir nem recarregar automaticamente", active.isOpen());
                View error = (View) field(activity, "pageErrorView");
                assertEquals(View.VISIBLE, error.getVisibility());
                assertFalse(engine.isPageLoading(active));
                engine.setActive(false); engine.setActive(true); // lifecycle must tolerate a dead process.
                assertFalse(active.isOpen());
                engine.loadUri("about:blank", false); // Explicit, internal request; no test-network exception.
                assertTrue(active.isOpen());
                assertFalse(engine.needsContentRecovery(active));
                assertNotNull(active.getPromptDelegate());
                assertNotNull(active.getPermissionDelegate());
                assertNotNull(active.getTranslationsSessionDelegate());
                GeckoSession background = engine.createTabSession();
                GeckoSession.ContentDelegate backgroundDelegate = background.getContentDelegate();
                background.close(); backgroundDelegate.onCrash(background);
                assertTrue(engine.needsContentRecovery(background));
                assertSame(active, engine.getSession());
                assertFalse(background.isOpen());
                engine.selectSession(background);
                assertFalse(background.isOpen());
                engine.loadUri("about:blank", false);
                assertTrue(background.isOpen());
                assertSame(background, engine.getSession());
                assertFalse(engine.needsContentRecovery(background));
                engine.selectSession(active);
                engine.closeTabSession(background);
                invoke(activity, "showScreen", new Class<?>[]{int.class}, 1);
            });
        }
    }

    @Test public void dimmingDoesNotChangeCompositorAlphaOrConsumeTouches() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                View browser = activity.findViewById(R.id.geckoview);
                assertTrue("Transformações da barra exigem TextureView", hasTexture(browser));
                invoke(activity, "applyPageDimming", new Class<?>[]{boolean.class}, true);
                assertEquals(1f, browser.getAlpha(), 0f);
                View dim = activity.findViewById(R.id.page_dimming_overlay);
                assertEquals(View.VISIBLE, dim.getVisibility());
                assertFalse(dim.isClickable()); assertFalse(dim.isFocusable());
                invoke(activity, "applyPageDimming", new Class<?>[]{boolean.class}, false);
                assertEquals(View.GONE, dim.getVisibility());
            });
        }
    }

    private static void awaitVisiblePageColor() {
        long deadline = SystemClock.uptimeMillis() + 15000;
        do {
            Bitmap screenshot = InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();
            if (screenshot != null) {
                int pixel = screenshot.getPixel(screenshot.getWidth() / 2, screenshot.getHeight() / 2);
                screenshot.recycle();
                if (Math.abs(Color.red(pixel) - 32) < 12 && Math.abs(Color.green(pixel) - 96) < 12
                        && Math.abs(Color.blue(pixel) - 96) < 12) return;
            }
            SystemClock.sleep(100);
        } while (SystemClock.uptimeMillis() < deadline);
        fail("Conteúdo Gecko não reapareceu na tela (cor diferente da página de teste)");
    }

    @Test public void realPageRemainsVisibleAfterTransformAndSurfaceReattachment() throws Exception {
        GeckoSession[] session = new GeckoSession[1];
        RefreshAwareGeckoView[] view = new RefreshAwareGeckoView[1];
        CountDownLatch painted = new CountDownLatch(1);
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            try {
                String html = "<meta name='viewport' content='width=device-width,initial-scale=1'><style>html,body{margin:0;width:100%;height:100%;background:#206060}</style><p>Conteúdo</p>";
                String uri = "data:text/html;charset=utf-8," + URLEncoder.encode(html, "UTF-8").replace("+", "%20");
                scenario.onActivity(activity -> {
                    FrameLayout root = new FrameLayout(activity); root.setKeepScreenOn(true);
                    activity.setContentView(root);
                    view[0] = new RefreshAwareGeckoView(activity, null);
                    root.addView(view[0], new FrameLayout.LayoutParams(-1, -1));
                    session[0] = new GeckoSession();
                    session[0].setContentDelegate(new GeckoSession.ContentDelegate() {
                        @Override public void onFirstContentfulPaint(GeckoSession source) { painted.countDown(); }
                    });
                    session[0].open(GeckoEngineController.getRuntime());
                    view[0].setSession(session[0]); session[0].setActive(true);
                    session[0].loadUri(uri);
                });
                assertTrue(painted.await(45, TimeUnit.SECONDS));
                awaitVisiblePageColor();
                scenario.onActivity(activity -> {
                    view[0].setTranslationY(32);
                    view[0].setVisibility(View.INVISIBLE);
                    session[0].setActive(false);
                });
                InstrumentationRegistry.getInstrumentation().waitForIdleSync();
                scenario.onActivity(activity -> {
                    view[0].setVisibility(View.VISIBLE); session[0].setActive(true);
                });
                awaitVisiblePageColor();
                scenario.onActivity(activity -> {
                    view[0].releaseSession(); view[0].setSession(session[0]);
                    session[0].setActive(true); view[0].setTranslationY(0);
                });
                awaitVisiblePageColor();
            } finally {
                scenario.onActivity(activity -> {
                    if (view[0] != null) view[0].releaseSession();
                    if (session[0] != null && session[0].isOpen()) session[0].close();
                });
            }
        }
    }
}
