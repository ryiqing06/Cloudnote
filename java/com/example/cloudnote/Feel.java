package com.example.cloudnote;
import android.app.*;
import android.widget.Space;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.view.animation.*;
import android.view.animation.Interpolator;
import android.widget.*;

// 长按手感：时长、强度、震动样式、动画曲线
public class Feel {
    static SharedPreferences p(Context c) { return c.getSharedPreferences("feel", 0); }
    static int duration(Context c) { return p(c).getInt("ms", 3000); }
    static float get(Context c, String k, float d) { return p(c).getFloat(k, d); }
    static Interpolator curve(Context c) {
        return new PathInterpolator(get(c, "x1", .34f), get(c, "y1", 1.56f), get(c, "x2", .64f), get(c, "y2", 1f));
    }
    static int amp(Context c, int a) {
        return Math.max(1, Math.min(255, a * p(c).getInt("power", 100) / 100));
    }
    static void tick(Context c) {
        c.getSystemService(Vibrator.class).vibrate(VibrationEffect.createOneShot(16, amp(c, 210)));
    }
    static void buzz(Context c) {
        int a = amp(c, 150);
        c.getSystemService(Vibrator.class).vibrate(VibrationEffect.createWaveform(
                new long[]{0, 14, 10, 14, 10, 14, 10, 14}, new int[]{0, a, 0, a, 0, a, 0, a}, -1));
    }
    static void charge(Context c) {
        int style = p(c).getInt("charge", 0), total = duration(c), delay = Math.min(250, total / 5);
        if (style == 3) return;
        int n = (total - delay) / 50;
        long[] t = new long[n * 2 + 1];
        int[] a = new int[n * 2 + 1];
        t[0] = delay;
        int next = 0;
        for (int i = 0; i < n; i++) {
            float k = i / (float) n;
            int on = 20, level = 120;
            if (style == 0) { on = 10 + (int)(32 * k); level = 25 + (int)(190 * k); }
            if (style == 1) { // 心跳：间隔越来越短
                boolean beat = i == next || i == next + 2;
                if (i == next + 2) next += Math.max(4, (int)(12 - 9 * k));
                on = 35; level = beat ? 90 + (int)(140 * k) : 0;
            }
            t[i * 2 + 1] = on; a[i * 2 + 1] = level == 0 ? 0 : amp(c, level);
            t[i * 2 + 2] = 50 - on;
        }
        c.getSystemService(Vibrator.class).vibrate(VibrationEffect.createWaveform(t, a, -1));
    }
    static void finish(Context c) {
        int style = p(c).getInt("end", 0);
        if (style == 4) return;
        String[] s = (style == 1 ? "0,90" : style == 2 ? "0,40,60,40,60,60"
                : style == 3 ? p(c).getString("custom", "0,45,90,60") : "0,45,90,60").split(",");
        long[] t = new long[s.length];
        int[] a = new int[s.length];
        for (int i = 0; i < s.length; i++) {
            t[i] = Long.parseLong(s[i]);
            a[i] = i % 2 == 1 ? amp(c, 255) : 0;
        }
        c.getSystemService(Vibrator.class).vibrate(VibrationEffect.createWaveform(t, a, -1));
    }

    static int tint(Context c, int res, int alpha) { return c.getColor(res) & 0xFFFFFF | alpha << 24; }
    static int px(Context c, float v) { return (int)(v * c.getResources().getDisplayMetrics().density); }

    static TextView label(LinearLayout box, String s) {
        Context c = box.getContext();
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(14);
        t.setTextColor(c.getColor(R.color.mute));
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setPadding(0, px(c, 22), 0, px(c, 8));
        box.addView(t);
        return t;
    }
    static TextView chip(Context c, String s) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(14);
        t.setGravity(Gravity.CENTER);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setPadding(px(c, 6), px(c, 12), px(c, 6), px(c, 12));
        return t;
    }
    static void style(TextView t, boolean sel) {
        Context c = t.getContext();
        Glass.apply(t, 16, sel ? tint(c, R.color.accent, 0xCC) : tint(c, R.color.card, 0x55));
        t.setTextColor(sel ? 0xFFFFFFFF : c.getColor(R.color.ink));
    }

    // 玻璃滑条
    static class Slider extends View {
        interface On { void change(int v); }
        int min, max, step, value;
        On on;
        final Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        Slider(Context c, int min, int max, int step, int value, On on) {
            super(c);
            this.min = min; this.max = max; this.step = step; this.value = value; this.on = on;
        }
        @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), px(getContext(), 40)); }
        @Override protected void onDraw(Canvas c) {
            float d = getResources().getDisplayMetrics().density, l = 16 * d, r = getWidth() - 16 * d, y = getHeight() / 2f;
            float x = l + (r - l) * (value - min) / (max - min);
            q.setColor(0x44888888);
            c.drawRoundRect(l, y - 4 * d, r, y + 4 * d, 4 * d, 4 * d, q);
            q.setColor(getContext().getColor(R.color.accent));
            c.drawRoundRect(l, y - 4 * d, x, y + 4 * d, 4 * d, 4 * d, q);
            q.setShadowLayer(4 * d, 0, 1.5f * d, 0x66000000);
            q.setColor(0xFFFFFFFF);
            c.drawCircle(x, y, 13 * d, q);
            q.clearShadowLayer();
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            Glass.touch.onTouch(this, e);
            getParent().requestDisallowInterceptTouchEvent(true);
            float d = getResources().getDisplayMetrics().density;
            float f = Math.max(0, Math.min(1, (e.getX() - 16 * d) / (getWidth() - 32 * d)));
            int v = min + Math.round(f * (max - min) / step) * step;
            if (v != value) { value = v; tick(getContext()); on.change(v); invalidate(); }
            return true;
        }
    }
    static void slider(LinearLayout box, final String name, final String key, int min, int max, int def, int step, final String unit) {
        final Context c = box.getContext();
        final TextView title = label(box, name + "  " + p(c).getInt(key, def) + unit);
        box.addView(new Slider(c, min, max, step, p(c).getInt(key, def), new Slider.On() {
            public void change(int v) { p(c).edit().putInt(key, v).apply(); title.setText(name + "  " + v + unit); }
        }));
    }

    static java.util.List<TextView> endChips;
    static void choice(LinearLayout box, String name, final String key, String[] items) {
        final Context c = box.getContext();
        label(box, name);
        int sel = p(c).getInt(key, 0);
        final java.util.List<TextView> all = new java.util.ArrayList<>();
        if (key.equals("end")) endChips = all;
        LinearLayout row = null;
        for (int i = 0; i < items.length || i % 3 != 0; i++) {
            if (i % 3 == 0) { row = new LinearLayout(c); box.addView(row); }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            lp.setMargins(px(c, 3), px(c, 3), px(c, 3), px(c, 3));
            if (i >= items.length) { row.addView(new Space(c), lp); continue; }
            final int idx = i;
            TextView t = chip(c, items[i]);
            style(t, i == sel);
            all.add(t);
            t.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
                tick(c);
                p(c).edit().putInt(key, idx).apply();
                for (int k = 0; k < all.size(); k++) style(all.get(k), k == idx);
                if (key.equals("end")) finish(c);
            } });
            row.addView(t, lp);
        }
    }
    // 直接在面板里打节奏，松手自动保存
    static void rhythm(LinearLayout box) {
        final Context c = box.getContext();
        label(box, Notes.tr("自己录制弹出震动：按住打节奏，松手保存", "Record your own release: tap a rhythm, it saves on release"));
        final TextView pad = chip(c, Notes.tr("在这里打节奏", "Tap your rhythm here"));
        pad.setPadding(0, px(c, 30), 0, px(c, 30));
        style(pad, false);
        final StringBuilder out = new StringBuilder();
        final long[] t = {0, 0};
        final Vibrator v = c.getSystemService(Vibrator.class);
        pad.setOnTouchListener(new View.OnTouchListener() {
            public boolean onTouch(View x, MotionEvent e) {
                Glass.touch.onTouch(x, e);
                long now = SystemClock.uptimeMillis();
                int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) {
                    x.getParent().requestDisallowInterceptTouchEvent(true);
                    if (now - t[1] > 2000) out.setLength(0);
                    out.append(out.length() == 0 ? "0" : "," + (now - t[1]));
                    t[0] = now;
                    v.vibrate(VibrationEffect.createOneShot(3000, amp(c, 255)));
                } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                    out.append(",").append(Math.max(1, now - t[0]));
                    t[1] = now;
                    v.cancel();
                    p(c).edit().putString("custom", out + ",800").putInt("end", 3).apply();
                    if (endChips != null) for (int k = 0; k < endChips.size(); k++) style(endChips.get(k), k == 3);
                }
                return true;
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(px(c, 3), px(c, 3), px(c, 3), px(c, 3));
        box.addView(pad, lp);
    }

    // 拖动两个圆点编辑贝塞尔曲线
    static class Curve extends View {
        final float[] v;
        final Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        int drag;
        Curve(Context c) {
            super(c);
            v = new float[]{get(c, "x1", .34f), get(c, "y1", 1.56f), get(c, "x2", .64f), get(c, "y2", 1f)};
        }
        float px(float x) { return 30 + x * (getWidth() - 60); }
        float py(float y) { return getHeight() - (y + .2f) / 2.2f * getHeight(); }
        void set(float[] n) {
            System.arraycopy(n, 0, v, 0, 4);
            p(getContext()).edit().putFloat("x1", v[0]).putFloat("y1", v[1]).putFloat("x2", v[2]).putFloat("y2", v[3]).apply();
            invalidate();
        }
        @Override protected void onDraw(Canvas c) {
            q.setStyle(Paint.Style.STROKE);
            q.setStrokeWidth(2);
            q.setColor(0x66888888);
            c.drawLine(px(0), py(0), px(1), py(0), q);
            c.drawLine(px(0), py(1), px(1), py(1), q);
            c.drawLine(px(0), py(0), px(v[0]), py(v[1]), q);
            c.drawLine(px(1), py(1), px(v[2]), py(v[3]), q);
            q.setColor(getContext().getColor(R.color.accent));
            q.setStrokeWidth(8);
            Path path = new Path();
            path.moveTo(px(0), py(0));
            path.cubicTo(px(v[0]), py(v[1]), px(v[2]), py(v[3]), px(1), py(1));
            c.drawPath(path, q);
            q.setStyle(Paint.Style.FILL);
            q.setShadowLayer(8, 0, 3, 0x66000000);
            q.setColor(0xFFFFFFFF);
            c.drawCircle(px(v[0]), py(v[1]), 24, q);
            c.drawCircle(px(v[2]), py(v[3]), 24, q);
            q.clearShadowLayer();
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            getParent().requestDisallowInterceptTouchEvent(true);
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN)
                drag = Math.hypot(e.getX() - px(v[0]), e.getY() - py(v[1]))
                        < Math.hypot(e.getX() - px(v[2]), e.getY() - py(v[3])) ? 0 : 2;
            float[] n = v.clone();
            n[drag] = Math.max(0, Math.min(1, (e.getX() - 30) / (getWidth() - 60)));
            n[drag + 1] = Math.max(-.2f, Math.min(2, (getHeight() - e.getY()) / getHeight() * 2.2f - .2f));
            set(n);
            return true;
        }
    }

    static void build(final Activity a, LinearLayout box) {
        slider(box, Notes.tr("长按时间", "Hold time"), "ms", 500, 3000, 3000, 100, " ms");
        slider(box, Notes.tr("震动强度", "Strength"), "power", 20, 100, 100, 10, "%");
        choice(box, Notes.tr("蓄力震动", "While holding"), "charge", new String[]{Notes.tr("渐强滋滋", "Rising buzz"),
                Notes.tr("心跳加速", "Heartbeat"), Notes.tr("均匀细振", "Steady"), Notes.tr("关闭", "Off")});
        choice(box, Notes.tr("弹出震动", "On release"), "end", new String[]{Notes.tr("哒哒", "Double"),
                Notes.tr("一记重击", "Single"), Notes.tr("哒哒哒", "Triple"), Notes.tr("自己录制", "Custom"), Notes.tr("关闭", "Off")});
        rhythm(box);
        label(box, Notes.tr("弹回 / 菜单动画曲线（拖动圆点）", "Bounce and menu curve (drag the dots)"));
        final Curve curve = new Curve(a);
        Glass.apply(curve, 20, tint(a, R.color.card, 0x44));
        box.addView(curve, -1, px(a, 190));
        LinearLayout row = new LinearLayout(a);
        String[] names = {Notes.tr("弹性", "Springy"), Notes.tr("超弹", "Bouncy"), Notes.tr("平滑", "Smooth"), Notes.tr("线性", "Linear")};
        final float[][] presets = {{.34f, 1.56f, .64f, 1}, {.2f, 2f, .4f, 1}, {.4f, 0, .2f, 1}, {0, 0, 1, 1}};
        for (int i = 0; i < 4; i++) {
            final float[] value = presets[i];
            TextView b = chip(a, names[i]);
            style(b, false);
            b.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { tick(a); curve.set(value); } });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            lp.setMargins(px(a, 3), px(a, 10), px(a, 3), px(a, 3));
            row.addView(b, lp);
        }
        box.addView(row);
        label(box, Notes.tr("试一试", "Try it"));
        TextView test = chip(a, Notes.tr("按住这里体验手感", "Hold here to feel it"));
        test.setPadding(0, px(a, 36), 0, px(a, 36));
        style(test, false);
        test.setOnTouchListener(new Hold() {
            void tap() { }
            void held(int x, int y) { }
        });
        box.addView(test);
    }
}
