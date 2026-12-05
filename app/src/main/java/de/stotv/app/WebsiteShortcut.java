package de.stotv.app;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

final class WebsiteShortcut {
    final String name;
    final String url;

    WebsiteShortcut(String name, String address) {
        url = UrlPolicy.normalize(address);
        if (!url.startsWith("https://")) throw new IllegalArgumentException("Bitte eine HTTPS-Adresse eingeben.");
        String title = name.trim();
        this.name = title.isEmpty() ? UrlPolicy.host(url) : title;
    }

    static List<WebsiteShortcut> read(String stored) {
        List<WebsiteShortcut> shortcuts = new ArrayList<>();
        try {
            JSONArray entries = new JSONArray(stored);
            for (int i = 0; i < entries.length(); i++) {
                JSONObject entry = entries.optJSONObject(i);
                if (entry == null) continue;
                try {
                    shortcuts.add(new WebsiteShortcut(entry.optString("name"), entry.optString("url")));
                } catch (IllegalArgumentException ignored) {
                    // Skip stale entries without losing the other saved shortcuts.
                }
            }
        } catch (JSONException ignored) {
            // A missing or invalid list starts empty.
        }
        return shortcuts;
    }

    static String write(List<WebsiteShortcut> shortcuts) {
        JSONArray entries = new JSONArray();
        for (WebsiteShortcut shortcut : shortcuts) {
            try {
                entries.put(new JSONObject().put("name", shortcut.name).put("url", shortcut.url));
            } catch (JSONException e) {
                throw new IllegalStateException("Website konnte nicht gespeichert werden.", e);
            }
        }
        return entries.toString();
    }
}
