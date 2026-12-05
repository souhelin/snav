package io.github.souhelin.snav;

import static org.junit.Assert.*;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.service.notification.StatusBarNotification;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Before;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mozilla.geckoview.GeckoSession;

/** Real Activity, real private GeckoSessions and the actual Android notification PendingIntent. */
@RunWith(AndroidJUnit4.class)
public class PrivateBrowsingTest {
    static Object field(Object target, String name) {
        try { Field f = target.getClass().getDeclaredField(name); f.setAccessible(true); return f.get(target); }
        catch (ReflectiveOperationException error) { throw new AssertionError(error); }
    }
    static Object invoke(MainActivity activity, String name, Class<?>[] types, Object... args) {
        try { Method m = MainActivity.class.getDeclaredMethod(name, types); m.setAccessible(true); return m.invoke(activity, args); }
        catch (ReflectiveOperationException error) { throw new AssertionError(error); }
    }
    static void open(MainActivity activity) {
        invoke(activity, "createBrowserTab", new Class<?>[]{String.class, boolean.class}, null, true);
    }
    static GeckoEngineController engine(MainActivity activity) { return (GeckoEngineController) field(activity, "geckoEngine"); }
    static View text(View root, String expected) {
        if (root == null || root.getVisibility() != View.VISIBLE) return null;
        if (root instanceof TextView && expected.contentEquals(((TextView) root).getText())) return root;
        if (root instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) root).getChildCount(); i++) {
            View result = text(((ViewGroup) root).getChildAt(i), expected);
            if (result != null) return result;
        }
        return null;
    }
    private static View description(View root, String expected) {
        if (root.getVisibility() != View.VISIBLE) return null;
        if (expected.contentEquals(root.getContentDescription() == null ? "" : root.getContentDescription())) return root;
        if (root instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) root).getChildCount(); i++) {
            View result = description(((ViewGroup) root).getChildAt(i), expected);
            if (result != null) return result;
        }
        return null;
    }
    private static void click(View label) {
        assertNotNull(label);
        while (!label.isClickable() && label.getParent() instanceof View) label = (View) label.getParent();
        assertTrue(label.isClickable());
        label.performClick();
    }
    static Context context() { return InstrumentationRegistry.getInstrumentation().getTargetContext(); }
    private String savedTabs;
    private int savedActive;
    private boolean hadTabs, hadActive;
    @Before public void notificationsAllowed() {
        android.content.SharedPreferences prefs = context().getSharedPreferences("Dados", 0);
        hadTabs = prefs.contains("browser_tabs_v1"); hadActive = prefs.contains("browser_active_tab_v1");
        savedTabs = prefs.getString("browser_tabs_v1", ""); savedActive = prefs.getInt("browser_active_tab_v1", 0);
        prefs.edit().remove("browser_tabs_v1").remove("browser_active_tab_v1").commit();
        if (Build.VERSION.SDK_INT >= 33) InstrumentationRegistry.getInstrumentation().getUiAutomation()
            .grantRuntimePermission(context().getPackageName(), Manifest.permission.POST_NOTIFICATIONS);
    }
    @After public void restoreTabs() {
        android.content.SharedPreferences.Editor edit = context().getSharedPreferences("Dados", 0).edit();
        if (hadTabs) edit.putString("browser_tabs_v1", savedTabs); else edit.remove("browser_tabs_v1");
        if (hadActive) edit.putInt("browser_active_tab_v1", savedActive); else edit.remove("browser_active_tab_v1");
        edit.commit();
    }
    private static Notification notification() {
        for (StatusBarNotification item : context().getSystemService(NotificationManager.class).getActiveNotifications())
            if (item.getId() == PrivateBrowsingService.NOTIFICATION_ID) return item.getNotification();
        return null;
    }
    private static Notification awaitNotification(boolean expected) {
        long deadline = SystemClock.uptimeMillis() + 10000;
        Notification value;
        do {
            value = notification();
            if ((value != null) == expected) return value;
            SystemClock.sleep(30);
        } while (SystemClock.uptimeMillis() < deadline);
        fail(expected ? "Notificação anônima não foi publicada" : "Notificação anônima não foi removida");
        return null;
    }

    @Test public void bothMenusOpenTheSamePrivateHomeAndNormalNewTabStaysNormal() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                GeckoSession normal = engine(activity).getSession();
                invoke(activity, "showMenuBottomSheet", new Class<?>[0]);
                BottomSheetDialog menu = (BottomSheetDialog) field(activity, "activeMenuSheet");
                click(text(menu.findViewById(com.google.android.material.R.id.design_bottom_sheet), "Nova aba anônima"));
                GeckoSession first = engine(activity).getSession();
                assertTrue(first.getSettings().getUsePrivateMode());
                assertFalse(normal.getSettings().getUsePrivateMode());
                assertTrue(activity.findViewById(R.id.private_browsing_notice).isShown());
                assertEquals("Anônimo", ((TextView) activity.findViewById(R.id.text_icon)).getText().toString());
                assertEquals(View.GONE, activity.findViewById(R.id.home_shortcuts_card).getVisibility());
                invoke(activity, "showTabsBottomSheet", new Class<?>[0]);
                View host = activity.findViewById(R.id.snav_snackbar_host);
                click(description(host, "Mais opções de abas"));
                click(text(host, "Nova aba anônima"));
                GeckoSession second = engine(activity).getSession();
                assertNotSame(first, second);
                assertTrue(second.getSettings().getUsePrivateMode());
                assertEquals(first.getSettings().getContextId(), second.getSettings().getContextId());
                assertNotNull(first.getSettings().getContextId());
                invoke(activity, "createBrowserTab", new Class<?>[0]);
                assertFalse(engine(activity).getSession().getSettings().getUsePrivateMode());
                assertEquals(View.GONE, activity.findViewById(R.id.private_browsing_notice).getVisibility());
                activity.closePrivateBrowsing();
                assertFalse(first.isOpen()); assertFalse(second.isOpen());
                assertTrue(normal.isOpen());
            });
            awaitNotification(false);
        }
    }

    @Test public void notificationClosesOnlyPrivateTabsAndPurgesTemporaryFiles() throws Exception {
        AtomicReference<GeckoSession> normal = new AtomicReference<>(), privateSession = new AtomicReference<>();
        File privateFile = new File(ContextImageStore.directory(context().getCacheDir()), "private-test.tmp");
        File normalFile = new File(ContextImageStore.directory(context().getCacheDir()), "snav-test.tmp");
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                normal.set(engine(activity).getSession());
                open(activity); privateSession.set(engine(activity).getSession());
            });
            Notification active = awaitNotification(true);
            assertNotEquals(0, active.flags & Notification.FLAG_ONGOING_EVENT);
            assertNotEquals(0, active.flags & Notification.FLAG_FOREGROUND_SERVICE);
            assertEquals(Notification.VISIBILITY_SECRET, active.visibility);
            assertEquals("Navegação anônima ativa", active.extras.getString(Notification.EXTRA_TITLE));
            assertFalse(active.extras.toString().contains("https://"));
            privateFile.getParentFile().mkdirs();
            assertTrue(privateFile.createNewFile()); assertTrue(normalFile.createNewFile());
            active.contentIntent.send(); // Not a direct call to the close method.
            awaitNotification(false);
            scenario.onActivity(activity -> {
                assertSame(normal.get(), engine(activity).getSession());
                assertTrue(normal.get().isOpen());
                assertFalse(privateSession.get().isOpen());
                assertFalse(engine(activity).ownsSession(privateSession.get()));
                assertFalse(privateFile.exists()); assertTrue(normalFile.exists());
                assertEquals(0, activity.getWindow().getAttributes().flags & android.view.WindowManager.LayoutParams.FLAG_SECURE);
            });
        } finally { privateFile.delete(); normalFile.delete(); }
    }

    @Test public void privateSearchAndSessionStateDoNotLeakAndRecreationEndsPrivateMode() {
        AtomicReference<GeckoSession> oldPrivate = new AtomicReference<>();
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                open(activity); oldPrivate.set(engine(activity).getSession());
                String secret = "snav-private-fixture-secret";
                EditText input = activity.findViewById(R.id.edittext1);
                input.setText(secret);
                invoke(activity, "refreshSearchSuggestions", new Class<?>[]{String.class}, "");
                assertEquals(0, ((ViewGroup) activity.findViewById(R.id.search_suggestions_container)).getChildCount());
                String uri = "https://example.test/" + secret;
                oldPrivate.get().getNavigationDelegate().onLocationChange(oldPrivate.get(), uri, java.util.Collections.emptyList(), false);
                oldPrivate.get().getContentDelegate().onTitleChange(oldPrivate.get(), secret);
                Bundle state = new Bundle();
                invoke(activity, "onSaveInstanceState", new Class<?>[]{Bundle.class}, state);
                assertFalse(state.containsKey("snav_gecko_session_state"));
                assertFalse(state.containsKey("snav_gecko_current_uri"));
                List<Bundle> saved = state.getParcelableArrayList("snav_browser_tabs");
                assertNotNull(saved);
                for (Bundle tab : saved) assertFalse(tab.toString().contains(secret));
                for (Object value : activity.getSharedPreferences("Dados", 0).getAll().values()) assertFalse(String.valueOf(value).contains(secret));
                for (Object value : activity.getSharedPreferences("snav_browser_library_v1", 0).getAll().values()) assertFalse(String.valueOf(value).contains(secret));
                assertFalse(activity.findViewById(R.id.geckoview).isSaveEnabled());
                assertEquals(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS,
                    activity.findViewById(R.id.geckoview).getImportantForAutofill());
            });
            scenario.recreate();
            scenario.onActivity(activity -> {
                assertFalse(engine(activity).getSession().getSettings().getUsePrivateMode());
                assertFalse(oldPrivate.get().isOpen());
                assertEquals("", ((EditText) activity.findViewById(R.id.edittext1)).getText().toString());
            });
            awaitNotification(false);
        }
    }

    @Test public void lastPrivateTabClosesNativeEpochAndFinishRemovesNotification() {
        AtomicReference<GeckoSession> first = new AtomicReference<>(), second = new AtomicReference<>();
        ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class);
        try {
            scenario.onActivity(activity -> { open(activity); first.set(engine(activity).getSession()); });
            awaitNotification(true);
            scenario.onActivity(activity -> {
                int index = (Integer) field(activity, "activeBrowserTab");
                invoke(activity, "closeBrowserTab", new Class<?>[]{int.class}, index);
                assertFalse(first.get().isOpen());
            });
            awaitNotification(false);
            scenario.onActivity(activity -> {
                if (field(activity, "activePanel") != null) activity.onBackPressed();
                open(activity); second.set(engine(activity).getSession());
                assertNotEquals(first.get().getSettings().getContextId(), second.get().getSettings().getContextId());
            });
            awaitNotification(true);
            scenario.onActivity(MainActivity::finishAndRemoveTask);
            awaitNotification(false);
            assertFalse(second.get().isOpen());
        } finally { scenario.close(); }
    }
    @Test public void privateDownloadsWarnBeforeSavingAndCancelUnfinishedFilesOnEnd() throws Exception {
        String name = "snav-private-download-" + java.util.UUID.randomUUID() + ".txt";
        java.util.concurrent.CountDownLatch reading = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.CountDownLatch closed = new java.util.concurrent.CountDownLatch(1);
        java.io.InputStream input = new java.io.InputStream() {
            boolean sent;
            @Override public int read() throws java.io.IOException { throw new java.io.IOException("Use buffered read"); }
            @Override public int read(byte[] bytes, int offset, int length) throws java.io.IOException {
                if (!sent) { sent = true; bytes[offset] = 1; return 1; }
                reading.countDown();
                try { if (!closed.await(15, java.util.concurrent.TimeUnit.SECONDS)) throw new java.io.IOException("timeout"); }
                catch (InterruptedException error) { Thread.currentThread().interrupt(); throw new java.io.IOException(error); }
                throw new java.io.IOException("closed");
            }
            @Override public void close() { closed.countDown(); }
        };
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                open(activity);
                org.mozilla.geckoview.WebResponse response = new org.mozilla.geckoview.WebResponse.Builder("https://example.test/" + name)
                    .isSecure(true).statusCode(200).header("Content-Type", "text/plain").body(input).build();
                invoke(activity, "handleGeckoDownload", new Class<?>[]{org.mozilla.geckoview.WebResponse.class}, response);
                List<?> dialogs = (List<?>) field(activity, "privateDialogs");
                BottomSheetDialog dialog = (BottomSheetDialog) ((java.lang.ref.WeakReference<?>) dialogs.get(dialogs.size() - 1)).get();
                assertNotNull(dialog); assertTrue(dialog.isShowing());
                View root = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
                assertNotNull(text(root, "Salvar " + name + " na pasta Downloads. Este arquivo ficará no dispositivo mesmo após encerrar a navegação anônima. Downloads incompletos serão cancelados ao encerrar a sessão."));
                click(text(root, "Baixar"));
            });
            assertTrue("Private download did not start", reading.await(15, java.util.concurrent.TimeUnit.SECONDS));
            for (StatusBarNotification notice : context().getSystemService(NotificationManager.class).getActiveNotifications())
                assertFalse(notice.getNotification().extras.toString().contains(name));
            scenario.onActivity(MainActivity::closePrivateBrowsing);
            assertTrue("Private response not closed", closed.await(5, java.util.concurrent.TimeUnit.SECONDS));
            long deadline = SystemClock.uptimeMillis() + 10000;
            boolean remains;
            do {
                try (android.database.Cursor cursor = context().getContentResolver().query(
                        android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, new String[]{"_id"},
                        "_display_name = ?", new String[]{name}, null)) {
                    remains = cursor != null && cursor.moveToFirst();
                }
                if (!remains) break;
                SystemClock.sleep(30);
            } while (SystemClock.uptimeMillis() < deadline);
            assertFalse("Unfinished private download remained in MediaStore", remains);
        } finally { input.close(); }
    }

    private static void notificationAppOp(String mode) throws Exception {
        try (android.os.ParcelFileDescriptor descriptor = InstrumentationRegistry.getInstrumentation().getUiAutomation()
                .executeShellCommand("appops set " + context().getPackageName() + " POST_NOTIFICATION " + mode);
             java.io.InputStream result = new android.os.ParcelFileDescriptor.AutoCloseInputStream(descriptor)) {
            while (result.read() != -1) { }
        }
    }

    @Test public void disabledNotificationsNeverStartAnUnannouncedPrivateSession() throws Exception {
        notificationAppOp("ignore");
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                assertFalse(PrivateBrowsingService.canNotify(activity));
                GeckoSession normal = engine(activity).getSession();
                open(activity);
                assertSame(normal, engine(activity).getSession());
                assertFalse(normal.getSettings().getUsePrivateMode());
                assertFalse((Boolean) field(activity, "privateNotificationStarted"));
            });
            awaitNotification(false);
        } finally { notificationAppOp("allow"); }
    }

}
