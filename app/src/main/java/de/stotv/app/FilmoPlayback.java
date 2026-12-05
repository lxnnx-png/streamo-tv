package de.stotv.app;

import java.net.URI;

final class FilmoPlayback {
    private FilmoPlayback() {}

    static boolean isOpenUrl(String url) {
        if (!AdFilter.isFilmSite(url)) return false;
        URI target = URI.create(url);
        return target.getRawUserInfo() == null && target.getPort() == -1
                && target.getRawPath().matches("/n/[^/]+");
    }

    static boolean usesOpenUrl(String frameUrl, String interceptedUrl) {
        return isOpenUrl(frameUrl) && frameUrl.equals(interceptedUrl);
    }
}
