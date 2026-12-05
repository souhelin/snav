package io.github.souhelin.snav;

import static org.junit.Assert.*;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.lang.reflect.Field;
import java.util.List;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class ExtensionManagerUiTest {
    private SharedPreferences prefs;
    private boolean hadTabs, hadActive;
    private String savedTabs;
    private int savedActive;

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

    private static Field field(Class<?> type, String name) {
        try {
            Field field = type.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
    }

    private static View findText(View view, String text) {
        if (view instanceof TextView && text.contentEquals(((TextView) view).getText())) return view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View match = findText(group.getChildAt(i), text);
                if (match != null) return match;
            }
        }
        return null;
    }

    @Test public void catalogOpensInNewBrowserTabAndXpiRemainsInMenu() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                try {
                    ExtensionManager manager = (ExtensionManager) field(MainActivity.class, "extensionManager").get(activity);
                    assertNotNull(manager);
                    MainActivity.BrowserPanel panel = manager.show();
                    assertNotNull(panel);
                    assertTrue(panel.isShowing());
                    for (String label : new String[]{"Instaladas", "Ações das extensões", "Catálogo Mozilla",
                            "Instalar arquivo XPI", "Sobre a compatibilidade"}) {
                        assertNotNull(label, findText(panel.frame, label));
                    }
                    List<?> tabs = (List<?>) field(MainActivity.class, "browserTabs").get(activity);
                    int previous = tabs.size();
                    View catalog = findText(panel.frame, "Catálogo Mozilla");
                    assertNotNull(catalog);
                    catalog.performClick();
                    assertFalse(panel.isShowing());
                    assertEquals(previous + 1, tabs.size());
                    Object newTab = tabs.get(tabs.size() - 1);
                    assertEquals(ExtensionManager.MOZILLA_CATALOG_URL, field(newTab.getClass(), "url").get(newTab));
                } catch (IllegalAccessException error) { throw new AssertionError(error); }
            });
        }
    }

    @Test public void xpiResultIsDistinctAndDoesNotDependOnLibraryStore() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                try {
                    int browserRequest = field(MainActivity.class, "REQUEST_DEFAULT_BROWSER").getInt(null);
                    assertNotEquals(browserRequest, ExtensionManager.REQUEST_XPI);
                    Field pending = field(MainActivity.class, "pendingExtensionFile");
                    Field library = field(MainActivity.class, "browserLibraryStore");
                    Object originalLibrary = library.get(activity);
                    Uri file = Uri.parse("content://example.test/extensions/test.xpi");
                    try {
                        library.set(activity, null);
                        activity.onActivityResult(browserRequest, Activity.RESULT_OK, new Intent().setData(file));
                        assertNull(pending.get(activity));
                        activity.onActivityResult(ExtensionManager.REQUEST_XPI, Activity.RESULT_CANCELED, new Intent().setData(file));
                        assertNull(pending.get(activity));
                        activity.onActivityResult(ExtensionManager.REQUEST_XPI, Activity.RESULT_OK, new Intent().setData(file));
                        assertEquals(file, pending.get(activity));
                    } finally {
                        pending.set(activity, null);
                        library.set(activity, originalLibrary);
                    }
                } catch (IllegalAccessException error) { throw new AssertionError(error); }
            });
        }
    }
}
