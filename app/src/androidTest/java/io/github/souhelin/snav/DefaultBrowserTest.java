package io.github.souhelin.snav;

import static org.junit.Assert.*;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import java.lang.reflect.Field;
import java.util.List;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class DefaultBrowserTest {
    private Context context;
    private SharedPreferences prefs;
    private String savedTabs;
    private int savedActive;
    private boolean hadTabs;
    private boolean hadActive;

    @Before public void prepare() {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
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

    private Intent link(String url) {
        return new Intent(Intent.ACTION_VIEW, Uri.parse(url)).setClass(context, MainActivity.class);
    }

    private void deliverNewIntent(MainActivity activity, String url) {
        // ActivityScenario tracks lifecycle events by its original launch intent. The app
        // correctly calls setIntent() in onNewIntent, so restore the test harness's filter
        // after verifying that behavior; otherwise Scenario ignores recreate/finish events.
        Intent original = activity.getIntent();
        Intent incoming = link(url);
        try {
            activity.onNewIntent(incoming);
            assertSame(incoming, activity.getIntent());
        } finally {
            activity.setIntent(original);
        }
    }

    private static Object field(Object instance, String name) {
        try {
            Field field = instance.getClass().getDeclaredField(name);
            field.setAccessible(true);
            return field.get(instance);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    private static List<?> tabs(MainActivity activity) {
        return (List<?>) field(activity, "browserTabs");
    }

    private static void assertBlankTab(Object tab) {
        Object url = field(tab, "url");
        assertTrue("A aba deve estar vazia, mas está em " + url,
            url == null || "about:blank".equals(url));
    }

    private static View findText(View view, String text) {
        if (view instanceof TextView && text.contentEquals(((TextView) view).getText())) return view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = findText(group.getChildAt(i), text);
                if (found != null) return found;
            }
        }
        return null;
    }

    @Test public void manifestAcceptsBothWebSchemes() {
        PackageManager pm = context.getPackageManager();
        for (String scheme : new String[] {"http", "https"}) {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(scheme + "://example.com/path"))
                .addCategory(Intent.CATEGORY_BROWSABLE).setPackage(context.getPackageName());
            assertFalse(scheme, pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY).isEmpty());
        }
    }

    @Test public void onlyValidHttpAndHttpsViewIntentsAreAccepted() {
        assertEquals("https://example.com/p?q=1#f", MainActivity.externalWebUri(link("HTTPS://example.com/p?q=1#f")).toString());
        assertNotNull(MainActivity.externalWebUri(link("http://example.com/")));
        for (String bad : new String[] {"file:///etc/passwd", "javascript:alert(1)", "content://a/b",
                "https://user@example.com/", "https:///missing", "https://example.com/white space",
                "https://example.com/%zz", "https://example.com/\\evil"}) {
            assertNull(bad, MainActivity.externalWebUri(link(bad)));
        }
        assertNull(MainActivity.externalWebUri(new Intent(Intent.ACTION_SEND).setData(Uri.parse("https://example.com"))));
        assertNull(MainActivity.externalWebUri(new Intent(Intent.ACTION_VIEW)));
    }

    @Test public void coldAndWarmLinksKeepTabsAndRecreationDoesNotReopenIntent() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(link("https://example.com/first"))) {
            scenario.onActivity(activity -> {
                assertEquals(1, tabs(activity).size());
                assertEquals("https://example.com/first", field(tabs(activity).get(0), "url"));
                assertEquals(View.VISIBLE, activity.findViewById(R.id.tela2).getVisibility());
                deliverNewIntent(activity, "https://example.org/second");
                assertEquals(2, tabs(activity).size());
                assertEquals("https://example.org/second", field(tabs(activity).get(1), "url"));
            });
            scenario.recreate();
            scenario.onActivity(activity -> assertEquals(2, tabs(activity).size()));
        }
    }

    @Test public void initialBlankCallbackDoesNotOverwriteExternalNavigation() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                deliverNewIntent(activity, "https://example.com/requested");
                GeckoEngineController engine = (GeckoEngineController) field(activity, "geckoEngine");
                org.mozilla.geckoview.GeckoSession session = engine.getSession();
                session.getNavigationDelegate().onLocationChange(
                    session, "about:blank", java.util.Collections.emptyList(), false);
                assertEquals("https://example.com/requested", field(tabs(activity).get(0), "url"));
                session.getNavigationDelegate().onLocationChange(
                    session, "https://example.com/requested", java.util.Collections.emptyList(), false);
                assertEquals("https://example.com/requested", field(tabs(activity).get(0), "url"));
                // Once a real location has arrived, a subsequent blank is not suppressed.
                session.getNavigationDelegate().onLocationChange(
                    session, "about:blank", java.util.Collections.emptyList(), false);
                assertEquals("about:blank", field(tabs(activity).get(0), "url"));
            });
        }
    }

    @Test public void pendingExternalLinkIsSavedBeforeGeckoReportsItsLocation() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                deliverNewIntent(activity, "https://example.com/requested");
                GeckoEngineController engine = (GeckoEngineController) field(activity, "geckoEngine");
                org.mozilla.geckoview.GeckoSession session = engine.getSession();
                session.getNavigationDelegate().onLocationChange(
                    session, "about:blank", java.util.Collections.emptyList(), false);
                assertEquals("https://example.com/requested", field(tabs(activity).get(0), "url"));
                assertSame(session, field(activity, "externalReturnSession"));
            });
            scenario.recreate();
            scenario.onActivity(activity -> {
                assertEquals("https://example.com/requested", field(tabs(activity).get(0), "url"));
                assertNotNull(field(activity, "externalReturnSession"));
            });
        }
    }

    @Test public void httpRequiresConsentAndRestoresPendingPrompt() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(link("http://example.com:80/path?q=1"))) {
            scenario.onActivity(activity -> {
                assertEquals("http://example.com:80/path?q=1", field(activity, "pendingExternalHttp"));
                assertBlankTab(tabs(activity).get(0));
            });
            scenario.recreate();
            scenario.onActivity(activity -> {
                BottomSheetDialog dialog = (BottomSheetDialog) field(activity, "externalLinkDialog");
                assertNotNull(dialog);
                View accept = findText(dialog.getWindow().getDecorView(), "Tentar HTTPS");
                assertNotNull(accept);
                accept.performClick();
                assertNull(field(activity, "pendingExternalHttp"));
                assertEquals("https://example.com/path?q=1", field(tabs(activity).get(0), "url"));
            });
        }
    }

    @Test public void httpCancellationDoesNotNavigate() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(link("http://example.com/path"))) {
            scenario.onActivity(activity -> {
                BottomSheetDialog dialog = (BottomSheetDialog) field(activity, "externalLinkDialog");
                View cancel = findText(dialog.getWindow().getDecorView(), "Cancelar");
                assertNotNull(cancel);
                cancel.performClick();
                assertNull(field(activity, "pendingExternalHttp"));
                assertBlankTab(tabs(activity).get(0));
            });
        }
    }

    @Test public void externalReturnMarkerSurvivesRecreation() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(link("https://example.com/"))) {
            scenario.onActivity(activity -> assertNotNull(field(activity, "externalReturnSession")));
            scenario.recreate();
            scenario.onActivity(activity -> {
                Object engine = field(activity, "geckoEngine");
                assertSame(((GeckoEngineController) engine).getSession(), field(activity, "externalReturnSession"));
            });
        }
    }

    @Test public void backAtStartOfExternalTabFinishesActivity() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(link("https://example.com/"))) {
            scenario.onActivity(activity -> {
                try {
                    java.lang.reflect.Method fallback = MainActivity.class.getDeclaredMethod("handleBackNavigationFallback");
                    fallback.setAccessible(true);
                    fallback.invoke(activity);
                    assertTrue(activity.isFinishing());
                } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
            });
        }
    }

    @Test public void explicitUnsupportedLinksDoNotNavigate() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(link("file:///etc/passwd"))) {
            scenario.onActivity(activity -> {
                assertBlankTab(tabs(activity).get(0));
                deliverNewIntent(activity, "https://user@example.com/");
                assertBlankTab(tabs(activity).get(0));
                assertNull(field(activity, "externalReturnSession"));
            });
        }
    }

    @Test public void settingsReflectTheSystemRole() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                TextView status = activity.findViewById(R.id.default_browser_status);
                assertNotNull(activity.findViewById(R.id.button_default_browser));
                if (Build.VERSION.SDK_INT >= 29) {
                    android.app.role.RoleManager manager = activity.getSystemService(android.app.role.RoleManager.class);
                    boolean held = manager != null && manager.isRoleAvailable(android.app.role.RoleManager.ROLE_BROWSER)
                        && manager.isRoleHeld(android.app.role.RoleManager.ROLE_BROWSER);
                    if (manager != null && manager.isRoleAvailable(android.app.role.RoleManager.ROLE_BROWSER)) {
                        assertEquals(held ? "O Snav é o navegador padrão deste dispositivo."
                            : "O Snav não está definido como navegador padrão.", status.getText().toString());
                    }
                } else assertTrue(status.getText().length() > 0);
            });
        }
    }
}
