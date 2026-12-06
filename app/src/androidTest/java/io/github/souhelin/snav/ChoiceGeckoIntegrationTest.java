package io.github.souhelin.snav;

import static org.junit.Assert.*;

import android.app.Instrumentation;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.widget.FrameLayout;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.net.URLEncoder;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mozilla.geckoview.GeckoSession;

/** Real HTML select -> Gecko -> native MDC -> DOM input/change and form data. No JS bridge. */
@RunWith(AndroidJUnit4.class)
public class ChoiceGeckoIntegrationTest {
    private static final Instrumentation INSTRUMENTATION = InstrumentationRegistry.getInstrumentation();
    private static final class Harness implements AutoCloseable {
        final ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class);
        final AtomicReference<String> title = new AtomicReference<>("");
        final CountDownLatch painted = new CountDownLatch(1);
        GeckoSession session;
        RefreshAwareGeckoView browser;
        GeckoPromptController prompts;
        int x, y;
        Harness(boolean multiple) throws Exception {
            String html = "<meta name='viewport' content='width=device-width,initial-scale=1'><title>ready</title>"
                + "<style>body{margin:0}select,button{display:block;width:100vw;height:80px;font-size:20px}</style>"
                + "<form id=f><select name=pick id=s " + (multiple ? "multiple size=1" : "") + ">"
                + "<optgroup label='Grupo'><option value=a selected>Primeira</option>"
                + "<option value=b>Segunda</option><option value=c disabled>Bloqueada</option></optgroup></select>"
                + "<button>Enviar</button></form><script>let inputs=0,changes=0;"
                + "s.oninput=()=>inputs++;s.onchange=()=>{changes++;document.title='change:'+"
                + "Array.from(s.selectedOptions).map(x=>x.value).join(',')+':'+inputs+':'+changes};"
                + "f.onsubmit=e=>{e.preventDefault();document.title='form:'+new FormData(f).getAll('pick').join(',')};</script>";
            scenario.onActivity(activity -> {
                FrameLayout frame = new FrameLayout(activity);
                frame.setKeepScreenOn(true);
                activity.setContentView(frame);
                browser = new RefreshAwareGeckoView(activity, null);
                frame.addView(browser, new FrameLayout.LayoutParams(-1, -1));
                session = new GeckoSession();
                session.setContentDelegate(new GeckoSession.ContentDelegate() {
                    @Override public void onTitleChange(GeckoSession current, String value) { title.set(value); }
                    @Override public void onFirstContentfulPaint(GeckoSession current) { painted.countDown(); }
                });
                prompts = new GeckoPromptController(activity, session, () -> "data:text/html,fixture", () -> true);
                session.open(GeckoEngineController.getRuntime());
                browser.setSession(session);
                session.setActive(true);
                try { session.loadUri("data:text/html;charset=utf-8," + URLEncoder.encode(html, "UTF-8").replace("+", "%20")); }
                catch (Exception error) { throw new AssertionError(error); }
            });
            assertTrue("Gecko não pintou o formulário", painted.await(45, TimeUnit.SECONDS));
            INSTRUMENTATION.waitForIdleSync();
            SystemClock.sleep(500);
            scenario.onActivity(activity -> {
                int[] position = new int[2]; browser.getLocationOnScreen(position);
                x = position[0] + browser.getWidth() / 2;
                y = position[1] + Math.round(40 * activity.getResources().getDisplayMetrics().density);
            });
        }
        void tap(int verticalOffset) {
            long deadline = SystemClock.uptimeMillis() + 5000;
            final boolean[] focused = {false};
            do {
                scenario.onActivity(activity -> focused[0] = activity.hasWindowFocus());
                if (focused[0]) break;
                SystemClock.sleep(25);
            } while (SystemClock.uptimeMillis() < deadline);
            assertTrue("Sem foco para tocar no formulário", focused[0]);
            long now = SystemClock.uptimeMillis();
            MotionEvent down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y + verticalOffset, 0);
            MotionEvent up = MotionEvent.obtain(now, now + 70, MotionEvent.ACTION_UP, x, y + verticalOffset, 0);
            INSTRUMENTATION.sendPointerSync(down); INSTRUMENTATION.sendPointerSync(up);
            down.recycle(); up.recycle();
        }
        void openSelect() {
            tap(0);
            long deadline = SystemClock.uptimeMillis() + 10000;
            final boolean[] showing = {false};
            do {
                scenario.onActivity(activity -> {
                    try {
                        java.lang.reflect.Field field = GeckoPromptController.class.getDeclaredField("pending");
                        field.setAccessible(true);
                        showing[0] = field.get(prompts) != null;
                    } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
                });
                if (showing[0]) break;
                SystemClock.sleep(25);
            } while (SystemClock.uptimeMillis() < deadline);
            assertTrue("O select HTML não abriu ChoicePrompt", showing[0]);
        }
        void awaitTitle(String expected) {
            long deadline = SystemClock.uptimeMillis() + 10000;
            while (!expected.equals(title.get()) && SystemClock.uptimeMillis() < deadline) SystemClock.sleep(25);
            assertEquals(expected, title.get());
        }
        @Override public void close() {
            scenario.onActivity(activity -> { prompts.close(); browser.releaseSession(); session.close(); });
            scenario.close();
        }
    }

    @Test public void singleSelectSendsInputChangeAndPreservesFormValueOnCancel() throws Exception {
        try (Harness harness = new Harness(false)) {
            harness.openSelect();
            harness.scenario.onActivity(activity -> {
                android.widget.ListView rows = ChoicePromptTest.list(ChoicePromptTest.dialog(harness.prompts));
                assertEquals(4, rows.getAdapter().getCount());
                assertFalse(rows.getAdapter().isEnabled(0));
                assertFalse(rows.getAdapter().isEnabled(3));
                ChoicePromptTest.click(rows, 2);
            });
            harness.awaitTitle("change:b:1:1");
            harness.openSelect();
            harness.scenario.onActivity(activity -> ChoicePromptTest.dialog(harness.prompts).cancel());
            // Submit via a real touch, not DOM mutation or a fabricated confirm response.
            final int[] offset = {0};
            harness.scenario.onActivity(activity -> offset[0] = Math.round(80 * activity.getResources().getDisplayMetrics().density));
            harness.tap(offset[0]);
            harness.awaitTitle("form:b");
        }
    }

    @Test public void multipleSelectReturnsAllChoicesAndNavigationRemainsUsable() throws Exception {
        try (Harness harness = new Harness(true)) {
            harness.openSelect();
            harness.scenario.onActivity(activity -> {
                androidx.appcompat.app.AlertDialog window = ChoicePromptTest.dialog(harness.prompts);
                ChoicePromptTest.click(ChoicePromptTest.list(window), 2);
                window.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).performClick();
            });
            harness.awaitTitle("change:a,b:1:1");
            harness.openSelect();
            AtomicReference<androidx.appcompat.app.AlertDialog> window = new AtomicReference<>();
            harness.scenario.onActivity(activity -> {
                window.set(ChoicePromptTest.dialog(harness.prompts));
                harness.session.loadUri("data:text/html,<title>navigated</title><p>Next page</p>");
            });
            harness.awaitTitle("navigated");
            INSTRUMENTATION.waitForIdleSync();
            harness.scenario.onActivity(activity -> assertFalse("Prompt antigo permaneceu após navegação", window.get().isShowing()));
        }
    }
}
