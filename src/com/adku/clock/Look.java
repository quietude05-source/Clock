package com.adku.clock;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import org.json.JSONObject;

/* The same background colors and light or dark choice as the main screen. */
final class Look {
    private static final String[][] PALETTE = {
        { "white", "#f3f3f0", "#121314", "#3d6b85", "#95c4dc" },
        { "grey", "#e9ecef", "#181b1f", "#4a5d73", "#adc1d8" },
        { "sage", "#e6ede6", "#141a16", "#3d6b52", "#9fcdb1" },
        { "sky", "#e5edf5", "#121920", "#35668f", "#9dc5e8" },
        { "sand", "#f1ebe0", "#1b1713", "#85602f", "#d8b98d" },
        { "lilac", "#ebe8f3", "#17151f", "#62539a", "#bdb1ea" } };

    final int bg, accent, ink, soft, onAccent, line;

    Look(Context c) {
        JSONObject s = Store.json(c);
        String mode = s.optString("mode", "auto"), key = s.optString("bg", "white");
        boolean night = (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        boolean dark = mode.equals("dark") || (mode.equals("auto") && night);
        String[] p = PALETTE[0];
        for (String[] x : PALETTE) if (x[0].equals(key)) p = x;
        bg = Color.parseColor(p[dark ? 2 : 1]);
        accent = Color.parseColor(p[dark ? 4 : 3]);
        ink = Color.parseColor(dark ? "#eceef0" : "#1f2329");
        soft = Color.parseColor(dark ? "#a6adb5" : "#575d66");
        onAccent = Color.parseColor(dark ? "#111315" : "#ffffff");
        line = Color.parseColor(dark ? "#33ffffff" : "#26000000");
    }
}
