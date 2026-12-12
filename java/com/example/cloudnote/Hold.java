package com.example.cloudnote;
import android.os.*;
import android.view.*;
import android.view.animation.*;

// 长按 3 秒：卡片慢慢按下 + 渐强震动，到时间弹回并哒哒两下
abstract class Hold implements View.OnTouchListener, Runnable {
    View card;
    float x, y, downX, downY;
    long start;
    boolean active;
    abstract void tap();
    abstract void held(int x, int y);

    public boolean onTouch(View v, MotionEvent e) {
        Glass.touch.onTouch(v, e);
        card = v;
        x = e.getRawX(); y = e.getRawY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = x; downY = y; active = true;
                start = SystemClock.uptimeMillis();
                v.animate().scaleX(.92f).scaleY(.92f).setDuration(Feel.duration(v.getContext())).setInterpolator(new DecelerateInterpolator());
                Feel.charge(v.getContext());
                Glass.rise(1, Feel.duration(v.getContext()));
                v.postDelayed(this, Feel.duration(v.getContext()));
                break;
            case MotionEvent.ACTION_MOVE:
                if (active && Math.hypot(x - downX, y - downY) > ViewConfiguration.get(v.getContext()).getScaledTouchSlop())
                    stop();
                break;
            case MotionEvent.ACTION_UP:
                if (active) {
                    stop();
                    if (SystemClock.uptimeMillis() - start < Math.min(400, Feel.duration(v.getContext()) * 6 / 10)) tap();
                }
                break;
            case MotionEvent.ACTION_CANCEL:
                if (active) stop();
                break;
        }
        return true;
    }
    void stop() {
        active = false;
        card.removeCallbacks(this);
        card.getContext().getSystemService(Vibrator.class).cancel();
        bounce(200);
    }
    void bounce(int ms) {
        card.animate().scaleX(1).scaleY(1).setDuration(ms).setInterpolator(Feel.curve(card.getContext()));
    }
    public void run() {
        active = false;
        card.getParent().requestDisallowInterceptTouchEvent(true);
        Feel.finish(card.getContext());
        bounce(350);
        held((int) x, (int) y);
    }
}
