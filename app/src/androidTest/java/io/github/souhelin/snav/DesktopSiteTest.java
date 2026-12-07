package io.github.souhelin.snav;

import static org.junit.Assert.*;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;
import android.view.ViewGroup;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.materialswitch.MaterialSwitch;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mozilla.geckoview.GeckoSession;
import org.mozilla.geckoview.GeckoSessionSettings;

@RunWith(AndroidJUnit4.class)
public class DesktopSiteTest {
    private SharedPreferences prefs;
    private String savedTabs;
    private int savedActive;
    private boolean hadTabs;
    private boolean hadActive;

    @Before public void prepare() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        prefs = context.getSharedPreferences("Dados", Context.MODE_PRIVATE);
        hadTabs = prefs.contains("browser_tabs_v1");
        hadActive = prefs.contains("browser_active_tab_v1");
        savedTabs = prefs.getString("browser_tabs_v1", null);
        savedActive = prefs.getInt("browser_active_tab_v1", 0);
        prefs.edit().remove("browser_tabs_v1").remove("browser_active_tab_v1").commit();
    }

    @After public void restore() {
        SharedPreferences.Editor edit = prefs.edit();
        if (hadTabs) edit.putString("browser_tabs_v1", savedTabs); else edit.remove("browser_tabs_v1");
        if (hadActive) edit.putInt("browser_active_tab_v1", savedActive); else edit.remove("browser_active_tab_v1");
        edit.commit();
    }

    private static Object field(Object instance, String name) {
        try {
            Field field = instance.getClass().getDeclaredField(name);
            field.setAccessible(true);
            return field.get(instance);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    private static void invoke(MainActivity activity, String method, Class<?>[] types, Object... args) {
        try {
            Method target = MainActivity.class.getDeclaredMethod(method, types);
            target.setAccessible(true);
            target.invoke(activity, args);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    private static MaterialSwitch findDesktopSwitch(View view) {
        if (view instanceof MaterialSwitch && "Site de computador".contentEquals(((MaterialSwitch) view).getText())) {
            return (MaterialSwitch) view;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                MaterialSwitch found = findDesktopSwitch(group.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    private static MaterialSwitch openMenu(MainActivity activity) {
        invoke(activity, "showMenuBottomSheet", new Class<?>[0]);
        BottomSheetDialog sheet = (BottomSheetDialog) field(activity, "activeMenuSheet");
        assertNotNull(sheet);
        View root = sheet.findViewById(com.google.android.material.R.id.design_bottom_sheet);
        assertNotNull(root);
        MaterialSwitch toggle = findDesktopSwitch(root);
        assertNotNull(toggle);
        return toggle;
    }

    private static void simulateLoadedPage(MainActivity activity, GeckoSession session) {
        invoke(activity, "showScreen", new Class<?>[]{int.class}, 2);
        session.getNavigationDelegate().onLocationChange(session,
            "https://example.com/article", Collections.emptyList(), false);
        activity.findViewById(R.id.vazio).setVisibility(View.GONE);
        View error = (View) field(activity, "pageErrorView");
        if (error != null) error.setVisibility(View.GONE);
        session.getProgressDelegate().onPageStop(session, true);
    }

    private static void assertMode(GeckoSession session, boolean desktop) {
        assertEquals(desktop ? GeckoSessionSettings.USER_AGENT_MODE_DESKTOP : GeckoSessionSettings.USER_AGENT_MODE_MOBILE,
            session.getSettings().getUserAgentMode());
        assertEquals(desktop ? GeckoSessionSettings.VIEWPORT_MODE_DESKTOP : GeckoSessionSettings.VIEWPORT_MODE_MOBILE,
            session.getSettings().getViewportMode());
    }

    @Test public void toggleConfiguresOnlyCurrentTabAndRestoresAfterRecreation() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                GeckoEngineController engine = (GeckoEngineController) field(activity, "geckoEngine");
                GeckoSession first = engine.getSession();
                assertMode(first, false);
                simulateLoadedPage(activity, first);
                MaterialSwitch toggle = openMenu(activity);
                assertTrue(toggle.isEnabled());
                assertFalse(toggle.isChecked());
                toggle.performClick();
                assertMode(first, true);
                assertTrue(prefs.getString("browser_tabs_v1", "").contains("\"desktop_mode\":true"));

                invoke(activity, "createBrowserTab", new Class<?>[]{String.class}, (Object) null);
                GeckoSession second = engine.getSession();
                assertNotSame(first, second);
                assertMode(second, false);
                assertMode(first, true);
                invoke(activity, "switchBrowserTab", new Class<?>[]{int.class}, 0);
                assertSame(first, engine.getSession());
                assertMode(engine.getSession(), true);
            });
            scenario.recreate();
            scenario.onActivity(activity -> {
                GeckoEngineController engine = (GeckoEngineController) field(activity, "geckoEngine");
                assertMode(engine.getSession(), true);
                invoke(activity, "switchBrowserTab", new Class<?>[]{int.class}, 1);
                assertMode(engine.getSession(), false);
                invoke(activity, "switchBrowserTab", new Class<?>[]{int.class}, 0);
                assertMode(engine.getSession(), true);
                simulateLoadedPage(activity, engine.getSession());
                MaterialSwitch toggle = openMenu(activity);
                assertTrue(toggle.isChecked());
                toggle.performClick();
                assertMode(engine.getSession(), false);
                assertFalse(prefs.getString("browser_tabs_v1", "").contains("\"desktop_mode\":true"));
            });
        }
    }

    @Test public void staleMenuCannotChangeAnotherTab() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                GeckoEngineController engine = (GeckoEngineController) field(activity, "geckoEngine");
                GeckoSession first = engine.getSession();
                simulateLoadedPage(activity, first);
                MaterialSwitch stale = openMenu(activity);
                assertTrue(stale.isEnabled());
                invoke(activity, "createBrowserTab", new Class<?>[]{String.class}, (Object) null);
                GeckoSession second = engine.getSession();
                stale.performClick();
                assertMode(first, false);
                assertMode(second, false);
            });
        }
    }

    @Test public void persistedTabModeAppliesToNewSessionOnLaunch() {
        prefs.edit().putString("browser_tabs_v1",
            "[{\"title\":\"Artigo\",\"url\":\"https://example.com/article\",\"desktop_mode\":true}]")
            .putInt("browser_active_tab_v1", 0).commit();
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                GeckoEngineController engine = (GeckoEngineController) field(activity, "geckoEngine");
                assertMode(engine.getSession(), true);
                invoke(activity, "createBrowserTab", new Class<?>[]{String.class}, (Object) null);
                assertMode(engine.getSession(), false);
            });
        }
    }

    @Test public void blankPageDisablesToggleAndClosingLastTabResetsMode() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                GeckoEngineController engine = (GeckoEngineController) field(activity, "geckoEngine");
                invoke(activity, "showScreen", new Class<?>[]{int.class}, 2);
                MaterialSwitch toggle = openMenu(activity);
                assertFalse(toggle.isEnabled());
                assertFalse(toggle.isChecked());
                ((BottomSheetDialog) field(activity, "activeMenuSheet")).dismiss();
                simulateLoadedPage(activity, engine.getSession());
                openMenu(activity).performClick();
                assertMode(engine.getSession(), true);
                invoke(activity, "closeBrowserTab", new Class<?>[]{int.class}, 0);
                assertMode(engine.getSession(), false);
                assertFalse(prefs.getString("browser_tabs_v1", "").contains("\"desktop_mode\":true"));
            });
        }
    }
}
