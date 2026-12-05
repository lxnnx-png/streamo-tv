package de.stotv.app;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

/** Pure URL rules, shared by address entry, navigation and tests. */
public final class UrlPolicy {
    public static final String HOME = "https://s.to/";
    public static final String IP_HOME = "http://186.2.175.5/";
    public static final String FILMO_HOME = "https://filmo.to/";
    public static final String ANIWORLD_HOME = "https://aniworld.to/";
    private UrlPolicy() {}

    public static String normalize(String input) {
        if (input == null) throw new IllegalArgumentException("Adresse fehlt.");
        String value = input.trim();
        if (value.isEmpty() || value.matches(".*[\\s\\\\\\p{Cntrl}].*"))
            throw new IllegalArgumentException("Bitte eine gültige Webadresse eingeben.");
        if (!value.contains(":")) value = "https://" + value;
        try {
            URI uri = new URI(value);
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            String host = uri.getHost();
            if (!(scheme.equals("https") || scheme.equals("http")) || host == null
                    || uri.getRawUserInfo() != null || uri.getPort() != -1)
                throw new IllegalArgumentException("Nur Webadressen ohne Zugangsdaten und eigene Ports sind erlaubt.");
            if (scheme.equals("http") && !host.equals("186.2.175.5"))
                throw new IllegalArgumentException("HTTP ist nur für die angegebene IP-Adresse freigegeben.");
            String path = uri.getRawPath().isEmpty() ? "/" : uri.getRawPath();
            return new URI(scheme + "://" + host.toLowerCase(Locale.ROOT) + path
                    + (uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery())
                    + (uri.getRawFragment() == null ? "" : "#" + uri.getRawFragment())).toASCIIString();
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("Diese Webadresse ist ungültig.");
        }
    }

    public static String host(String url) {
        try {
            String host = new URI(url).getHost();
            return host == null ? "" : host.toLowerCase(Locale.ROOT);
        } catch (URISyntaxException | NullPointerException e) { return ""; }
    }

    public static boolean isSite(String url, String home) {
        String host = host(url);
        return !host.isEmpty() && (host.equals("s.to") || host.equals("www.s.to")
                || host.equals("186.2.175.5") || host.equals(host(home)));
    }

    static boolean isShortcutSite(String url, String shortcut) {
        if (url == null || !url.startsWith("https://")) return false;
        try {
            URI target = new URI(url);
            String host = host(url);
            String savedHost = host(shortcut);
            return !host.isEmpty() && !savedHost.isEmpty() && target.getRawUserInfo() == null
                    && (target.getPort() == -1 || target.getPort() == 443)
                    && host.replaceFirst("^www\\.", "").equals(savedHost.replaceFirst("^www\\.", ""));
        } catch (URISyntaxException e) {
            return false;
        }
    }
}
