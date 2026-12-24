package com.adku.clock;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import org.json.JSONObject;

/* GitHub edition: asks the repository for its latest release and offers it as an Update button.
   Nothing about the user is sent; the browser does the download and Android asks before installing. */
class Updates {
    private static final String LATEST = "https://api.github.com/repos/quietude05-source/Clock/releases/latest";
    private static final long EVERY = 6 * 60 * 60 * 1000L;

    static void attach(Activity a, WebView web) {
        web.addJavascriptInterface(new Bridge(a), "Updates");
    }

    public static class Bridge {
        private final Activity a;
        private volatile boolean busy, failed;

        Bridge(Activity a) { this.a = a; }

        private SharedPreferences saved() { return a.getSharedPreferences("updates", Context.MODE_PRIVATE); }

        private String current() {
            try { return a.getPackageManager().getPackageInfo(a.getPackageName(), 0).versionName; }
            catch (Exception e) { return "0"; }
        }

        @JavascriptInterface public String info() {
            String latest = saved().getString("version", "");
            boolean ready = latest.length() > 0 && Release.newer(latest, current());
            try {
                return new JSONObject().put("current", current()).put("latest", ready ? latest : "")
                        .put("busy", busy).put("failed", failed).put("checked", saved().getLong("at", 0) > 0).toString();
            } catch (Exception e) {
                return "{}";
            }
        }

        @JavascriptInterface public synchronized void check(boolean now) {
            long since = System.currentTimeMillis() - saved().getLong("at", 0);
            // on its own: at most every six hours, and no retry loop after a failure
            if (busy || (!now && (failed || (since >= 0 && since < EVERY)))) return;
            busy = true;
            failed = false;
            new Thread(new Runnable() {
                @Override public void run() {
                    try { fetch(); } catch (Exception e) { failed = true; }
                    busy = false;
                }
            }).start();
        }

        private void fetch() throws Exception {
            HttpURLConnection c = (HttpURLConnection) new URL(LATEST).openConnection();
            c.setConnectTimeout(10000);
            c.setReadTimeout(10000);
            c.setRequestProperty("Accept", "application/vnd.github+json");
            c.setRequestProperty("User-Agent", "Clock");
            try {
                String[] found = null;
                int code = c.getResponseCode();
                if (code == 200) {
                    InputStream in = c.getInputStream();
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    byte[] part = new byte[8192];
                    for (int n; (n = in.read(part)) > 0 && out.size() < 1000000; ) out.write(part, 0, n);
                    in.close();
                    found = Release.read(out.toString("UTF-8"));
                } else if (code != 404) {   // 404 = nothing has been released yet
                    throw new java.io.IOException("HTTP " + code);
                }
                saved().edit().putLong("at", System.currentTimeMillis())
                        .putString("version", found == null ? "" : found[0])
                        .putString("link", found == null ? "" : found[1]).apply();
            } finally {
                c.disconnect();
            }
        }

        @JavascriptInterface public void get() {
            final String link = saved().getString("link", "");
            if (link.length() == 0) return;
            a.runOnUiThread(new Runnable() {
                @Override public void run() {
                    try { a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(link))); }
                    catch (Exception e) { android.util.Log.e("Clock", "update", e); }
                }
            });
        }
    }
}
