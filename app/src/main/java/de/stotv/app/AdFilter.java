package de.stotv.app;

import java.net.URI;
import java.util.Locale;

final class AdFilter {
    private static final String[] AD_DOMAINS = {
            "adnxs.com", "adservice.google.com", "adsterra.com", "doubleclick.net",
            "googlesyndication.com", "llvpn.com", "popads.net", "popcash.net", "propellerads.com",
            "rabon.org", "spanish-speakingsecularisemethod.com", "ueuee.com"
    };

    private AdFilter() {}

    static boolean blocksRequest(String host) {
        if (host == null) return false;
        host = host.toLowerCase(Locale.ROOT);
        if (host.endsWith(".")) host = host.substring(0, host.length() - 1);
        for (String domain : AD_DOMAINS) {
            if (host.equals(domain) || host.endsWith("." + domain)) return true;
        }
        return false;
    }

    static boolean allowsSiteNavigation(String url, String home) {
        return isContentSite(url, home)
                && (url.startsWith("https://") || url.startsWith("http://") && home.startsWith("http://"));
    }

    static boolean isContentSite(String url, String home) {
        return isSeriesSite(url, home) || isFilmSite(url);
    }

    static boolean isSeriesSite(String url, String home) {
        return UrlPolicy.isSite(url, home) || isAniWorld(url);
    }

    private static boolean isAniWorld(String url) {
        if (url == null || !url.startsWith("https://")) return false;
        String host = UrlPolicy.host(url);
        return host.equals("aniworld.to") || host.equals("www.aniworld.to");
    }

    static boolean isFilmSite(String url) {
        if (url == null || !url.startsWith("https://")) return false;
        String host = UrlPolicy.host(url);
        return host.equals("filmo.to") || host.equals("www.filmo.to");
    }

    static boolean allowsSiteNavigation(String url, String home, String current, boolean directClick) {
        return allowsSiteNavigation(url, home)
                && (current == null || directClick
                || (isFilmSite(url) == isFilmSite(current) && isAniWorld(url) == isAniWorld(current)));
    }

    static boolean allowsPlayerNavigation(String url, String home, String current, boolean redirect) {
        if (!url.startsWith("https://")) return allowsSiteNavigation(url, home) && current == null;
        String host = UrlPolicy.host(url);
        if (host.isEmpty() || blocksRequest(host)) return false;
        if (current == null) return redirect || isContentSite(url, home)
                || host.equals("voe.sx") && URI.create(url).getPath().startsWith("/e/");
        String currentHost = UrlPolicy.host(current);
        if (host.equals(currentHost)) return true;
        return isVoeMirrorNavigation(url, current);
    }

    static boolean isVoeMirrorNavigation(String url, String current) {
        if (!url.startsWith("https://") || !"voe.sx".equals(UrlPolicy.host(current))) return false;
        String host = UrlPolicy.host(url);
        if (host.isEmpty() || host.equals("voe.sx") || blocksRequest(host)) return false;
        URI target = URI.create(url);
        String path = target.getRawPath();
        return target.getRawUserInfo() == null && target.getPort() == -1
                && path.startsWith("/e/") && path.equals(URI.create(current).getRawPath());
    }

    static boolean isSeriesProviderEmbed(String url, boolean redirect) {
        if (!url.startsWith("https://")) return false;
        String host = UrlPolicy.host(url);
        if (host.isEmpty() || blocksRequest(host)) return false;
        URI target = URI.create(url);
        return (redirect || host.equals("voe.sx") || host.equals("loritrainingstate.com")
                || host.equals("ashleyhardat.com"))
                && target.getRawUserInfo() == null && target.getPort() == -1
                && target.getRawPath().matches("/e/[A-Za-z0-9_-]+/?");
    }
}
