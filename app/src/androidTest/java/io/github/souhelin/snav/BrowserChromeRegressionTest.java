package io.github.souhelin.snav;

import static org.junit.Assert.*;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;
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

    private static void invoke(MainActivity activity, String name, Class<?>[] types, Object... args) {
        try {
            java.lang.reflect.Method method = MainActivity.class.getDeclaredMethod(name, types);
            method.setAccessible(true);
            method.invoke(activity, args);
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
                int initialContentHeight = content.getHeight();
                assertEquals(0, ((FrameLayout.LayoutParams) content.getLayoutParams()).topMargin);
                assertEquals(height, content.getTop() + content.getTranslationY(), 0.5f);
                assertEquals(View.VISIBLE, bar.getVisibility());

                toolbar.setVisible(false, false);
                assertEquals(0, ((FrameLayout.LayoutParams) content.getLayoutParams()).topMargin);
                assertEquals(0f, content.getTop() + content.getTranslationY(), 0.5f);
                assertEquals(View.INVISIBLE, bar.getVisibility());
                assertEquals(initialContentHeight, content.getHeight());

                toolbar.setVisible(true, false);
                assertEquals(View.VISIBLE, bar.getVisibility());
                assertEquals(0, ((FrameLayout.LayoutParams) content.getLayoutParams()).topMargin);
                assertEquals(height, content.getTop() + content.getTranslationY(), 0.5f);
                assertEquals(initialContentHeight, content.getHeight());

                screen(activity, 1);
                assertEquals(0, ((FrameLayout.LayoutParams) content.getLayoutParams()).topMargin);
                assertEquals(0f, content.getTop() + content.getTranslationY(), 0.5f);
                assertEquals(View.INVISIBLE, bar.getVisibility());
            });
        }
    }

    @Test public void toolbarTracksVerticalTouchWithoutMutatingContentLayout() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                FrameLayout host = new FrameLayout(activity);
                View bar = new View(activity);
                int height = Math.round(56 * activity.getResources().getDisplayMetrics().density);
                host.addView(bar, new FrameLayout.LayoutParams(400, height));
                View content = new View(activity);
                host.addView(content, new FrameLayout.LayoutParams(400, 800));

                BrowserToolbarController controller = new BrowserToolbarController(bar, content);
                controller.attachBrowser(null, () -> true);
                controller.reset(true, 200);
                assertEquals(height, content.getTranslationY(), 0.5f);

                int slop = android.view.ViewConfiguration.get(activity).getScaledTouchSlop();
                long down = android.os.SystemClock.uptimeMillis();
                float startY = 500f;
                android.view.MotionEvent evDown = android.view.MotionEvent.obtain(down, down, android.view.MotionEvent.ACTION_DOWN, 200f, startY, 0);
                controller.onPreDispatchTouch(evDown);
                evDown.recycle();

                float step = height * 0.4f;
                android.view.MotionEvent evMove1 = android.view.MotionEvent.obtain(down, down + 16, android.view.MotionEvent.ACTION_MOVE, 200f, startY - slop - step, 0);
                controller.onPreDispatchTouch(evMove1);
                evMove1.recycle();
                assertEquals(-step, bar.getTranslationY(), 1.5f);
                assertEquals(height - step, content.getTranslationY(), 1.5f);
                assertEquals(0, ((FrameLayout.LayoutParams) content.getLayoutParams()).topMargin);

                android.view.MotionEvent evMove2 = android.view.MotionEvent.obtain(down, down + 32, android.view.MotionEvent.ACTION_MOVE, 200f, startY - slop - height - 10f, 0);
                controller.onPreDispatchTouch(evMove2);
                evMove2.recycle();
                android.view.MotionEvent evUp = android.view.MotionEvent.obtain(down, down + 48, android.view.MotionEvent.ACTION_UP, 200f, startY - slop - height - 10f, 0);
                controller.onPreDispatchTouch(evUp);
                evUp.recycle();

                assertEquals(-height, bar.getTranslationY(), 0.5f);
                assertEquals(0f, content.getTranslationY(), 0.5f);
                assertEquals(View.INVISIBLE, bar.getVisibility());

                long down2 = down + 100;
                android.view.MotionEvent evDown2 = android.view.MotionEvent.obtain(down2, down2, android.view.MotionEvent.ACTION_DOWN, 200f, 300f, 0);
                controller.onPreDispatchTouch(evDown2);
                evDown2.recycle();
                android.view.MotionEvent evMoveDown = android.view.MotionEvent.obtain(down2, down2 + 16, android.view.MotionEvent.ACTION_MOVE, 200f, 300f + slop + height + 10f, 0);
                controller.onPreDispatchTouch(evMoveDown);
                evMoveDown.recycle();
                android.view.MotionEvent evUp2 = android.view.MotionEvent.obtain(down2, down2 + 32, android.view.MotionEvent.ACTION_UP, 200f, 300f + slop + height + 10f, 0);
                controller.onPreDispatchTouch(evUp2);
                evUp2.recycle();

                assertEquals(0f, bar.getTranslationY(), 0.5f);
                assertEquals(height, content.getTranslationY(), 0.5f);
                assertEquals(View.VISIBLE, bar.getVisibility());
                controller.cancel();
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
                for (String label : new String[]{"Extensões", "Histórico", "Favoritos", "Downloads", "Abas", "Configurar atalhos", "Configurações"}) {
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
                    "Salvar nos favoritos", "Informações do site", "Modo de leitura", "Site de computador",
                    "Extensões", "Mais", "Histórico", "Favoritos", "Downloads", "Abas",
                    "Configurações"}) {
                    assertNotNull("Esperado no menu de navegação: " + label, findVisibleText(browserRoot, label));
                }
                assertNull("Atalhos devem ser configurados somente na tela inicial",
                    findVisibleText(browserRoot, "Configurar atalhos"));
                assertTrue("Ação de recarregar/parar deve estar visível",
                    findVisibleText(browserRoot, "Atualizar") != null || findVisibleText(browserRoot, "Parar") != null);
                assertTrue("Badge do modo de leitura deve estar visível",
                    findVisibleText(browserRoot, "Desativado") != null || findVisibleText(browserRoot, "Ativado") != null);
                for (String unsupported : new String[]{"VPN", "Senhas", "Entrar", "Imprimir", "Salvar como PDF"}) {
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

    private static View findVisibleByDescription(View view, String expectedDescription) {
        if (view == null || view.getVisibility() != View.VISIBLE) return null;
        CharSequence desc = view.getContentDescription();
        if (desc != null && expectedDescription.equals(desc.toString())) return view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View match = findVisibleByDescription(group.getChildAt(i), expectedDescription);
                if (match != null) return match;
            }
        }
        return null;
    }

    private static android.widget.EditText findVisibleEditTextByHint(View view, String expectedHint) {
        if (view == null || view.getVisibility() != View.VISIBLE) return null;
        if (view instanceof android.widget.EditText) {
            CharSequence hint = ((android.widget.EditText) view).getHint();
            if (hint != null && expectedHint.equals(hint.toString())) {
                return (android.widget.EditText) view;
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                android.widget.EditText match = findVisibleEditTextByHint(group.getChildAt(i), expectedHint);
                if (match != null) return match;
            }
        }
        return null;
    }

    private static com.google.android.material.card.MaterialCardView enclosingCard(View view) {
        View current = view;
        while (current != null) {
            if (current instanceof com.google.android.material.card.MaterialCardView && current.isClickable()) {
                return (com.google.android.material.card.MaterialCardView) current;
            }
            current = current.getParent() instanceof View ? (View) current.getParent() : null;
        }
        return null;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void seedBrowserTabsForTest(MainActivity activity) {
        try {
            java.util.List tabs = (java.util.List) field(activity, "browserTabs");
            tabs.clear();
            Class<?> tabClass = null;
            for (Class<?> declared : MainActivity.class.getDeclaredClasses()) {
                if ("BrowserTab".equals(declared.getSimpleName())) {
                    tabClass = declared;
                    break;
                }
            }
            assertNotNull(tabClass);
            java.lang.reflect.Constructor<?> ctor = tabClass.getDeclaredConstructor(
                String.class, String.class, org.mozilla.geckoview.GeckoSession.SessionState.class);
            ctor.setAccessible(true);
            tabs.add(ctor.newInstance("YouTube", "https://m.youtube.com", null));
            tabs.add(ctor.newInstance("GitHub", "https://github.com", null));
            java.lang.reflect.Field activeField = MainActivity.class.getDeclaredField("activeBrowserTab");
            activeField.setAccessible(true);
            activeField.setInt(activity, 1);
        } catch (Exception error) {
            throw new AssertionError(error);
        }
    }

    private static void openTabs(MainActivity activity) {
        try {
            java.lang.reflect.Method method = MainActivity.class.getDeclaredMethod("showTabsBottomSheet");
            method.setAccessible(true);
            method.invoke(activity);
        } catch (Exception error) {
            throw new AssertionError(error);
        }
    }

    @Test public void tabsPanelUsesTraditionalMd3CardsSearchAndOnlySnavActions() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                seedBrowserTabsForTest(activity);
                openTabs(activity);

                ViewGroup host = activity.findViewById(R.id.snav_snackbar_host);
                assertEquals(2, host.getChildCount());
                View panel = host.getChildAt(1);

                assertNotNull(findVisibleText(panel, "Abas"));
                assertNotNull(findVisibleText(panel, "2"));
                android.widget.TextView ytTitle = findVisibleText(panel, "YouTube");
                android.widget.TextView ghTitle = findVisibleText(panel, "GitHub");
                assertNotNull(ytTitle);
                assertNotNull(ghTitle);

                com.google.android.material.card.MaterialCardView ytCard = enclosingCard(ytTitle);
                com.google.android.material.card.MaterialCardView ghCard = enclosingCard(ghTitle);
                assertNotNull(ytCard);
                assertNotNull(ghCard);
                assertTrue("Aba ativa deve ter borda MD3 destacada",
                    ghCard.getStrokeWidth() > ytCard.getStrokeWidth());

                assertNotNull(findVisibleByDescription(panel, "Pesquisar em abas"));
                assertNotNull(findVisibleByDescription(panel, "Mais opções de abas"));
                assertNotNull(findVisibleByDescription(panel, "Nova aba"));

                for (String unsupported : new String[]{
                    "Abas privadas", "Grupos de abas", "Abas sincronizadas", "Você está protegido"
                }) {
                    assertNull("Elemento inexistente no Snav não deve aparecer: " + unsupported,
                        findVisibleText(panel, unsupported));
                }

                // Menu de opções das abas (⋮) contém apenas funções existentes do Snav
                View moreBtn = findVisibleByDescription(panel, "Mais opções de abas");
                assertNotNull(moreBtn);
                moreBtn.performClick();
                assertNotNull(findVisibleText(panel, "Nova aba"));
                assertNotNull(findVisibleText(panel, "Fechar aba atual"));
                assertNotNull(findVisibleText(panel, "Fechar todas as abas"));
                for (String unsupportedMenu : new String[]{
                    "Selecionar abas", "Selecionar tudo", "Fechadas recentemente", "Configurações de abas"
                }) {
                    assertNull("Item inexistente no Snav não deve estar no menu de abas: " + unsupportedMenu,
                        findVisibleText(panel, unsupportedMenu));
                }

                // Voltar fecha o menu de opções mantendo o painel de abas aberto
                activity.onBackPressed();
                assertEquals(2, host.getChildCount());
                assertNull(findVisibleText(panel, "Fechar todas as abas"));

                // Pesquisa em abas filtra em tempo real e trata estado vazio
                View searchBtn = findVisibleByDescription(panel, "Pesquisar em abas");
                assertNotNull(searchBtn);
                searchBtn.performClick();

                android.widget.EditText searchInput = findVisibleEditTextByHint(panel, "Pesquisar em abas");
                assertNotNull(searchInput);
                assertNull(findVisibleByDescription(panel, "Limpar pesquisa"));
                assertNull(findVisibleText(panel, "Nenhum resultado encontrado."));

                searchInput.setText("you");
                assertNotNull(findVisibleText(panel, "YouTube"));
                assertNull(findVisibleText(panel, "GitHub"));
                View clearBtn = findVisibleByDescription(panel, "Limpar pesquisa");
                assertNotNull(clearBtn);

                searchInput.setText("inexistente");
                assertNotNull(findVisibleText(panel, "Nenhum resultado encontrado."));
                assertNotNull(findVisibleText(panel, "Tente outra pesquisa!"));

                clearBtn.performClick();
                assertEquals("", searchInput.getText().toString());
                assertNull(findVisibleText(panel, "Nenhum resultado encontrado."));

                // Voltar sai do modo de pesquisa restaurando a grade de abas
                activity.onBackPressed();
                assertEquals(2, host.getChildCount());
                assertNotNull(findVisibleText(panel, "YouTube"));
                assertNotNull(findVisibleText(panel, "GitHub"));

                // Fechar uma aba atualiza a grade no lugar sem recriar o painel
                View closeYt = findVisibleByDescription(panel, "Fechar YouTube");
                assertNotNull(closeYt);
                closeYt.performClick();
                assertEquals(2, host.getChildCount());
                assertNull(findVisibleText(panel, "YouTube"));
                assertNotNull(findVisibleText(panel, "GitHub"));
                assertNotNull(findVisibleText(panel, "1"));

                // Fechar todas as abas limpa a sessão para uma Nova aba e retorna à tela inicial
                View moreAfterClose = findVisibleByDescription(panel, "Mais opções de abas");
                assertNotNull(moreAfterClose);
                moreAfterClose.performClick();
                assertNull(findVisibleText(panel, "Fechar aba atual"));
                View closeAllRow = clickableAncestor(findVisibleText(panel, "Fechar todas as abas"));
                assertNotNull(closeAllRow);
                closeAllRow.performClick();

                assertEquals(1, host.getChildCount());
                assertEquals(View.VISIBLE, activity.findViewById(R.id.tela1).getVisibility());
                java.util.List<?> remainingTabs = (java.util.List<?>) field(activity, "browserTabs");
                assertEquals(1, remainingTabs.size());
            });
        }
    }

    @Test public void geckoFullScreenVideoHandlesInsetsOrientationWakeLockAndBackCleanly() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                screen(activity, 2);
                int initialOrientation = activity.getRequestedOrientation();
                View bar = activity.findViewById(R.id.linear_b);
                View contentFrame = activity.findViewById(R.id.linear1);
                View topDivider = activity.findViewById(R.id.browser_top_divider);
                View browserContainer = activity.findViewById(R.id.browser_content_container);
                View windowContent = activity.findViewById(android.R.id.content);

                assertEquals(View.VISIBLE, bar.getVisibility());
                assertEquals(View.VISIBLE, topDivider.getVisibility());
                assertTrue(contentFrame.getTranslationY() > 0f);
                assertEquals(0, activity.getWindow().getAttributes().flags
                    & android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

                GeckoEngineController engine = (GeckoEngineController) field(activity, "geckoEngine");
                assertNotNull(engine);
                GeckoEngineController.Listener listener;
                try {
                    java.lang.reflect.Field listenerField = GeckoEngineController.class.getDeclaredField("listener");
                    listenerField.setAccessible(true);
                    listener = (GeckoEngineController.Listener) listenerField.get(engine);
                } catch (Exception error) {
                    throw new AssertionError(error);
                }
                assertNotNull(listener);

                // Vídeo horizontal 16:9 entra em tela cheia
                listener.onMediaPlaybackStateChanged(true);
                listener.onMediaFullscreenChanged(true,
                    new org.mozilla.geckoview.MediaSession.ElementMetadata(
                        "https://example.com/video.mp4", 120.0, 1920, 1080, 1, 1));
                listener.onFullScreenChanged(true);

                assertEquals(Boolean.TRUE, field(activity, "browserFullScreen"));
                assertEquals(View.INVISIBLE, bar.getVisibility());
                assertEquals(0f, contentFrame.getTranslationY(), 0.5f);
                assertEquals(View.GONE, topDivider.getVisibility());
                assertTrue(browserContainer.getBackground() instanceof android.graphics.drawable.ColorDrawable);
                assertEquals(android.graphics.Color.BLACK,
                    ((android.graphics.drawable.ColorDrawable) browserContainer.getBackground()).getColor());
                assertEquals(0, windowContent.getPaddingLeft());
                assertEquals(0, windowContent.getPaddingTop());
                assertEquals(0, windowContent.getPaddingRight());
                assertEquals(0, windowContent.getPaddingBottom());
                assertTrue("Tela deve permanecer ligada durante vídeo em tela cheia",
                    (activity.getWindow().getAttributes().flags
                        & android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) != 0);
                assertEquals(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
                    activity.getRequestedOrientation());

                // Vídeo vertical 9:16 ajusta orientação para retrato do usuário
                listener.onMediaFullscreenChanged(true,
                    new org.mozilla.geckoview.MediaSession.ElementMetadata(
                        "https://example.com/vertical.mp4", 30.0, 1080, 1920, 1, 1));
                assertEquals(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT,
                    activity.getRequestedOrientation());

                // Limites seguros de proporção para Picture-in-Picture
                android.util.Rational sixteenByNine = GeckoFullScreenController.clampedAspectRatio(
                    new org.mozilla.geckoview.MediaSession.ElementMetadata(null, 10.0, 1920, 1080, 1, 1));
                assertNotNull(sixteenByNine);
                assertEquals(16, sixteenByNine.getNumerator());
                assertEquals(9, sixteenByNine.getDenominator());
                android.util.Rational clampedWide = GeckoFullScreenController.clampedAspectRatio(
                    new org.mozilla.geckoview.MediaSession.ElementMetadata(null, 10.0, 1000, 100, 1, 1));
                assertNotNull(clampedWide);
                assertEquals(239, clampedWide.getNumerator());
                assertEquals(100, clampedWide.getDenominator());
                android.util.Rational clampedTall = GeckoFullScreenController.clampedAspectRatio(
                    new org.mozilla.geckoview.MediaSession.ElementMetadata(null, 10.0, 100, 1000, 1, 1));
                assertNotNull(clampedTall);
                assertEquals(100, clampedTall.getNumerator());
                assertEquals(239, clampedTall.getDenominator());

                // Botão Voltar sai apenas da tela cheia sem fechar ou sair da página de vídeo
                activity.onBackPressed();
                assertEquals(Boolean.FALSE, field(activity, "browserFullScreen"));
                assertEquals(View.VISIBLE, activity.findViewById(R.id.tela2).getVisibility());
                assertEquals(View.GONE, activity.findViewById(R.id.tela1).getVisibility());
                assertEquals(View.VISIBLE, bar.getVisibility());
                assertEquals(View.VISIBLE, topDivider.getVisibility());
                assertTrue(contentFrame.getTranslationY() > 0f);
                assertEquals(initialOrientation, activity.getRequestedOrientation());

                // Ao pausar/encerrar a reprodução, FLAG_KEEP_SCREEN_ON é liberada
                listener.onMediaPlaybackStateChanged(false);
                assertEquals(0, activity.getWindow().getAttributes().flags
                    & android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            });
        }
    }

    @Test public void homeScreenUsesTraditionalMd3LayoutWithOnlySnavFeatures() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                android.content.SharedPreferences prefs =
                    activity.getSharedPreferences("Dados", android.content.Context.MODE_PRIVATE);
                boolean prevVisible = prefs.getBoolean("home_shortcuts_visible", true);
                boolean prevPinned = prefs.getBoolean("home_show_pinned", true);
                boolean prevRecent = prefs.getBoolean("home_show_recent", true);
                String prevTrackingMode = prefs.getString(TrackingProtectionPolicy.MODE, TrackingProtectionPolicy.NORMAL);
                BrowserLibraryStore store = (BrowserLibraryStore) field(activity, "browserLibraryStore");
                assertNotNull(store);
                java.util.List<BrowserLibraryStore.Entry> savedPinned = store.getPinned();
                java.util.List<BrowserLibraryStore.Entry> savedHistory = store.getHistory();

                try {
                    screen(activity, 1);
                    View tela1 = activity.findViewById(R.id.tela1);
                    View topBar = activity.findViewById(R.id.home_top_bar);
                    View searchBar = activity.findViewById(R.id.linear_barra_pesquisa);
                    android.widget.EditText searchInput = activity.findViewById(R.id.edittext1);
                    View clearSearch = activity.findViewById(R.id.button_clear_search);
                    View searchAction = activity.findViewById(R.id.image_search_action);
                    View tabsBtn = activity.findViewById(R.id.button_home_tabs);
                    TextView tabCount = activity.findViewById(R.id.text_home_tab_count);
                    View menuBtn = activity.findViewById(R.id.button_home_menu);
                    TextView brandTitle = activity.findViewById(R.id.text_icon);
                    com.google.android.material.button.MaterialButton privacyPill =
                        activity.findViewById(R.id.button_home_privacy);

                    View telaPesquisa = activity.findViewById(R.id.tela_pesquisa);
                    TextView homeSearchHint = activity.findViewById(R.id.text_home_search_hint);

                    assertEquals(View.VISIBLE, tela1.getVisibility());
                    assertEquals(View.GONE, telaPesquisa.getVisibility());
                    assertNotNull(topBar);
                    assertNotNull(searchBar);
                    assertNotNull(homeSearchHint);
                    assertNotNull(searchInput);
                    assertNotNull(clearSearch);
                    assertNotNull(searchAction);
                    assertNotNull(tabsBtn);
                    assertNotNull(tabCount);
                    assertNotNull(menuBtn);
                    assertNotNull(brandTitle);
                    assertNotNull(privacyPill);

                    assertEquals("Snav", brandTitle.getText().toString());
                    assertEquals("Pesquisar ou inserir endereço", homeSearchHint.getText().toString());

                    // Tocar na barra da tela inicial abre a tela dedicada de pesquisa MD3
                    searchBar.performClick();
                    assertEquals(View.VISIBLE, telaPesquisa.getVisibility());
                    assertEquals(View.GONE, clearSearch.getVisibility());
                    searchInput.setText("snav");
                    assertEquals(View.VISIBLE, clearSearch.getVisibility());
                    clearSearch.performClick();
                    assertEquals("", searchInput.getText().toString());
                    assertEquals(View.GONE, clearSearch.getVisibility());
                    activity.onBackPressed();
                    assertEquals(View.GONE, telaPesquisa.getVisibility());
                    assertEquals(View.VISIBLE, tela1.getVisibility());

                    // Nenhum elemento do Firefox, Google ou Unsplash na tela inicial
                    assertNull(findVisibleText(tela1, "Firefox"));
                    assertNull(findVisibleText(tela1, "Patrocinado"));
                    assertNull(findVisibleText(tela1, "Você está protegido"));
                    assertNull(findVisibleText(tela1, "Unsplash"));
                    assertNull(findVisibleByDescription(tela1, "Pesquisa por voz"));
                    assertNull(findVisibleByDescription(tela1, "Modo privado"));

                    // Contador de abas real sincronizado e abrindo o painel de abas MD3
                    assertEquals("1", tabCount.getText().toString());
                    invoke(activity, "createBrowserTab", new Class<?>[]{String.class}, (String) null);
                    screen(activity, 1);
                    assertEquals("2", tabCount.getText().toString());

                    ViewGroup host = activity.findViewById(R.id.snav_snackbar_host);
                    assertEquals(1, host.getChildCount());
                    tabsBtn.performClick();
                    assertEquals(2, host.getChildCount());
                    assertNotNull(findVisibleText(host.getChildAt(1), "Abas"));
                    assertNotNull(findVisibleText(host.getChildAt(1), "Nova aba"));
                    activity.onBackPressed();
                    assertEquals(1, host.getChildCount());

                    // Grade de atalhos MD3 unificada (fixados com selo + recentes sem duplicar + Mostrar tudo)
                    for (BrowserLibraryStore.Entry p : new java.util.ArrayList<>(store.getPinned())) {
                        store.unpin(p.url);
                    }
                    store.clearHistory();
                    prefs.edit()
                        .putBoolean("home_shortcuts_visible", true)
                        .putBoolean("home_show_pinned", true)
                        .putBoolean("home_show_recent", true)
                        .apply();

                    store.pin("GitHub", "https://github.com");
                    store.pin("MDN", "https://developer.mozilla.org");
                    store.addVisit("GitHub", "https://github.com"); // duplicado de fixado: não deve repetir
                    for (int i = 1; i <= 8; i++) {
                        store.addVisit("Site " + i, "https://site" + i + ".example.org");
                    }
                    invoke(activity, "refreshHomeShortcuts", new Class<?>[0]);

                    ViewGroup shortcuts = activity.findViewById(R.id.home_shortcuts);
                    assertEquals(View.VISIBLE, ((View) shortcuts.getParent()).getVisibility());
                    assertNotNull(findVisibleText(shortcuts, "Atalhos"));
                    assertNotNull(findVisibleText(shortcuts, "GitHub"));
                    assertNotNull(findVisibleText(shortcuts, "MDN"));
                    assertEquals(2, countViewsWithTag(shortcuts, "pinned_badge"));

                    // Colapsado mostra 8 itens (2 fixados + 6 recentes mais novos: Site 8..Site 3) e botão Mostrar tudo
                    assertNotNull(findVisibleText(shortcuts, "Site 8"));
                    assertNotNull(findVisibleText(shortcuts, "Site 3"));
                    assertNull(findVisibleText(shortcuts, "Site 2"));
                    View expandBtn = findVisibleText(shortcuts, "Mostrar tudo");
                    assertNotNull(expandBtn);

                    expandBtn.performClick();
                    assertNotNull(findVisibleText(shortcuts, "Site 2"));
                    assertNotNull(findVisibleText(shortcuts, "Site 1"));
                    View collapseBtn = findVisibleText(shortcuts, "Mostrar menos");
                    assertNotNull(collapseBtn);

                    collapseBtn.performClick();
                    assertNull(findVisibleText(shortcuts, "Site 1"));
                    assertNotNull(findVisibleText(shortcuts, "Mostrar tudo"));

                    // Pílula de privacidade reflete configuração real e abre Privacidade e conteúdo
                    prefs.edit().putString(TrackingProtectionPolicy.MODE, TrackingProtectionPolicy.NORMAL).apply();
                    invoke(activity, "updateHomePrivacyPill", new Class<?>[0]);
                    assertEquals("Proteção contra rastreamento · Normal", privacyPill.getText().toString());

                    prefs.edit().putString(TrackingProtectionPolicy.MODE, TrackingProtectionPolicy.STRICT).apply();
                    invoke(activity, "updateHomePrivacyPill", new Class<?>[0]);
                    assertEquals("Proteção contra rastreamento · Rigoroso", privacyPill.getText().toString());

                    privacyPill.performClick();
                    assertEquals(2, host.getChildCount());
                    assertNotNull(findVisibleText(host.getChildAt(1), "Privacidade"));
                    assertNotNull(findVisibleText(host.getChildAt(1), "Proteção aprimorada contra rastreamento"));
                    activity.onBackPressed();
                    assertEquals(1, host.getChildCount());
                } finally {
                    for (BrowserLibraryStore.Entry p : new java.util.ArrayList<>(store.getPinned())) {
                        store.unpin(p.url);
                    }
                    for (BrowserLibraryStore.Entry p : savedPinned) {
                        store.pin(p.title, p.url);
                    }
                    store.clearHistory();
                    for (int i = savedHistory.size() - 1; i >= 0; i--) {
                        BrowserLibraryStore.Entry h = savedHistory.get(i);
                        store.addVisit(h.title, h.url);
                    }
                    prefs.edit()
                        .putBoolean("home_shortcuts_visible", prevVisible)
                        .putBoolean("home_show_pinned", prevPinned)
                        .putBoolean("home_show_recent", prevRecent)
                        .putString(TrackingProtectionPolicy.MODE, prevTrackingMode)
                        .apply();
                    invoke(activity, "closeAllBrowserTabs", new Class<?>[0]);
                    invoke(activity, "refreshHomeShortcuts", new Class<?>[0]);
                    invoke(activity, "updateHomePrivacyPill", new Class<?>[0]);
                    invoke(activity, "dismissHomeSearchKeyboard", new Class<?>[0]);
                }
            });
        }
    }

    @Test
    public void browserAddressBarUsesTraditionalMd3PillAndRealSnavActions() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                try {
                    screen(activity, 2);

                    View bar = activity.findViewById(R.id.linear_b);
                    View pill = activity.findViewById(R.id.browser_address_pill);
                    View siteInfo = activity.findViewById(R.id.button_toolbar_site_info);
                    TextView addressText = activity.findViewById(R.id.text_barra);
                    View readerBtn = activity.findViewById(R.id.button_toolbar_reader);
                    View newTabBtn = activity.findViewById(R.id.button_toolbar_new_tab);
                    View tabsBtn = activity.findViewById(R.id.button_toolbar_tabs);
                    TextView tabCount = activity.findViewById(R.id.text_toolbar_tab_count);
                    View menuBtn = activity.findViewById(R.id.button_menu);

                    assertEquals(View.VISIBLE, bar.getVisibility());
                    assertNotNull(pill);
                    assertNotNull(siteInfo);
                    assertNotNull(addressText);
                    assertNotNull(readerBtn);
                    assertNotNull(newTabBtn);
                    assertNotNull(tabsBtn);
                    assertNotNull(tabCount);
                    assertNotNull(menuBtn);

                    // Sem página HTTPS carregada, o modo de leitura não aparece na pílula
                    assertEquals(View.GONE, readerBtn.getVisibility());

                    // Formatação de endereço destaca domínio sem www e preserva caminho
                    CharSequence formatted = MainActivity.formatAddressForToolbar(
                        "https://www.minecraft.net/pt-br?utm_source=test", 0xFF111111, 0xFF666666);
                    assertEquals("minecraft.net/pt-br", formatted.toString());

                    CharSequence rootOnly = MainActivity.formatAddressForToolbar(
                        "https://snav.example.org/", 0xFF111111, 0xFF666666);
                    assertEquals("snav.example.org", rootOnly.toString());

                    // Botão "+" cria nova aba real e sincroniza o contador na barra superior
                    assertEquals("1", tabCount.getText().toString());
                    newTabBtn.performClick();
                    assertEquals("2", tabCount.getText().toString());

                    // Botão de abas na barra superior abre o painel de abas MD3
                    screen(activity, 2);
                    ViewGroup host = activity.findViewById(R.id.snav_snackbar_host);
                    assertEquals(1, host.getChildCount());
                    tabsBtn.performClick();
                    assertEquals(2, host.getChildCount());
                    assertNotNull(findVisibleText(host.getChildAt(1), "Abas"));
                    activity.onBackPressed();
                    assertEquals(1, host.getChildCount());

                    // Tocar na pílula de endereço abre a tela de pesquisa e Voltar retorna ao navegador
                    pill.performClick();
                    View telaPesquisa = activity.findViewById(R.id.tela_pesquisa);
                    assertEquals(View.VISIBLE, telaPesquisa.getVisibility());
                    activity.onBackPressed();
                    assertEquals(View.GONE, telaPesquisa.getVisibility());
                    assertEquals(View.VISIBLE, activity.findViewById(R.id.tela2).getVisibility());
                } finally {
                    invoke(activity, "closeAllBrowserTabs", new Class<?>[0]);
                    invoke(activity, "dismissHomeSearchKeyboard", new Class<?>[0]);
                }
            });
        }
    }

    @Test
    public void searchScreenUsesTraditionalMd3WithLocalRecentSearchesAndSuggestions() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                BrowserLibraryStore store = new BrowserLibraryStore(activity);
                java.util.List<String> savedSearches = new java.util.ArrayList<>(store.getRecentSearches());
                java.util.List<BrowserLibraryStore.Entry> savedHistory = new java.util.ArrayList<>(store.getHistory());
                try {
                    store.clearRecentSearches();
                    store.clearHistory();
                    store.addRecentSearch("minecraft java");
                    store.addRecentSearch("material design 3");
                    store.addVisit("Documentação MDN", "https://developer.mozilla.org/pt-BR");

                    screen(activity, 1);
                    activity.findViewById(R.id.linear_barra_pesquisa).performClick();

                    View telaPesquisa = activity.findViewById(R.id.tela_pesquisa);
                    View backBtn = activity.findViewById(R.id.button_search_back);
                    android.widget.EditText searchInput = activity.findViewById(R.id.edittext1);
                    ViewGroup suggestions = activity.findViewById(R.id.search_suggestions_container);

                    assertEquals(View.VISIBLE, telaPesquisa.getVisibility());
                    assertNotNull(backBtn);
                    assertNotNull(findVisibleText(suggestions, "Pesquisas recentes"));
                    assertNotNull(findVisibleText(suggestions, "Limpar"));
                    assertNotNull(findVisibleText(suggestions, "material design 3"));
                    assertNotNull(findVisibleText(suggestions, "minecraft java"));
                    assertNotNull(findVisibleText(suggestions, "Visitados recentemente"));
                    assertNotNull(findVisibleText(suggestions, "Documentação MDN"));

                    // Sem elementos do Google ou Firefox (Em alta, microfone, câmera/Lens, seletor externo)
                    assertNull(findVisibleText(telaPesquisa, "Em alta no Google"));
                    assertNull(findVisibleText(telaPesquisa, "Firefox"));
                    assertNull(findVisibleByDescription(telaPesquisa, "Pesquisa por voz"));
                    assertNull(findVisibleByDescription(telaPesquisa, "Google Lens"));

                    // Botão diagonal (↖) preenche o campo sem disparar navegação
                    View fillBtn = findVisibleByDescription(
                        suggestions, "Preencher pesquisa: minecraft java");
                    assertNotNull(fillBtn);
                    fillBtn.performClick();
                    assertEquals("minecraft java", searchInput.getText().toString());

                    // Filtragem ao vivo mostra ação primária e filtra biblioteca local
                    searchInput.setText("developer");
                    assertNotNull(findVisibleText(suggestions, "Pesquisar \"developer\""));
                    assertNotNull(findVisibleText(suggestions, "Documentação MDN"));

                    // Limpar campo restaura lista inicial e botão "Limpar" apaga pesquisas recentes
                    activity.findViewById(R.id.button_clear_search).performClick();
                    View clearRecentBtn = findVisibleText(suggestions, "Limpar");
                    assertNotNull(clearRecentBtn);
                    clearRecentBtn.performClick();
                    assertTrue(store.getRecentSearches().isEmpty());
                    assertNull(findVisibleText(suggestions, "Pesquisas recentes"));

                    // Botão voltar fecha a tela de pesquisa e retorna à tela inicial
                    backBtn.performClick();
                    assertEquals(View.GONE, telaPesquisa.getVisibility());
                    assertEquals(View.VISIBLE, activity.findViewById(R.id.tela1).getVisibility());
                } finally {
                    store.clearRecentSearches();
                    for (int i = savedSearches.size() - 1; i >= 0; i--) {
                        store.addRecentSearch(savedSearches.get(i));
                    }
                    store.clearHistory();
                    for (int i = savedHistory.size() - 1; i >= 0; i--) {
                        BrowserLibraryStore.Entry h = savedHistory.get(i);
                        store.addVisit(h.title, h.url);
                    }
                    invoke(activity, "closeSearchScreen", new Class<?>[]{boolean.class}, false);
                    invoke(activity, "dismissHomeSearchKeyboard", new Class<?>[0]);
                }
            });
        }
    }

    @Test
    public void bookmarksScreenIsDedicatedMd3WithSortSearchImportExportAndNoForeignFeatures() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                BrowserLibraryStore store = new BrowserLibraryStore(activity);
                java.util.List<BrowserLibraryStore.Entry> savedBookmarks =
                    new java.util.ArrayList<>(store.getBookmarks());
                android.content.SharedPreferences prefs =
                    activity.getSharedPreferences("Dados", android.content.Context.MODE_PRIVATE);
                String prevSort = prefs.getString("bookmarks_sort_mode", "recent");
                try {
                    for (BrowserLibraryStore.Entry bm : new java.util.ArrayList<>(store.getBookmarks())) {
                        store.removeBookmark(bm.url);
                    }
                    prefs.edit().putString("bookmarks_sort_mode", "recent").apply();

                    ViewGroup host = activity.findViewById(R.id.snav_snackbar_host);
                    assertEquals(1, host.getChildCount());

                    invoke(activity, "showBookmarksScreen", new Class<?>[0]);
                    assertEquals(2, host.getChildCount());
                    View panel = host.getChildAt(1);

                    // Tela própria de Favoritos sem misturar com Histórico ou Biblioteca antiga
                    assertNotNull(findVisibleText(panel, "Favoritos"));
                    assertNull(findVisibleText(panel, "Biblioteca"));
                    assertNull(findVisibleText(panel, "Histórico"));
                    assertNotNull(findVisibleText(panel, "Nenhum favorito salvo"));
                    assertNotNull(findVisibleText(panel, "Importar favoritos"));

                    // Nenhum elemento copiado/inexistente (conta, sincronização, pastas, ordenação manual)
                    assertNull(findVisibleText(panel, "Entrar na conta para sincronizar"));
                    assertNull(findVisibleText(panel, "Mantenha todos os seus favoritos juntos"));
                    assertNull(findVisibleText(panel, "Adicionar pasta"));
                    assertNull(findVisibleText(panel, "Selecionar pasta"));
                    assertNull(findVisibleByDescription(panel, "Adicionar pasta"));

                    // Menu de ordenação exibe apenas modos reais do Snav
                    View sortBtn = findVisibleByDescription(panel, "Ordenar favoritos");
                    assertNotNull(sortBtn);
                    sortBtn.performClick();
                    assertNotNull(findVisibleText(panel, "Ordenar por mais recentes"));
                    assertNotNull(findVisibleText(panel, "Ordenar por mais antigos"));
                    assertNotNull(findVisibleText(panel, "Ordenar de A a Z"));
                    assertNotNull(findVisibleText(panel, "Ordenar de Z a A"));
                    assertNull(findVisibleText(panel, "Ordenação personalizada"));
                    activity.onBackPressed(); // fecha o menu de ordenação mantendo a tela aberta
                    assertEquals(2, host.getChildCount());

                    // Popular favoritos reais e testar ordenação + pesquisa local + menu de importação/exportação
                    activity.onBackPressed();
                    assertEquals(1, host.getChildCount());

                    store.addBookmark("Zeta Docs", "https://zeta.example.org");
                    store.addBookmark("Alpha Guia", "https://alpha.example.org");
                    store.addBookmark("Beta Portal", "https://beta.example.org");

                    java.util.List<BrowserLibraryStore.Entry> az =
                        MainActivity.sortBookmarks(store.getBookmarks(), "az");
                    assertEquals("Alpha Guia", az.get(0).title);
                    assertEquals("Beta Portal", az.get(1).title);
                    assertEquals("Zeta Docs", az.get(2).title);

                    java.util.List<BrowserLibraryStore.Entry> za =
                        MainActivity.sortBookmarks(store.getBookmarks(), "za");
                    assertEquals("Zeta Docs", za.get(0).title);
                    assertEquals("Beta Portal", za.get(1).title);
                    assertEquals("Alpha Guia", za.get(2).title);

                    invoke(activity, "showBookmarksScreen", new Class<?>[0]);
                    assertEquals(2, host.getChildCount());
                    panel = host.getChildAt(1);

                    assertNotNull(findVisibleText(panel, "Alpha Guia"));
                    assertNotNull(findVisibleText(panel, "Beta Portal"));
                    assertNotNull(findVisibleText(panel, "Zeta Docs"));

                    // Menu de mais opções oferece Importar e Exportar favoritos reais do Snav
                    View moreBtn = findVisibleByDescription(panel, "Mais opções de favoritos");
                    assertNotNull(moreBtn);
                    moreBtn.performClick();
                    assertNotNull(findVisibleText(panel, "Importar favoritos"));
                    assertNotNull(findVisibleText(panel, "Exportar favoritos"));
                    activity.onBackPressed();
                    assertEquals(2, host.getChildCount());

                    // Pesquisa local nos favoritos e retorno com Voltar
                    View searchBtn = findVisibleByDescription(panel, "Pesquisar nos favoritos");
                    assertNotNull(searchBtn);
                    searchBtn.performClick();
                    android.widget.EditText searchEdit =
                        findVisibleEditTextByHint(panel, "Pesquisar nos favoritos");
                    assertNotNull(searchEdit);
                    searchEdit.setText("beta");
                    assertNotNull(findVisibleText(panel, "Beta Portal"));
                    assertNull(findVisibleText(panel, "Zeta Docs"));

                    activity.onBackPressed(); // sai do modo de pesquisa
                    assertEquals(2, host.getChildCount());
                    assertNotNull(findVisibleText(panel, "Zeta Docs"));

                    activity.onBackPressed(); // fecha a tela de Favoritos
                    assertEquals(1, host.getChildCount());
                } finally {
                    for (BrowserLibraryStore.Entry bm : new java.util.ArrayList<>(store.getBookmarks())) {
                        store.removeBookmark(bm.url);
                    }
                    for (BrowserLibraryStore.Entry bm : savedBookmarks) {
                        store.addBookmark(bm.title, bm.url);
                    }
                    prefs.edit().putString("bookmarks_sort_mode", prevSort).apply();
                    while (activity.findViewById(R.id.snav_snackbar_host) instanceof ViewGroup
                            && ((ViewGroup) activity.findViewById(R.id.snav_snackbar_host)).getChildCount() > 1) {
                        activity.onBackPressed();
                    }
                }
            });
        }
    }

    @Test
    public void historyScreenIsDedicatedMd3WithDateGroupsSearchIndividualDeleteAndNoForeignFeatures() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                BrowserLibraryStore store = new BrowserLibraryStore(activity);
                java.util.List<BrowserLibraryStore.Entry> savedHistory =
                    new java.util.ArrayList<>(store.getHistory());
                try {
                    store.clearHistory();

                    ViewGroup host = activity.findViewById(R.id.snav_snackbar_host);
                    assertEquals(1, host.getChildCount());

                    // Estado vazio dedicado do Histórico sem elementos inexistentes
                    invoke(activity, "showHistoryScreen", new Class<?>[0]);
                    assertEquals(2, host.getChildCount());
                    View panel = host.getChildAt(1);

                    assertNotNull(findVisibleText(panel, "Histórico"));
                    assertNull(findVisibleText(panel, "Biblioteca"));
                    assertNull(findVisibleText(panel, "Favoritos"));
                    assertNotNull(findVisibleText(panel, "Seu histórico está vazio"));
                    assertNull(findVisibleText(panel, "Abas fechadas recentemente"));

                    activity.onBackPressed();
                    assertEquals(1, host.getChildCount());

                    // Histórico populado agrupado por data ("Hoje"), pesquisa local e remoção individual
                    store.addVisit("Documentação MDN", "https://developer.mozilla.org/pt-BR");
                    store.addVisit("Repositório Snav", "https://github.com/souhelin/snav");

                    invoke(activity, "showHistoryScreen", new Class<?>[0]);
                    assertEquals(2, host.getChildCount());
                    panel = host.getChildAt(1);

                    assertNotNull(findVisibleText(panel, "Hoje"));
                    assertNotNull(findVisibleText(panel, "Documentação MDN"));
                    assertNotNull(findVisibleText(panel, "Repositório Snav"));
                    assertNotNull(findVisibleByDescription(panel, "Limpar histórico"));
                    assertNull(findVisibleText(panel, "Abas fechadas recentemente"));

                    // Pesquisa local no histórico
                    View searchBtn = findVisibleByDescription(panel, "Pesquisar no histórico");
                    assertNotNull(searchBtn);
                    searchBtn.performClick();
                    android.widget.EditText searchEdit =
                        findVisibleEditTextByHint(panel, "Pesquisar no histórico");
                    assertNotNull(searchEdit);
                    searchEdit.setText("mdn");
                    assertNotNull(findVisibleText(panel, "Documentação MDN"));
                    assertNull(findVisibleText(panel, "Repositório Snav"));

                    activity.onBackPressed(); // sai da pesquisa
                    assertEquals(2, host.getChildCount());
                    assertNotNull(findVisibleText(panel, "Repositório Snav"));

                    // Remoção individual pelo botão "✕" da linha
                    View removeRowBtn = findVisibleByDescription(panel, "Remover do histórico: Documentação MDN");
                    assertNotNull(removeRowBtn);
                    removeRowBtn.performClick();
                    assertNull(findVisibleText(panel, "Documentação MDN"));
                    assertNotNull(findVisibleText(panel, "Repositório Snav"));

                    activity.onBackPressed();
                    assertEquals(1, host.getChildCount());
                } finally {
                    store.clearHistory();
                    for (int i = savedHistory.size() - 1; i >= 0; i--) {
                        BrowserLibraryStore.Entry h = savedHistory.get(i);
                        store.addVisit(h.title, h.url);
                    }
                    while (activity.findViewById(R.id.snav_snackbar_host) instanceof ViewGroup
                            && ((ViewGroup) activity.findViewById(R.id.snav_snackbar_host)).getChildCount() > 1) {
                        activity.onBackPressed();
                    }
                }
            });
        }
    }

    @Test
    public void eachTabOpensUniqueIsolatedGeckoSessionWithoutMixingNavigation() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                try {
                    GeckoEngineController engine = (GeckoEngineController) field(activity, "geckoEngine");
                    org.mozilla.geckoview.GeckoSession session0 = engine.getSession();
                    assertNotNull(session0);
                    assertTrue(session0.isOpen());
                    assertTrue(session0.getPromptDelegate() instanceof GeckoPromptController);
                    assertNotNull(session0.getPermissionDelegate());

                    // Navega na Aba 0 e popula histórico de voltar isolado
                    session0.getNavigationDelegate().onLocationChange(
                        session0, "https://developer.mozilla.org/pt-BR", java.util.Collections.emptyList(), false);
                    session0.getNavigationDelegate().onCanGoBack(session0, true);
                    session0.getContentDelegate().onTitleChange(session0, "MDN");
                    assertEquals("https://developer.mozilla.org/pt-BR", engine.getCurrentUri());
                    assertTrue(engine.canGoBack());

                    // Cria Aba 1: deve receber GeckoSession própria e histórico limpo
                    invoke(activity, "createBrowserTab", new Class<?>[]{String.class}, (String) null);
                    org.mozilla.geckoview.GeckoSession session1 = engine.getSession();
                    assertNotNull(session1);
                    assertNotSame("Cada aba deve ter uma GeckoSession própria", session0, session1);
                    assertTrue(session1.isOpen());
                    assertTrue("A sessão da aba anterior continua aberta em segundo plano", session0.isOpen());
                    assertTrue(session1.getPromptDelegate() instanceof GeckoPromptController);
                    assertNotNull(session1.getPermissionDelegate());
                    assertNull("Nova aba não deve herdar URL de outra aba", engine.getCurrentUri());
                    assertFalse("Nova aba não deve herdar histórico Voltar de outra aba", engine.canGoBack());
                    assertFalse(engine.canGoForward());

                    // Callback tardio na Aba 0 em segundo plano NÃO pode vazar para a Aba 1 ativa
                    session0.getNavigationDelegate().onLocationChange(
                        session0, "https://developer.mozilla.org/pt-BR/docs/Web",
                        java.util.Collections.emptyList(), false);
                    session0.getContentDelegate().onTitleChange(session0, "MDN Web Docs");
                    assertNull("Evento em segundo plano da Aba 0 não pode alterar a Aba 1", engine.getCurrentUri());
                    assertFalse(engine.canGoBack());

                    // Volta para a Aba 0: recupera exatamente sua própria sessão e navegação isolada
                    invoke(activity, "switchBrowserTab", new Class<?>[]{int.class}, 0);
                    assertSame(session0, engine.getSession());
                    assertEquals("https://developer.mozilla.org/pt-BR/docs/Web", engine.getCurrentUri());
                    assertTrue(engine.canGoBack());

                    // Fecha a Aba 0: fecha sua GeckoSession e ativa a Aba 1 sem misturar histórico
                    invoke(activity, "closeBrowserTab", new Class<?>[]{int.class}, 0);
                    assertFalse("Sessão da aba fechada deve ser encerrada", session0.isOpen());
                    assertSame(session1, engine.getSession());
                    assertFalse(engine.canGoBack());
                } finally {
                    while (activity.findViewById(R.id.snav_snackbar_host) instanceof ViewGroup
                            && ((ViewGroup) activity.findViewById(R.id.snav_snackbar_host)).getChildCount() > 1) {
                        activity.onBackPressed();
                    }
                    invoke(activity, "closeAllBrowserTabs", new Class<?>[0]);
                }
            });
        }
    }

    @Test
    public void addressBarReaderIconOnlyVisibleWhenPageIsReaderCompatible() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                try {
                    GeckoEngineController engine = (GeckoEngineController) field(activity, "geckoEngine");
                    org.mozilla.geckoview.GeckoSession session = engine.getSession();
                    View readerBtn = activity.findViewById(R.id.button_toolbar_reader);
                    View vazioView = activity.findViewById(R.id.vazio);
                    assertNotNull(readerBtn);

                    // Página HTTPS carregada porém NÃO compatível com modo leitura: ícone permanece oculto
                    screen(activity, 2);
                    vazioView.setVisibility(View.GONE);
                    session.getNavigationDelegate().onLocationChange(
                        session, "https://www.google.com/", java.util.Collections.emptyList(), false);
                    session.getProgressDelegate().onPageStop(session, true);
                    activity.setCurrentPageReaderable(false);
                    assertEquals(
                        "Ícone de leitura deve ficar oculto em páginas incompatíveis",
                        View.GONE, readerBtn.getVisibility());

                    // Página HTTPS compatível com modo leitura: ícone fica visível na barra de endereço
                    activity.setCurrentPageReaderable(true);
                    assertEquals(
                        "Ícone de leitura deve ficar visível quando a página é compatível",
                        View.VISIBLE, readerBtn.getVisibility());

                    // Ao iniciar nova navegação, a compatibilidade reseta e o ícone oculta novamente
                    session.getProgressDelegate().onPageStart(session, "https://github.com/");
                    assertEquals(
                        "Ícone de leitura deve ocultar ao iniciar carregamento de outra página",
                        View.GONE, readerBtn.getVisibility());
                } finally {
                    invoke(activity, "closeAllBrowserTabs", new Class<?>[0]);
                }
            });
        }
    }

    private static int countViewsWithTag(View view, Object tag) {
        if (view == null || view.getVisibility() != View.VISIBLE) return 0;
        int count = tag.equals(view.getTag()) ? 1 : 0;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                count += countViewsWithTag(group.getChildAt(i), tag);
            }
        }
        return count;
    }
}
