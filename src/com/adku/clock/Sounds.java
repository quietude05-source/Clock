package com.adku.clock;

import android.content.Context;
import android.database.Cursor;
import android.media.MediaPlayer;
import android.net.Uri;
import android.provider.OpenableColumns;
import java.io.*;
import org.json.*;

/* Audio the person picked, copied into the app so it still plays if the original is moved. */
final class Sounds {
    static File file(Context c, String id) {
        File dir = new File(Store.dp(c).getFilesDir(), "sounds");
        dir.mkdirs();
        return new File(dir, id.replaceAll("[^a-z0-9]", ""));
    }

    static synchronized String list(Context c) { return Store.prefs(c).getString("sounds", "[]"); }

    static String nameOf(Context c, Uri u) {
        String name = "My audio";
        Cursor q = c.getContentResolver().query(u, new String[] { OpenableColumns.DISPLAY_NAME }, null, null, null);
        if (q != null) {
            try { if (q.moveToFirst() && q.getString(0) != null) name = q.getString(0); } finally { q.close(); }
        }
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    /* Returns the new id, or throws if the file cannot be copied or played. */
    static synchronized String add(Context c, Uri u) throws Exception {
        String id = "f:" + Long.toString(System.nanoTime(), 36);
        File out = file(c, id);
        try {
            InputStream in = c.getContentResolver().openInputStream(u);
            OutputStream os = new FileOutputStream(out);
            try {
                byte[] buf = new byte[65536];
                for (int n; (n = in.read(buf)) > 0; ) os.write(buf, 0, n);
            } finally { in.close(); os.close(); }
            FileInputStream check = new FileInputStream(out);
            MediaPlayer m = new MediaPlayer();
            try { m.setDataSource(check.getFD()); m.prepare(); } finally { m.release(); check.close(); }
        } catch (Exception e) {
            out.delete();
            throw e;
        }
        JSONArray l = new JSONArray(list(c));
        l.put(new JSONObject().put("id", id).put("name", nameOf(c, u)));
        Store.prefs(c).edit().putString("sounds", l.toString()).commit();
        return id;
    }

    static synchronized void remove(Context c, String id) {
        try {
            JSONArray l = new JSONArray(list(c)), keep = new JSONArray();
            for (int i = 0; i < l.length(); i++)
                if (!id.equals(l.getJSONObject(i).optString("id"))) keep.put(l.getJSONObject(i));
            Store.prefs(c).edit().putString("sounds", keep.toString()).commit();
            file(c, id).delete();
        } catch (Exception e) {
            android.util.Log.e("Clock", "remove", e);
        }
    }
}
