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
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mozilla.geckoview.ContentBlocking;
import org.mozilla.geckoview.GeckoResult;
import org.mozilla.geckoview.GeckoSession;
import org.mozilla.geckoview.WebExtension;
import org.mozilla.geckoview.WebExtensionController;

/** Real classifier/permission/HTTPS-cookie tests. No synthetic BlockEvent, TLS bypass or seeded DB. */
@RunWith(AndroidJUnit4.class)
public class TrackingProtectionGeckoTest {
    private final TrackingProtectionTest preferences = new TrackingProtectionTest();
    @Before public void before() { preferences.before(); }
    @After public void after() { preferences.after(); }
    private static <T> T await(Handler handler, Supplier<GeckoResult<T>> operation) throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<T> result = new AtomicReference<>();
        AtomicReference<Throwable> error = new AtomicReference<>();
        handler.post(() -> {
            try { operation.get().accept(value -> { result.set(value); done.countDown(); }, failure -> { error.set(failure); done.countDown(); }); }
            catch (Throwable failure) { error.set(failure); done.countDown(); }
        });
        assertTrue("Gecko operation timed out", done.await(60, TimeUnit.SECONDS));
        if (error.get() != null) throw new Exception("Gecko operation failed", error.get());
        return result.get();
    }
    private static final class Harness implements AutoCloseable {
        final ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class);
        final HandlerThread worker = new HandlerThread("SnavTrackingFixture");
        final Handler handler;
        final Handler main = new Handler(android.os.Looper.getMainLooper());
        GeckoEngineController engine;
        WebExtensionController addons;
        WebExtension fixture;
        Harness() throws Exception {
            worker.start(); handler = new Handler(worker.getLooper());
            scenario.onActivity(activity -> {
                engine = TrackingProtectionTest.engine(activity);
                addons = GeckoEngineController.getRuntime().getWebExtensionController();
            });
            try { fixture = await(handler, () -> addons.ensureBuiltIn("resource://android/assets/tracking_protection_fixture/", "tracking-protection-fixture@snav.test")); }
            catch (Exception | AssertionError error) { scenario.close(); worker.quitSafely(); throw error; }
        }
        void policy(String mode) {
            scenario.onActivity(activity -> {
                android.content.SharedPreferences prefs = activity.getSharedPreferences("Dados", 0);
                prefs.edit().putString(TrackingProtectionPolicy.MODE, mode).putBoolean(TrackingProtectionPolicy.GPC, true).commit();
                engine.applyTrackingProtection();
            });
        }
        Page page() { return page(false); }
        Page page(boolean privateMode) {
            AtomicReference<Page> page = new AtomicReference<>();
            scenario.onActivity(activity -> page.set(new Page(this, engine.createTabSession(privateMode))));
            return page.get();
        }
        @Override public void close() throws Exception {
            try { if (fixture != null) await(handler, () -> addons.uninstall(fixture)); }
            finally { scenario.close(); worker.quitSafely(); }
        }
    }
    private static final class Page {
        final Harness harness;
        final GeckoSession session;
        final AtomicReference<JSONObject> reply = new AtomicReference<>();
        final AtomicInteger blocked = new AtomicInteger();
        Page(Harness harness, GeckoSession session) {
            this.harness = harness; this.session = session;
            session.getWebExtensionController().setMessageDelegate(harness.fixture, new WebExtension.MessageDelegate() {
                @Override public GeckoResult<Object> onMessage(String app, Object message, WebExtension.MessageSender sender) {
                    if (sender.session == session && message instanceof JSONObject) reply.set((JSONObject) message);
                    return GeckoResult.fromValue(null);
                }
            }, "snavTrackingFixture");
            session.setContentBlockingDelegate(new ContentBlocking.Delegate() {
                @Override public void onContentBlocked(GeckoSession source, ContentBlocking.BlockEvent event) {
                    if (event.uri.startsWith("https://itisatracker.org/tracker.js") && event.isBlocking()) blocked.incrementAndGet();
                }
            });
        }
        JSONObject probe(String host, String operation, String key, String write) throws Exception {
            String id = UUID.randomUUID().toString();
            JSONObject request = new JSONObject().put("id", id).put("op", operation).put("key", key)
                .put("write", write == null ? JSONObject.NULL : write);
            String uri = "https://" + host + "/#snav-etp=" + URLEncoder.encode(request.toString(), "UTF-8").replace("+", "%20");
            reply.set(null); blocked.set(0);
            harness.scenario.onActivity(activity -> { session.setActive(true); session.loadUri(uri); });
            long deadline = SystemClock.uptimeMillis() + 45000;
            while ((reply.get() == null || !id.equals(reply.get().optString("id"))) && SystemClock.uptimeMillis() < deadline) SystemClock.sleep(25);
            JSONObject result = reply.get();
            assertNotNull("HTTPS DOM fixture did not respond", result);
            assertEquals("Stale DOM fixture response", id, result.getString("id"));
            return result;
        }
        GeckoSession.PermissionDelegate.ContentPermission permission() {
            AtomicReference<GeckoSession.PermissionDelegate.ContentPermission> permission = new AtomicReference<>();
            harness.scenario.onActivity(activity -> permission.set(harness.engine.getTrackingPermission(session)));
            assertNotNull("Gecko did not provide its tracking permission", permission.get());
            return permission.get();
        }
    }

    @Test public void nativeClassifierBlocksInNormalAndStrictAndSiteExceptionDoesNotDisableOtherSites() throws Exception {
        String key = "snav_etp_" + UUID.randomUUID().toString().replace("-", "");
        try (Harness harness = new Harness()) {
            Page page = harness.page();
            int countBefore = await(harness.main, () -> harness.engine.getTrackingStatistics());
            for (String mode : new String[]{TrackingProtectionPolicy.NORMAL, TrackingProtectionPolicy.STRICT}) {
                harness.policy(mode);
                page.probe("example.com", "tracker", key, null);
                assertTrue("No actual native tracking block in " + mode, page.blocked.get() > 0);
            }
            GeckoSession.PermissionDelegate.ContentPermission permission = page.permission();
            try {
                harness.scenario.onActivity(activity -> harness.engine.setTrackingException(page.session, permission, true));
                // Navigate away and back: do not race an asynchronous reload with a hash change.
                page.probe("example.org", "cookie", key, null);
                page.probe("example.com", "tracker", key, null);
                assertEquals(GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW, page.permission().value);
                assertEquals("Site exception still blocked the same tracker", 0, page.blocked.get());
                assertTrue(await(harness.main, () -> harness.engine.getTrackingExceptions()).stream()
                    .anyMatch(p -> p.uri.contains("example.com")));
                assertTrue(await(harness.main, () -> harness.engine.getSitePermissions("https://example.com/")).stream()
                    .anyMatch(p -> p.permission == GeckoSession.PermissionDelegate.PERMISSION_TRACKING
                        && p.value == GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW));
                harness.scenario.recreate();
                harness.scenario.onActivity(activity -> harness.engine = TrackingProtectionTest.engine(activity));
                Page restored = harness.page();
                restored.probe("example.com", "tracker", key, null);
                assertEquals(GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW, restored.permission().value);
                assertEquals(0, restored.blocked.get());
                Page other = harness.page();
                other.probe("example.net", "tracker", key, null);
                assertTrue("An exception disabled protection for another domain", other.blocked.get() > 0);
                harness.scenario.onActivity(activity -> {
                    assertEquals(ContentBlocking.EtpLevel.STRICT, GeckoEngineController.getRuntime().getSettings().getContentBlocking().getEnhancedTrackingProtectionLevel());
                    harness.engine.setTrackingException(restored.session, harness.engine.getTrackingPermission(restored.session), false);
                });
                restored.probe("example.org", "cookie", key, null);
                restored.probe("example.com", "tracker", key, null);
                assertTrue("Removing exception did not restore native blocking", restored.blocked.get() > 0);
                assertTrue("Real native blocks were not recorded by the database",
                    await(harness.main, () -> harness.engine.getTrackingStatistics()) > countBefore);
            } finally {
                harness.scenario.onActivity(activity -> harness.engine.setSitePermission(permission, permission.value));
            }
        }
    }

    @Test public void nativeDatabaseDoesNotPersistPrivateTrackingEvents() throws Exception {
        String key = "snav_etp_" + UUID.randomUUID().toString().replace("-", "");
        try (Harness harness = new Harness()) {
            harness.policy(TrackingProtectionPolicy.NORMAL);
            WebExtension installed = harness.fixture;
            harness.fixture = await(harness.handler, () -> harness.addons.setAllowedInPrivateBrowsing(installed, true));
            int before = await(harness.main, () -> harness.engine.getTrackingStatistics());
            Page privatePage = harness.page(true);
            privatePage.probe("example.com", "tracker", key, null);
            assertTrue("No real private tracking block", privatePage.blocked.get() > 0);
            int after = await(harness.main, () -> harness.engine.getTrackingStatistics());
            assertEquals("Private events were persisted in the normal statistics database", before, after);
        }
    }

    @Test public void firstPartyCookieWorksButThirdPartyCookieIsPartitionedAcrossTopLevelSitesAndTabs() throws Exception {
        String key = "snav_etp_" + UUID.randomUUID().toString().replace("-", "");
        try (Harness harness = new Harness()) {
            harness.policy(TrackingProtectionPolicy.NORMAL);
            Page a = harness.page(), b = harness.page(), direct = harness.page();
            try {
                JSONObject first = a.probe("example.com", "frame", key, "siteA");
                assertEquals("Third-party cookie did not work in its own partition", "siteA", first.getString("cookie"));
                assertTrue("Native GPC did not reach the DOM", first.getBoolean("gpc"));
                assertTrue("Cookie leaked across top-level sites", b.probe("example.net", "frame", key, null).isNull("cookie"));
                assertTrue("Partitioned cookie leaked to first-party jar", direct.probe("example.org", "cookie", key, null).isNull("cookie"));
                assertEquals("firstParty", direct.probe("example.org", "cookie", key, "firstParty").getString("cookie"));
                assertEquals("siteA", a.probe("example.com", "frame", key, null).getString("cookie"));
                harness.policy(TrackingProtectionPolicy.STRICT);
                assertEquals("siteA", a.probe("example.com", "frame", key, null).getString("cookie"));
                assertEquals("firstParty", direct.probe("example.org", "cookie", key, null).getString("cookie"));
            } finally {
                a.probe("example.com", "frame", key, "clear");
                b.probe("example.net", "frame", key, "clear");
                direct.probe("example.org", "cookie", key, "clear");
            }
        }
    }
}
