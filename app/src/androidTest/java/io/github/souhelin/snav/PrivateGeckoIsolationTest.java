package io.github.souhelin.snav;

import static org.junit.Assert.*;

import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.net.URLEncoder;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mozilla.geckoview.GeckoResult;
import org.mozilla.geckoview.GeckoSession;
import org.mozilla.geckoview.GeckoSessionSettings;
import org.mozilla.geckoview.WebExtension;
import org.mozilla.geckoview.WebExtensionController;

/** Real HTTPS page-origin storage. The DOM probe extension exists only in emulator-test APKs.
 * No TLS exception, production bridge, fake cookie jar or simulated storage delegate. */
@RunWith(AndroidJUnit4.class)
public class PrivateGeckoIsolationTest {
    private static final class Page {
        final GeckoSession session;
        final ActivityScenario<MainActivity> scenario;
        final AtomicReference<JSONObject> reply = new AtomicReference<>();
        Page(ActivityScenario<MainActivity> scenario, GeckoSession session, WebExtension fixture) {
            this.scenario = scenario; this.session = session;
            scenario.onActivity(activity -> session.getWebExtensionController().setMessageDelegate(fixture,
                new WebExtension.MessageDelegate() {
                    @Override public GeckoResult<Object> onMessage(String app, Object message, WebExtension.MessageSender sender) {
                        if (sender.session == session && message instanceof JSONObject) reply.set((JSONObject) message);
                        return GeckoResult.fromValue(null);
                    }
                }, "snavPrivateFixture"));
        }
        JSONObject probe(String key, String write) throws Exception {
            String id = UUID.randomUUID().toString();
            JSONObject request = new JSONObject().put("id", id).put("key", key).put("write", write == null ? JSONObject.NULL : write);
            String uri = "https://example.com/#snav-fixture=" + URLEncoder.encode(request.toString(), "UTF-8").replace("+", "%20");
            reply.set(null);
            scenario.onActivity(activity -> { session.setActive(true); session.loadUri(uri); });
            long deadline = SystemClock.uptimeMillis() + 45000;
            while ((reply.get() == null || !id.equals(reply.get().optString("id"))) && SystemClock.uptimeMillis() < deadline) SystemClock.sleep(25);
            JSONObject result = reply.get();
            assertNotNull("Native HTTPS DOM fixture did not respond", result);
            assertEquals(id, result.getString("id"));
            assertFalse("DOM fixture error: " + result, result.has("error"));
            return result;
        }
    }
    private static <T> T await(Handler handler, Supplier<GeckoResult<T>> operation) throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<T> value = new AtomicReference<>();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        handler.post(() -> {
            try { operation.get().accept(result -> { value.set(result); done.countDown(); }, error -> { failure.set(error); done.countDown(); }); }
            catch (Throwable error) { failure.set(error); done.countDown(); }
        });
        assertTrue("Gecko extension fixture operation timed out", done.await(60, TimeUnit.SECONDS));
        if (failure.get() != null) throw new Exception("Gecko extension fixture failed", failure.get());
        return value.get();
    }
    private static void assertValue(JSONObject state, String expected) throws Exception {
        if (expected == null) {
            assertTrue(state.toString(), state.isNull("cookie"));
            assertTrue(state.toString(), state.isNull("local"));
        } else {
            assertEquals(state.toString(), expected, state.getString("cookie"));
            assertEquals(state.toString(), expected, state.getString("local"));
        }
        // Gecko may deny CacheStorage to a private page/content script. Denial cannot expose a normal cache.
        if (!state.optString("cache", "").startsWith("unavailable:")) {
            if (expected == null) assertTrue(state.toString(), state.isNull("cache"));
            else assertEquals(state.toString(), expected, state.getString("cache"));
        }
    }

    @Test public void realNativeStorageIsIsolatedSharedOnlyWithinPrivateEpochAndDiscardedOnClose() throws Exception {
        HandlerThread worker = new HandlerThread("SnavPrivateFixture"); worker.start();
        Handler handler = new Handler(worker.getLooper());
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            AtomicReference<WebExtensionController> addonsRef = new AtomicReference<>();
            scenario.onActivity(activity -> addonsRef.set(GeckoEngineController.getRuntime().getWebExtensionController()));
            WebExtensionController addons = addonsRef.get();
            WebExtension installed = await(handler, () -> addons.ensureBuiltIn("resource://android/assets/private_storage_fixture/", "private-storage-fixture@snav.test"));
            try {
                WebExtension fixture = await(handler, () -> addons.setAllowedInPrivateBrowsing(installed, true));
                AtomicReference<GeckoEngineController> controller = new AtomicReference<>();
                AtomicReference<GeckoSession> normal = new AtomicReference<>(), first = new AtomicReference<>(), second = new AtomicReference<>(), reopened = new AtomicReference<>(), oldContextProbe = new AtomicReference<>();
                scenario.onActivity(activity -> {
                    controller.set(PrivateBrowsingTest.engine(activity));
                    normal.set(controller.get().getSession());
                    first.set(controller.get().createTabSession(true)); second.set(controller.get().createTabSession(true));
                    assertTrue(first.get().getSettings().getUsePrivateMode()); assertTrue(second.get().getSettings().getUsePrivateMode());
                    assertFalse(normal.get().getSettings().getUsePrivateMode());
                    assertEquals(first.get().getSettings().getContextId(), second.get().getSettings().getContextId());
                });
                String key = "snav_fixture_" + UUID.randomUUID().toString().replace("-", "");
                Page normalPage = new Page(scenario, normal.get(), fixture);
                try {
                    assertValue(normalPage.probe(key, "normal"), "normal");
                    Page privatePage = new Page(scenario, first.get(), fixture);
                    assertValue(privatePage.probe(key, null), null);
                    assertValue(privatePage.probe(key, "private"), "private");
                    assertValue(new Page(scenario, second.get(), fixture).probe(key, null), "private");
                    assertValue(normalPage.probe(key, null), "normal");
                    scenario.onActivity(activity -> {
                        controller.get().closeTabSession(first.get()); controller.get().closeTabSession(second.get());
                        assertFalse(first.get().isOpen()); assertFalse(second.get().isOpen());
                        reopened.set(controller.get().createTabSession(true));
                        assertNotEquals(first.get().getSettings().getContextId(), reopened.get().getSettings().getContextId());
                        oldContextProbe.set(new GeckoSession(new GeckoSessionSettings.Builder().usePrivateMode(true)
                            .contextId(first.get().getSettings().getContextId()).build()));
                        oldContextProbe.get().open(GeckoEngineController.getRuntime());
                    });
                    assertValue(new Page(scenario, reopened.get(), fixture).probe(key, null), null);
                    assertValue(new Page(scenario, oldContextProbe.get(), fixture).probe(key, null), null);
                    assertValue(normalPage.probe(key, null), "normal");
                } finally {
                    try { normalPage.probe(key, "clear"); }
                    finally { scenario.onActivity(activity -> {
                        controller.get().closeTabSession(first.get()); controller.get().closeTabSession(second.get());
                        controller.get().closeTabSession(reopened.get());
                        if (oldContextProbe.get() != null && oldContextProbe.get().isOpen()) oldContextProbe.get().close();
                    }); }
                }
            } finally { await(handler, () -> addons.uninstall(installed)); }
        } finally { worker.quitSafely(); }
    }
}
