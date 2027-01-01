package com.adku.clock;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.InputType;
import android.util.DisplayMetrics;
import android.view.*;
import android.widget.*;
import java.util.Calendar;
import java.util.Random;
import org.json.JSONObject;

/* The full-screen alarm, shown over the lock screen. */
public class RingActivity extends Activity {
    static RingActivity shown;
    private TextView hello, time, label, sub, question, error, stop, snooze, message, when;
    private View dial;
    private LinearLayout note;
    private EditText answer;
    private int sum;
    private String asked = "";

    /* Three slow circles that grow and fade, like breathing. */
    static class Halo extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final long start = SystemClock.uptimeMillis();
        Halo(Context c, int color) {
            super(c);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(c.getResources().getDisplayMetrics().density * 1.2f);
            paint.setColor(color);
        }
        @Override protected void onDraw(Canvas canvas) {
            float half = getWidth() / 2f;
            long t = SystemClock.uptimeMillis() - start;
            for (int i = 0; i < 3; i++) {
                float k = (float) (0.5 - 0.5 * Math.cos((t - i * 400) / 5000.0 * 2 * Math.PI));
                paint.setAlpha((int) ((0.25 + 0.45 * k) * 255));
                canvas.drawCircle(half, half, half * (1 - 0.07f * 2 * i) * (0.93f + 0.06f * k), paint);
            }
            postInvalidateDelayed(33);
        }
    }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private TextView text(float size, int color) {
        TextView t = new TextView(this);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private TextView button(int fill, int color, int stroke) {
        TextView b = text(16, color);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(26));
        d.setColor(fill);
        if (stroke != 0) d.setStroke(dp(1), stroke);
        b.setBackground(d);
        b.setClickable(true);
        b.setFocusable(true);
        return b;
    }

    private static LinearLayout.LayoutParams row(int w, int h) { return new LinearLayout.LayoutParams(w, h); }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        shown = this;
        setVolumeControlStream(android.media.AudioManager.STREAM_ALARM);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        Look look = new Look(this);
        getWindow().setStatusBarColor(look.bg);
        getWindow().setNavigationBarColor(look.bg);
        boolean light = Color.red(look.bg) > 128;
        getWindow().getDecorView().setSystemUiVisibility(light ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | 0x10 : 0);

        int wide = ViewGroup.LayoutParams.MATCH_PARENT, fit = ViewGroup.LayoutParams.WRAP_CONTENT;
        DisplayMetrics m = getResources().getDisplayMetrics();
        int size = Math.min(Math.min((int) (m.widthPixels * 0.76f), (int) (m.heightPixels * 0.4f)), dp(300));

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setGravity(Gravity.CENTER_HORIZONTAL);
        page.setPadding(dp(24), dp(44), dp(24), dp(28));
        hello = text(19, look.ink);
        page.addView(hello, row(wide, fit));
        page.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1));

        FrameLayout dial = new FrameLayout(this);
        this.dial = dial;
        dial.addView(new Halo(this, look.accent), new FrameLayout.LayoutParams(size, size));
        LinearLayout middle = new LinearLayout(this);
        middle.setOrientation(LinearLayout.VERTICAL);
        middle.setGravity(Gravity.CENTER);
        time = text(44, look.ink);
        time.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        label = text(16, look.ink);
        label.setMaxWidth((int) (size * 0.68f));
        label.setMaxLines(2);
        sub = text(13, look.soft);
        middle.addView(time, row(fit, fit));
        middle.addView(label, row(fit, fit));
        middle.addView(sub, row(fit, fit));
        dial.addView(middle, new FrameLayout.LayoutParams(size, size));
        page.addView(dial, row(size, size));

        // a reminder fills the screen with its own words instead of the dial
        note = new LinearLayout(this);
        note.setOrientation(LinearLayout.VERTICAL);
        note.setGravity(Gravity.CENTER);
        message = text(32, look.ink);
        when = text(15, look.soft);
        when.setPadding(0, dp(16), 0, 0);
        note.addView(message, row(wide, fit));
        note.addView(when, row(wide, fit));
        note.setVisibility(View.GONE);
        page.addView(note, row(wide, fit));
        page.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1));

        question = text(19, look.ink);
        answer = new EditText(this);
        answer.setInputType(InputType.TYPE_CLASS_NUMBER);
        answer.setGravity(Gravity.CENTER);
        answer.setTextColor(look.ink);
        answer.setHint("Answer");
        answer.setHintTextColor(look.soft);
        error = text(13, look.soft);
        page.addView(question, row(wide, fit));
        page.addView(answer, row(wide, dp(48)));
        page.addView(error, row(wide, fit));

        stop = button(look.accent, look.onAccent, 0);
        stop.setText("Stop");
        LinearLayout.LayoutParams first = row(wide, dp(54));
        first.topMargin = dp(8);
        page.addView(stop, first);
        snooze = button(Color.TRANSPARENT, look.ink, look.line);
        LinearLayout.LayoutParams second = row(wide, dp(52));
        second.topMargin = dp(12);
        page.addView(snooze, second);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(look.bg);
        scroll.addView(page, new ViewGroup.LayoutParams(wide, wide));
        setContentView(scroll);

        stop.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (answer.getVisibility() == View.VISIBLE
                        && !answer.getText().toString().trim().equals(String.valueOf(sum))) {
                    error.setText(answer.length() == 0 ? "Type the answer to stop the alarm." : "Not quite. Try again.");
                    return;
                }
                send(RingService.STOP);
            }
        });
        snooze.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { send(RingService.SNOOZE); }
        });
        render();
    }

    private void send(String action) { startService(new Intent(this, RingService.class).setAction(action)); }

    void render() {
        JSONObject it = RingService.self == null ? null : RingService.self.current;
        if (it == null || time == null) { finish(); return; }
        boolean timer = "timer".equals(it.optString("kind"));
        int now = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        hello.setText(timer ? "Time is up" : now < 5 ? "Good night" : now < 12 ? "Good morning"
                : now < 17 ? "Good afternoon" : now < 21 ? "Good evening" : "Good night");
        int h = it.optInt("h"), min = it.optInt("m");
        time.setText(timer ? "0:00" : (h % 12 == 0 ? 12 : h % 12) + ":" + (min < 10 ? "0" : "") + min
                + (h < 12 ? " AM" : " PM"));
        time.setTextSize(timer ? 44 : 38);
        boolean rem = it.optBoolean("rem");
        dial.setVisibility(rem ? View.GONE : View.VISIBLE);
        note.setVisibility(rem ? View.VISIBLE : View.GONE);
        stop.setText(rem ? "Done" : "Stop");
        if (rem) {
            String words = Notes.title(it);
            hello.setText("Reminder");
            message.setText(words);
            message.setTextSize(words.length() <= 40 ? 40 : words.length() <= 100 ? 30 : 23);
            when.setText(time.getText() + ("test".equals(it.optString("kind")) ? ". This is a preview" : ""));
        }
        label.setText(Notes.title(it));
        sub.setText("test".equals(it.optString("kind")) ? "This is a test" : "");
        int n = it.optInt("snooze");
        snooze.setVisibility(timer || n > 0 ? View.VISIBLE : View.GONE);
        snooze.setText(timer ? "Add 1 minute" : "Snooze " + n + " min");
        int check = it.optBoolean("check") ? View.VISIBLE : View.GONE;
        question.setVisibility(check);
        answer.setVisibility(check);
        error.setVisibility(check);
        String key = it.optString("id") + it.optLong("at");
        if (check == View.VISIBLE && !key.equals(asked)) {
            asked = key;
            Random r = new Random();
            int a = 12 + r.nextInt(30), b = 5 + r.nextInt(14);
            sum = a + b;
            question.setText(a + " + " + b + " = ?");
            answer.setText("");
            error.setText("");
        }
    }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); render(); }

    @Override protected void onResume() { super.onResume(); shown = this; render(); }

    @Override protected void onDestroy() { if (shown == this) shown = null; super.onDestroy(); }

    @Override public void onBackPressed() { }
}
