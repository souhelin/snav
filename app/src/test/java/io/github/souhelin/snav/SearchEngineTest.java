package io.github.souhelin.snav;

import static org.junit.Assert.*;
import org.junit.Test;

public class SearchEngineTest {
    @Test public void fixedHttpsEndpointsEncodeWholeQuery() {
        String[] endpoints = {"https://www.google.com/search?q=", "https://search.brave.com/search?q=",
            "https://duckduckgo.com/?q=", "https://www.bing.com/search?q="};
        SearchEngine[] engines = SearchEngine.values();
        for (int i = 0; i < engines.length; i++) {
            assertSame(engines[i], SearchEngine.fromId(engines[i].id));
            assertEquals(endpoints[i] + "a%C3%A7%C3%A3o+%26+x%3D1%23", engines[i].searchUrl("ação & x=1#"));
            assertEquals(endpoints[i], engines[i].searchUrl(null));
        }
    }
    @Test public void invalidOrMissingPreferenceFallsBackToGoogle() {
        assertSame(SearchEngine.GOOGLE, SearchEngine.fromId(null));
        assertSame(SearchEngine.GOOGLE, SearchEngine.fromId("https://untrusted.test/?q="));
    }
}
