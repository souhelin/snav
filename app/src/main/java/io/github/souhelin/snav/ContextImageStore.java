package io.github.souhelin.snav;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Locale;

/** Private FileProvider staging shared by image clipboard and Android sharing. */
final class ContextImageStore {
    static final long MAX_IMAGE_BYTES = 20L * 1024 * 1024;
    static final long MAX_CACHE_BYTES = 64L * 1024 * 1024;
    static File directory(File cache) { return new File(cache, "shared_images"); }

    static void clearPrivate(File cache) {
        File[] files = directory(cache).listFiles();
        if (files != null) for (File file : files) if (file.getName().startsWith("private-")) file.delete();
    }

    /** Consumes/closes input; on all failures removes the partially written file. */
    static synchronized File stage(File cache, InputStream input, String mime, boolean privateMode) throws IOException {
        File result = null;
        try (InputStream stream = input) {
            if (stream == null || mime == null || !mime.toLowerCase(Locale.ROOT).startsWith("image/")) throw new IOException("Resposta não é imagem");
            File directory = directory(cache);
            if (!directory.exists() && !directory.mkdirs()) throw new IOException("Cache indisponível");
            long used = 0;
            File[] files = directory.listFiles();
            if (files != null) for (File file : files) {
                if (System.currentTimeMillis() - file.lastModified() > 24L * 60 * 60 * 1000) file.delete();
                if (file.exists()) used += file.length();
            }
            String extension = android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(mime);
            if (extension == null || !extension.matches("[a-zA-Z0-9]{1,8}")) extension = "img";
            result = File.createTempFile(privateMode ? "private-" : "snav-", "." + extension, directory);
            try (OutputStream output = new FileOutputStream(result)) {
                byte[] buffer = new byte[32768]; int count; long total = 0;
                while ((count = stream.read(buffer)) != -1) {
                    total += count;
                    if (total > MAX_IMAGE_BYTES || used + total > MAX_CACHE_BYTES) throw new IOException("Limite do cache de imagens");
                    output.write(buffer, 0, count);
                }
                if (total == 0) throw new IOException("Imagem vazia");
            }
            return result;
        } catch (IOException | RuntimeException error) {
            if (result != null) result.delete();
            throw error;
        }
    }
}
