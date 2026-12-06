package io.github.souhelin.snav;

import static org.junit.Assert.*;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.view.View;
import android.view.ViewGroup;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.graphics.ColorUtils;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.materialswitch.MaterialSwitch;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class SettingsThemePersistenceTest {
    @SuppressWarnings("unchecked")
    private static Map<String, android.widget.LinearLayout> categories(MainActivity activity) {
        try { Field f = MainActivity.class.getDeclaredField("settingsCategories"); f.setAccessible(true); return (Map<String, android.widget.LinearLayout>) f.get(activity); }
        catch (Exception error) { throw new AssertionError(error); }
    }
    private static MaterialSwitch toggle(View view, String title) {
        if (view instanceof MaterialSwitch && title.contentEquals(((MaterialSwitch) view).getText())) return (MaterialSwitch) view;
        if (view instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) {
            MaterialSwitch found = toggle(((ViewGroup) view).getChildAt(i), title);
            if (found != null) return found;
        }
        return null;
    }
    private static void screen(MainActivity activity) {
        try { Method m = MainActivity.class.getDeclaredMethod("showScreen", int.class); m.setAccessible(true); m.invoke(activity, 3); }
        catch (Exception error) { throw new AssertionError(error); }
    }

    @Test public void categoriesUseSemanticColorsInLightAndDarkThemes() {
        int old = AppCompatDelegate.getDefaultNightMode();
        try {
            for (int mode : new int[]{AppCompatDelegate.MODE_NIGHT_NO, AppCompatDelegate.MODE_NIGHT_YES}) {
                InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> AppCompatDelegate.setDefaultNightMode(mode));
                try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
                    scenario.onActivity(activity -> {
                        screen(activity);
                        int night = activity.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
                        assertEquals(mode == AppCompatDelegate.MODE_NIGHT_YES ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO, night);
                        int surface = MaterialColors.getColor(activity, com.google.android.material.R.attr.colorSurface, 0);
                        int text = MaterialColors.getColor(activity, com.google.android.material.R.attr.colorOnSurface, 0);
                        assertTrue(ColorUtils.calculateContrast(text, surface) >= 4.5);
                        assertNotNull(activity.findViewById(R.id.settings_toolbar));
                        for (int id : new int[]{R.id.linear_limpar_dados2, R.id.button_extensions, R.id.checkbox_brilho}) {
                            View control = activity.findViewById(id);
                            assertEquals("Altura acompanha conteúdo/escala de fonte", ViewGroup.LayoutParams.WRAP_CONTENT, control.getLayoutParams().height);
                            assertTrue("Alvo de toque não deve encolher", control.getMinimumHeight() >= Math.round(56 * activity.getResources().getDisplayMetrics().density));
                        }
                        for (Map.Entry<String, android.widget.LinearLayout> category : categories(activity).entrySet()) {
                            assertEquals(View.GONE, category.getValue().getVisibility());
                            assertEquals(ViewGroup.LayoutParams.WRAP_CONTENT, category.getValue().getLayoutParams().height);
                        }
                    });
                }
            }
        } finally {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> AppCompatDelegate.setDefaultNightMode(old));
        }
    }

    @Test public void movedControlsKeepExistingPreferenceKeysAndValuesAcrossActivities() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        SharedPreferences prefs = context.getSharedPreferences("Dados", 0);
        String[] keys = {"brilho", "do_not_track", "allow_site_notifications"};
        Map<String, ?> before = prefs.getAll();
        boolean dimmed = !"ativado".equals(prefs.getString("brilho", ""));
        boolean dnt = !prefs.getBoolean("do_not_track", false);
        boolean notifications = !prefs.getBoolean("allow_site_notifications", true);
        try {
            try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
                scenario.onActivity(activity -> {
                    Map<String, android.widget.LinearLayout> categories = categories(activity);
                    ((MaterialSwitch) activity.findViewById(R.id.checkbox_brilho)).setChecked(dimmed);
                    toggle(categories.get("Privacidade"), "Do Not Track").setChecked(dnt);
                    toggle(categories.get("Notificações"), "Notificações de sites").setChecked(notifications);
                    assertNotNull(toggle(categories.get("Segurança"), "Câmera"));
                    assertNotNull(toggle(categories.get("Avançado"), "JavaScript"));
                    assertNull(toggle(categories.get("Privacidade"), "JavaScript"));
                    assertEquals(dimmed ? "ativado" : "desativado", prefs.getString("brilho", ""));
                    assertEquals(dnt, prefs.getBoolean("do_not_track", false));
                    assertEquals(notifications, prefs.getBoolean("allow_site_notifications", true));
                });
            }
            try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
                scenario.onActivity(activity -> {
                    assertEquals(dimmed, ((MaterialSwitch) activity.findViewById(R.id.checkbox_brilho)).isChecked());
                    assertEquals(dnt, toggle(categories(activity).get("Privacidade"), "Do Not Track").isChecked());
                    assertEquals(notifications, toggle(categories(activity).get("Notificações"), "Notificações de sites").isChecked());
                });
            }
        } finally {
            SharedPreferences.Editor editor = prefs.edit();
            for (String key : keys) {
                if (!before.containsKey(key)) editor.remove(key);
                else if (before.get(key) instanceof Boolean) editor.putBoolean(key, (Boolean) before.get(key));
                else editor.putString(key, (String) before.get(key));
            }
            editor.commit();
        }
    }
}
