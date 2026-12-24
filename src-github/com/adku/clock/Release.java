package com.adku.clock;

import org.json.JSONArray;
import org.json.JSONObject;

/* Reads GitHub's "latest release" answer. No Android code, so it can be tested on its own. */
class Release {
    static final String DOWNLOADS = "https://github.com/quietude05-source/Clock/releases/download/";

    /* {version, apk link}, or null if the release has no APK from our own repository. */
    static String[] read(String json) throws Exception {
        JSONObject r = new JSONObject(json);
        String version = r.getString("tag_name").trim();
        if (version.startsWith("v") || version.startsWith("V")) version = version.substring(1);
        if (!version.matches("\\d{1,4}(\\.\\d{1,4}){0,3}")) return null;
        JSONArray files = r.getJSONArray("assets");
        for (int i = 0; i < files.length(); i++) {
            String link = files.getJSONObject(i).optString("browser_download_url");
            if (link.regionMatches(true, 0, DOWNLOADS, 0, DOWNLOADS.length()) && link.endsWith(".apk"))
                return new String[] { version, link };
        }
        return null;
    }

    static boolean newer(String latest, String current) {
        String[] a = latest.split("\\."), b = current.split("\\.");
        for (int i = 0; i < Math.max(a.length, b.length); i++) {
            int x = i < a.length ? Integer.parseInt(a[i]) : 0, y = i < b.length ? Integer.parseInt(b[i]) : 0;
            if (x != y) return x > y;
        }
        return false;
    }
}
