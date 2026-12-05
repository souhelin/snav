package io.github.souhelin.snav;

import static org.junit.Assert.*;

import android.os.SystemClock;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mozilla.geckoview.GeckoResult;
import org.mozilla.geckoview.GeckoSession;
import org.mozilla.geckoview.AllowOrDeny;

/** Actual HTTPS DOM cookie/localStorage/CacheStorage isolation, not delegate-simulated storage.
 * Uses only synthetic random fixture data on example.com, without TLS exceptions.
 * The test's javascript: loads are confined to its own delegates; production policy is unchanged. */
@RunWith(AndroidJUnit4.class)
public class PrivateGeckoIsolationTest {
    private static final String PREFIX = "SNAV_PRIVATE_FIXTURE:";
    private static final class Page {
        final GeckoSession session;
        final ActivityScenario<MainActivity> scenario;
        final AtomicReference<String> title = new AtomicReference<>("");
        Page(ActivityScenario<MainActivity> scenario, GeckoSession session) throws Exception {
            this.scenario = scenario; this.session = session;
            CountDownLatch loaded = new CountDownLatch(1);
            AtomicReference<Boolean> success = new AtomicReference<>(false);
            scenario.onActivity(activity -> {
                session.setNavigationDelegate(new GeckoSession.NavigationDelegate() {
                    @Override public GeckoResult<AllowOrDeny> onLoadRequest(GeckoSession s, LoadRequest request) {
                        return GeckoResult.fromValue(AllowOrDeny.ALLOW);
                    }
                });
                session.setContentDelegate(new GeckoSession.ContentDelegate() {
                    @Override public void onTitleChange(GeckoSession s, String value) { title.set(value); }
                });
                session.setProgressDelegate(new GeckoSession.ProgressDelegate() {
                    @Override public void onPageStop(GeckoSession s, boolean ok) { success.set(ok); loaded.countDown(); }
                });
                session.setActive(true);
                session.loadUri("https://example.com/");
            });
            assertTrue("HTTPS fixture timed out", loaded.await(45, TimeUnit.SECONDS));
            assertTrue("HTTPS fixture failed (no TLS bypass is permitted)", success.get());
        }
        JSONObject probe(String key, String write) throws Exception {
            title.set("");
            String quoted = JSONObject.quote(key);
            String value = write == null ? null : JSONObject.quote(write);
            String script = "(async()=>{try{const k=" + quoted + ";";
            if ("clear".equals(write)) script += "document.cookie=k+'=;Max-Age=0;Secure;SameSite=Strict;Path=/';localStorage.removeItem(k);try{await caches.delete(k)}catch(e){};";
            else if (write != null) script += "document.cookie=k+'=' + " + value + "+';Secure;SameSite=Strict;Path=/';localStorage.setItem(k," + value + ");try{let c=await caches.open(k);await c.put('/'+k,new Response(" + value + "))}catch(e){};";
            script += "let cache=null;try{let c=await caches.open(k),r=await c.match('/'+k);cache=r?await r.text():null}catch(e){cache='unavailable:'+e.name};"
                + "const cookie=document.cookie.split('; ').find(x=>x.startsWith(k+'='));"
                + "document.title='" + PREFIX + "'+JSON.stringify({cookie:cookie?cookie.substring(k.length+1):null,local:localStorage.getItem(k),cache})"
                + "}catch(e){document.title='" + PREFIX + "'+JSON.stringify({error:e.name})}})();void(0)";
            final String uri = "javascript:" + script;
            scenario.onActivity(activity -> session.load(new GeckoSession.Loader().uri(uri).referrer(session)));
            long deadline = SystemClock.uptimeMillis() + 15000;
            while (!title.get().startsWith(PREFIX) && SystemClock.uptimeMillis() < deadline) SystemClock.sleep(25);
            assertTrue("DOM fixture did not respond: " + title.get(), title.get().startsWith(PREFIX));
            JSONObject result = new JSONObject(title.get().substring(PREFIX.length()));
            assertFalse("DOM fixture error: " + result, result.has("error"));
            return result;
        }
    }
    private static void assertValue(JSONObject state, String expected) throws Exception {
        if (expected == null) {
            assertTrue(state.toString(), state.isNull("cookie"));
            assertTrue(state.toString(), state.isNull("local"));
        } else {
            assertEquals(state.toString(), expected, state.getString("cookie"));
            assertEquals(state.toString(), expected, state.getString("local"));
        }
        // Gecko may deny CacheStorage in private mode. Denial cannot expose a normal cache.
        String cache = state.optString("cache", "");
        if (!cache.startsWith("unavailable:")) {
            if (expected == null) assertTrue(state.toString(), state.isNull("cache"));
            else assertEquals(state.toString(), expected, cache);
        }
    }

    @Test public void realNativeStorageIsIsolatedSharedOnlyWithinPrivateEpochAndDiscardedOnClose() throws Exception {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            AtomicReference<GeckoEngineController> controller = new AtomicReference<>();
            AtomicReference<GeckoSession> normal = new AtomicReference<>(), first = new AtomicReference<>(), second = new AtomicReference<>(), reopened = new AtomicReference<>();
            scenario.onActivity(activity -> {
                controller.set(PrivateBrowsingTest.engine(activity));
                normal.set(controller.get().getSession());
                first.set(controller.get().createTabSession(true));
                second.set(controller.get().createTabSession(true));
                assertTrue(first.get().getSettings().getUsePrivateMode());
                assertTrue(second.get().getSettings().getUsePrivateMode());
                assertFalse(normal.get().getSettings().getUsePrivateMode());
                assertEquals(first.get().getSettings().getContextId(), second.get().getSettings().getContextId());
            });
            String key = "snav_fixture_" + UUID.randomUUID().toString().replace("-", "");
            Page normalPage = new Page(scenario, normal.get());
            try {
                assertValue(normalPage.probe(key, "normal"), "normal");
                Page privatePage = new Page(scenario, first.get());
                assertValue(privatePage.probe(key, null), null);
                assertValue(privatePage.probe(key, "private"), "private");
                Page sameEpoch = new Page(scenario, second.get());
                assertValue(sameEpoch.probe(key, null), "private");
                assertValue(normalPage.probe(key, null), "normal");
                scenario.onActivity(activity -> {
                    controller.get().closeTabSession(first.get());
                    controller.get().closeTabSession(second.get());
                    assertFalse(first.get().isOpen()); assertFalse(second.get().isOpen());
                    reopened.set(controller.get().createTabSession(true));
                    assertNotEquals(first.get().getSettings().getContextId(), reopened.get().getSettings().getContextId());
                });
                assertValue(new Page(scenario, reopened.get()).probe(key, null), null);
                assertValue(normalPage.probe(key, null), "normal");
            } finally {
                normalPage.probe(key, "clear");
                scenario.onActivity(activity -> {
                    controller.get().closeTabSession(first.get()); controller.get().closeTabSession(second.get());
                    controller.get().closeTabSession(reopened.get());
                });
            }
        }
    }
}
