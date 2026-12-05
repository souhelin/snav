package io.github.souhelin.snav;

import static org.junit.Assert.*;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import androidx.appcompat.app.AlertDialog;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.material.search.SearchView;
import java.io.*;
import java.lang.reflect.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.mozilla.geckoview.GeckoSession;

@RunWith(AndroidJUnit4.class)
public class WebContextActionsTest {
    private android.content.SharedPreferences prefs;
    private Map<String, ?> saved;
    @Before public void isolate() {
        prefs = InstrumentationRegistry.getInstrumentation().getTargetContext().getSharedPreferences("Dados", 0);
        saved = prefs.getAll();
        prefs.edit().remove("browser_tabs_v1").remove("browser_active_tab_v1").remove(SearchEngine.PREFERENCE).commit();
    }
    @After public void restore() {
        android.content.SharedPreferences.Editor edit = prefs.edit();
        for (String key : new String[]{"browser_tabs_v1", "browser_active_tab_v1", SearchEngine.PREFERENCE}) {
            Object value = saved.get(key);
            if (value == null) edit.remove(key);
            else if (value instanceof Integer) edit.putInt(key, (Integer) value);
            else edit.putString(key, (String) value);
        }
        edit.commit();
    }
    private static Object field(Object object, String name) {
        try { Field f = object.getClass().getDeclaredField(name); f.setAccessible(true); return f.get(object); }
        catch (Exception error) { throw new AssertionError(error); }
    }
    private static Object invoke(MainActivity a, String name, Class<?>[] types, Object... args) {
        try { Method m = MainActivity.class.getDeclaredMethod(name, types); m.setAccessible(true); return m.invoke(a, args); }
        catch (Exception error) { throw new AssertionError(error); }
    }
    private static final class Element extends GeckoSession.ContentDelegate.ContextElement {
        Element(String link, String type, String image, String text) {
            super("https://example.test/", link, "not selected text", "not selected text", type, image, text);
        }
    }
    private static Set<WebContextActions.Kind> kinds(Element element) {
        Set<WebContextActions.Kind> result = new HashSet<>();
        for (WebContextActions.Action action : WebContextActions.forElement(element)) result.add(action.kind);
        return result;
    }
    @Test public void nativeHitTestShowsOnlyApplicableActions() {
        Element link = new Element("https://example.test/link", "HTMLAnchorElement", null, "Texto do link");
        assertEquals(6, kinds(link).size());
        assertTrue(kinds(link).contains(WebContextActions.Kind.OPEN_PRIVATE));
        assertFalse(kinds(link).contains(WebContextActions.Kind.COPY_IMAGE));
        Element image = new Element(null, "HTMLImageElement", "https://example.test/img.png", null);
        assertEquals(4, kinds(image).size());
        assertTrue(kinds(image).contains(WebContextActions.Kind.COPY_IMAGE));
        Element both = new Element("https://example.test/link", "HTMLImageElement", "https://example.test/img.png", null);
        assertEquals(8, kinds(both).size());
        assertTrue(kinds(both).contains(WebContextActions.Kind.OPEN_LINK));
        assertTrue(kinds(both).contains(WebContextActions.Kind.SHARE_IMAGE));
        assertTrue(kinds(new Element(null, "HTMLDivElement", null, null)).isEmpty());
        assertTrue(kinds(new Element("javascript:alert(1)", "HTMLImageElement", "blob:local", null)).isEmpty());
        for (String url : new String[]{"http://example.test", "file:///tmp/image", "https://user:secret@example.test/", "https://example.test/\n"})
            assertFalse(url, WebContextActions.secure(url));
    }
    @Test public void callbackUsesNativePrivateSessionAndNeverPersistsPrivateTabs() {
        if (android.os.Build.VERSION.SDK_INT >= 33) InstrumentationRegistry.getInstrumentation().getUiAutomation()
            .grantRuntimePermission(InstrumentationRegistry.getInstrumentation().getTargetContext().getPackageName(), android.Manifest.permission.POST_NOTIFICATIONS);
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(a -> {
                GeckoEngineController engine = (GeckoEngineController) field(a, "geckoEngine");
                GeckoSession normal = engine.getSession();
                invoke(a, "showScreen", new Class<?>[]{int.class}, 2);
                normal.getNavigationDelegate().onLocationChange(normal, "https://example.test/", Collections.emptyList(), false);
                ((View) field(a, "vazio")).setVisibility(View.GONE);
                invoke(a, "finishPageProgress", new Class<?>[0]);
                normal.getContentDelegate().onContextMenu(normal, 20, 30,
                    new Element("https://example.test/private-secret", "HTMLAnchorElement", null, null));
                AlertDialog menu = (AlertDialog) field(a, "webContextMenu");
                assertNotNull(menu); assertTrue(menu.isShowing());
                assertEquals(4, menu.getListView().getAdapter().getCount());
                menu.getListView().performItemClick(null, 1, 1); // Real context menu private action.
                assertTrue(engine.getSession().getSettings().getUsePrivateMode());
                assertFalse(normal.getSettings().getUsePrivateMode());
                assertTrue((a.getWindow().getAttributes().flags & android.view.WindowManager.LayoutParams.FLAG_SECURE) != 0);
                String persisted = prefs.getString("browser_tabs_v1", "");
                assertFalse(persisted.contains("private-secret"));
                Bundle state = new Bundle();
                invoke(a, "onSaveInstanceState", new Class<?>[]{Bundle.class}, state);
                ArrayList<Bundle> tabs = state.getParcelableArrayList("snav_browser_tabs");
                // Use serialized output keys from the Activity, not assumptions about Gecko internals.
                for (String key : state.keySet()) {
                    Object value = state.get(key);
                    if (value instanceof String) assertFalse(((String) value).contains("private-secret"));
                }
                assertNotNull(tabs);
                assertEquals(1, tabs.size());
                for (Bundle tab : tabs) assertFalse(String.valueOf(tab.getString("url")).contains("private-secret"));
                assertFalse(a.findViewById(R.id.geckoview).isSaveEnabled());
                invoke(a, "closeBrowserTab", new Class<?>[]{int.class}, 1);
                assertSame(normal, engine.getSession());
                assertEquals(0, a.getWindow().getAttributes().flags & android.view.WindowManager.LayoutParams.FLAG_SECURE);
            });
        }
    }
    @Test public void enginePreferenceDrivesNavigationAndSurvivesRecreation() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            for (SearchEngine engine : SearchEngine.values()) {
                prefs.edit().putString(SearchEngine.PREFERENCE, engine.id).commit();
                scenario.onActivity(a -> assertEquals(engine.searchUrl("ação & x=1"), invoke(a, "buildSearchUrl", new Class<?>[]{String.class}, "ação & x=1")));
            }
            scenario.recreate();
            scenario.onActivity(a -> assertEquals(SearchEngine.BING.searchUrl("persistido"), invoke(a, "buildSearchUrl", new Class<?>[]{String.class}, "persistido")));
        }
    }
    @SuppressWarnings("unchecked")
    private static AlertDialog lastDialog(MainActivity activity) {
        try {
            Field f = SnavSnackbar.class.getDeclaredField("DIALOGS"); f.setAccessible(true);
            Map<android.app.Activity, List<java.lang.ref.WeakReference<android.app.Dialog>>> dialogs =
                (Map<android.app.Activity, List<java.lang.ref.WeakReference<android.app.Dialog>>>) f.get(null);
            List<java.lang.ref.WeakReference<android.app.Dialog>> list = dialogs.get(activity);
            return (AlertDialog) list.get(list.size() - 1).get();
        } catch (Exception error) { throw new AssertionError(error); }
    }
    @Test public void engineDialogCancelAndSaveAreRealAndUpdateSummary() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(a -> {
                invoke(a, "chooseSearchEngine", new Class<?>[0]);
                AlertDialog dialog = lastDialog(a);
                assertEquals(4, dialog.getListView().getAdapter().getCount());
                dialog.getListView().performItemClick(null, 1, 1);
                dialog.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
            });
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(a -> {
                assertEquals("google", prefs.getString(SearchEngine.PREFERENCE, "google"));
                invoke(a, "chooseSearchEngine", new Class<?>[0]);
                AlertDialog dialog = lastDialog(a);
                dialog.getListView().performItemClick(null, 1, 1);
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            });
            // AlertController dispatches button listeners through its main-thread Handler.
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(a -> {
                assertEquals("brave", prefs.getString(SearchEngine.PREFERENCE, "google"));
                assertEquals("Mecanismo padrão: Brave Search", ((android.widget.TextView) field(a, "searchEngineSummary")).getText().toString());
                assertEquals(SearchEngine.BRAVE.searchUrl("teste"), invoke(a, "buildSearchUrl", new Class<?>[]{String.class}, "teste"));
            });
        }
    }
    @Test public void copiedImageUsesSystemClipboardNotPlainText() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        byte[] png = android.util.Base64.decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+jY4kAAAAASUVORK5CYII=", 0);
        File file = ContextImageStore.stage(context.getCacheDir(), new ByteArrayInputStream(png), "image/png", false);
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(a -> {
                ClipboardManager clipboard = (ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE);
                ClipData previous = clipboard.getPrimaryClip();
                try {
                    invoke(a, "deliverContextImage", new Class<?>[]{File.class, String.class, boolean.class, boolean.class}, file, "image/png", true, false);
                    ClipData copied = clipboard.getPrimaryClip();
                    assertNotNull(copied); assertNull(copied.getItemAt(0).getText());
                    assertEquals("content", copied.getItemAt(0).getUri().getScheme());
                    assertTrue(copied.getDescription().hasMimeType("image/png"));
                } finally {
                    if (previous != null) clipboard.setPrimaryClip(previous);
                    else clipboard.setPrimaryClip(ClipData.newPlainText("", ""));
                }
            });
        } finally { file.delete(); }
    }
    @Test public void searchOverlayCannotLeaveDimLayerAfterImmediateClose() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(a -> {
                SearchView search = a.findViewById(R.id.settings_search_view);
                SettingsSearchController controller = (SettingsSearchController) field(a, "settingsSearch");
                search.setVisible(true);
                search.setText("pesquisa");
                assertEquals(View.VISIBLE, search.getVisibility());
                controller.close();
                assertFalse(search.isShowing());
                assertEquals(View.INVISIBLE, search.getVisibility());
                assertEquals("", search.getText().toString());
                int[] attrs = {com.google.android.material.R.attr.scrimBackground};
                android.content.res.TypedArray colors = search.getContext().obtainStyledAttributes(attrs);
                assertEquals(android.graphics.Color.TRANSPARENT, colors.getColor(0, -1)); colors.recycle();
            });
        }
    }
    private static final class Selected extends GeckoSession.SelectionActionDelegate.Selection {
        final List<String> executed = new ArrayList<>();
        Selected(String text, int flags) {
            super();
            try {
                Field content = GeckoSession.SelectionActionDelegate.Selection.class.getDeclaredField("text");
                content.setAccessible(true); content.set(this, text);
                Field bits = GeckoSession.SelectionActionDelegate.Selection.class.getDeclaredField("flags");
                bits.setAccessible(true); bits.setInt(this, flags);
            } catch (Exception error) { throw new AssertionError(error); }
            availableActions.add(GeckoSession.SelectionActionDelegate.ACTION_COPY);
            availableActions.add(GeckoSession.SelectionActionDelegate.ACTION_SELECT_ALL);
            availableActions.add(GeckoSession.SelectionActionDelegate.ACTION_HIDE);
        }
        @Override public void execute(String action) { executed.add(action); }
    }
    @Test public void nativeTextSelectionKeepsCopySelectAllAndGuardsPasswordSharing() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(a -> {
                GeckoEngineController engine = (GeckoEngineController) field(a, "geckoEngine");
                GeckoSession session = engine.getSession();
                invoke(a, "showScreen", new Class<?>[]{int.class}, 2);
                session.getNavigationDelegate().onLocationChange(session, "https://example.test/", Collections.emptyList(), false);
                ((View) field(a, "vazio")).setVisibility(View.GONE);
                invoke(a, "finishPageProgress", new Class<?>[0]);
                org.mozilla.geckoview.BasicSelectionActionDelegate delegate =
                    (org.mozilla.geckoview.BasicSelectionActionDelegate) session.getSelectionActionDelegate();
                Selected selection = new Selected("texto selecionado", 0);
                delegate.onShowActionRequest(session, selection);
                androidx.appcompat.view.menu.MenuBuilder menu = new androidx.appcompat.view.menu.MenuBuilder(a);
                delegate.onPrepareActionMode(null, menu);
                assertNotNull(menu.findItem(0x534e42)); // sharing supplied by Snav
                assertNotNull(menu.findItem(0x534e41)); // search supplied by Snav
                android.view.MenuItem copy = null;
                for (int n = 0; n < menu.size(); n++)
                    if (a.getString(android.R.string.copy).contentEquals(menu.getItem(n).getTitle())) copy = menu.getItem(n);
                assertNotNull("Copy remains Gecko's native command", copy);
                delegate.onActionItemClicked(null, copy);
                assertTrue(selection.executed.contains(GeckoSession.SelectionActionDelegate.ACTION_COPY));
                delegate.onHideAction(session, GeckoSession.SelectionActionDelegate.HIDE_REASON_NO_SELECTION);
                Selected password = new Selected("sensitive", GeckoSession.SelectionActionDelegate.FLAG_IS_PASSWORD);
                delegate.onShowActionRequest(session, password);
                menu.clear(); delegate.onPrepareActionMode(null, menu);
                assertNull(menu.findItem(0x534e42)); assertNull(menu.findItem(0x534e41));
                assertFalse(delegate.areExternalActionsEnabled());
                delegate.onHideAction(session, GeckoSession.SelectionActionDelegate.HIDE_REASON_NO_SELECTION);
            });
        }
    }
    @Test public void imageClipboardCarriesReadableBytesNotAddressAndFailureRemovesPartialFile() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        File cache = new File(context.getCacheDir(), "context-image-test"); cache.mkdirs();
        // Real, tiny PNG file; content URI bytes survive Android's FileProvider contract.
        byte[] png = android.util.Base64.decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+jY4kAAAAASUVORK5CYII=", 0);
        File staged = ContextImageStore.stage(context.getCacheDir(), new ByteArrayInputStream(png), "image/png", true);
        try {
            Uri uri = androidx.core.content.FileProvider.getUriForFile(context, context.getPackageName() + ".fileprovider", staged);
            assertEquals("content", uri.getScheme());
            ClipData clip = ClipData.newUri(context.getContentResolver(), "Imagem", uri);
            assertEquals(uri, clip.getItemAt(0).getUri()); assertNull(clip.getItemAt(0).getText());
            try (InputStream input = context.getContentResolver().openInputStream(uri); ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[256]; int count;
                while ((count = input.read(buffer)) != -1) bytes.write(buffer, 0, count);
                assertArrayEquals(png, bytes.toByteArray());
            }
            assertEquals("image/png", context.getContentResolver().getType(uri));
        } finally { staged.delete(); }
        final boolean[] closed = {false};
        InputStream broken = new InputStream() {
            @Override public int read() throws IOException { throw new IOException("simulated"); }
            @Override public void close() { closed[0] = true; }
        };
        try { ContextImageStore.stage(cache, broken, "image/png", false); fail("must reject read errors"); }
        catch (IOException expected) { assertTrue(closed[0]); }
        File[] remaining = ContextImageStore.directory(cache).listFiles();
        assertTrue(remaining == null || remaining.length == 0);
        ContextImageStore.directory(cache).delete(); cache.delete();
    }
}
