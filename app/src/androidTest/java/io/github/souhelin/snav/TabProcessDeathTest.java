package io.github.souhelin.snav;

import static org.junit.Assert.*;
import static io.github.souhelin.snav.TabPersistenceTest.*;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mozilla.geckoview.GeckoSession;

/** Two separate instrumentation invocations with a host-driven SIGKILL between them. */
@RunWith(AndroidJUnit4.class)
public class TabProcessDeathTest {
    private static final String A = "https://example.com/#snav-process-a", B = "https://example.com/#snav-process-b";
    private static final String C = "https://example.com/#snav-process-c", D = "https://example.com/#snav-process-d";

    @Test public void seed() throws Exception {
        new PrivateBrowsingTest().notificationsAllowed();
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            load(scenario, A); load(scenario, B);
            scenario.onActivity(a -> call(a, "createBrowserTab"));
            load(scenario, C); load(scenario, D);
            scenario.onActivity(a -> {
                call(a, "moveBrowserTab", 0, 1); // Selected tab follows its object to index zero.
                try {
                    java.lang.reflect.Field desktop = tabs(a).get(0).getClass().getDeclaredField("desktopMode");
                    desktop.setAccessible(true); desktop.setBoolean(tabs(a).get(0), true);
                } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
                engine(a).setDesktopMode(true);
                PrivateBrowsingTest.open(a);
                call(a, "switchBrowserTab", 0);
            });
            assertEquals(2, checkpoint(scenario).size());
            scenario.onActivity(a -> {
                try {
                    JSONArray expected = new JSONArray();
                    for (Object tab : tabs(a)) if (!(Boolean) field(tab, "privateMode"))
                        expected.put(new JSONObject().put("id", field(tab, "id")).put("url", field(tab, "url")));
                    a.getSharedPreferences("snav_process_test", 0).edit().putString("expected", expected.toString()).commit();
                } catch (org.json.JSONException error) { throw new AssertionError(error); }
            });
        }
    }

    @Test public void restore() throws Exception {
        JSONArray expected = new JSONArray(PrivateBrowsingTest.context().getSharedPreferences("snav_process_test", 0).getString("expected", "[]"));
        assertEquals("Run the host-driven seed phase first", 2, expected.length());
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            await(scenario, a -> at(a, D) && engine(a).canGoBack(), "Selected history did not survive process death");
            GeckoSession[] selected = new GeckoSession[1];
            scenario.onActivity(a -> {
                assertEquals(2, tabs(a).size()); assertEquals(0, field(a, "activeBrowserTab"));
                for (int i = 0; i < 2; i++) {
                    try { assertEquals(expected.getJSONObject(i).getString("id"), field(tabs(a).get(i), "id")); }
                    catch (org.json.JSONException error) { throw new AssertionError(error); }
                    assertFalse((Boolean) field(tabs(a).get(i), "privateMode"));
                }
                assertTrue((Boolean) field(tabs(a).get(0), "desktopMode"));
                assertFalse(engine(a).getSession().getSettings().getUsePrivateMode());
                assertNull("Background tab must stay lazy until selected", field(tabs(a).get(1), "geckoSession"));
                selected[0] = engine(a).getSession();
                engine(a).goBack();
            });
            await(scenario, a -> C.equals(engine(a).getCurrentUri()) && engine(a).canGoForward(), "Selected restored Back failed");
            scenario.onActivity(a -> call(a, "switchBrowserTab", 1));
            await(scenario, a -> at(a, B) && engine(a).canGoBack(), "Background native history did not restore");
            scenario.onActivity(a -> {
                assertNotSame(selected[0], engine(a).getSession());
                engine(a).goBack();
            });
            await(scenario, a -> A.equals(engine(a).getCurrentUri()), "Background restored Back failed");
            scenario.onActivity(a -> {
                call(a, "switchBrowserTab", 0);
                assertSame(selected[0], engine(a).getSession()); assertEquals(C, engine(a).getCurrentUri());
                assertTrue(((java.util.List<?>) field(a, "recentlyClosedTabs")).isEmpty());
            });
        } finally { PrivateBrowsingTest.context().getSharedPreferences("snav_process_test", 0).edit().clear().commit(); }
    }
}
