package com.example.cloudnote;
import android.animation.*;
import android.content.Context;
import android.graphics.*;
import android.view.*;

// 可点可拖的开关：按下嘀嗒，开始拖动时滋一下
public class GlassSwitch extends View {
    public interface Listener { void changed(boolean on); }
    boolean on, dragging;
    float pos, downX, from;
    Listener listener;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    GlassSwitch(Context c, boolean on) {
        super(c);
        this.on = on;
        pos = on ? 1 : 0;
        setClickable(true);
    }
    float d() { return getResources().getDisplayMetrics().density; }
    @Override protected void onMeasure(int w, int h) { setMeasuredDimension((int)(58 * d()), (int)(40 * d())); }
    @Override protected void onDraw(Canvas c) {
        float d = d(), top = 4 * d, h = 32 * d, travel = getWidth() - h;
        p.setColor((Integer) new ArgbEvaluator().evaluate(pos, 0x66888888, getContext().getColor(R.color.accent)));
        c.drawRoundRect(0, top, getWidth(), top + h, h / 2, h / 2, p);
        p.setShadowLayer(3 * d, 0, d, 0x55000000);
        p.setColor(0xFFFFFFFF);
        c.drawCircle(h / 2 + travel * pos, top + h / 2, h / 2 - 3 * d, p);
        p.clearShadowLayer();
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        Glass.touch.onTouch(this, e);
        float travel = getWidth() - 32 * d();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getRawX(); from = pos; dragging = false;
                Feel.tick(getContext());
                break;
            case MotionEvent.ACTION_MOVE:
                float dx = e.getRawX() - downX;
                if (!dragging && Math.abs(dx) > ViewConfiguration.get(getContext()).getScaledTouchSlop()) {
                    dragging = true;
                    getParent().requestDisallowInterceptTouchEvent(true);
                    Feel.buzz(getContext());
                }
                if (dragging) { pos = Math.max(0, Math.min(1, from + dx / travel)); invalidate(); }
                break;
            case MotionEvent.ACTION_UP:
                if (dragging) slide(pos > .5f); else performClick();
                break;
            case MotionEvent.ACTION_CANCEL:
                slide(on);
                break;
        }
        return true;
    }
    @Override public boolean performClick() {
        super.performClick();
        slide(!on);
        return true;
    }
    void slide(final boolean target) {
        ValueAnimator a = ValueAnimator.ofFloat(pos, target ? 1 : 0);
        a.setDuration(240);
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(ValueAnimator v) { pos = (Float) v.getAnimatedValue(); invalidate(); }
        });
        a.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator x) {
                if (target == on) return;
                on = target;
                if (listener != null) listener.changed(on);
            }
        });
        a.start();
    }
}
