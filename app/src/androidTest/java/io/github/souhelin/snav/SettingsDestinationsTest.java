package io.github.souhelin.snav;

import static org.junit.Assert.*;

import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.google.android.material.materialswitch.MaterialSwitch;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import org.junit.Test;
import org.junit.runner.RunWith;

/** UI regressions for existing features, without downloading files or extensions. */
@RunWith(AndroidJUnit4.class)
public class SettingsDestinationsTest {
    private static void invoke(MainActivity activity, String name, Class<?>[] types, Object... args) {
        try {
            Method method = MainActivity.class.getDeclaredMethod(name, types);
            method.setAccessible(true);
            method.invoke(activity, args);
        } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
    }

    private static TextView findText(View view, String text) {
        if (view.getVisibility() != View.VISIBLE) return null;
        if (view instanceof TextView && text.contentEquals(((TextView) view).getText())) return (TextView) view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                TextView found = findText(group.getChildAt(i), text);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static View clickableAncestor(View view) {
        while (view != null && !view.isClickable()) {
            view = view.getParent() instanceof View ? (View) view.getParent() : null;
        }
        return view;
    }

    private static boolean containsSwitch(View view) {
        if (view instanceof MaterialSwitch) return true;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                if (containsSwitch(group.getChildAt(i))) return true;
            }
        }
        return false;
    }

    private static boolean containsCard(View view) {
        if (view instanceof com.google.android.material.card.MaterialCardView) return true;
        if (view instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++)
            if (containsCard(((ViewGroup) view).getChildAt(i))) return true;
        return false;
    }

    @Test public void settingsOnlyExposeExistingDestinationsAndRestoreAppearanceContents() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                invoke(activity, "showScreen", new Class<?>[]{int.class}, 3);
                ViewGroup tools = activity.findViewById(R.id.linear33);
                assertNotNull(activity.findViewById(R.id.settings_toolbar));
                for (String title : new String[]{"Geral", "Aparência", "Pesquisa", "Privacidade", "Segurança",
                        "Downloads", "Notificações", "Avançado", "Sobre o Snav"}) {
                    assertNotNull(title, findText(tools, title));
                }
                for (String absent : new String[]{"Senhas", "Preenchimento automático", "Resumo de páginas",
                        "Controles de inteligência artificial", "Tradução", "Idioma", "Configurar atalhos"}) {
                    assertNull(absent, findText(tools, absent));
                }
                assertFalse("Configurações não usam cards", containsCard(tools));
                Map<String, ?> before = new HashMap<>(activity.getSharedPreferences("Dados", 0).getAll());
                for (String category : new String[]{"Geral", "Aparência", "Privacidade", "Segurança", "Notificações", "Avançado", "Sobre o Snav"}) {
                    View item = clickableAncestor(findText(tools, category));
                    assertNotNull(category, item);
                    assertEquals("Indicador de navegação", 3, ((ViewGroup) item).getChildCount());
                    item.performClick();
                    ViewGroup panelHost = activity.findViewById(R.id.snav_snackbar_host);
                    assertEquals(2, panelHost.getChildCount());
                    assertNotNull(category, findText(panelHost.getChildAt(1), category));
                    activity.onBackPressed();
                    assertEquals(1, panelHost.getChildCount());
                }
                assertEquals("Abrir categorias não altera preferências", before, activity.getSharedPreferences("Dados", 0).getAll());
                ViewGroup host = activity.findViewById(R.id.snav_snackbar_host);
                int children = tools.getChildCount();
                View appearanceRow = clickableAncestor(findText(tools, "Aparência"));
                assertNotNull(appearanceRow);
                appearanceRow.performClick();
                assertEquals(2, host.getChildCount());
                assertNotNull(findText(host.getChildAt(1), "Escurecer páginas"));
                activity.onBackPressed();
                assertEquals(1, host.getChildCount());
                assertEquals(children, tools.getChildCount());
                assertSame(tools, activity.findViewById(R.id.tools_appearance).getParent());
            });
        }
    }

    @Test public void downloadInformationIsReadOnlyAndBackRestoresDownloads() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                Map<String, ?> before = new HashMap<>(activity.getSharedPreferences("Dados", 0).getAll());
                ViewGroup host = activity.findViewById(R.id.snav_snackbar_host);
                invoke(activity, "showDownloadsBottomSheet", new Class<?>[0]);
                assertEquals(2, host.getChildCount());
                invoke(activity, "showDownloadInformation", new Class<?>[0]);
                assertEquals(2, host.getChildCount());
                View information = host.getChildAt(1);
                assertNotNull(findText(information, "Informações de downloads"));
                assertNotNull(findText(information, "Local dos arquivos"));
                assertNotNull(findText(information, "Excluir do dispositivo"));
                assertFalse(containsSwitch(information));
                assertNull(findText(information, "Remover do histórico de downloads"));
                assertEquals(before, activity.getSharedPreferences("Dados", 0).getAll());
                activity.onBackPressed();
                assertEquals(2, host.getChildCount());
                assertNotNull(findText(host.getChildAt(1), "Downloads"));
                activity.onBackPressed();
                assertEquals(1, host.getChildCount());
            });
        }
    }

    @Test public void informationalRowsDoNotPretendToBeEditableSettings() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                View row = activity.createPreferenceRow(R.drawable.ms_download, "Local dos arquivos",
                    "Pasta Downloads do dispositivo", null);
                assertFalse(row.isClickable());
                assertFalse(row.isFocusable());
                assertFalse(row.hasOnClickListeners());
                assertNotNull(findText(row, "Local dos arquivos"));
                View empty = activity.createEmptyState(R.drawable.ms_download, "Nenhum arquivo disponível",
                    "Os arquivos baixados e acessíveis ao Snav aparecem aqui.");
                assertNotNull(findText(empty, "Nenhum arquivo disponível"));
                assertFalse(empty.isClickable());
            });
        }
    }

    @Test public void downloadRowsKeepOpenAndLongPressActions() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                LinearLayout list = new LinearLayout(activity);
                invoke(activity, "addDownloadFileRow",
                    new Class<?>[]{LinearLayout.class, android.net.Uri.class, String.class, long.class},
                    list, android.net.Uri.parse("content://media/external/downloads/1"), "Exemplo.pdf", 1024L);
                assertEquals(1, list.getChildCount());
                View item = list.getChildAt(0);
                assertNotNull(findText(item, "Exemplo.pdf"));
                assertTrue(item.hasOnClickListeners());
                assertTrue(item.isLongClickable());
            });
        }
    }
}
