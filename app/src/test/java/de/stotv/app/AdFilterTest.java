package de.stotv.app;

import org.junit.Test;
import static org.junit.Assert.*;

public class AdFilterTest {
    @Test public void blocksAdHostsAndSubdomainsWithoutBlockingSimilarNames() {
        assertTrue(AdFilter.blocksRequest("rabon.org"));
        assertTrue(AdFilter.blocksRequest("llvpn.com"));
        assertTrue(AdFilter.blocksRequest("ueuee.com"));
        assertTrue(AdFilter.blocksRequest("ADS.DoubleClick.Net."));
        assertFalse(AdFilter.blocksRequest("notdoubleclick.net"));
        assertFalse(AdFilter.blocksRequest("doubleclick.net.example.org"));
        assertFalse(AdFilter.blocksRequest("challenges.cloudflare.com"));
        assertFalse(AdFilter.blocksRequest("ashleyhardat.com"));
    }

    @Test public void moviePortalCanOpenFromADirectClickButNotARedirect() {
        String portal = "https://filmo.to/";
        assertTrue(AdFilter.allowsSiteNavigation(portal, UrlPolicy.HOME, UrlPolicy.HOME, true));
        assertFalse(AdFilter.allowsSiteNavigation(portal, UrlPolicy.HOME, UrlPolicy.HOME, false));
        assertTrue(AdFilter.allowsSiteNavigation(portal + "movie", UrlPolicy.HOME, portal, false));
    }

    @Test public void aniworldSupportsItsOwnPagesAndDirectPortalChanges() {
        String title = "https://aniworld.to/anime/example/staffel-1/episode-1";
        assertTrue(AdFilter.isSeriesSite(title, UrlPolicy.IP_HOME));
        assertTrue(AdFilter.allowsSiteNavigation(title, UrlPolicy.IP_HOME, UrlPolicy.ANIWORLD_HOME, false));
        assertTrue(AdFilter.allowsSiteNavigation(title, UrlPolicy.HOME, UrlPolicy.HOME, true));
        assertFalse(AdFilter.allowsSiteNavigation(title, UrlPolicy.HOME, UrlPolicy.HOME, false));
        assertFalse(AdFilter.allowsSiteNavigation("https://aniworld.to.example/episode", UrlPolicy.HOME));
    }

    @Test public void mainPageAllowsTitlesAndConfiguredHomeButRejectsExternalAds() {
        assertTrue(AdFilter.allowsSiteNavigation("https://s.to/serie/title", UrlPolicy.HOME));
        assertTrue(AdFilter.allowsSiteNavigation("https://www.s.to/film/title", UrlPolicy.HOME));
        assertTrue(AdFilter.allowsSiteNavigation("http://186.2.175.5/serie/title", UrlPolicy.IP_HOME));
        assertFalse(AdFilter.allowsSiteNavigation("https://rabon.org/ad", UrlPolicy.HOME));
        assertFalse(AdFilter.allowsSiteNavigation("https://s.to.example.org/ad", UrlPolicy.HOME));
        assertFalse(AdFilter.allowsSiteNavigation(UrlPolicy.IP_HOME, UrlPolicy.HOME));
    }

    @Test public void selectedPlayerCanLoadButForeignNavigationCannotReplaceIt() {
        String voe = "https://voe.sx/e/video";
        assertTrue(AdFilter.allowsPlayerNavigation(voe, UrlPolicy.HOME, null, true));
        assertTrue(AdFilter.allowsPlayerNavigation("https://new-provider.example/embed", UrlPolicy.HOME, null, true));
        assertTrue(AdFilter.allowsPlayerNavigation("https://ashleyhardat.com/e/video", UrlPolicy.HOME, voe, false));
        String mirror = "https://loritrainingstate.com/e/video";
        assertTrue(AdFilter.allowsPlayerNavigation(mirror, UrlPolicy.HOME, voe, false));
        assertFalse(AdFilter.allowsPlayerNavigation("https://new-mirror.example/e/video", UrlPolicy.HOME, mirror, false));
        assertTrue(AdFilter.allowsPlayerNavigation(voe + "?play=1", UrlPolicy.HOME, voe, false));
        assertFalse(AdFilter.allowsPlayerNavigation("https://ashleyhardat.com/e/other", UrlPolicy.HOME, voe, true));
        assertFalse(AdFilter.allowsPlayerNavigation("https://rabon.org/ad", UrlPolicy.HOME, null, true));
        assertFalse(AdFilter.allowsPlayerNavigation("https://other.example/ad", UrlPolicy.HOME, null, false));
        assertFalse(AdFilter.allowsPlayerNavigation("https://other.example/ad", UrlPolicy.HOME, voe, true));
    }

    @Test public void directVoeHandoffKeepsTheExactEmbedAndRejectsAdDestinations() {
        String voe = "https://voe.sx/e/video";
        assertTrue(AdFilter.isVoeMirrorNavigation("https://loritrainingstate.com/e/video", voe));
        assertFalse(AdFilter.isVoeMirrorNavigation("https://loritrainingstate.com/e/other", voe));
        assertFalse(AdFilter.isVoeMirrorNavigation("https://rabon.org/e/video", voe));
        assertFalse(AdFilter.isVoeMirrorNavigation("https://loritrainingstate.com/e/video", null));
    }

    @Test public void acceptsTheProviderEmbedButNeverTheSeriesRedirectEndpoint() {
        assertTrue(AdFilter.isSeriesProviderEmbed("https://voe.sx/e/dexter-9", false));
        assertTrue(AdFilter.isSeriesProviderEmbed("https://new-mirror.example/e/dexter-9", true));
        assertFalse(AdFilter.isSeriesProviderEmbed("https://new-mirror.example/e/dexter-9", false));
        assertFalse(AdFilter.isSeriesProviderEmbed("https://rabon.org/e/dexter-9", true));
        assertFalse(AdFilter.isSeriesProviderEmbed("https://s.to/r?t=used", true));
        assertFalse(AdFilter.isSeriesProviderEmbed("https://s.to/", true));
    }
}
