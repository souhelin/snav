package io.github.souhelin.snav;

import static org.junit.Assert.*;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class BrowserChromeRegressionTest {
    private static Object field(Object target, String name) {
        try {
            java.lang.reflect.Field field = target.getClass().getDeclaredField(name);
            field.setAccessible(true);
            return field.get(target);
        } catch (Exception error) { throw new AssertionError(error); }
    }

    private static void screen(MainActivity activity, int screen) {
        try {
            java.lang.reflect.Method method = MainActivity.class.getDeclaredMethod("showScreen", int.class);
            method.setAccessible(true);
            method.invoke(activity, screen);
        } catch (Exception error) { throw new AssertionError(error); }
    }

    @Test public void homeAndToolsDeactivateSessionWithoutClosingIt() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                GeckoEngineController engine = (GeckoEngineController) field(activity, "geckoEngine");
                org.mozilla.geckoview.GeckoSession original = engine.getSession();
                screen(activity, 2);
                assertEquals(true, field(engine, "active"));
                screen(activity, 1);
                assertEquals(false, field(engine, "active"));
                assertSame(original, engine.getSession());
                assertTrue(original.isOpen());
                screen(activity, 3);
                assertEquals(false, field(engine, "active"));
                screen(activity, 2);
                assertEquals(true, field(engine, "active"));
            });
        }
    }

    @Test public void addressBarDoesNotLeaveSpaceWhenHidden() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                BrowserToolbarController toolbar = (BrowserToolbarController) field(activity, "browserToolbar");
                View bar = activity.findViewById(R.id.linear_b);
                View content = activity.findViewById(R.id.linear1);
                screen(activity, 2);
                assertTrue(content.getLayoutParams() instanceof FrameLayout.LayoutParams);
                int height = bar.getLayoutParams().height;
                assertEquals(height, ((FrameLayout.LayoutParams) content.getLayoutParams()).topMargin);
                toolbar.setVisible(false, false);
                assertEquals(0, ((FrameLayout.LayoutParams) content.getLayoutParams()).topMargin);
                assertEquals(View.INVISIBLE, bar.getVisibility());
                toolbar.setVisible(true, false);
                assertEquals(View.VISIBLE, bar.getVisibility());
                assertEquals(height, ((FrameLayout.LayoutParams) content.getLayoutParams()).topMargin);
                screen(activity, 1);
                assertEquals(0, ((FrameLayout.LayoutParams) content.getLayoutParams()).topMargin);
            });
        }
    }

    private static boolean hasDivider(View view) {
        if (view instanceof com.google.android.material.divider.MaterialDivider) return true;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) if (hasDivider(group.getChildAt(i))) return true;
        }
        return false;
    }

    @Test public void toolsHaveNoDividersAndEngineHasRealPromptDelegate() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                assertFalse(hasDivider(activity.findViewById(R.id.tela3)));
                GeckoEngineController engine = (GeckoEngineController) field(activity, "geckoEngine");
                assertTrue(engine.getSession().getPromptDelegate() instanceof GeckoPromptController);
                assertNotNull(engine.getSession().getPermissionDelegate());
                assertEquals("io.github.souhelin.snav", activity.getPackageName());
            });
        }
    }

    private static android.widget.TextView findVisibleText(View view, String expected) {
        if (view == null || view.getVisibility() != View.VISIBLE) return null;
        if (view instanceof android.widget.TextView) {
            CharSequence text = ((android.widget.TextView) view).getText();
            if (text != null && expected.equals(text.toString())) return (android.widget.TextView) view;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                android.widget.TextView match = findVisibleText(group.getChildAt(i), expected);
                if (match != null) return match;
            }
        }
        return null;
    }

    private static View clickableAncestor(View view) {
        View current = view;
        while (current != null && !current.isClickable()) {
            current = current.getParent() instanceof View ? (View) current.getParent() : null;
        }
        return current;
    }

    private static void openMenu(MainActivity activity) {
        try {
            java.lang.reflect.Method method = MainActivity.class.getDeclaredMethod("showMenuBottomSheet");
            method.setAccessible(true);
            method.invoke(activity);
        } catch (Exception error) { throw new AssertionError(error); }
    }

    @Test public void menuSheetUsesGroupedMd3StructureWithOnlySnavFeatures() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                screen(activity, 1);
                openMenu(activity);
                com.google.android.material.bottomsheet.BottomSheetDialog homeSheet =
                    (com.google.android.material.bottomsheet.BottomSheetDialog) field(activity, "activeMenuSheet");
                assertNotNull(homeSheet);
                View homeRoot = homeSheet.findViewById(com.google.android.material.R.id.design_bottom_sheet);
                assertNotNull(homeRoot);
                for (String label : new String[]{"Extensões", "Histórico", "Favoritos", "Downloads", "Abas", "Configurar atalhos", "Ferramentas"}) {
                    assertNotNull("Esperado no menu inicial: " + label, findVisibleText(homeRoot, label));
                }
                for (String absent : new String[]{"Voltar", "Avançar", "Compartilhar", "Mais", "VPN", "Senhas", "Site de computador", "Entrar", "Imprimir"}) {
                    assertNull("Não deve existir no menu inicial: " + absent, findVisibleText(homeRoot, absent));
                }
                homeSheet.dismiss();

                screen(activity, 2);
                openMenu(activity);
                com.google.android.material.bottomsheet.BottomSheetDialog browserSheet =
                    (com.google.android.material.bottomsheet.BottomSheetDialog) field(activity, "activeMenuSheet");
                assertNotNull(browserSheet);
                View browserRoot = browserSheet.findViewById(com.google.android.material.R.id.design_bottom_sheet);
                assertNotNull(browserRoot);
                for (String label : new String[]{"Voltar", "Avançar", "Compartilhar",
                    "Salvar nos favoritos", "Informações do site", "Modo de leitura",
                    "Extensões", "Mais", "Histórico", "Favoritos", "Downloads", "Abas",
                    "Configurar atalhos", "Ferramentas"}) {
                    assertNotNull("Esperado no menu de navegação: " + label, findVisibleText(browserRoot, label));
                }
                assertTrue("Ação de recarregar/parar deve estar visível",
                    findVisibleText(browserRoot, "Atualizar") != null || findVisibleText(browserRoot, "Parar") != null);
                assertTrue("Badge do modo de leitura deve estar visível",
                    findVisibleText(browserRoot, "Desativado") != null || findVisibleText(browserRoot, "Ativado") != null);
                for (String unsupported : new String[]{"VPN", "Senhas", "Site de computador", "Entrar", "Imprimir", "Salvar como PDF"}) {
                    assertNull("Função inexistente no Snav não deve aparecer: " + unsupported, findVisibleText(browserRoot, unsupported));
                }
                assertNull(findVisibleText(browserRoot, "Gerenciar extensões"));
                assertNull(findVisibleText(browserRoot, "Traduzir página"));

                View extClick = clickableAncestor(findVisibleText(browserRoot, "Extensões"));
                assertNotNull(extClick);
                extClick.performClick();
                assertNotNull(findVisibleText(browserRoot, "Gerenciar extensões"));
                extClick.performClick();
                assertNull(findVisibleText(browserRoot, "Gerenciar extensões"));

                View maisClick = clickableAncestor(findVisibleText(browserRoot, "Mais"));
                assertNotNull(maisClick);
                maisClick.performClick();
                assertNull(findVisibleText(browserRoot, "Mais"));
                for (String expanded : new String[]{"Traduzir página", "Copiar link", "Abrir em outro navegador"}) {
                    assertNotNull("Esperado ao expandir Mais: " + expanded, findVisibleText(browserRoot, expanded));
                }
                assertTrue("Ação de fixar/desafixar deve estar visível ao expandir Mais",
                    findVisibleText(browserRoot, "Fixar na tela inicial") != null
                        || findVisibleText(browserRoot, "Desafixar da tela inicial") != null);
                browserSheet.dismiss();
            });
        }
    }
}
