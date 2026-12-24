package com.adku.clock;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import java.io.FileInputStream;

/* Plays on the alarm volume, so it is heard even when the phone is on silent. */
final class Player {
    private MediaPlayer mp;
    private float volume;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable ramp = new Runnable() {
        @Override public void run() {
            if (mp == null) return;
            volume = Math.min(1f, volume + 0.031f);
            mp.setVolume(volume, volume);
            if (volume < 1f) handler.postDelayed(this, 1000);
        }
    };

    static int builtIn(String s) {
        if ("b:ripple".equals(s)) return R.raw.ripple;
        if ("b:bell".equals(s)) return R.raw.bell;
        if ("b:beep".equals(s)) return R.raw.beep;
        return R.raw.tide;
    }

    private static MediaPlayer load(Context c, String sound) throws Exception {
        MediaPlayer m = new MediaPlayer();
        try {
            m.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
            if (sound.startsWith("f:")) {
                FileInputStream in = new FileInputStream(Sounds.file(c, sound));
                try { m.setDataSource(in.getFD()); } finally { in.close(); }
            } else {
                AssetFileDescriptor fd = c.getResources().openRawResourceFd(builtIn(sound));
                try { m.setDataSource(fd.getFileDescriptor(), fd.getStartOffset(), fd.getLength()); } finally { fd.close(); }
            }
            m.prepare();
            return m;
        } catch (Exception e) {
            m.release();
            throw e;
        }
    }

    void play(Context c, String sound, boolean gradual) {
        stop();
        try {
            try { mp = load(c, sound); } catch (Exception e) { mp = load(c, "b:tide"); }
            mp.setLooping(true);
            volume = gradual ? 0.08f : 1f;
            mp.setVolume(volume, volume);
            mp.start();
            if (gradual) handler.postDelayed(ramp, 1000);
        } catch (Exception e) {
            android.util.Log.e("Clock", "play", e);
        }
    }

    void stop() {
        handler.removeCallbacks(ramp);
        if (mp != null) { mp.release(); mp = null; }
    }
}
