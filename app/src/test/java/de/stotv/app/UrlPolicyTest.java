package de.stotv.app;

import org.junit.Test;
import static org.junit.Assert.*;

public class UrlPolicyTest {
    @Test public void defaultHttpsAndExplicitIp() {
        assertEquals("https://s.to/", UrlPolicy.normalize(" s.to "));
        assertEquals("https://s.to/serien?seite=2#liste", UrlPolicy.normalize("https://S.TO/serien?seite=2#liste"));
        assertEquals(UrlPolicy.IP_HOME, UrlPolicy.normalize(UrlPolicy.IP_HOME));
    }
    @Test public void onlyExactSiteHostsAreTrusted() {
        assertTrue(UrlPolicy.isSite("https://www.s.to/serie", UrlPolicy.HOME));
        assertFalse(UrlPolicy.isSite("https://s.to.evil.example/", UrlPolicy.HOME));
        assertFalse(UrlPolicy.isSite("https://s.to@evil.example/", UrlPolicy.HOME));
        assertFalse(UrlPolicy.isSite("not a url", UrlPolicy.HOME));
    }
    @Test public void unsafeAddressesAreRejected() {
        String[] rejected = {"", "javascript:alert(1)", "file:///etc/passwd", "intent://play",
                "https://user:password@s.to/", "http://s.to/", "https://s.to:443/",
                "https://s.to\\@evil.example", "https://s.to/\nattack", "data:text/html,hello"};
        for (String url : rejected) {
            try { UrlPolicy.normalize(url); fail("Accepted: " + url); }
            catch (IllegalArgumentException expected) { /* required */ }
        }
    }
    @Test public void encodedLinksRetainTheirMeaning() {
        assertEquals("https://s.to/path%2Fpart?q=a%26b", UrlPolicy.normalize("https://s.to/path%2Fpart?q=a%26b"));
    }

    @Test public void shortcutsFollowTheirOwnLinksAndWwwRedirects() {
        String shortcut = UrlPolicy.normalize("example.org/watch");
        assertTrue(UrlPolicy.isShortcutSite("https://example.org/details", shortcut));
        assertTrue(UrlPolicy.isShortcutSite("https://www.example.org/", shortcut));
        assertFalse(UrlPolicy.isShortcutSite("https://example.org.example/advert", shortcut));
        assertFalse(UrlPolicy.isShortcutSite("https://user@example.org/", shortcut));
        assertFalse(UrlPolicy.isShortcutSite("http://example.org/", shortcut));
    }
}
