package io.github.souhelin.snav;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** Fixed HTTPS endpoints: no user-controlled URL templates or third-party suggestions. */
enum SearchEngine {
    GOOGLE("google", "Google", "https://www.google.com/search?q="),
    BRAVE("brave", "Brave Search", "https://search.brave.com/search?q="),
    DUCKDUCKGO("duckduckgo", "DuckDuckGo", "https://duckduckgo.com/?q="),
    BING("bing", "Bing", "https://www.bing.com/search?q=");

    static final String PREFERENCE = "search_engine";
    final String id, label, endpoint;
    SearchEngine(String id, String label, String endpoint) { this.id = id; this.label = label; this.endpoint = endpoint; }
    static SearchEngine fromId(String id) {
        for (SearchEngine engine : values()) if (engine.id.equals(id)) return engine;
        return GOOGLE;
    }
    String searchUrl(String query) {
        try { return endpoint + URLEncoder.encode(query == null ? "" : query, StandardCharsets.UTF_8.name()); }
        catch (java.io.UnsupportedEncodingException impossible) { throw new AssertionError(impossible); }
    }
}
