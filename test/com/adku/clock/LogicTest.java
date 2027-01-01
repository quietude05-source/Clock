package com.adku.clock;

import java.nio.file.*;
import java.util.*;
import org.json.*;

public class LogicTest {
    static int fails, checks;
    static void ok(String what, boolean v) { checks++; if (!v) { fails++; System.out.println("FAIL " + what); } }
    static long at(TimeZone z, int y, int mo, int d, int h, int m) {
        Calendar c = new GregorianCalendar(z); c.clear(); c.set(y, mo - 1, d, h, m); return c.getTimeInMillis();
    }
    static JSONObject alarm(String id, int h, int m, int... days) throws Exception {
        JSONArray d = new JSONArray(); for (int x : days) d.put(x);
        return new JSONObject().put("id", id).put("h", h).put("m", m).put("days", d).put("on", true)
                .put("sound", "b:tide").put("snooze", 5).put("grad", true).put("check", false).put("label", "");
    }
    static JSONObject state(JSONObject... a) throws Exception {
        JSONArray l = new JSONArray(); for (JSONObject x : a) l.put(x);
        return new JSONObject().put("alarms", l).put("timers", new JSONArray()).put("tsound", "b:bell");
    }
    static List<JSONObject> fire(JSONObject s, long now, TimeZone z, List<JSONObject> missed) throws Exception {
        missed.clear(); return Logic.fire(s, now, z, missed);
    }

    public static void main(String[] args) throws Exception {
        TimeZone in = TimeZone.getTimeZone("Asia/Kolkata"), ny = TimeZone.getTimeZone("America/New_York");
        long thu = at(in, 2026, 12, 24, 12, 0);
        List<JSONObject> miss = new ArrayList<JSONObject>();

        JSONObject a = alarm("a", 6, 30, 1, 2, 3, 4, 5);
        ok("weekday next", Logic.nextOf(a, thu, in) == at(in, 2026, 12, 25, 6, 30));
        ok("weekend skipped", Logic.nextOf(a, at(in, 2026, 12, 25, 7, 0), in) == at(in, 2026, 12, 28, 6, 30));
        a.put("skip", new JSONArray().put(2026).put(11).put(25));
        ok("skip next", Logic.nextOf(a, thu, in) == at(in, 2026, 12, 28, 6, 30));
        a.put("skip", 0);
        ok("skip cleared", Logic.nextOf(a, thu, in) == at(in, 2026, 12, 25, 6, 30));

        // repeating alarm rings, re-arms itself, then snoozes and rings again
        long due = at(in, 2026, 12, 25, 6, 30);
        a.put("next", due);
        JSONObject s = state(a);
        ok("earliest", Logic.earliest(s) == due);
        ok("early fire does nothing", fire(s, due - 2000, in, miss).isEmpty() && miss.isEmpty());
        List<JSONObject> r = fire(s, due + 200, in, miss);
        ok("rings once", r.size() == 1 && miss.isEmpty() && r.get(0).getString("label").equals("Alarm"));
        ok("re-armed for Monday", a.getLong("next") == at(in, 2026, 12, 28, 6, 30));
        ok("not twice", fire(s, due + 900, in, miss).isEmpty());
        Logic.snooze(s, r.get(0), due + 10000, in);
        ok("snooze set", Logic.earliest(s) == due + 10000 + 5 * Logic.MIN);
        r = fire(s, due + 10000 + 5 * Logic.MIN, in, miss);
        ok("snoozed rings", r.size() == 1 && a.getLong("snz") == 0 && a.getLong("next") == at(in, 2026, 12, 28, 6, 30));

        // a reminder is an alarm with a message: it keeps its words through ringing and snoozing
        JSONObject m = alarm("m", 17, 0, 4).put("rem", true).put("label", "Call home");
        m.put("next", at(in, 2026, 12, 24, 17, 0)); JSONObject ms = state(m);
        List<JSONObject> mr = fire(ms, at(in, 2026, 12, 24, 17, 0), in, miss);
        ok("reminder rings", mr.size() == 1 && mr.get(0).getBoolean("rem") && mr.get(0).getString("label").equals("Call home"));
        ok("reminder next week", m.getLong("next") == at(in, 2026, 12, 31, 17, 0));
        Logic.snooze(ms, mr.get(0), at(in, 2026, 12, 24, 17, 1), in);
        ok("reminder snooze", Logic.earliest(ms) == at(in, 2026, 12, 24, 17, 6));
        ok("unnamed reminder", Logic.item(alarm("n", 1, 0).put("rem", true)).getString("label").equals("Reminder"));

        JSONObject dt = alarm("d", 9, 0).put("rem", true).put("date", new JSONArray().put(2027).put(2).put(15));
        ok("chosen date", Logic.nextOf(dt, thu, in) == at(in, 2027, 3, 15, 9, 0));
        ok("date passed", Logic.nextOf(dt, at(in, 2027, 3, 15, 9, 0), in) == 0);
        ok("same wall time in another zone", Logic.nextOf(dt, thu, ny) == at(ny, 2027, 3, 15, 9, 0));
        dt.put("next", Logic.nextOf(dt, thu, in)); JSONObject ds = state(dt);
        ok("dated reminder rings once", fire(ds, at(in, 2027, 3, 15, 9, 0), in, miss).size() == 1 && !dt.getBoolean("on") && Logic.earliest(ds) == 0);

        // 9:00 in India on the 15th is still ahead, but already past on a clock moved to Sydney
        JSONObject tz = alarm("z", 9, 0).put("rem", true).put("date", new JSONArray().put(2027).put(2).put(15));
        tz.put("next", at(in, 2027, 3, 15, 9, 0)); JSONObject zs = state(tz);
        long early = at(in, 2027, 3, 15, 6, 0);
        Logic.reclock(zs, early, TimeZone.getTimeZone("Australia/Sydney"));
        ok("passed by zone change still rings", tz.getLong("next") == early && fire(zs, early, in, miss).size() == 1);

        // one-off turns itself off; snoozing brings it back
        JSONObject o = alarm("o", 13, 0); o.put("next", at(in, 2026, 12, 24, 13, 0)); s = state(o);
        r = fire(s, at(in, 2026, 12, 24, 13, 0), in, miss);
        ok("one-off off", r.size() == 1 && !o.getBoolean("on") && Logic.earliest(s) == 0);
        Logic.snooze(s, r.get(0), at(in, 2026, 12, 24, 13, 1), in);
        ok("one-off snooze", Logic.earliest(s) == at(in, 2026, 12, 24, 13, 6));
        r = fire(s, at(in, 2026, 12, 24, 13, 6), in, miss);
        ok("one-off snooze ends", r.size() == 1 && !o.getBoolean("on") && Logic.earliest(s) == 0);

        // a nap is removed when it rings, and snoozing makes it again
        JSONObject n = alarm("n", 12, 20); n.put("nap", true).put("next", thu + 20 * Logic.MIN); s = state(n);
        r = fire(s, thu + 20 * Logic.MIN, in, miss);
        ok("nap removed", r.size() == 1 && s.getJSONArray("alarms").length() == 0);
        Logic.snooze(s, r.get(0), thu + 21 * Logic.MIN, in);
        ok("nap snoozed", s.getJSONArray("alarms").length() == 1 && Logic.earliest(s) == thu + 26 * Logic.MIN);

        // phone was off: more than 10 minutes late is reported as missed, not rung
        JSONObject late = alarm("l", 6, 0, 0, 1, 2, 3, 4, 5, 6); late.put("next", at(in, 2026, 12, 24, 6, 0)); s = state(late);
        r = fire(s, thu, in, miss);
        ok("missed", r.isEmpty() && miss.size() == 1 && late.getLong("next") == at(in, 2026, 12, 25, 6, 0));

        // timers
        s = state();
        s.getJSONArray("timers").put(new JSONObject().put("id", "t").put("name", "Tea").put("total", 180000).put("end", thu).put("run", true));
        s.getJSONArray("timers").put(new JSONObject().put("id", "p").put("name", "").put("total", 60000).put("left", 30000).put("run", false));
        r = fire(s, thu, in, miss);
        ok("timer rings", r.size() == 1 && r.get(0).getString("sound").equals("b:bell") && s.getJSONArray("timers").length() == 1);
        Logic.snooze(s, r.get(0), thu + 3000, in);
        ok("add a minute", Logic.earliest(s) == thu + 3000 + Logic.MIN);

        // time zone change keeps the wall-clock time; naps keep their length
        JSONObject z = alarm("z", 6, 30, 0, 1, 2, 3, 4, 5, 6); z.put("next", at(in, 2026, 12, 25, 6, 30));
        JSONObject zn = alarm("zn", 12, 20); zn.put("nap", true).put("next", thu + 20 * Logic.MIN);
        s = state(z, zn);
        Logic.reclock(s, thu, ny);
        ok("zone", z.getLong("next") == at(ny, 2026, 12, 24, 6, 30) || z.getLong("next") == at(ny, 2026, 12, 25, 6, 30));
        ok("nap unchanged", zn.getLong("next") == thu + 20 * Logic.MIN);

        // the clock jumps past a due alarm: it still rings or is reported, never silently moved
        JSONObject j = alarm("j", 13, 0, 0, 1, 2, 3, 4, 5, 6); j.put("next", at(in, 2026, 12, 24, 13, 0)); s = state(j);
        Logic.reclock(s, at(in, 2026, 12, 24, 13, 5), in);
        ok("due kept", j.getLong("next") == at(in, 2026, 12, 24, 13, 0));
        ok("due still rings", fire(s, at(in, 2026, 12, 24, 13, 5), in, miss).size() == 1);
        // clock set back a day: the next ring moves with it
        Logic.reclock(s, at(in, 2026, 12, 23, 9, 0), in);
        ok("set back", j.getLong("next") == at(in, 2026, 12, 23, 13, 0));

        // daylight saving: stays at 7:00 local on both sides of the change
        JSONObject d = alarm("d", 7, 0, 0, 1, 2, 3, 4, 5, 6);
        ok("dst", Logic.nextOf(d, at(ny, 2027, 3, 13, 8, 0), ny) == at(ny, 2027, 3, 14, 7, 0));

        if (args.length > 0) {   // state saved by the real screen code
            JSONObject ui = new JSONObject(new String(Files.readAllBytes(Paths.get(args[0])), "UTF-8"));
            long first = Logic.earliest(ui);
            ok("screen state schedules", first > 0);
            int rung = 0; long t = first;
            for (int i = 0; i < 4 && t > 0; i++) { rung += fire(ui, t, in, miss).size(); t = Logic.earliest(ui); }
            System.out.println("from screen state: rang " + rung + " items");
            ok("screen state rings", rung >= 3);
        }
        System.out.println((checks - fails) + "/" + checks + " checks passed");
        if (fails > 0) System.exit(1);
    }
}
