package io.github.souhelin.snav;

import android.Manifest;
import android.app.Activity;
import android.content.ClipData;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import androidx.core.content.FileProvider;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import org.mozilla.geckoview.GeckoSession.PromptDelegate.FilePrompt;

/** Explicit, transient URI grants only. No broad storage/gallery permission. */
final class GeckoFilePicker {
    enum Source { FILES, GALLERY, CAMERA }
    static final long MAX_BYTES = 256L * 1024 * 1024;
    private static final long MAX_AGE = 24L * 60 * 60 * 1000;
    private final Activity activity;
    private final int resultCode, permissionCode;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private volatile boolean closed;
    private boolean busy, waitingForCamera;
    private BooleanSupplier current;
    private Consumer<Uri[]> completion;
    private FilePrompt prompt;
    private File captureFile;
    private Uri captureUri;
    private boolean privateRequest;
    private volatile long privateGeneration;
    private File privateRoot;

    private File newPrivateRoot() {
        return new File(activity.getCacheDir(), "site_uploads/private-" + java.util.UUID.randomUUID());
    }

    private File requestRoot() {
        return privateRequest ? privateRoot : new File(activity.getCacheDir(), "site_uploads");
    }

    static void deleteTree(File file) {
        File[] children = file.listFiles();
        if (children != null) for (File child : children) deleteTree(child);
        file.delete();
    }

    /** Called only at a cold Activity start, before accepting any private upload. */
    static void purgePrivateFiles(File cache) {
        File[] roots = new File(cache, "site_uploads").listFiles();
        if (roots != null) for (File root : roots) if (root.getName().startsWith("private-")) deleteTree(root);
    }

    void clearPrivateFiles() {
        privateGeneration++;
        if (privateRequest && busy) {
            if (captureUri != null) activity.revokeUriPermission(captureUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            complete(null);
        }
        File previous = privateRoot;
        privateRoot = newPrivateRoot();
        if (!worker.isShutdown()) worker.execute(() -> deleteTree(previous));
    }

    GeckoFilePicker(Activity activity, int resultCode, int permissionCode) {
        this.activity = activity;
        this.resultCode = resultCode;
        this.permissionCode = permissionCode;
        this.privateRoot = newPrivateRoot();
        worker.execute(() -> purgeOldFiles(new File(activity.getCacheDir(), "site_uploads")));
    }

    boolean isBusy() { return busy; }

    static String[] mimeTypes(FilePrompt prompt) {
        ArrayList<String> types = new ArrayList<>();
        if (prompt.mimeTypes != null) for (String raw : prompt.mimeTypes) {
            if (raw == null) continue;
            String type = raw.trim().toLowerCase(Locale.ROOT);
            // Gecko normally supplies MIME types; tolerate common filename extensions as well.
            if (type.startsWith(".")) type = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(type.substring(1));
            if (type != null && type.matches("[a-z0-9!#$&^_.+*-]+/[a-z0-9!#$&^_.+*-]+") && !types.contains(type)) types.add(type);
        }
        return types.toArray(new String[0]);
    }

    static String mediaType(FilePrompt prompt) {
        String[] types = mimeTypes(prompt);
        if (types.length == 0) return "image_and_video";
        boolean images = false, videos = false;
        for (String type : types) {
            images |= type.startsWith("image/") || "*/*".equals(type);
            videos |= type.startsWith("video/") || "*/*".equals(type);
        }
        return images && videos ? "image_and_video" : images ? "image/*" : videos ? "video/*" : null;
    }

    private static String commonType(String[] types) {
        if (types.length == 0) return "*/*";
        if (types.length == 1) return types[0];
        String major = types[0].substring(0, types[0].indexOf('/'));
        for (String type : types) if (!type.startsWith(major + "/")) return "*/*";
        return major + "/*";
    }

    static Intent pickerIntent(FilePrompt prompt, Source source) {
        String[] types = mimeTypes(prompt);
        String media = mediaType(prompt);
        if (source == Source.GALLERY && Build.VERSION.SDK_INT >= 33) {
            Intent picker = new Intent(MediaStore.ACTION_PICK_IMAGES);
            if (!"image_and_video".equals(media)) picker.setType(media == null ? "image/*" : types.length == 1 ? types[0] : media);
            if (prompt.type == FilePrompt.Type.MULTIPLE) picker.putExtra(MediaStore.EXTRA_PICK_IMAGES_MAX,
                Math.min(100, MediaStore.getPickImagesMaxLimit()));
            return picker.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        }
        Intent picker = new Intent(source == Source.GALLERY ? Intent.ACTION_GET_CONTENT : Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, prompt.type == FilePrompt.Type.MULTIPLE);
        String common = source == Source.GALLERY && media != null && !"image_and_video".equals(media)
            ? types.length == 1 && (types[0].startsWith("image/") || types[0].startsWith("video/")) ? types[0] : media
            : commonType(types);
        picker.setType(common);
        if (source == Source.GALLERY && "image_and_video".equals(media)) {
            picker.putExtra(Intent.EXTRA_MIME_TYPES, new String[] {"image/*", "video/*"});
        } else if (types.length > 1) {
            ArrayList<String> filtered = new ArrayList<>();
            for (String type : types) if (source != Source.GALLERY || type.startsWith("image/") || type.startsWith("video/")) filtered.add(type);
            if (!filtered.isEmpty()) picker.putExtra(Intent.EXTRA_MIME_TYPES, filtered.toArray(new String[0]));
        }
        return picker;
    }

    void start(FilePrompt prompt, Source source, BooleanSupplier current, Consumer<Uri[]> completion) {
        start(prompt, source, current, completion, false);
    }

    void start(FilePrompt prompt, Source source, BooleanSupplier current, Consumer<Uri[]> completion, boolean privateMode) {
        if (busy || closed) { completion.accept(null); return; }
        this.privateRequest = privateMode;
        this.prompt = prompt;
        this.current = current;
        this.completion = completion;
        busy = true;
        if (source == Source.CAMERA) {
            if (!activity.getSharedPreferences("Dados", Activity.MODE_PRIVATE).getBoolean("allow_camera", true)) {
                complete(null); return;
            }
            if (activity.checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                waitingForCamera = true;
                try { activity.requestPermissions(new String[] {Manifest.permission.CAMERA}, permissionCode); }
                catch (RuntimeException error) { complete(null); }
            } else launchCamera();
            return;
        }
        try { activity.startActivityForResult(pickerIntent(prompt, source), resultCode); }
        catch (android.content.ActivityNotFoundException error) {
            // Devices without a Photo Picker still get a media-filtered provider chooser.
            if (source == Source.GALLERY && Build.VERSION.SDK_INT >= 33) {
                Intent fallback = new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("image_and_video".equals(mediaType(prompt)) ? "*/*" : mediaType(prompt))
                    .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, prompt.type == FilePrompt.Type.MULTIPLE)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                if ("image_and_video".equals(mediaType(prompt)))
                    fallback.putExtra(Intent.EXTRA_MIME_TYPES, new String[] {"image/*", "video/*"});
                try { activity.startActivityForResult(fallback, resultCode); }
                catch (RuntimeException failure) { fail(); }
            } else fail();
        } catch (SecurityException error) { fail(); }
    }

    private void launchCamera() {
        if (closed || !current.getAsBoolean()) { complete(null); return; }
        try {
            File root = requestRoot();
            if (!root.isDirectory() && !root.mkdirs()) throw new IOException();
            boolean video = "video/*".equals(mediaType(prompt));
            captureFile = File.createTempFile("capture-", video ? ".mp4" : ".jpg", root);
            captureUri = FileProvider.getUriForFile(activity, activity.getPackageName() + ".fileprovider", captureFile);
            Intent camera = new Intent(video ? MediaStore.ACTION_VIDEO_CAPTURE : MediaStore.ACTION_IMAGE_CAPTURE)
                .putExtra(MediaStore.EXTRA_OUTPUT, captureUri)
                .addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            camera.setClipData(ClipData.newRawUri("Captura", captureUri));
            if (video) camera.putExtra(MediaStore.EXTRA_SIZE_LIMIT, MAX_BYTES);
            if (prompt.capture == FilePrompt.Capture.USER) camera.putExtra("android.intent.extra.USE_FRONT_CAMERA", true);
            activity.startActivityForResult(camera, resultCode);
        } catch (IOException | RuntimeException error) { fail(); }
    }

    private void fail() {
        if (!closed && current != null && current.getAsBoolean()) SnavSnackbar.show(activity,
            "Não foi possível abrir o seletor ou a câmera. Verifique os aplicativos e permissões do Android.",
            com.google.android.material.snackbar.Snackbar.LENGTH_LONG);
        complete(null);
    }

    boolean onPermissionResult(int code) {
        if (code != permissionCode) return false;
        if (!busy || !waitingForCamera) return true;
        waitingForCamera = false;
        if (activity.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) launchCamera();
        else complete(null);
        return true;
    }

    boolean onActivityResult(int code, int result, Intent data) {
        if (code != resultCode) return false;
        if (!busy || waitingForCamera) return true;
        if (closed || !current.getAsBoolean() || result != Activity.RESULT_OK) { complete(null); return true; }
        if (captureFile != null) {
            if (captureFile.length() <= 0 || captureFile.length() > MAX_BYTES) complete(null);
            else complete(new Uri[] {Uri.fromFile(captureFile)});
            return true;
        }
        ArrayList<Uri> uris = new ArrayList<>();
        if (data != null && data.getClipData() != null) {
            if (data.getClipData().getItemCount() > 100) { complete(null); return true; }
            for (int i = 0; i < data.getClipData().getItemCount(); i++) uris.add(data.getClipData().getItemAt(i).getUri());
        } else if (data != null && data.getData() != null) uris.add(data.getData());
        if (uris.isEmpty() || (prompt.type == FilePrompt.Type.SINGLE && uris.size() != 1)) { complete(null); return true; }
        for (Uri uri : uris) if (uri == null || !"content".equals(uri.getScheme())
            || (activity.getPackageName() + ".fileprovider").equals(uri.getAuthority())) { complete(null); return true; }
        // Modern/cloud/photo providers often have no filesystem _data path. Gecko160 needs a real file.
        final File stagingRoot = requestRoot();
        final long generation = privateGeneration;
        final boolean privateMode = privateRequest;
        final BooleanSupplier valid = current;
        worker.execute(() -> {
            ArrayList<File> staged = new ArrayList<>();
            Uri[] ready = null;
            try {
                File root = stagingRoot;
                if (!root.isDirectory() && !root.mkdirs()) throw new IOException();
                purgeOldFiles(root);
                long total = 0;
                for (Uri uri : uris) {
                    if (closed || (privateMode && generation != privateGeneration)) throw new IOException();
                    String name = uploadName(activity, uri);
                    File directory = new File(root, java.util.UUID.randomUUID().toString());
                    if (!directory.mkdir()) throw new IOException();
                    File file = new File(directory, name);
                    staged.add(file);
                    try (InputStream in = activity.getContentResolver().openInputStream(uri);
                         FileOutputStream out = new FileOutputStream(file)) {
                        if (in == null) throw new IOException();
                        byte[] buffer = new byte[65536]; int length;
                        while ((length = in.read(buffer)) != -1) {
                            total += length;
                            if (closed || (privateMode && generation != privateGeneration) || total > MAX_BYTES || root.getUsableSpace() < 32L * 1024 * 1024) throw new IOException();
                            out.write(buffer, 0, length);
                        }
                    }
                }
                ready = new Uri[staged.size()];
                for (int i = 0; i < ready.length; i++) ready[i] = Uri.fromFile(staged.get(i));
            } catch (IOException | RuntimeException error) { /* Cancel without logging private file/provider names. */ }
            final Uri[] files = ready;
            main.post(() -> {
                if (files == null || closed || !valid.getAsBoolean() || (privateMode && generation != privateGeneration)) {
                    for (File file : staged) { file.delete(); file.getParentFile().delete(); }
                    if (!closed && current.getAsBoolean()) SnavSnackbar.show(activity,
                        "Não foi possível preparar o upload. Limite: 100 arquivos e 256 MiB por seleção.",
                        com.google.android.material.snackbar.Snackbar.LENGTH_LONG);
                    if (valid == current) complete(null);
                } else if (valid == current) complete(files);
            });
        });
        return true;
    }

    private static String uploadName(Activity activity, Uri uri) {
        String name = "upload";
        try (android.database.Cursor cursor = activity.getContentResolver().query(uri,
                new String[] {android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst() && !cursor.isNull(0)) name = cursor.getString(0);
        }
        name = name.replaceAll("[^\\p{L}\\p{N} ._()-]", "_");
        if (name.length() > 100) name = name.substring(name.length() - 100);
        return name.isEmpty() || ".".equals(name) || "..".equals(name) ? "upload" : name;
    }

    static void purgeOldFiles(File root) {
        File[] files = root.listFiles();
        if (files != null) for (File file : files)
            if (System.currentTimeMillis() - file.lastModified() > MAX_AGE) {
                if (file.isDirectory()) {
                    File[] children = file.listFiles();
                    if (children != null) for (File child : children) if (child.isFile()) child.delete();
                }
                file.delete();
            }
    }

    private void complete(Uri[] files) {
        if (!busy) return;
        Consumer<Uri[]> callback = completion;
        busy = false; waitingForCamera = false;
        if (captureUri != null) activity.revokeUriPermission(captureUri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        if (files == null && captureFile != null) captureFile.delete();
        captureFile = null; captureUri = null;
        completion = null;
        if (!closed && current.getAsBoolean()) callback.accept(files);
    }

    void close() {
        clearPrivateFiles();
        closed = true;
        complete(null);
        worker.shutdown();
    }
}
