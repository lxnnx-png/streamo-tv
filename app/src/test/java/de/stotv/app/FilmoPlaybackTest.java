package de.stotv.app;

import org.junit.Test;
import static org.junit.Assert.*;

public class FilmoPlaybackTest {
    @Test public void onlyFilmoOpenUrlsAreTransferred() {
        assertTrue(FilmoPlayback.isOpenUrl("https://filmo.to/n/token%2Fpart"));
        assertFalse(FilmoPlayback.isOpenUrl("https://filmo.to/n"));
        assertFalse(FilmoPlayback.isOpenUrl("https://filmo.to/movies/title"));
        assertFalse(FilmoPlayback.isOpenUrl("https://filmo.to.example/n/token"));
        assertFalse(FilmoPlayback.isOpenUrl("https://s.to/r?t=token"));
        assertFalse(FilmoPlayback.isOpenUrl("http://45.10.243.23/n/token"));
    }

    @Test public void playerUsesOnlyTheInterceptedLinkForTheSelectedFrame() {
        String current = "https://filmo.to/n/new-token";
        assertTrue(FilmoPlayback.usesOpenUrl(current, current));
        assertFalse(FilmoPlayback.usesOpenUrl(current, null));
        assertFalse(FilmoPlayback.usesOpenUrl(current, "https://filmo.to/n/old-token"));
    }
}
