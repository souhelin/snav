package io.github.souhelin.snav;

import static org.junit.Assert.*;

import android.graphics.Rect;
import android.view.View;
import android.widget.LinearLayout;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.material.search.SearchBar;
import com.google.android.material.search.SearchView;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class SettingsSearchTest {
    private static Object invoke(MainActivity activity, String name, Class<?>[] types, Object... args) {
        try {
            Method method = MainActivity.class.getDeclaredMethod(name, types);
            method.setAccessible(true);
            return method.invoke(activity, args);
        } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
    }

    @Test public void matchingIgnoresAccentsCaseAndWordOrderWithoutInventingSettings() {
        SettingsSearchController.Entry entry = new SettingsSearchController.Entry("Escurecer páginas", "Aparência", "", () -> {});
        List<SettingsSearchController.Entry> entries = Arrays.asList(entry);
        assertEquals(Arrays.asList(entry), SettingsSearchController.matching(entries, "  PAGINAS aparência  "));
        assertTrue(SettingsSearchController.matching(entries, "páginas senhas").isEmpty());
        assertTrue(SettingsSearchController.matching(entries, "   ").isEmpty());
        assertTrue(SettingsSearchController.matching(entries, "preenchimento automático").isEmpty());
    }

    @SuppressWarnings("unchecked")
    @Test public void bottomMd3SearchFindsNestedSettingWithoutChangingItsValue() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> invoke(activity, "showScreen", new Class<?>[]{int.class}, 3));
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                SearchBar bar = activity.findViewById(R.id.settings_search_bar);
                SearchView search = activity.findViewById(R.id.settings_search_view);
                assertNotNull(bar); assertNotNull(search);
                Rect barBounds = new Rect(), listBounds = new Rect();
                assertTrue(bar.getGlobalVisibleRect(barBounds));
                assertTrue(activity.findViewById(R.id.vscroll1).getGlobalVisibleRect(listBounds));
                assertTrue("Barra fica abaixo da lista rolável", barBounds.top >= listBounds.bottom);
                Map<String, ?> before = new HashMap<>(activity.getSharedPreferences("Dados", 0).getAll());
                List<SettingsSearchController.Entry> entries = (List<SettingsSearchController.Entry>) invoke(
                    activity, "settingsSearchEntries", new Class<?>[0]);
                List<SettingsSearchController.Entry> found = SettingsSearchController.matching(entries, "escurecer paginas");
                assertEquals("Índice deve alcançar o controle, não somente o cartão pai", 1, found.size());
                assertEquals("Escurecer páginas", found.get(0).title);
                assertTrue(SettingsSearchController.matching(entries, "senhas").isEmpty());
                search.setVisible(true);
                search.getEditText().setText("escurecer paginas");
                LinearLayout results = activity.findViewById(R.id.settings_search_results);
                assertEquals(2, results.getChildCount());
                assertTrue(results.getChildAt(1) instanceof com.google.android.material.button.MaterialButton);
                results.getChildAt(1).performClick();
                assertFalse(search.isShowing());
                assertEquals("", search.getText().toString());
                assertEquals(View.VISIBLE, activity.findViewById(R.id.tools_appearance).getVisibility());
                assertEquals(before, activity.getSharedPreferences("Dados", 0).getAll());
                activity.onBackPressed();
                assertSame(activity.findViewById(R.id.linear33), activity.findViewById(R.id.tools_appearance).getParent());
                search.setVisible(true);
                search.getEditText().setText("xyzconfiguracaoinexistente");
                assertEquals(1, results.getChildCount());
                activity.onBackPressed();
                assertEquals(View.VISIBLE, activity.findViewById(R.id.tela3).getVisibility());
            });
        }
    }
}
