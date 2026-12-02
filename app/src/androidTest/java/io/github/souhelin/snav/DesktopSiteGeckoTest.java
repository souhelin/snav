package io.github.souhelin.snav;

import static org.junit.Assert.*;

import android.widget.FrameLayout;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.net.URLEncoder;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mozilla.geckoview.GeckoSession;
import org.mozilla.geckoview.GeckoView;

/** Check the actual Gecko document, not only the Java settings or the menu state. */
@RunWith(AndroidJUnit4.class)
public class DesktopSiteGeckoTest {
    @Test public void switchingModeChangesUserAgentAndViewportAfterReload() throws Exception {
        CountDownLatch mobileReady = new CountDownLatch(1);
        CountDownLatch desktopReady = new CountDownLatch(1);
        AtomicInteger phase = new AtomicInteger();
        AtomicReference<String> mobile = new AtomicReference<>();
        AtomicReference<String> desktop = new AtomicReference<>();
        GeckoSession[] session = new GeckoSession[1];
        GeckoView[] view = new GeckoView[1];
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            try {
                scenario.onActivity(activity -> {
                    FrameLayout container = new FrameLayout(activity);
                    activity.setContentView(container);
                    view[0] = new GeckoView(activity);
                    container.addView(view[0], new FrameLayout.LayoutParams(-1, -1));
                    session[0] = new GeckoSession();
                    session[0].setContentDelegate(new GeckoSession.ContentDelegate() {
                        @Override public void onTitleChange(GeckoSession current, String title) {
                            if (title == null || !title.contains("|")) return;
                            if (phase.get() == 0) { mobile.set(title); mobileReady.countDown(); }
                            else if (!title.equals(mobile.get())) { desktop.set(title); desktopReady.countDown(); }
                        }
                    });
                    session[0].open(GeckoEngineController.getRuntime());
                    view[0].setSession(session[0]);
                    session[0].setActive(true);
                    GeckoEngineController.applyDesktopMode(session[0], false);
                    String html = "<!doctype html><meta name='viewport' content='width=device-width,initial-scale=1'>"
                        + "<script>window.onload=function(){document.title=window.innerWidth+'|'+navigator.userAgent}</script>";
                    try {
                        session[0].loadUri("data:text/html;charset=utf-8,"
                            + URLEncoder.encode(html, "UTF-8").replace("+", "%20"));
                    } catch (java.io.UnsupportedEncodingException e) { throw new AssertionError(e); }
                });
                assertTrue("O Gecko não carregou a página móvel", mobileReady.await(45, TimeUnit.SECONDS));
                scenario.onActivity(activity -> {
                    phase.set(1);
                    GeckoEngineController.applyDesktopMode(session[0], true);
                    session[0].reload(GeckoSession.LOAD_FLAGS_BYPASS_CACHE);
                });
                assertTrue("O Gecko não recarregou a página em modo computador", desktopReady.await(45, TimeUnit.SECONDS));
                String[] mobileParts = mobile.get().split("\\|", 2);
                String[] desktopParts = desktop.get().split("\\|", 2);
                assertEquals(2, mobileParts.length);
                assertEquals(2, desktopParts.length);
                assertNotEquals("O user agent informado à página deve mudar", mobileParts[1], desktopParts[1]);
                assertTrue("O viewport de computador deve ter largura próxima a 980 CSS px",
                    Integer.parseInt(desktopParts[0]) >= 900);
            } finally {
                scenario.onActivity(activity -> {
                    if (view[0] != null) view[0].releaseSession();
                    if (session[0] != null && session[0].isOpen()) session[0].close();
                });
            }
        }
    }
}
