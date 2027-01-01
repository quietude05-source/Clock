package com.adku.clock;

import android.app.Notification;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.os.*;
import android.widget.Toast;
import java.util.*;
import org.json.*;

/* Keeps the alarm sounding, with its notification, until someone presses Stop or Snooze. */
public class RingService extends Service {
    static final String RING = "com.adku.clock.RING", STOP = "com.adku.clock.STOP", SNOOZE = "com.adku.clock.SNOOZE";
    static RingService self;
    JSONObject current;
    private final List<JSONObject> queue = new ArrayList<JSONObject>();
    private final Player player = new Player();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private PowerManager.WakeLock wake;
    private final Runnable timeout = new Runnable() {
        @Override public void run() {
            if (current != null) Notes.missed(RingService.this, current);
            finishCurrent(false);
        }
    };

    static void start(Context c, List<JSONObject> items) {
        Intent i = new Intent(c, RingService.class).setAction(RING).putExtra("items", new JSONArray(items).toString());
        if (Sys.call(c, "startForegroundService", new Class<?>[] { Intent.class }, i) == null) c.startService(i);
    }

    @Override public void onCreate() {
        super.onCreate();
        self = this;
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        wake = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "clock:ring");
        wake.setReferenceCounted(false);
    }

    @Override public IBinder onBind(Intent i) { return null; }

    private void foreground(Notification n) {
        if (Build.VERSION.SDK_INT >= 29) {
            try {
                Service.class.getMethod("startForeground", int.class, Notification.class, int.class)
                        .invoke(this, Notes.RINGING, n, 2);
                return;
            } catch (Exception e) {
                android.util.Log.e("Clock", "foreground", e);
            }
        }
        startForeground(Notes.RINGING, n);
    }

    @Override public int onStartCommand(Intent in, int flags, int startId) {
        String action = in == null ? null : in.getAction();
        if (RING.equals(action)) {
            try {
                JSONArray items = new JSONArray(in.getStringExtra("items"));
                for (int i = 0; i < items.length(); i++) queue.add(items.getJSONObject(i));
            } catch (Exception e) {
                android.util.Log.e("Clock", "items", e);
            }
            if (current != null) foreground(Notes.ringing(this, current));
            else next();
        } else if (STOP.equals(action)) {
            finishCurrent(false);
        } else if (SNOOZE.equals(action)) {
            finishCurrent(true);
        } else {
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    private void next() {
        if (queue.isEmpty()) {
            stopForeground(true);
            if (RingActivity.shown != null) RingActivity.shown.finish();
            stopSelf();
            return;
        }
        current = queue.remove(0);
        foreground(Notes.ringing(this, current));
        wake.acquire(Logic.LATE + Logic.MIN);
        AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
        am.requestAudioFocus(null, AudioManager.STREAM_ALARM, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT);
        player.play(this, current.optString("sound", "b:tide"), current.optBoolean("grad"));
        Vibrator v = (Vibrator) getSystemService(VIBRATOR_SERVICE);
        v.cancel();
        if (current.optBoolean("vib", true))
            v.vibrate(new long[] { 0, 600, 800 }, 0, new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build());
        handler.removeCallbacks(timeout);
        handler.postDelayed(timeout, Logic.LATE);
        if (RingActivity.shown != null) RingActivity.shown.render();
        else if (MainActivity.visible != null
                // a reminder may cover whatever is on screen, if the person has allowed that
                || current.optBoolean("rem") && android.provider.Settings.canDrawOverlays(this))
            startActivity(new Intent(this, RingActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    private void quiet() {
        handler.removeCallbacks(timeout);
        player.stop();
        ((Vibrator) getSystemService(VIBRATOR_SERVICE)).cancel();
        ((AudioManager) getSystemService(AUDIO_SERVICE)).abandonAudioFocus(null);
    }

    private void finishCurrent(boolean snooze) {
        JSONObject it = current;
        current = null;
        quiet();
        if (snooze && it != null) {
            boolean timer = "timer".equals(it.optString("kind"));
            if (!"test".equals(it.optString("kind"))) {
                try {
                    synchronized (Store.class) {
                        JSONObject s = Store.json(this);
                        Logic.snooze(s, it, System.currentTimeMillis(), TimeZone.getDefault());
                        Store.write(this, s);
                    }
                    Scheduler.schedule(this);
                    MainActivity.refresh();
                } catch (Exception e) {
                    android.util.Log.e("Clock", "snooze", e);
                }
            }
            Toast.makeText(this, "test".equals(it.optString("kind")) ? "This was only a test"
                    : timer ? "1 more minute" : "Snoozed for " + it.optInt("snooze", 5) + " min",
                    Toast.LENGTH_SHORT).show();
        }
        next();
    }

    @Override public void onDestroy() {
        quiet();
        if (wake.isHeld()) wake.release();
        self = null;
        super.onDestroy();
    }
}
