package io.github.souhelin.snav;

import static org.junit.Assert.*;

import android.os.Bundle;
import android.os.SystemClock;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mozilla.geckoview.GeckoSession;

@RunWith(AndroidJUnit4.class)
public class TabPersistenceTest {
    private final PrivateBrowsingTest prefs = new PrivateBrowsingTest();
    @Before public void before() { prefs.notificationsAllowed(); }
    @After public void after() { prefs.restoreTabs(); }
    static Object field(Object target, String name) { return PrivateBrowsingTest.field(target, name); }
    static GeckoEngineController engine(MainActivity a) { return PrivateBrowsingTest.engine(a); }
    static List<?> tabs(MainActivity a) { return (List<?>) field(a, "browserTabs"); }
    static void call(MainActivity a, String name, int... args) {
        Class<?>[] types = new Class<?>[args.length]; Object[] values = new Object[args.length];
        for (int i = 0; i < args.length; i++) { types[i] = int.class; values[i] = args[i]; }
        PrivateBrowsingTest.invoke(a, name, types, values);
    }
    static void await(ActivityScenario<MainActivity> scenario, Predicate<MainActivity> condition, String message) {
        long deadline = SystemClock.uptimeMillis() + 60000;
        AtomicBoolean ready = new AtomicBoolean();
        do {
            scenario.onActivity(a -> ready.set(condition.test(a)));
            if (ready.get()) return;
            SystemClock.sleep(50);
        } while (SystemClock.uptimeMillis() < deadline);
        fail(message);
    }
    static boolean at(MainActivity a, String url) {
        return url.equals(engine(a).getCurrentUri()) && TabStateStore.matches(engine(a).getSessionState(), url);
    }
    static void load(ActivityScenario<MainActivity> scenario, String url) {
        scenario.onActivity(a -> engine(a).loadUri(url, false));
        await(scenario, a -> at(a, url), "Native snapshot did not arrive for test page " + url);
    }
    static Map<String, TabStateStore.Entry> checkpoint(ActivityScenario<MainActivity> scenario) throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<Map<String, TabStateStore.Entry>> saved = new AtomicReference<>();
        scenario.onActivity(a -> {
            call(a, "checkpointBrowserTabs");
            // Serialized after all previously enqueued writes: reads the actual encrypted file.
            new TabStateStore(a).load(entries -> { saved.set(entries); done.countDown(); });
        });
        assertTrue("Checkpoint I/O timed out", done.await(30, TimeUnit.SECONDS));
        return saved.get();
    }

    @Test public void stableIdsDesktopOrderAndNativeHistorySurviveActivityRecreation() throws Exception {
        String first = "https://example.com/#snav-persist-one", second = "https://example.com/#snav-persist-two";
        String[] id = new String[1]; GeckoSession[] previous = new GeckoSession[1];
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            load(scenario, first); load(scenario, second);
            scenario.onActivity(a -> {
                id[0] = (String) field(tabs(a).get(0), "id"); previous[0] = engine(a).getSession();
                Bundle bundle = new Bundle();
                PrivateBrowsingTest.invoke(a, "onSaveInstanceState", new Class<?>[]{Bundle.class}, bundle);
                assertFalse(bundle.containsKey("snav_gecko_session_state"));
                for (Bundle tab : bundle.<Bundle>getParcelableArrayList("snav_browser_tabs")) assertFalse(tab.containsKey("state"));
            });
            Map<String, TabStateStore.Entry> saved = checkpoint(scenario);
            assertEquals(1, saved.size()); assertTrue(TabStateStore.matches(saved.get(id[0]).state, second));
            File encrypted = new File(PrivateBrowsingTest.context().getNoBackupFilesDir(), "tab-checkpoints-v1.enc");
            byte[] bytes = new byte[(int) encrypted.length()];
            try (FileInputStream input = new FileInputStream(encrypted)) { assertEquals(bytes.length, input.read(bytes)); }
            assertFalse(new String(bytes, java.nio.charset.StandardCharsets.UTF_8).contains("snav-persist-two"));
            scenario.recreate();
            await(scenario, a -> at(a, second) && engine(a).canGoBack(), "History was not restored after recreation");
            scenario.onActivity(a -> {
                assertEquals(android.view.View.VISIBLE, a.findViewById(R.id.tela2).getVisibility());
                assertEquals(id[0], field(tabs(a).get(0), "id"));
                assertNotSame(previous[0], engine(a).getSession()); assertFalse(previous[0].isOpen());
                engine(a).goBack();
            });
            await(scenario, a -> first.equals(engine(a).getCurrentUri()) && engine(a).canGoForward(), "Restored Back/Forward history failed");
        }
    }

    @Test public void migrationFiltersInvalidMetadataCapsTabsAndKeepsLogicalSelection() throws Exception {
        JSONArray items = new JSONArray(); String selected = java.util.UUID.randomUUID().toString();
        items.put(new JSONObject().put("id", "bad").put("url", "javascript:alert(1)"));
        items.put(new JSONObject().put("id", "private").put("url", "https://secret.test/").put("private_mode", true));
        for (int i = 0; i < 14; i++) items.put(new JSONObject().put("id", i == 3 ? selected : "legacy")
            .put("title", "Tab " + i).put("url", "").put("desktop_mode", i == 3));
        PrivateBrowsingTest.context().getSharedPreferences("Dados", 0).edit()
            .putString("browser_tabs_v1", items.toString()).putString("browser_active_tab_id_v2", selected).commit();
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(a -> {
                assertTrue(tabs(a).size() <= 12);
                assertEquals(selected, field(tabs(a).get((Integer) field(a, "activeBrowserTab")), "id"));
                assertEquals(org.mozilla.geckoview.GeckoSessionSettings.USER_AGENT_MODE_DESKTOP,
                    engine(a).getSession().getSettings().getUserAgentMode());
                java.util.Set<String> ids = new java.util.HashSet<>();
                for (Object tab : tabs(a)) {
                    assertTrue(ids.add((String) field(tab, "id")));
                    java.util.UUID.fromString((String) field(tab, "id"));
                    assertFalse((Boolean) field(tab, "privateMode"));
                }
            });
        }
    }

    @Test public void userNavigationWinsOverAnOutstandingDiskRestore() throws Exception {
        String requested = "https://example.com/#snav-persist-user-request";
        PrivateBrowsingTest.context().getSharedPreferences("Dados", 0).edit().putString("browser_tabs_v1",
            new JSONArray().put(new JSONObject().put("id", java.util.UUID.randomUUID().toString())
                .put("url", "https://example.com/#snav-persist-old-request")).toString()).commit();
        java.lang.reflect.Field io = TabStateStore.class.getDeclaredField("IO"); io.setAccessible(true);
        java.util.concurrent.ExecutorService executor = (java.util.concurrent.ExecutorService) io.get(null);
        CountDownLatch blocked = new CountDownLatch(1), release = new CountDownLatch(1);
        executor.execute(() -> {
            blocked.countDown();
            try { release.await(30, TimeUnit.SECONDS); }
            catch (InterruptedException error) { Thread.currentThread().interrupt(); }
        });
        assertTrue(blocked.await(30, TimeUnit.SECONDS));
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(a -> {
                assertTrue((Boolean) field(tabs(a).get(0), "restorePending"));
                PrivateBrowsingTest.invoke(a, "loadUrlWithPrivacyHeaders", new Class<?>[]{String.class}, requested);
                assertFalse((Boolean) field(tabs(a).get(0), "restorePending"));
            });
            release.countDown();
            await(scenario, a -> at(a, requested), "Disk restore overwrote the newer user request");
        } finally { release.countDown(); }
    }

    @Test public void switchingTabsBeforeDiskReadStillRestoresTheAlreadyCreatedSessions() throws Exception {
        String first = "https://example.com/#snav-persist-delayed-first", second = "https://example.com/#snav-persist-delayed-second";
        JSONArray saved = new JSONArray();
        for (String url : new String[]{first, second}) saved.put(new JSONObject().put("id", java.util.UUID.randomUUID().toString()).put("url", url));
        PrivateBrowsingTest.context().getSharedPreferences("Dados", 0).edit().putString("browser_tabs_v1", saved.toString())
            .putInt("browser_active_tab_v1", 0).remove("browser_active_tab_id_v2").commit();
        java.lang.reflect.Field io = TabStateStore.class.getDeclaredField("IO"); io.setAccessible(true);
        CountDownLatch blocked = new CountDownLatch(1), release = new CountDownLatch(1);
        ((java.util.concurrent.ExecutorService) io.get(null)).execute(() -> {
            blocked.countDown();
            try { release.await(30, TimeUnit.SECONDS); }
            catch (InterruptedException error) { Thread.currentThread().interrupt(); }
        });
        assertTrue(blocked.await(30, TimeUnit.SECONDS));
        GeckoSession[] original = new GeckoSession[1];
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(a -> {
                original[0] = engine(a).getSession();
                call(a, "switchBrowserTab", 1);
                assertTrue((Boolean) field(tabs(a).get(1), "restorePending"));
            });
            release.countDown();
            await(scenario, a -> at(a, second), "Selected pending tab did not restore");
            scenario.onActivity(a -> call(a, "switchBrowserTab", 0));
            await(scenario, a -> at(a, first), "Already-created background session stayed blank after disk read");
            scenario.onActivity(a -> {
                assertSame(original[0], engine(a).getSession());
                assertFalse((Boolean) field(tabs(a).get(0), "needsRestore"));
            });
        } finally { release.countDown(); }
    }

    @Test public void corruptedCheckpointCannotRestoreAndMetadataStillLoads() throws Exception {
        String[] savedId = new String[1];
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(a -> savedId[0] = (String) field(tabs(a).get(0), "id"));
            checkpoint(scenario);
        }
        // Drain the destruction checkpoint before simulating corruption.
        CountDownLatch drained = new CountDownLatch(1);
        TabStateStore store = new TabStateStore(PrivateBrowsingTest.context());
        store.load(entries -> drained.countDown()); assertTrue(drained.await(30, TimeUnit.SECONDS));
        File file = new File(PrivateBrowsingTest.context().getNoBackupFilesDir(), "tab-checkpoints-v1.enc");
        byte[] tampered = new byte[(int) file.length()];
        try (FileInputStream input = new FileInputStream(file)) { assertEquals(tampered.length, input.read(tampered)); }
        assertTrue(tampered.length > 29);
        tampered[tampered.length - 1] ^= 1; // Real GCM authentication failure, not just malformed JSON.
        try (FileOutputStream output = new FileOutputStream(file)) { output.write(tampered); }
        CountDownLatch loaded = new CountDownLatch(1);
        AtomicReference<Map<String, TabStateStore.Entry>> result = new AtomicReference<>();
        store.load(entries -> { result.set(entries); loaded.countDown(); });
        assertTrue(loaded.await(30, TimeUnit.SECONDS)); assertTrue(result.get().isEmpty());
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            await(scenario, a -> !(Boolean) field(tabs(a).get(0), "restorePending"), "Corruption stalled restoration");
            scenario.onActivity(a -> {
                assertEquals(1, tabs(a).size());
                assertEquals(savedId[0], field(tabs(a).get(0), "id"));
            });
        }
        store.close();
    }

    @Test public void privateTabsNeverEnterEncryptedCheckpointAndClearDropsOldIds() throws Exception {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            load(scenario, "https://example.com/#snav-persist-normal");
            String[] normal = new String[1], secret = new String[1];
            scenario.onActivity(a -> {
                normal[0] = (String) field(tabs(a).get(0), "id");
                PrivateBrowsingTest.open(a); secret[0] = (String) field(tabs(a).get(1), "id");
            });
            load(scenario, "https://example.com/#snav-persist-private");
            Map<String, TabStateStore.Entry> entries = checkpoint(scenario);
            assertTrue(entries.containsKey(normal[0])); assertFalse(entries.containsKey(secret[0]));
            scenario.onActivity(a -> { a.closePrivateBrowsing(); call(a, "closeAllBrowserTabs"); });
            assertTrue(checkpoint(scenario).isEmpty());
        }
    }
}
