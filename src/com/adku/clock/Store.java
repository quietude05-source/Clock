package com.adku.clock;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONObject;

/* One copy of the app's state, readable even before the phone is unlocked after a restart. */
final class Store {
    static Context dp(Context c) {
        Object d = Sys.call(c, "createDeviceProtectedStorageContext", new Class<?>[0]);
        return d != null ? (Context) d : c;
    }

    static SharedPreferences prefs(Context c) { return dp(c).getSharedPreferences("clock", 0); }

    static synchronized String raw(Context c) { return prefs(c).getString("state", ""); }

    static synchronized JSONObject json(Context c) {
        try { String r = raw(c); return r.length() == 0 ? new JSONObject() : new JSONObject(r); }
        catch (Exception e) { return new JSONObject(); }
    }

    /* The screen may only save over the version it last read. */
    static synchronized boolean saveFromScreen(Context c, String text) {
        try {
            JSONObject in = new JSONObject(text);
            if (raw(c).length() > 0 && in.optLong("rev") != json(c).optLong("rev")) return false;
            return prefs(c).edit().putString("state", text).commit();
        } catch (Exception e) { return false; }
    }

    static synchronized void write(Context c, JSONObject s) {
        try { s.put("rev", s.optLong("rev") + 1); } catch (Exception e) { return; }
        prefs(c).edit().putString("state", s.toString()).commit();
    }
}
