package com.adku.clock;

import java.util.*;
import org.json.*;

/* Pure alarm and timer rules, mirroring the app's JavaScript. No Android classes, so it runs in tests. */
final class Logic {
    static final long MIN = 60000L, LATE = 10 * MIN;

    static JSONArray arr(JSONObject s, String k) throws Exception {
        JSONArray a = s.optJSONArray(k);
        if (a == null) { a = new JSONArray(); s.put(k, a); }
        return a;
    }

    static boolean repeats(JSONObject a) {
        JSONArray d = a.optJSONArray("days");
        return d != null && d.length() > 0;
    }

    static long skipAt(JSONObject a, TimeZone z) {
        JSONArray k = a.optJSONArray("skip");
        if (k == null) return 0;
        Calendar c = new GregorianCalendar(z);
        c.clear();
        c.set(k.optInt(0), k.optInt(1), k.optInt(2), a.optInt("h"), a.optInt("m"));
        return c.getTimeInMillis();
    }

    static long nextOf(JSONObject a, long from, TimeZone z) {
        JSONArray days = a.optJSONArray("days");
        long skip = skipAt(a, z);
        JSONArray date = a.optJSONArray("date");   // one chosen day: {year, month from 0, day}
        if (date != null && !repeats(a)) {
            Calendar c = new GregorianCalendar(z);
            c.clear();
            c.set(date.optInt(0), date.optInt(1), date.optInt(2), a.optInt("h"), a.optInt("m"));
            long t = c.getTimeInMillis();
            return t > from && t > skip ? t : 0;
        }
        for (int i = 0; i < 16; i++) {
            Calendar c = new GregorianCalendar(z);
            c.setTimeInMillis(from);
            c.add(Calendar.DATE, i);
            c.set(Calendar.HOUR_OF_DAY, a.optInt("h"));
            c.set(Calendar.MINUTE, a.optInt("m"));
            c.set(Calendar.SECOND, 0);
            c.set(Calendar.MILLISECOND, 0);
            long t = c.getTimeInMillis();
            if (t <= from || t <= skip) continue;
            if (!repeats(a)) return t;
            int wd = c.get(Calendar.DAY_OF_WEEK) - 1;
            for (int j = 0; j < days.length(); j++) if (days.optInt(j, -1) == wd) return t;
        }
        return 0;
    }

    static long due(JSONObject a) {
        if (!a.optBoolean("on")) return 0;
        long s = a.optLong("snz");
        return s > 0 ? s : a.optLong("next");
    }

    static JSONObject find(JSONArray l, String id) {
        for (int i = 0; i < l.length(); i++) {
            JSONObject o = l.optJSONObject(i);
            if (o != null && id.equals(o.optString("id"))) return o;
        }
        return null;
    }

    static void settle(JSONObject s, JSONObject a, long now, TimeZone z) throws Exception {
        a.put("snz", 0);
        if (a.optBoolean("nap")) {
            JSONArray l = arr(s, "alarms"), keep = new JSONArray();
            for (int i = 0; i < l.length(); i++)
                if (!a.optString("id").equals(l.getJSONObject(i).optString("id"))) keep.put(l.getJSONObject(i));
            s.put("alarms", keep);
        } else if (!repeats(a)) {
            a.put("on", false);
            a.put("next", 0);
        } else {
            a.put("next", nextOf(a, now + 1000, z));
        }
    }

    static JSONObject item(JSONObject a) throws Exception {
        JSONObject it = new JSONObject();
        String label = a.optString("label");
        if (label.length() == 0) label = a.optBoolean("rem") ? "Reminder" : a.optBoolean("nap") ? "Nap" : "Alarm";
        it.put("kind", "alarm").put("id", a.optString("id")).put("label", label)
          .put("sound", a.optString("sound", "b:tide")).put("grad", a.optBoolean("grad", true))
          .put("check", a.optBoolean("check")).put("snooze", a.optInt("snooze", 5))
          .put("vib", a.optBoolean("vib", true)).put("nap", a.optBoolean("nap"))
          .put("h", a.optInt("h")).put("m", a.optInt("m")).put("rem", a.optBoolean("rem"));
        return it;
    }

    /* Moves everything that is due out of the way, and returns what should ring now. */
    static List<JSONObject> fire(JSONObject s, long now, TimeZone z, List<JSONObject> missed) throws Exception {
        List<JSONObject> ring = new ArrayList<JSONObject>();
        JSONArray al = arr(s, "alarms");
        List<JSONObject> ready = new ArrayList<JSONObject>();
        for (int i = 0; i < al.length(); i++) {
            JSONObject a = al.getJSONObject(i);
            long d = due(a);
            if (d > 0 && d <= now + 500) ready.add(a);
        }
        for (JSONObject a : ready) {
            long d = due(a);
            JSONObject it = item(a).put("at", d);
            if (now - d > LATE) missed.add(it); else ring.add(it);
            settle(s, a, now, z);
        }
        JSONArray tm = arr(s, "timers"), keep = new JSONArray();
        for (int i = 0; i < tm.length(); i++) {
            JSONObject t = tm.getJSONObject(i);
            long end = t.optLong("end");
            if (!t.optBoolean("run") || end > now + 500) { keep.put(t); continue; }
            JSONObject it = new JSONObject();
            it.put("kind", "timer").put("id", t.optString("id")).put("label", t.optString("name"))
              .put("sound", s.optString("tsound", "b:bell")).put("total", t.optLong("total"))
              .put("at", end).put("vib", true);
            if (now - end > LATE) missed.add(it); else ring.add(it);
        }
        s.put("timers", keep);
        return ring;
    }

    /* Snooze for an alarm, "add 1 minute" for a timer. */
    static void snooze(JSONObject s, JSONObject it, long now, TimeZone z) throws Exception {
        if ("timer".equals(it.optString("kind"))) {
            arr(s, "timers").put(new JSONObject().put("id", it.optString("id")).put("name", it.optString("label"))
                    .put("total", MIN).put("end", now + MIN).put("run", true));
            return;
        }
        long when = now + Math.max(1, it.optInt("snooze", 5)) * MIN;
        JSONObject a = find(arr(s, "alarms"), it.optString("id"));
        if (a != null) {
            a.put("on", true);
            a.put("snz", when);
            return;
        }
        Calendar c = new GregorianCalendar(z);
        c.setTimeInMillis(when);
        JSONObject n = new JSONObject(it.toString());
        n.put("label", "Nap".equals(it.optString("label")) ? "" : it.optString("label"));
        n.put("days", new JSONArray()).put("on", true).put("nap", true).put("snz", 0).put("next", when)
         .put("h", c.get(Calendar.HOUR_OF_DAY)).put("m", c.get(Calendar.MINUTE));
        arr(s, "alarms").put(n);
    }

    static long earliest(JSONObject s) throws Exception {
        long best = 0;
        JSONArray al = arr(s, "alarms");
        for (int i = 0; i < al.length(); i++) {
            long d = due(al.getJSONObject(i));
            if (d > 0 && (best == 0 || d < best)) best = d;
        }
        JSONArray tm = arr(s, "timers");
        for (int i = 0; i < tm.length(); i++) {
            JSONObject t = tm.getJSONObject(i);
            long d = t.optBoolean("run") ? t.optLong("end") : 0;
            if (d > 0 && (best == 0 || d < best)) best = d;
        }
        return best;
    }

    /* After a clock or time zone change, alarms keep their wall-clock time. */
    static void reclock(JSONObject s, long now, TimeZone z) throws Exception {
        JSONArray al = arr(s, "alarms");
        for (int i = 0; i < al.length(); i++) {
            JSONObject a = al.getJSONObject(i);
            if (!a.optBoolean("on") || a.optBoolean("nap") || a.optLong("snz") > 0) continue;
            // one that is already due is left for fire(), which rings it or reports it as missed
            if (a.optLong("next") - now > 2 * MIN) {
                long t = nextOf(a, now, z);
                a.put("next", t > 0 ? t : now);   // a chosen date that has just passed here still rings
            }
        }
    }
}
