package com.adku.clock;

import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.view.View;
import android.webkit.*;
import java.util.*;
import org.json.JSONObject;

/* The app screen: the design runs in a WebView; this class connects it to the phone. */
public class MainActivity extends Activity {
    static MainActivity visible;
    private static final int PICK = 7;
    private static final String NOTIFY = "android.permission.POST_NOTIFICATIONS";
    private WebView web;
    private final Player preview = new Player();

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setVolumeControlStream(AudioManager.STREAM_ALARM);
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setTextZoom(100);
        web.setWebViewClient(new WebViewClient());
        web.setWebChromeClient(new WebChromeClient());
        web.addJavascriptInterface(new Bridge(), "Android");
        Updates.attach(this, web);
        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(NOTIFY) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[] { NOTIFY }, 1);
        Scheduler.schedule(this);
    }

    private void js(final String code) {
        runOnUiThread(new Runnable() {
            @Override public void run() { web.evaluateJavascript(code, null); }
        });
    }

    static void refresh() {
        MainActivity a = visible;
        if (a != null) a.js("window.reload&&reload()");
    }

    @Override protected void onResume() {
        super.onResume();
        visible = this;
        web.onResume();
        js("window.reload&&reload()");
        // opening the app while something rings must always lead to the Stop button
        if (RingService.self != null && RingService.self.current != null)
            startActivity(new Intent(this, RingActivity.class));
    }

    @Override protected void onPause() {
        visible = null;
        preview.stop();
        js("window.hush&&hush()");
        web.onPause();
        super.onPause();
    }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        js("window.reload&&reload()");
    }

    @Override public void onRequestPermissionsResult(int code, String[] names, int[] results) {
        js("window.reload&&reload()");
    }

    @Override public void onBackPressed() {
        web.evaluateJavascript("window.goBack?goBack():false", new ValueCallback<String>() {
            @Override public void onReceiveValue(String handled) {
                if (!"true".equals(handled)) moveTaskToBack(true);
            }
        });
    }

    @Override protected void onActivityResult(int code, int result, Intent data) {
        if (code != PICK || result != RESULT_OK || data == null) return;
        final List<Uri> files = new ArrayList<Uri>();
        ClipData many = data.getClipData();
        if (many != null) for (int i = 0; i < many.getItemCount(); i++) files.add(many.getItemAt(i).getUri());
        else if (data.getData() != null) files.add(data.getData());
        new Thread(new Runnable() {
            @Override public void run() {
                String last = "";
                int failed = 0;
                for (Uri u : files) {
                    try { last = Sounds.add(MainActivity.this, u); } catch (Exception e) { failed++; }
                }
                String message = (last.length() > 0 ? "Added and selected. " : "")
                        + (failed > 0 ? "Could not play " + failed + " of the files. Try MP3 or WAV." : "");
                js("window.soundsChanged&&soundsChanged(" + JSONObject.quote(last) + "," + JSONObject.quote(message) + ")");
            }
        }).start();
    }

    private void open(Intent i) {
        try { startActivity(i); }
        catch (Exception e) {
            startActivity(new Intent("android.settings.APPLICATION_DETAILS_SETTINGS", Uri.parse("package:" + getPackageName())));
        }
    }

    public class Bridge {
        private AudioManager audio() { return (AudioManager) getSystemService(AUDIO_SERVICE); }

        @JavascriptInterface public String load() { return Store.raw(MainActivity.this); }

        @JavascriptInterface public boolean save(String state) {
            boolean ok = Store.saveFromScreen(MainActivity.this, state);
            if (ok) Scheduler.schedule(MainActivity.this);
            return ok;
        }

        @JavascriptInterface public String sounds() { return Sounds.list(MainActivity.this); }

        @JavascriptInterface public void removeSound(String id) { Sounds.remove(MainActivity.this, id); }

        @JavascriptInterface public void pick() {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
                    .putExtra(Intent.EXTRA_MIME_TYPES, new String[] { "audio/*", "application/ogg" })
                    .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
            startActivityForResult(i, PICK);
        }

        @JavascriptInterface public void play(final String id, final boolean gradual) {
            runOnUiThread(new Runnable() {
                @Override public void run() { preview.play(MainActivity.this, id, gradual); }
            });
        }

        @JavascriptInterface public void quiet() {
            runOnUiThread(new Runnable() {
                @Override public void run() { preview.stop(); }
            });
        }

        @JavascriptInterface public void test(String alarm) {
            try {
                JSONObject it = Logic.item(new JSONObject(alarm)).put("kind", "test").put("at", System.currentTimeMillis());
                RingService.start(MainActivity.this, Collections.singletonList(it));
            } catch (Exception e) {
                android.util.Log.e("Clock", "test", e);
            }
        }

        @JavascriptInterface public boolean systemDark() {
            return (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                    == Configuration.UI_MODE_NIGHT_YES;
        }

        @JavascriptInterface public void bars(final String color, final boolean dark) {
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    getWindow().setStatusBarColor(Color.parseColor(color));
                    getWindow().setNavigationBarColor(Color.parseColor(color));
                    getWindow().getDecorView().setSystemUiVisibility(dark ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | 0x10);
                }
            });
        }

        @JavascriptInterface public String status() {
            boolean notify = Build.VERSION.SDK_INT < 33
                    || checkSelfPermission(NOTIFY) == PackageManager.PERMISSION_GRANTED;
            Object enabled = Sys.call(Notes.manager(MainActivity.this), "areNotificationsEnabled", new Class<?>[0]);
            if (Boolean.FALSE.equals(enabled)) notify = false;
            boolean full = !Boolean.FALSE.equals(Sys.call(Notes.manager(MainActivity.this), "canUseFullScreenIntent", new Class<?>[0]));
            boolean volume = audio().getStreamVolume(AudioManager.STREAM_ALARM) > 0;
            boolean restricted = Boolean.TRUE.equals(
                    Sys.call(getSystemService(ACTIVITY_SERVICE), "isBackgroundRestricted", new Class<?>[0]));
            boolean battery = ((PowerManager) getSystemService(POWER_SERVICE)).isIgnoringBatteryOptimizations(getPackageName());
            return "{\"notif\":" + notify + ",\"full\":" + full + ",\"vol\":" + volume
                    + ",\"restricted\":" + restricted + ",\"battery\":" + battery
                    + ",\"over\":" + android.provider.Settings.canDrawOverlays(MainActivity.this) + "}";
        }

        @JavascriptInterface public void fix(final String what) {
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    if (what.equals("notif"))
                        open(new Intent("android.settings.APP_NOTIFICATION_SETTINGS")
                                .putExtra("android.provider.extra.APP_PACKAGE", getPackageName()));
                    else if (what.equals("battery"))
                        open(new Intent("android.settings.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS", Uri.parse("package:" + getPackageName())));
                    else if (what.equals("over"))
                        open(new Intent("android.settings.action.MANAGE_OVERLAY_PERMISSION", Uri.parse("package:" + getPackageName())));
                    else if (what.equals("restricted"))
                        open(new Intent("android.settings.APPLICATION_DETAILS_SETTINGS", Uri.parse("package:" + getPackageName())));
                    else if (what.equals("full"))
                        open(new Intent("android.settings.MANAGE_APP_USE_FULL_SCREEN_INTENT", Uri.parse("package:" + getPackageName())));
                    else
                        audio().adjustStreamVolume(AudioManager.STREAM_ALARM, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI);
                }
            });
        }
    }
}
