package com.adku.clock;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.net.Uri;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import org.json.JSONObject;

final class Notes {
    static final int RINGING = 1;

    static NotificationManager manager(Context c) {
        return (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
    }

    static void channel(Context c, String id, String name, int importance) {
        try {
            Class<?> k = Class.forName("android.app.NotificationChannel");
            Object ch = k.getConstructor(String.class, CharSequence.class, int.class).newInstance(id, name, importance);
            if (id.equals("ring")) {
                k.getMethod("setSound", Uri.class, AudioAttributes.class).invoke(ch, new Object[] { null, null });
                k.getMethod("enableVibration", boolean.class).invoke(ch, false);
            }
            NotificationManager.class.getMethod("createNotificationChannel", k).invoke(manager(c), ch);
        } catch (Exception e) {
            android.util.Log.e("Clock", "channel", e);
        }
    }

    static Notification.Builder builder(Context c, String id) {
        channel(c, "ring", "Alarms, timers and reminders", 4);
        channel(c, "info", "Missed alarms and reminders", 3);
        Notification.Builder b = new Notification.Builder(c);
        Sys.call(b, "setChannelId", new Class<?>[] { String.class }, id);
        b.setSmallIcon(R.drawable.ic_stat);
        return b;
    }

    static String time(long at) { return new SimpleDateFormat("h:mm a", Locale.US).format(new Date(at)); }

    static String title(JSONObject it) {
        String l = it.optString("label");
        return l.length() > 0 ? l : "Timer finished";
    }

    static PendingIntent service(Context c, String action, int code) {
        return PendingIntent.getService(c, code, new Intent(c, RingService.class).setAction(action), Scheduler.FLAGS);
    }

    static Notification ringing(Context c, JSONObject it) {
        boolean timer = "timer".equals(it.optString("kind")), rem = it.optBoolean("rem");
        PendingIntent open = PendingIntent.getActivity(c, 3,
                new Intent(c, RingActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), Scheduler.FLAGS);
        Notification.Builder b = builder(c, "ring")
                .setContentTitle(title(it))
                .setContentText(timer ? "Time is up" : (rem ? "Reminder, " : "") + time(it.optLong("at", System.currentTimeMillis())))
                .setOngoing(true).setCategory("alarm").setVisibility(Notification.VISIBILITY_PUBLIC)
                .setPriority(Notification.PRIORITY_MAX).setContentIntent(open).setFullScreenIntent(open, true);
        if (rem) b.setStyle(new Notification.BigTextStyle().bigText(title(it)));
        if (!it.optBoolean("check")) b.addAction(R.drawable.ic_stat, rem ? "Done" : "Stop", service(c, RingService.STOP, 4));
        if (timer) b.addAction(R.drawable.ic_stat, "Add 1 min", service(c, RingService.SNOOZE, 5));
        else if (it.optInt("snooze") > 0) b.addAction(R.drawable.ic_stat, "Snooze", service(c, RingService.SNOOZE, 5));
        Sys.call(b, "setForegroundServiceBehavior", new Class<?>[] { int.class }, 1);
        return b.build();
    }

    static void missed(Context c, JSONObject it) {
        PendingIntent open = PendingIntent.getActivity(c, 6, new Intent(c, MainActivity.class), Scheduler.FLAGS);
        boolean rem = it.optBoolean("rem");
        String at = time(it.optLong("at", System.currentTimeMillis()));
        Notification.Builder b = builder(c, "info")
                .setContentTitle(rem ? title(it) : "Missed: " + title(it))
                .setContentText(rem ? "Reminder from " + at : "Was due at " + at)
                .setContentIntent(open).setAutoCancel(true);
        if (rem) b.setStyle(new Notification.BigTextStyle().bigText(title(it) + "\n" + "Reminder from " + at));
        Notification n = b.build();
        manager(c).notify(100 + (it.optString("id").hashCode() & 0xffff), n);
    }
}
