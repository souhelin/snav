package io.github.souhelin.snav;

import static org.junit.Assert.*;

import android.Manifest;
import android.content.pm.PackageManager;
import androidx.appcompat.app.AlertDialog;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.lang.reflect.Field;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mozilla.gecko.util.GeckoBundle;
import org.mozilla.geckoview.GeckoSession;
import org.mozilla.geckoview.GeckoSession.PermissionDelegate;

@RunWith(AndroidJUnit4.class)
public class SitePermissionsTest {
    static Object field(Object target, String name) {
        try { Field field = target.getClass().getDeclaredField(name); field.setAccessible(true); return field.get(target); }
        catch (ReflectiveOperationException error) { throw new AssertionError(error); }
    }
    static void set(Object target, String name, Object value) {
        try { Field field = target.getClass().getDeclaredField(name); field.setAccessible(true); field.set(target, value); }
        catch (ReflectiveOperationException error) { throw new AssertionError(error); }
    }
    private static GeckoSession foreground(MainActivity activity) {
        try {
            java.lang.reflect.Method method = MainActivity.class.getDeclaredMethod("showScreen", int.class);
            method.setAccessible(true); method.invoke(activity, 2);
        } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
        GeckoEngineController engine = (GeckoEngineController) field(activity, "geckoEngine");
        // No external server or TLS exception: set only the delegate's fixture origin.
        set(engine, "currentUri", "https://example.test/");
        return engine.getSession();
    }
    private static PermissionDelegate.ContentPermission permission(String kind) {
        try {
            GeckoBundle bundle = new GeckoBundle();
            bundle.putString("uri", "https://example.test/");
            bundle.putString("principal", "fixture");
            bundle.putString("perm", kind);
            bundle.putInt("value", PermissionDelegate.ContentPermission.VALUE_PROMPT);
            java.lang.reflect.Constructor<PermissionDelegate.ContentPermission> constructor =
                PermissionDelegate.ContentPermission.class.getDeclaredConstructor(GeckoBundle.class);
            constructor.setAccessible(true);
            return constructor.newInstance(bundle);
        } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
    }

    @Test public void settingsDoNotRequestRuntimePermissionsAndAutoplayHasNoConsentDialog() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            AtomicInteger value = new AtomicInteger();
            scenario.onActivity(activity -> {
                assertNull(field(activity, "androidConsentDialog"));
                assertNull(field(activity, "pendingAndroidPermissionCallback"));
                assertTrue(((List<?>) field(activity, "sitePermissionDialogs")).isEmpty());
                GeckoSession session = foreground(activity);
                session.getPermissionDelegate().onContentPermissionRequest(session, permission("autoplay-media-audible"))
                    .accept(value::set);
                assertTrue(((List<?>) field(activity, "sitePermissionDialogs")).isEmpty());
            });
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            assertEquals(PermissionDelegate.ContentPermission.VALUE_DENY, value.get());
        }
    }

    @Test public void androidMicPermissionWaitsForExplicitSiteConsentAndCancelRejectsOnce() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            AtomicInteger rejected = new AtomicInteger(), granted = new AtomicInteger();
            scenario.onActivity(activity -> {
                assertNotEquals("Teste requer emulador sem permissão de microfone prévia", PackageManager.PERMISSION_GRANTED,
                    activity.checkSelfPermission(Manifest.permission.RECORD_AUDIO));
                activity.getSharedPreferences("Dados", 0).edit().putBoolean("allow_microphone", true).apply();
                GeckoSession session = foreground(activity);
                session.getPermissionDelegate().onAndroidPermissionsRequest(session,
                    new String[] {Manifest.permission.RECORD_AUDIO}, new PermissionDelegate.Callback() {
                        @Override public void grant() { granted.incrementAndGet(); }
                        @Override public void reject() { rejected.incrementAndGet(); }
                    });
                assertNull("Não deve pedir autorização Android antes do consentimento", field(activity, "pendingAndroidPermissionCallback"));
                AlertDialog consent = (AlertDialog) field(activity, "androidConsentDialog");
                assertNotNull(consent); assertTrue(consent.isShowing());
                assertEquals(0, granted.get()); assertEquals(0, rejected.get());
                consent.cancel();
            });
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            assertEquals(0, granted.get()); assertEquals(1, rejected.get());
        }
    }

    @Test public void locationIsAskedOnlyOnRequestAndNavigationDismissesPendingConsent() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            AtomicInteger result = new AtomicInteger();
            scenario.onActivity(activity -> {
                activity.getSharedPreferences("Dados", 0).edit().putBoolean("allow_location", true).apply();
                GeckoSession session = foreground(activity);
                session.getPermissionDelegate().onContentPermissionRequest(session, permission("geolocation")).accept(result::set);
                List<?> dialogs = (List<?>) field(activity, "sitePermissionDialogs");
                assertEquals(1, dialogs.size());
                assertTrue(((AlertDialog) dialogs.get(0)).isShowing());
                assertNull(field(activity, "pendingAndroidPermissionCallback"));
                try {
                    java.lang.reflect.Method clear = MainActivity.class.getDeclaredMethod("clearTransientPermissionConsent");
                    clear.setAccessible(true); clear.invoke(activity);
                } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
            });
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            assertEquals(PermissionDelegate.ContentPermission.VALUE_DENY, result.get());
        }
    }
}
