package com.adku.clock;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import java.util.*;
import org.json.JSONObject;

public class Receiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent in) {
        String action = in.getAction();
        try {
            long now = System.currentTimeMillis();
            if (Scheduler.FIRE.equals(action)) {
                List<JSONObject> ring, missed = new ArrayList<JSONObject>();
                synchronized (Store.class) {
                    JSONObject s = Store.json(c);
                    ring = Logic.fire(s, now, TimeZone.getDefault(), missed);
                    if (!ring.isEmpty() || !missed.isEmpty()) Store.write(c, s);
                }
                Scheduler.schedule(c);
                for (JSONObject it : missed) Notes.missed(c, it);
                if (!ring.isEmpty()) RingService.start(c, ring);
                MainActivity.refresh();
                return;
            }
            if ((Intent.ACTION_TIME_CHANGED.equals(action) || Intent.ACTION_TIMEZONE_CHANGED.equals(action))
                    && Store.raw(c).length() > 0) {
                synchronized (Store.class) {
                    JSONObject s = Store.json(c);
                    Logic.reclock(s, now, TimeZone.getDefault());
                    Store.write(c, s);
                }
                MainActivity.refresh();
            }
            Scheduler.schedule(c);
        } catch (Exception e) {
            android.util.Log.e("Clock", "receiver", e);
        }
    }
}
