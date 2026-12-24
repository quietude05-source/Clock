package com.adku.clock;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

final class Scheduler {
    static final String FIRE = "com.adku.clock.FIRE";
    static final int FLAGS = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;

    /* Only the soonest alarm or timer is registered; each time it fires, the next one is set. */
    static void schedule(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        PendingIntent op = PendingIntent.getBroadcast(c, 1, new Intent(c, Receiver.class).setAction(FIRE)
                .addFlags(Intent.FLAG_RECEIVER_FOREGROUND), FLAGS);
        long t = 0;
        try { t = Logic.earliest(Store.json(c)); } catch (Exception e) { }
        if (t == 0) { am.cancel(op); return; }
        t = Math.max(t, System.currentTimeMillis() + 500);
        PendingIntent show = PendingIntent.getActivity(c, 2, new Intent(c, MainActivity.class), FLAGS);
        try { am.setAlarmClock(new AlarmManager.AlarmClockInfo(t, show), op); }
        catch (SecurityException e) { am.set(AlarmManager.RTC_WAKEUP, t, op); }
    }
}
