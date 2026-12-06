package io.github.souhelin.snav;

import static org.junit.Assert.*;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.MediaStore;
import androidx.core.content.FileProvider;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mozilla.geckoview.GeckoSession;
import org.mozilla.geckoview.GeckoSession.PromptDelegate.FilePrompt;
import org.mozilla.geckoview.GeckoSession.PromptDelegate.PromptResponse;

@RunWith(AndroidJUnit4.class)
public class FileUploadTest {
    private static final Instrumentation INSTRUMENTATION = InstrumentationRegistry.getInstrumentation();
    static final class Prompt extends FilePrompt {
        final CountDownLatch done = new CountDownLatch(1);
        Uri[] files;
        int dismissals;
        Prompt(int type, int capture, String... mime) {
            super("upload-test", null, type, capture, mime, new Observer() {});
        }
        @Override public PromptResponse confirm(Context context, Uri[] files) {
            this.files = files;
            PromptResponse response = super.confirm(context, files);
            done.countDown();
            return response;
        }
        @Override public PromptResponse dismiss() {
            dismissals++;
            PromptResponse response = super.dismiss();
            done.countDown();
            return response;
        }
    }

    private static GeckoPromptController bind(MainActivity activity, GeckoPromptController replacement) {
        try {
            java.lang.reflect.Field field = MainActivity.class.getDeclaredField("geckoPrompts");
            field.setAccessible(true);
            GeckoPromptController original = (GeckoPromptController) field.get(activity);
            field.set(activity, replacement);
            return original;
        } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
    }

    /** A programmatic performItemClick can invoke a detached/hidden list and miss UI regressions. */
    private static void tapVisibleSource(ActivityScenario<MainActivity> scenario,
            GeckoPromptController prompts, String label) {
        android.graphics.Rect bounds = new android.graphics.Rect();
        long deadline = android.os.SystemClock.uptimeMillis() + 5000;
        do {
            scenario.onActivity(activity -> {
                bounds.setEmpty();
                androidx.appcompat.app.AlertDialog dialog = ChoicePromptTest.dialog(prompts);
                if (dialog == null || !dialog.isShowing() || !dialog.getWindow().getDecorView().hasWindowFocus()) return;
                android.widget.ListView list = dialog.getListView();
                for (int i = 0; i < list.getChildCount(); i++) {
                    android.view.View row = list.getChildAt(i);
                    android.widget.TextView text = row.findViewById(android.R.id.text1);
                    if (text != null && label.contentEquals(text.getText()) && row.isShown()) {
                        row.getGlobalVisibleRect(bounds);
                        if (!bounds.isEmpty()) {
                            int[] screen = new int[2]; row.getLocationOnScreen(screen);
                            bounds.offsetTo(screen[0], screen[1]);
                        }
                        return;
                    }
                }
            });
            if (!bounds.isEmpty()) break;
            android.os.SystemClock.sleep(25);
        } while (android.os.SystemClock.uptimeMillis() < deadline);
        assertFalse("A opção deve estar visível e tocável: " + label, bounds.isEmpty());
        long time = android.os.SystemClock.uptimeMillis();
        android.view.MotionEvent down = android.view.MotionEvent.obtain(time, time,
            android.view.MotionEvent.ACTION_DOWN, bounds.centerX(), bounds.centerY(), 0);
        android.view.MotionEvent up = android.view.MotionEvent.obtain(time, time + 50,
            android.view.MotionEvent.ACTION_UP, bounds.centerX(), bounds.centerY(), 0);
        try { INSTRUMENTATION.sendPointerSync(down); INSTRUMENTATION.sendPointerSync(up); }
        finally { down.recycle(); up.recycle(); }
        INSTRUMENTATION.waitForIdleSync();
    }

    @Test public void intentsRespectMimeMultiplicityAndPhotoPicker() {
        Prompt image = new Prompt(FilePrompt.Type.SINGLE, FilePrompt.Capture.NONE, "image/png");
        Intent file = GeckoFilePicker.pickerIntent(image, GeckoFilePicker.Source.FILES);
        assertEquals(Intent.ACTION_OPEN_DOCUMENT, file.getAction());
        assertEquals("image/png", file.getType());
        assertFalse(file.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE, true));
        Intent photo = GeckoFilePicker.pickerIntent(image, GeckoFilePicker.Source.GALLERY);
        assertEquals(android.os.Build.VERSION.SDK_INT >= 33 ? MediaStore.ACTION_PICK_IMAGES : Intent.ACTION_GET_CONTENT, photo.getAction());
        assertEquals("image/png", photo.getType());
        Prompt mixed = new Prompt(FilePrompt.Type.MULTIPLE, FilePrompt.Capture.NONE, "image/*", "video/*");
        assertEquals("image_and_video", GeckoFilePicker.mediaType(mixed));
        Intent many = GeckoFilePicker.pickerIntent(mixed, GeckoFilePicker.Source.FILES);
        assertTrue(many.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE, false));
        assertArrayEquals(new String[] {"image/*", "video/*"}, many.getStringArrayExtra(Intent.EXTRA_MIME_TYPES));
        assertNull(GeckoFilePicker.mediaType(new Prompt(FilePrompt.Type.SINGLE, FilePrompt.Capture.NONE, "application/pdf")));
        assertEquals("image_and_video", GeckoFilePicker.mediaType(new Prompt(FilePrompt.Type.SINGLE, FilePrompt.Capture.NONE)));
        Prompt imageAndPdf = new Prompt(FilePrompt.Type.SINGLE, FilePrompt.Capture.NONE, "image/*", "application/pdf");
        assertEquals("image/*", GeckoFilePicker.mediaType(imageAndPdf));
        assertEquals("*/*", GeckoFilePicker.pickerIntent(imageAndPdf, GeckoFilePicker.Source.FILES).getType());
    }

    @Test public void galleryContentWithoutDataColumnIsCopiedAndDeliveredToGecko() throws Exception {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            Context app = INSTRUMENTATION.getTargetContext();
            Uri uri = Uri.parse("content://io.github.souhelin.snav.test.uploadfixture/selected");
            AtomicReference<Intent> launched = new AtomicReference<>();
            Instrumentation.ActivityMonitor monitor = new Instrumentation.ActivityMonitor() {
                @Override public Instrumentation.ActivityResult onStartActivity(Intent intent) {
                    launched.set(intent);
                    return new Instrumentation.ActivityResult(Activity.RESULT_OK, new Intent().setData(uri)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
                }
            };
            INSTRUMENTATION.addMonitor(monitor);
            GeckoPromptController[] prompts = new GeckoPromptController[1];
            GeckoPromptController[] original = new GeckoPromptController[1];
            Prompt prompt = new Prompt(FilePrompt.Type.SINGLE, FilePrompt.Capture.NONE, "image/png");
            try {
                scenario.onActivity(activity -> {
                    GeckoSession session = new GeckoSession();
                    prompts[0] = new GeckoPromptController(activity, session, () -> "https://example.test", () -> true);
                    original[0] = bind(activity, prompts[0]);
                    prompts[0].onFilePrompt(session, prompt);
                });
                tapVisibleSource(scenario, prompts[0], "Galeria");
                assertTrue(prompt.done.await(15, TimeUnit.SECONDS));
                assertNotNull(launched.get());
                assertEquals(android.os.Build.VERSION.SDK_INT >= 33 ? MediaStore.ACTION_PICK_IMAGES
                    : Intent.ACTION_GET_CONTENT, launched.get().getAction());
                assertEquals(0, prompt.dismissals);
                assertNotNull(prompt.files);
                assertEquals(1, prompt.files.length);
                assertEquals("file", prompt.files[0].getScheme());
                File staged = new File(prompt.files[0].getPath());
                assertEquals("original-name.png", staged.getName());
                assertEquals(4, staged.length());
                staged.delete(); staged.getParentFile().delete();
            } finally {
                INSTRUMENTATION.removeMonitor(monitor);
                scenario.onActivity(activity -> {
                    if (original[0] != null) bind(activity, original[0]);
                    if (prompts[0] != null) prompts[0].close();
                });
            }
        }
    }

    @Test public void unrestrictedUploadShowsTouchableFilesAndDeliversSelectedDocument() throws Exception {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            Uri uri = Uri.parse("content://io.github.souhelin.snav.test.uploadfixture/selected");
            AtomicReference<Intent> launched = new AtomicReference<>();
            Instrumentation.ActivityMonitor monitor = new Instrumentation.ActivityMonitor() {
                @Override public Instrumentation.ActivityResult onStartActivity(Intent intent) {
                    launched.set(intent);
                    return new Instrumentation.ActivityResult(Activity.RESULT_OK, new Intent().setData(uri)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
                }
            };
            INSTRUMENTATION.addMonitor(monitor);
            GeckoPromptController[] prompts = new GeckoPromptController[1];
            GeckoPromptController[] original = new GeckoPromptController[1];
            Prompt prompt = new Prompt(FilePrompt.Type.SINGLE, FilePrompt.Capture.NONE);
            try {
                scenario.onActivity(activity -> {
                    GeckoSession session = new GeckoSession();
                    prompts[0] = new GeckoPromptController(activity, session, () -> "https://example.test", () -> true);
                    original[0] = bind(activity, prompts[0]);
                    prompts[0].onFilePrompt(session, prompt);
                    assertFalse("Abrir a lista não deve concluir o pedido", prompt.isComplete());
                });
                tapVisibleSource(scenario, prompts[0], "Arquivos");
                assertTrue(prompt.done.await(15, TimeUnit.SECONDS));
                assertNotNull(launched.get());
                assertEquals(Intent.ACTION_OPEN_DOCUMENT, launched.get().getAction());
                assertEquals("*/*", launched.get().getType());
                assertEquals(0, prompt.dismissals);
                assertNotNull(prompt.files);
                assertEquals(1, prompt.files.length);
                File staged = new File(prompt.files[0].getPath());
                assertEquals(4, staged.length());
                staged.delete(); staged.getParentFile().delete();
            } finally {
                INSTRUMENTATION.removeMonitor(monitor);
                scenario.onActivity(activity -> {
                    if (original[0] != null) bind(activity, original[0]);
                    if (prompts[0] != null) prompts[0].close();
                });
            }
        }
    }

    @Test public void captureUsesCameraOutputAndAcceptsSuccessfulNullData() throws Exception {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            Context app = INSTRUMENTATION.getTargetContext();
            try (ParcelFileDescriptor grant = INSTRUMENTATION.getUiAutomation().executeShellCommand(
                    "pm grant " + app.getPackageName() + " android.permission.CAMERA");
                 InputStream result = new ParcelFileDescriptor.AutoCloseInputStream(grant)) {
                while (result.read() != -1) { }
            }
            AtomicReference<Intent> launched = new AtomicReference<>();
            Instrumentation.ActivityMonitor monitor = new Instrumentation.ActivityMonitor() {
                @Override public Instrumentation.ActivityResult onStartActivity(Intent intent) {
                    launched.set(intent);
                    Uri output = intent.getParcelableExtra(MediaStore.EXTRA_OUTPUT);
                    try (java.io.OutputStream out = app.getContentResolver().openOutputStream(output)) {
                        out.write(new byte[] {1, 2, 3});
                    } catch (Exception error) { throw new AssertionError(error); }
                    return new Instrumentation.ActivityResult(Activity.RESULT_OK, null);
                }
            };
            INSTRUMENTATION.addMonitor(monitor);
            GeckoPromptController[] prompts = new GeckoPromptController[1];
            GeckoPromptController[] original = new GeckoPromptController[1];
            Prompt prompt = new Prompt(FilePrompt.Type.SINGLE, FilePrompt.Capture.ENVIRONMENT, "image/*");
            try {
                scenario.onActivity(activity -> {
                    activity.getSharedPreferences("Dados", Context.MODE_PRIVATE).edit().putBoolean("allow_camera", true).apply();
                    GeckoSession session = new GeckoSession();
                    prompts[0] = new GeckoPromptController(activity, session, () -> "https://example.test", () -> true);
                    original[0] = bind(activity, prompts[0]);
                    prompts[0].onFilePrompt(session, prompt);
                });
                assertTrue(prompt.done.await(10, TimeUnit.SECONDS));
                assertEquals(MediaStore.ACTION_IMAGE_CAPTURE, launched.get().getAction());
                Uri output = launched.get().getParcelableExtra(MediaStore.EXTRA_OUTPUT);
                assertEquals("content", output.getScheme());
                assertNotNull(launched.get().getClipData());
                assertNotNull(prompt.files);
                assertEquals(3, new File(prompt.files[0].getPath()).length());
                new File(prompt.files[0].getPath()).delete();
            } finally {
                INSTRUMENTATION.removeMonitor(monitor);
                scenario.onActivity(activity -> {
                    if (original[0] != null) bind(activity, original[0]);
                    if (prompts[0] != null) prompts[0].close();
                });
            }
        }
    }

    @Test public void arbitraryFileUriFromExternalPickerIsRejected() throws Exception {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            Instrumentation.ActivityMonitor monitor = new Instrumentation.ActivityMonitor() {
                @Override public Instrumentation.ActivityResult onStartActivity(Intent intent) {
                    return new Instrumentation.ActivityResult(Activity.RESULT_OK,
                        new Intent().setData(Uri.parse("file:///data/data/private.txt")));
                }
            };
            INSTRUMENTATION.addMonitor(monitor);
            GeckoPromptController[] prompts = new GeckoPromptController[1];
            GeckoPromptController[] original = new GeckoPromptController[1];
            Prompt prompt = new Prompt(FilePrompt.Type.SINGLE, FilePrompt.Capture.NONE, "application/pdf");
            try {
                scenario.onActivity(activity -> {
                    GeckoSession session = new GeckoSession();
                    prompts[0] = new GeckoPromptController(activity, session, () -> "https://example.test", () -> true);
                    original[0] = bind(activity, prompts[0]);
                    prompts[0].onFilePrompt(session, prompt);
                });
                assertTrue(prompt.done.await(10, TimeUnit.SECONDS));
                assertNull(prompt.files);
                assertEquals(1, prompt.dismissals);
            } finally {
                INSTRUMENTATION.removeMonitor(monitor);
                scenario.onActivity(activity -> {
                    if (original[0] != null) bind(activity, original[0]);
                    if (prompts[0] != null) prompts[0].close();
                });
            }
        }
    }
}
