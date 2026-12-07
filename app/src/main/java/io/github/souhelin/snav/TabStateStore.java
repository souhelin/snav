package io.github.souhelin.snav;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.AtomicFile;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import org.json.JSONArray;
import org.json.JSONObject;
import org.mozilla.geckoview.GeckoSession;

/** Persistence only; never owns a GeckoSession. All crypto/JSON/disk work is serialized off UI. */
final class TabStateStore {
    private static final String KEY_ALIAS = "snav-tab-checkpoints-v1";
    private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> new Thread(r, "SnavTabCheckpoints"));
    private static final int MAX_STATE_CHARS = 256 * 1024;
    private static final int MAX_FILE_BYTES = 4 * 1024 * 1024;
    private final AtomicFile file;
    private final Handler main = new Handler(Looper.getMainLooper());
    private Map<String, Entry> cached = new HashMap<>(); // IO thread only
    private volatile boolean closed;

    static final class Entry {
        final String id, url;
        final GeckoSession.SessionState state;
        Entry(String id, String url, GeckoSession.SessionState state) {
            this.id = id; this.url = url;
            this.state = state == null ? null : new GeckoSession.SessionState(state);
        }
    }

    TabStateStore(Context context) {
        file = new AtomicFile(new File(context.getNoBackupFilesDir(), "tab-checkpoints-v1.enc"));
    }

    static boolean matches(GeckoSession.SessionState state, String url) {
        if (state == null || state.isEmpty() || !restorableUrl(url)) return false;
        try {
            int index = state.getCurrentIndex();
            return index >= 0 && index < state.size() && java.util.Objects.equals(url, state.get(index).getUri());
        } catch (IllegalArgumentException | IllegalStateException error) { return false; }
    }

    static boolean restorableUrl(String url) {
        if (url == null || url.isEmpty() || "about:blank".equals(url)) return true;
        try {
            java.net.URI uri = new java.net.URI(url);
            return "https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null && uri.getUserInfo() == null;
        } catch (java.net.URISyntaxException error) { return false; }
    }

    void load(Consumer<Map<String, Entry>> callback) {
        IO.execute(() -> {
            cached = read();
            Map<String, Entry> result = new HashMap<>(cached);
            main.post(() -> { if (!closed) callback.accept(result); });
        });
    }

    void save(List<Entry> entries) {
        // Entries are immutable copies, already filtered to normal tabs by the caller.
        List<Entry> snapshot = new ArrayList<>(entries);
        IO.execute(() -> {
            Map<String, Entry> next = new HashMap<>();
            JSONArray items = new JSONArray();
            for (Entry entry : snapshot) {
                if (next.size() >= 12 || !restorableUrl(entry.url)) continue;
                GeckoSession.SessionState state = entry.state;
                Entry previous = cached.get(entry.id);
                if (!matches(state, entry.url) && previous != null && java.util.Objects.equals(entry.url, previous.url))
                    state = previous.state;
                if (!matches(state, entry.url)) continue;
                String serialized = state.toString(); // Official Gecko API, never Parcel marshalling.
                if (serialized == null || serialized.length() > MAX_STATE_CHARS) continue;
                try {
                    JSONObject item = new JSONObject();
                    item.put("id", entry.id); item.put("url", entry.url); item.put("state", serialized);
                    items.put(item);
                    next.put(entry.id, new Entry(entry.id, entry.url, state));
                } catch (org.json.JSONException ignored) { }
            }
            try {
                byte[] plain = new JSONObject().put("version", 1).put("tabs", items).toString().getBytes(StandardCharsets.UTF_8);
                if (plain.length > MAX_FILE_BYTES - 64) return;
                Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
                cipher.init(Cipher.ENCRYPT_MODE, key());
                cipher.updateAAD(KEY_ALIAS.getBytes(StandardCharsets.UTF_8));
                byte[] encrypted = cipher.doFinal(plain);
                FileOutputStream output = null;
                try {
                    output = file.startWrite();
                    output.write(1); output.write(cipher.getIV()); output.write(encrypted);
                    file.finishWrite(output);
                    cached = next;
                } catch (Exception error) {
                    if (output != null) file.failWrite(output);
                }
            } catch (Exception error) {
                // Keystore/disk unavailable: keep metadata/URL fallback, never write plaintext.
            }
        });
    }

    private Map<String, Entry> read() {
        Map<String, Entry> result = new HashMap<>();
        try (java.io.FileInputStream input = file.openRead()) {
            if (input.getChannel().size() > MAX_FILE_BYTES) return result;
            java.io.ByteArrayOutputStream buffer = new java.io.ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int count;
            while ((count = input.read(chunk)) != -1) {
                if (buffer.size() + count > MAX_FILE_BYTES) return result;
                buffer.write(chunk, 0, count);
            }
            byte[] bytes = buffer.toByteArray();
            if (bytes.length < 30 || bytes[0] != 1) return result;
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, java.util.Arrays.copyOfRange(bytes, 1, 13)));
            cipher.updateAAD(KEY_ALIAS.getBytes(StandardCharsets.UTF_8));
            JSONObject root = new JSONObject(new String(cipher.doFinal(bytes, 13, bytes.length - 13), StandardCharsets.UTF_8));
            if (root.optInt("version") != 1) return result;
            JSONArray items = root.optJSONArray("tabs");
            if (items == null) return result;
            for (int i = 0; i < items.length() && i < 12; i++) {
                JSONObject item = items.optJSONObject(i);
                if (item == null) continue;
                String id = item.optString("id"), url = item.optString("url"), value = item.optString("state");
                if (id.length() != 36 || value.length() > MAX_STATE_CHARS || !restorableUrl(url)) continue;
                GeckoSession.SessionState state = GeckoSession.SessionState.fromString(value);
                if (matches(state, url)) result.put(id, new Entry(id, url, state));
            }
        } catch (Exception error) {
            // Corruption, missing/invalidated key or incomplete data cannot restore a session.
        }
        return result;
    }

    private static SecretKey key() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        if (store.containsAlias(KEY_ALIAS)) return (SecretKey) store.getKey(KEY_ALIAS, null);
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true).build());
        return generator.generateKey();
    }

    void close() { closed = true; } // Queued writes drain; callbacks never revive a destroyed Activity.
}
