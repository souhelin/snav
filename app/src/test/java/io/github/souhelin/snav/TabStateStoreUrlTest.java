package io.github.souhelin.snav;

import static org.junit.Assert.*;
import org.junit.Test;

public class TabStateStoreUrlTest {
    @Test public void acceptsNormalHttpsAndBlankMetadata() {
        assertTrue(TabStateStore.restorableUrl(null));
        assertTrue(TabStateStore.restorableUrl(""));
        assertTrue(TabStateStore.restorableUrl("about:blank"));
        assertTrue(TabStateStore.restorableUrl("https://example.com/path?q=one#two"));
    }
    @Test public void rejectsUnsafeMalformedOrCredentialBearingAddresses() {
        for (String url : new String[]{"http://example.com/", "https://user:pass@example.com/", "https://", "javascript:alert(1)",
                "file:///data/test", "data:text/html,test", "https://example.com/space here", "https://example.com/\\bad", "about:config"})
            assertFalse(url, TabStateStore.restorableUrl(url));
    }
}
