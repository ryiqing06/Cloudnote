package com.example.cloudnote;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.*;
import java.util.*;

// 凝光玻璃：模糊背景 + 半透明染色 + 边缘高光 + 全局共享的触摸光源
public class Glass extends Drawable {
    static float lx, ly, power;
    static Bitmap sharp, blur;
    static View stage;
    static boolean night;
    static ValueAnimator fade;
    static final Set<View> views = Collections.newSetFromMap(new WeakHashMap<View, Boolean>());

    final View host;
    final float radius;
    final int tint;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);

    Glass(View host, float radius, int tint) {
        this.host = host; this.radius = radius; this.tint = tint;
        views.add(host);
    }
    static void apply(View v, int radiusDp, int tint) {
        float d = v.getResources().getDisplayMetrics().density;
        v.setBackground(new Glass(v, radiusDp * d, tint));
        light(v);
    }
    // 触摸只移动光源，不拦截点击
    static void light(View v) {
        v.setOnTouchListener(touch);
    }
    static final View.OnTouchListener touch = new View.OnTouchListener() {
            public boolean onTouch(View x, MotionEvent e) {
                int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) rise(0, 700);
                else {
                    lx = e.getRawX(); ly = e.getRawY();
                    if (a == MotionEvent.ACTION_DOWN) rise(1, 450); else redraw();
                }
                return false;
            }
    };
    // 光从当前亮度缓缓过渡到目标亮度
    static void rise(float to, long ms) {
        if (fade != null) fade.cancel();
        fade = ValueAnimator.ofFloat(power, to);
        fade.setDuration(ms);
        fade.setInterpolator(null);
        fade.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(ValueAnimator an) { power = (Float) an.getAnimatedValue(); redraw(); }
        });
        fade.start();
    }
    static void redraw() { for (View v : views) v.invalidate(); }

    static void wallpaper(Activity a, View root) {
        stage = root;
        night = (a.getResources().getConfiguration().uiMode & 48) == 32;
        int sw = a.getResources().getDisplayMetrics().widthPixels;
        int sh = a.getResources().getDisplayMetrics().heightPixels;
        sharp = Bitmap.createBitmap(sw / 2, sh / 2, Bitmap.Config.ARGB_8888);
        paint(a, new Canvas(sharp), sw / 2, sh / 2);
        int w = sw / 8, h = sh / 8;
        int[] px = new int[w * h], tmp = new int[w * h];
        Bitmap.createScaledBitmap(sharp, w, h, true).getPixels(px, 0, w, 0, 0, w, h);
        for (int n = 0; n < 3; n++) { box(px, tmp, w, h, 1, w); box(tmp, px, h, w, w, 1); }
        blur = Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888);
    }
    static void paint(Activity a, Canvas c, int w, int h) {
        int style = a.getSharedPreferences("ui", 0).getInt("bg", 0);
        c.drawColor(a.getColor(R.color.bg));
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        if (style == 3) return;
        if (style == 4) {
            Bitmap photo = load(a, Math.max(w, h));
            if (photo != null) {
                float k = Math.max((float) w / photo.getWidth(), (float) h / photo.getHeight());
                float pw = photo.getWidth() * k, ph = photo.getHeight() * k;
                c.drawBitmap(photo, null, new RectF((w - pw) / 2, (h - ph) / 2, (w + pw) / 2, (h + ph) / 2), q);
                c.drawColor(a.getColor(R.color.bg) & 0xFFFFFF | 0x66000000); // 蒙层保证文字清楚
                return;
            }
        }
        int[][] light = {{0x8FB4FF, 0xD3B3FF, 0x93E6DD, 0xFFC7D9}, {0xFFB38A, 0xFF9DB5, 0xFFD98A, 0xC9A7FF},
                {0x8ED9A8, 0xB8E08A, 0x7FD3D0, 0xE6E39A}};
        int[][] dark = {{0x2747A8, 0x5B2E91, 0x0F6B70, 0x1E3A8A}, {0x8A3B1E, 0x8A2449, 0x7A5410, 0x47247A},
                {0x14603A, 0x42611B, 0x0F5C5A, 0x5C5714}};
        int[] colors = (night ? dark : light)[style < 3 ? style : 0];
        float[][] dots = {{.9f, .08f}, {.0f, .4f}, {1f, .65f}, {.15f, .95f}};
        for (int i = 0; i < 4; i++) {
            float x = dots[i][0] * w, y = dots[i][1] * h, r = w * .8f;
            q.setShader(new RadialGradient(x, y, r, new int[]{0xF0000000 | colors[i], 0x80000000 | colors[i], colors[i]},
                    new float[]{0, .5f, 1}, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, r, q);
        }
    }
    static Bitmap load(Activity a, final int max) {
        java.io.File f = a.getFileStreamPath("wallpaper");
        try {
            if (Build.VERSION.SDK_INT >= 28)
                return ImageDecoder.decodeBitmap(ImageDecoder.createSource(f), new ImageDecoder.OnHeaderDecodedListener() {
                    public void onHeaderDecoded(ImageDecoder dec, ImageDecoder.ImageInfo info, ImageDecoder.Source src) {
                        dec.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                        int big = Math.max(info.getSize().getWidth(), info.getSize().getHeight());
                        dec.setTargetSampleSize(Math.max(1, big / max));
                    }
                });
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = 4;
            return BitmapFactory.decodeFile(f.getPath(), o);
        } catch (Exception e) { return null; }
    }
    // 三次盒式模糊近似高斯模糊
    static void box(int[] in, int[] out, int len, int lines, int step, int stride) {
        int r = 7;
        for (int y = 0; y < lines; y++)
            for (int x = 0; x < len; x++) {
                int red = 0, g = 0, b = 0;
                for (int k = -r; k <= r; k++) {
                    int v = in[y * stride + Math.max(0, Math.min(len - 1, x + k)) * step];
                    red += v >> 16 & 255; g += v >> 8 & 255; b += v & 255;
                }
                int n = 2 * r + 1;
                out[y * stride + x * step] = 0xFF000000 | red / n << 16 | g / n << 8 | b / n;
            }
    }
    // 页面底图：mix 从 0 到 1，由清晰过渡到高斯模糊
    static class Backdrop extends Drawable {
        float mix;
        final Paint q = new Paint(Paint.FILTER_BITMAP_FLAG);
        public void draw(Canvas c) {
            q.setAlpha(255);
            c.drawBitmap(sharp, null, getBounds(), q);
            if (mix > 0) { q.setAlpha((int)(mix * 255)); c.drawBitmap(blur, null, getBounds(), q); }
        }
        public void setAlpha(int a) { }
        public void setColorFilter(ColorFilter f) { }
        public int getOpacity() { return PixelFormat.OPAQUE; }
    }
    static Backdrop backdrop() { return new Backdrop(); }

    @Override public void draw(Canvas c) {
        RectF r = new RectF(getBounds());
        int[] at = new int[2];
        host.getLocationOnScreen(at);
        Path path = new Path();
        path.addRoundRect(r, radius, radius, Path.Direction.CW);
        c.save();
        c.clipPath(path);
        p.setStyle(Paint.Style.FILL);
        p.setShader(null);
        p.setColor(0xFF000000);
        if (stage != null && host.getRootView() == stage.getRootView()) {
            int[] o = new int[2];
            stage.getLocationOnScreen(o);
            c.drawBitmap(blur, null, new RectF(o[0] - at[0], o[1] - at[1],
                    o[0] - at[0] + stage.getWidth(), o[1] - at[1] + stage.getHeight()), p);
        }
        p.setColor(tint);
        c.drawRect(r, p);
        // 顶部到中部的玻璃反光
        p.setColor(0xFFFFFFFF);
        p.setShader(new LinearGradient(0, 0, 0, r.height() * .6f, night ? 0x18FFFFFF : 0x50FFFFFF, 0, Shader.TileMode.CLAMP));
        c.drawRect(r, p);
        float d = host.getResources().getDisplayMetrics().density;
        float x = lx - at[0], y = ly - at[1], reach = 220 * d;
        int glow = night ? 0x8AB8FF : 0x5C9DFF;
        if (power > 0) {
            p.setShader(new RadialGradient(x, y, reach, (int)(power * 120) << 24 | glow, glow, Shader.TileMode.CLAMP));
            c.drawRect(r, p);
        }
        c.restore();
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.2f * d);
        p.setShader(new LinearGradient(0, 0, r.width(), r.height(),
                new int[]{night ? 0x66FFFFFF : 0xEEFFFFFF, 0x18FFFFFF, night ? 0x33FFFFFF : 0x99FFFFFF}, null, Shader.TileMode.CLAMP));
        r.inset(d * .6f, d * .6f);
        c.drawRoundRect(r, radius, radius, p);
        if (power > 0) {
            p.setStrokeWidth(2 * d);
            p.setShader(new RadialGradient(x, y, reach, (int)(power * 255) << 24 | 0xFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
            c.drawRoundRect(r, radius, radius, p);
        }
    }
    @Override public void getOutline(Outline o) { o.setRoundRect(getBounds(), radius); }
    @Override public void setAlpha(int a) { }
    @Override public void setColorFilter(ColorFilter f) { }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
