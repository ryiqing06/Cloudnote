package com.example.cloudnote;
import android.animation.*;
import android.app.*;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.view.animation.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.*;
import android.os.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import org.json.JSONObject;

public class MainActivity extends Activity {
    LinearLayout list;
    TextView count;
    LinearLayout archList;
    Glass.Backdrop pageBg;
    FrameLayout stage, safe, page;
    int originX, originY;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if (Build.VERSION.SDK_INT >= 33)
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        LinearLayout root = column();
        int w = getResources().getDisplayMetrics().widthPixels;
        int side = Math.max(dp(20), (w - dp(600)) / 2);
        root.setPadding(side, dp(24), side, dp(16));
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(text(Notes.tr("流体云笔记", "Cloud Notes"), 30, R.color.ink, true), new LinearLayout.LayoutParams(0, -2, 1));
        ImageView gear = new ImageView(this);
        gear.setImageResource(R.drawable.gear);
        gear.setColorFilter(getColor(R.color.ink));
        gear.setPadding(dp(11), dp(11), dp(11), dp(11));
        gear.setContentDescription(Notes.tr("设置", "Settings"));
        press(gear, 24, new View.OnClickListener() { public void onClick(View v) { openSettings(v); } });
        head.addView(gear, dp(48), dp(48));
        root.addView(head);
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        count = text("", 14, R.color.mute, false);
        bar.addView(count, new LinearLayout.LayoutParams(0, -2, 1));
        TextView box = text(Notes.tr("归档箱", "Archive"), 14, R.color.ink, true);
        Drawable icon = getDrawable(R.drawable.box).mutate();
        icon.setTint(getColor(R.color.ink));
        icon.setBounds(0, 0, dp(18), dp(18));
        box.setCompoundDrawables(icon, null, null, null);
        box.setCompoundDrawablePadding(dp(6));
        box.setPadding(dp(14), dp(9), dp(16), dp(9));
        press(box, 24, new View.OnClickListener() { public void onClick(View v) { openArchive(v); } });
        bar.addView(box);
        root.addView(bar, gap(8));
        list = column();
        ScrollView s = new ScrollView(this);
        s.setVerticalScrollBarEnabled(false);
        s.addView(list);
        root.addView(s, new LinearLayout.LayoutParams(-1, 0, 1));
        pill(root, Notes.tr("＋ 新建笔记", "+ New note"), R.color.accent, R.color.card,
                new View.OnClickListener() { public void onClick(View v) { edit(newId(), ""); } });
        stage = new FrameLayout(this);
        Glass.wallpaper(this, stage);
        stage.setBackground(Glass.backdrop());
        safe = new FrameLayout(this);
        safe.setFitsSystemWindows(true);
        safe.addView(root);
        stage.addView(safe);
        View decor = getWindow().getDecorView();
        decor.setSystemUiVisibility(decor.getSystemUiVisibility() | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        getWindow().setStatusBarColor(0);
        getWindow().setNavigationBarColor(0);
        s.getViewTreeObserver().addOnScrollChangedListener(new ViewTreeObserver.OnScrollChangedListener() {
            public void onScrollChanged() { Glass.redraw(); }
        });
        setContentView(stage);
        if (state == null) handle(getIntent());
    }
    @Override protected void onResume() { super.onResume(); refresh(); }

    int dp(int v) { return (int)(v * getResources().getDisplayMetrics().density); }
    GradientDrawable shape(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }
    TextView text(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(getColor(color));
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }
    LinearLayout.LayoutParams gap(int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(top);
        return p;
    }
    int tint(int res) {
        int alpha = res == R.color.accent ? 0xCC : res == R.color.soft ? 0x99 : 0x66;
        return getColor(res) & 0xFFFFFF | alpha << 24;
    }
    TextView pill(LinearLayout p, String s, int bg, int fg, View.OnClickListener l) {
        TextView b = text(s, 16, fg, true);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(16), dp(15), dp(16), dp(15));
        Glass.apply(b, 28, tint(bg));
        b.setOnClickListener(l);
        p.addView(b, gap(10));
        return b;
    }

    // 点通知打开笔记；从别的应用分享文字则新建
    void handle(Intent i) {
        if (Intent.ACTION_SEND.equals(i.getAction())) {
            CharSequence t = i.getCharSequenceExtra(Intent.EXTRA_TEXT);
            if (t != null) edit(newId(), t.toString());
        } else if (i.hasExtra("id")) edit(i.getIntExtra("id", 0), "");
    }
    int newId() { return (int)(System.currentTimeMillis() / 1000); }

    LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(1);
        return l;
    }
    EditText field(LinearLayout p, String hint, String value) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setText(value);
        e.setTextColor(getColor(R.color.ink));
        e.setHintTextColor(getColor(R.color.mute));
        Glass.apply(e, 18, tint(R.color.card));
        e.setPadding(dp(16), dp(14), dp(16), dp(14));
        p.addView(e, gap(10));
        return e;
    }
    void edit(final int id, String shared) {
        JSONObject o = Notes.get(this, id);
        final Dialog dlg = new Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = column();
        box.setPadding(dp(20), dp(12), dp(20), dp(20));
        final EditText t = field(box, Notes.tr("标题", "Title"), o.optString("t"));
        final EditText b = field(box, Notes.tr("内容（取件码、待办、车牌…）", "Content (pickup code, to-do, plate number…)"), o.optString("b", shared));
        b.setMinLines(3);
        b.setGravity(Gravity.TOP);
        final EditText c = field(box, Notes.tr("胶囊短文字（最多 7 字）", "Chip text (max 7 characters)"), o.optString("c"));
        c.setFilters(new InputFilter[]{new InputFilter.LengthFilter(7)});
        final long[] when = {o.optLong("r")};
        final TextView set = pill(box, "", R.color.soft, R.color.accent, null);
        label(set, when[0]);
        set.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { pickTime(set, when); } });
        set.setOnLongClickListener(new View.OnLongClickListener() {
            public boolean onLongClick(View v) { when[0] = 0; label(set, 0); return true; }
        });
        box.addView(text(Notes.tr("长按可清除提醒", "Long-press to clear the reminder"), 12, R.color.mute, false), gap(4));
        class Save implements View.OnClickListener {
            final boolean up;
            Save(boolean up) { this.up = up; }
            public void onClick(View v) {
                String title = t.getText().toString().trim();
                String body = b.getText().toString().trim();
                if (!title.isEmpty() || !body.isEmpty()) {
                    if (title.isEmpty()) title = Notes.tr("笔记", "Note");
                    String chip = c.getText().toString().trim();
                    if (chip.isEmpty()) chip = title.substring(0, Math.min(7, title.length()));
                    Notes.put(MainActivity.this, id, title, body, chip, up);
                    boolean future = when[0] > System.currentTimeMillis();
                    Notes.remindAt(MainActivity.this, id, future ? when[0] : 0);
                    if (up || future) check();
                }
                dlg.dismiss();
                refresh();
            }
        }
        pill(box, Notes.tr("保存并上岛", "Save & pin"), R.color.accent, R.color.card, new Save(true));
        pill(box, Notes.tr("仅保存", "Save only"), R.color.soft, R.color.accent, new Save(false));
        TextView del = text(Notes.tr("删除", "Delete"), 14, R.color.mute, true);
        del.setGravity(Gravity.CENTER);
        del.setPadding(0, dp(12), 0, 0);
        del.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { Notes.delete(MainActivity.this, id); dlg.dismiss(); refresh(); }
        });
        box.addView(del);
        ScrollView sv = new ScrollView(this);
        sv.addView(box);
        dlg.setContentView(sv);
        Window win = dlg.getWindow();
        boolean frost = Build.VERSION.SDK_INT >= 31 && getWindowManager().isCrossWindowBlurEnabled();
        win.setBackgroundDrawable(shape(getColor(R.color.card) & 0xFFFFFF | (frost ? 0xB8 : 0xF5) << 24, 32));
        if (frost) win.setBackgroundBlurRadius(dp(36));
        win.setGravity(Gravity.BOTTOM);
        dlg.show();
        win.setLayout(Math.min(getResources().getDisplayMetrics().widthPixels - dp(16), dp(560)), -2);
    }
    void label(TextView b, long when) {
        b.setText(when > 0 ? "⏰ " + Notes.time(when) : Notes.tr("⏰ 设置提醒时间", "⏰ Set reminder"));
    }
    void pickTime(final TextView b, final long[] when) {
        final Calendar c = Calendar.getInstance();
        if (when[0] > 0) c.setTimeInMillis(when[0]);
        new DatePickerDialog(this, new DatePickerDialog.OnDateSetListener() {
            public void onDateSet(DatePicker p, final int y, final int mo, final int d) {
                new TimePickerDialog(MainActivity.this, new TimePickerDialog.OnTimeSetListener() {
                    public void onTimeSet(TimePicker tp, int h, int mi) {
                        c.set(y, mo, d, h, mi, 0);
                        c.set(Calendar.MILLISECOND, 0);
                        if (c.getTimeInMillis() <= System.currentTimeMillis()) {
                            Toast.makeText(MainActivity.this, Notes.tr("请选择将来的时间", "Pick a future time"), 1).show();
                            return;
                        }
                        when[0] = c.getTimeInMillis();
                        label(b, when[0]);
                    }
                }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), true).show();
            }
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
    }
    void check() {
        if (!getSystemService(NotificationManager.class).areNotificationsEnabled())
            Toast.makeText(this, Notes.tr("请先允许通知，否则无法上岛", "Allow notifications first to pin notes"), 1).show();
    }
    void refresh() {
        fill(list, false);
        if (archList != null) fill(archList, true);
    }
    void fill(LinearLayout list, boolean archived) {
        list.removeAllViews();
        int up = 0;
        List<String> keys = new ArrayList<>(Notes.prefs(this).getAll().keySet());
        Collections.sort(keys, new Comparator<String>() {
            public int compare(String x, String y) {
                boolean a = Notes.get(MainActivity.this, Integer.parseInt(x)).optBoolean("top");
                boolean b = Notes.get(MainActivity.this, Integer.parseInt(y)).optBoolean("top");
                return a != b ? (a ? -1 : 1) : y.compareTo(x);
            }
        });
        for (String k : keys) {
            final int id = Integer.parseInt(k);
            JSONObject o = Notes.get(this, id);
            boolean on = o.optBoolean("p");
            if (on) up++;
            if (o.optBoolean("a") != archived) continue;
            LinearLayout card = column();
            card.setPadding(dp(18), dp(16), dp(14), dp(12));
            Glass.apply(card, 24, tint(R.color.card));
            card.setOnTouchListener(new Hold() {
                void tap() { edit(id, ""); }
                void held(int x, int y) { menu(id, x, y); }
            });
            card.addView(text((o.optBoolean("top") ? "📌 " : "") + o.optString("t"), 18, R.color.ink, true));
            if (!o.optString("b").isEmpty()) {
                TextView body = text(o.optString("b"), 15, R.color.mute, false);
                body.setMaxLines(3);
                body.setEllipsize(TextUtils.TruncateAt.END);
                card.addView(body, gap(4));
            }
            if (o.optLong("r") > 0) card.addView(text("⏰ " + Notes.time(o.optLong("r")), 13, R.color.accent, true), gap(8));
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            TextView chip = text("●  " + o.optString("c"), 13, R.color.ink, true);
            chip.setTextColor(0xFFFFFFFF);
            GradientDrawable black = shape(0xFF000000, 20);
            black.setStroke(1, 0x44888888);
            chip.setBackground(black);
            chip.setPadding(dp(14), dp(6), dp(16), dp(6));
            chip.setVisibility(on ? View.VISIBLE : View.INVISIBLE);
            row.addView(chip);
            row.addView(new Space(this), new LinearLayout.LayoutParams(0, 1, 1));
            GlassSwitch s = new GlassSwitch(this, on);
            s.setContentDescription(Notes.tr("上岛", "Pin"));
            s.listener = new GlassSwitch.Listener() {
                public void changed(boolean checked) {
                    Notes.pin(MainActivity.this, id, checked);
                    if (checked) check();
                    refresh();
                }
            };
            row.addView(s);
            card.addView(row, gap(8));
            list.addView(card, gap(12));
        }
        count.setText(up + Notes.tr(" 条在岛上", " pinned"));
        if (list.getChildCount() == 0) {
            TextView empty = text(archived ? Notes.tr("归档箱是空的", "Nothing archived") : Notes.tr("还没有笔记\n新建一条，把它放上流体云", "No notes yet\nCreate one and pin it"), 16, R.color.mute, false);
            empty.setGravity(Gravity.CENTER);
            list.addView(empty, gap(120));
        }
    }
    // 长按菜单：从手指处长出来，关闭时缩回手指处
    FrameLayout menuLayer;
    void menu(final int id, int x, int y) {
        if (menuLayer != null) return;
        final JSONObject o = Notes.get(this, id);
        final boolean top = o.optBoolean("top"), arch = o.optBoolean("a");
        final LinearLayout box = column();
        box.setPadding(dp(8), dp(8), dp(8), dp(8));
        box.setClickable(true);
        Glass.apply(box, 22, getColor(R.color.card) & 0xFFFFFF | 0xDD000000);
        String[] names = {arch ? Notes.tr("取消归档", "Unarchive") : Notes.tr("归档", "Archive"),
                top ? Notes.tr("取消置顶", "Remove from top") : Notes.tr("置顶", "Move to top"), Notes.tr("删除", "Delete")};
        for (int i = 0; i < 3; i++) {
            final int which = i;
            TextView item = text(names[i], 16, R.color.ink, true);
            if (i == 2) item.setTextColor(0xFFE5484D);
            item.setPadding(dp(16), dp(13), dp(16), dp(13));
            item.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    Feel.tick(MainActivity.this);
                    closeMenu(new Runnable() { public void run() {
                        if (which == 0) {
                            if (!arch) { Notes.pin(MainActivity.this, id, false); Notes.remindAt(MainActivity.this, id, 0); }
                            Notes.flag(MainActivity.this, id, "a", !arch);
                        } else if (which == 1) Notes.flag(MainActivity.this, id, "top", !top);
                        else {
                            new AlertDialog.Builder(MainActivity.this).setMessage(Notes.tr("删除这条笔记？", "Delete this note?"))
                                .setPositiveButton(Notes.tr("删除", "Delete"), new DialogInterface.OnClickListener() {
                                    public void onClick(DialogInterface d, int w) { Notes.delete(MainActivity.this, id); refresh(); }
                                }).setNegativeButton(Notes.tr("取消", "Cancel"), null).show();
                        }
                        refresh();
                    } });
                }
            });
            box.addView(item);
        }
        menuLayer = new FrameLayout(this);
        menuLayer.setClickable(true);
        menuLayer.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { closeMenu(null); } });
        int[] o2 = new int[2];
        stage.getLocationOnScreen(o2);
        int w = dp(176), h = dp(184);
        int left = Math.max(dp(8), Math.min(x - o2[0], stage.getWidth() - w - dp(8)));
        int topPos = y - o2[1] + h > stage.getHeight() ? y - o2[1] - h : y - o2[1];
        topPos = Math.max(dp(8), topPos);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(w, -2);
        lp.leftMargin = left;
        lp.topMargin = topPos;
        menuLayer.addView(box, lp);
        stage.addView(menuLayer);
        box.setPivotX(x - o2[0] - left);
        box.setPivotY(y - o2[1] - topPos);
        box.setScaleX(.2f);
        box.setScaleY(.2f);
        box.setAlpha(0);
        box.animate().scaleX(1).scaleY(1).alpha(1).setDuration(320).setInterpolator(Feel.curve(this));
    }
    void closeMenu(final Runnable after) {
        final FrameLayout l = menuLayer;
        if (l == null) return;
        menuLayer = null;
        l.getChildAt(0).animate().scaleX(.2f).scaleY(.2f).alpha(0).setDuration(240)
            .setInterpolator(new AccelerateInterpolator(1.4f)).withEndAction(new Runnable() {
                public void run() { stage.removeView(l); if (after != null) after.run(); }
            });
    }

    // iOS 式展开卡片：按下弹下去，松手弹开成面板，其余内容高斯模糊
    interface Filler { void fill(LinearLayout box); }
    FrameLayout focus;
    Runnable collapse;
    void card(LinearLayout body, final String name, final Filler f) {
        final TextView t = text(name + "   ›", 17, R.color.ink, true);
        t.setPadding(dp(20), dp(20), dp(20), dp(20));
        press(t, 22, new View.OnClickListener() { public void onClick(View v) { expand(t, name, f); } });
        body.addView(t, gap(12));
    }
    void blur(float r) {
        if (Build.VERSION.SDK_INT >= 31 && page != null)
            page.getChildAt(0).setRenderEffect(r < .5f ? null : RenderEffect.createBlurEffect(r, r, Shader.TileMode.CLAMP));
    }
    void expand(final View card, String name, Filler f) {
        if (focus != null || page == null) return;
        int[] a = new int[2], b = new int[2];
        card.getLocationOnScreen(a);
        page.getLocationOnScreen(b);
        final int top0 = a[1] - b[1], left = a[0] - b[0], w = card.getWidth(), h0 = card.getHeight();
        final int pageH = page.getHeight();
        final FrameLayout fl = new FrameLayout(this);
        final View scrim = new View(this);
        scrim.setBackgroundColor(0x55000000);
        scrim.setAlpha(0);
        scrim.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { if (collapse != null) collapse.run(); } });
        fl.addView(scrim, -1, -1);
        final FrameLayout panel = new FrameLayout(this);
        panel.setClickable(true);
        Glass.apply(panel, 26, getColor(R.color.card) & 0xFFFFFF | 0x99000000);
        LinearLayout col = column();
        col.setPadding(dp(20), dp(16), dp(20), dp(20));
        col.addView(text(name, 20, R.color.ink, true));
        f.fill(col);
        final ScrollView sv = new ScrollView(this);
        sv.addView(col);
        sv.getViewTreeObserver().addOnScrollChangedListener(new ViewTreeObserver.OnScrollChangedListener() {
            public void onScrollChanged() { Glass.redraw(); }
        });
        panel.addView(sv);
        col.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED);
        final int th = Math.min(col.getMeasuredHeight(), pageH - dp(130));
        final int tTop = Math.max(safe.getPaddingTop() + dp(12), Math.min(top0, pageH - th - dp(24)));
        final FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(w, h0);
        lp.leftMargin = left;
        lp.topMargin = top0;
        fl.addView(panel, lp);
        page.addView(fl);
        focus = fl;
        card.setVisibility(View.INVISIBLE);
        sv.setAlpha(0);
        final ValueAnimator.AnimatorUpdateListener upd = new ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(ValueAnimator an) {
                float t = (Float) an.getAnimatedValue();
                float c = Math.max(0, Math.min(1, t));
                lp.height = (int)(h0 + (th - h0) * t);
                lp.topMargin = (int)(top0 + (tTop - top0) * t);
                panel.setLayoutParams(lp);
                sv.setAlpha(Math.max(0, Math.min(1, (c - .25f) * 2)));
                scrim.setAlpha(c);
                blur(28 * c);
                if (pageBg != null) { pageBg.mix = c; pageBg.invalidateSelf(); }
            }
        };
        ValueAnimator open = ValueAnimator.ofFloat(0, 1);
        open.setDuration(520);
        open.setInterpolator(Feel.curve(this));
        open.addUpdateListener(upd);
        open.start();
        collapse = new Runnable() { public void run() {
            collapse = null;
            ValueAnimator close = ValueAnimator.ofFloat(1, 0);
            close.setDuration(380);
            close.setInterpolator(new DecelerateInterpolator());
            close.addUpdateListener(upd);
            close.addListener(new AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(Animator x) {
                    if (page != null) page.removeView(fl);
                    focus = null;
                    blur(0);
                    card.setVisibility(View.VISIBLE);
                    card.setScaleX(.95f);
                    card.setScaleY(.95f);
                    card.animate().scaleX(1).scaleY(1).setDuration(300).setInterpolator(Feel.curve(MainActivity.this));
                }
            });
            close.start();
        } };
    }
    // 药丸 / 图标按钮：玻璃底、嘀嗒、按下缩小再弹回
    void press(final View v, int radius, View.OnClickListener l) {
        Glass.apply(v, radius, tint(R.color.card));
        v.setOnClickListener(l);
        v.setOnTouchListener(new View.OnTouchListener() {
            public boolean onTouch(View x, MotionEvent e) {
                Glass.touch.onTouch(x, e);
                int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) {
                    Feel.tick(MainActivity.this);
                    x.animate().scaleX(.9f).scaleY(.9f).setDuration(120).setInterpolator(null);
                } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL)
                    x.animate().scaleX(1).scaleY(1).setDuration(300).setInterpolator(Feel.curve(MainActivity.this));
                return false;
            }
        });
    }
    // 从按钮位置圆形展开成全屏页面
    LinearLayout openPage(View from, String title) {
        if (page != null) return null;
        int[] at = new int[2];
        from.getLocationInWindow(at);
        originX = at[0] + from.getWidth() / 2;
        originY = at[1] + from.getHeight() / 2;
        page = new FrameLayout(this);
        pageBg = Glass.backdrop();
        page.setBackground(pageBg);
        page.setClickable(true);
        LinearLayout col = column();
        int side = Math.max(dp(20), (stage.getWidth() - dp(600)) / 2);
        col.setPadding(side, safe.getPaddingTop() + dp(16), side, safe.getPaddingBottom() + dp(12));
        TextView back = text("←  " + title, 24, R.color.ink, true);
        back.setPadding(dp(16), dp(10), dp(20), dp(10));
        press(back, 28, new View.OnClickListener() { public void onClick(View v) { closePage(); } });
        col.addView(back, -2, -2);
        LinearLayout body = column();
        ScrollView s = new ScrollView(this);
        s.addView(body);
        s.getViewTreeObserver().addOnScrollChangedListener(new ViewTreeObserver.OnScrollChangedListener() {
            public void onScrollChanged() { Glass.redraw(); }
        });
        col.addView(s, new LinearLayout.LayoutParams(-1, 0, 1));
        page.addView(col);
        stage.addView(page);
        page.setVisibility(View.INVISIBLE);
        page.post(new Runnable() { public void run() {
            if (page == null) return;
            page.setVisibility(View.VISIBLE);
            ViewAnimationUtils.createCircularReveal(page, originX, originY, 0,
                    (float) Math.hypot(stage.getWidth(), stage.getHeight())).setDuration(450).start();
        } });
        return body;
    }
    void closePage() {
        final FrameLayout old = page;
        if (old == null || !old.isAttachedToWindow()) return;
        page = null;
        pageBg = null;
        archList = null;
        Animator a = ViewAnimationUtils.createCircularReveal(old, originX, originY,
                (float) Math.hypot(stage.getWidth(), stage.getHeight()), 0);
        a.setDuration(350);
        a.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator x) { stage.removeView(old); }
        });
        a.start();
    }
    @Override public void onBackPressed() {
        if (menuLayer != null) closeMenu(null);
        else if (collapse != null) collapse.run();
        else if (page != null) closePage(); else super.onBackPressed();
    }
    void openArchive(View from) {
        LinearLayout body = openPage(from, Notes.tr("归档箱", "Archive"));
        if (body == null) return;
        archList = body;
        refresh();
    }
    void openSettings(View from) {
        LinearLayout body = openPage(from, Notes.tr("设置", "Settings"));
        if (body == null) return;
        card(body, Notes.tr("自定义背景", "Background"), new Filler() { public void fill(LinearLayout box) {
            String[] names = {Notes.tr("云彩（默认）", "Clouds (default)"), Notes.tr("日落", "Sunset"), Notes.tr("森林", "Forest"),
                    Notes.tr("纯色简约", "Plain"), Notes.tr("从相册选择…", "Choose a photo…")};
            int now = getSharedPreferences("ui", 0).getInt("bg", 0);
            for (int i = 0; i < 5; i++) {
                final int which = i;
                TextView o = text((i == now ? "✓  " : "") + names[i], 16, R.color.ink, true);
                o.setPadding(dp(16), dp(14), dp(16), dp(14));
                press(o, 18, new View.OnClickListener() { public void onClick(View v) {
                    if (which == 4) startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                            .addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), 1);
                    else setBackground(which);
                } });
                box.addView(o, gap(8));
            }
        } });
        card(body, Notes.tr("手感 Haptics", "Haptics & motion"), new Filler() { public void fill(LinearLayout box) {
            Feel.build(MainActivity.this, box);
        } });
        body.addView(text(Notes.tr("通知调节", "Notifications"), 14, R.color.mute, true), gap(24));
        item(body, Notes.tr("实时活动（流体云）", "Live Updates"), new View.OnClickListener() {
            public void onClick(View v) { settings(); } });
        item(body, Notes.tr("提醒铃声与震动", "Reminder sound & vibration"), new View.OnClickListener() {
            public void onClick(View v) {
                NotificationChannel ch = new NotificationChannel("remind", Notes.tr("笔记提醒", "Reminders"), NotificationManager.IMPORTANCE_HIGH);
                ch.enableVibration(true);
                getSystemService(NotificationManager.class).createNotificationChannel(ch);
                startActivity(new Intent("android.settings.CHANNEL_NOTIFICATION_SETTINGS")
                        .putExtra("android.provider.extra.APP_PACKAGE", getPackageName())
                        .putExtra("android.provider.extra.CHANNEL_ID", "remind"));
            } });
        item(body, Notes.tr("通知总开关", "All notifications"), new View.OnClickListener() {
            public void onClick(View v) {
                startActivity(new Intent("android.settings.APP_NOTIFICATION_SETTINGS")
                        .putExtra("android.provider.extra.APP_PACKAGE", getPackageName()));
            } });
    }
    void item(LinearLayout body, String name, View.OnClickListener l) {
        TextView t = text(name + "   ›", 17, R.color.ink, true);
        t.setPadding(dp(20), dp(20), dp(20), dp(20));
        press(t, 22, l);
        body.addView(t, gap(12));
    }
    void chooseBackground() {
        String[] items = {Notes.tr("云彩（默认）", "Clouds (default)"), Notes.tr("日落", "Sunset"),
                Notes.tr("森林", "Forest"), Notes.tr("纯色简约", "Plain"), Notes.tr("从相册选择…", "Choose a photo…")};
        new AlertDialog.Builder(this).setItems(items, new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface d, int i) {
                if (i == 4) startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                        .addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), 1);
                else setBackground(i);
            }
        }).show();
    }
    void setBackground(int i) {
        getSharedPreferences("ui", 0).edit().putInt("bg", i).commit();
        recreate();
    }
    // 复制一份到应用内部，原图删掉也不影响
    @Override protected void onActivityResult(int code, int result, Intent data) {
        if (result != RESULT_OK || data == null) return;
        try (java.io.InputStream in = getContentResolver().openInputStream(data.getData());
             java.io.OutputStream out = openFileOutput("wallpaper", 0)) {
            byte[] buf = new byte[65536];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
        } catch (java.io.IOException e) {
            Toast.makeText(this, Notes.tr("图片读取失败", "Couldn’t read that image"), 1).show();
            return;
        }
        setBackground(4);
    }
    void settings() {
        Intent i = new Intent("android.settings.APP_NOTIFICATION_PROMOTION_SETTINGS")
                .putExtra("android.provider.extra.APP_PACKAGE", getPackageName());
        try { startActivity(i); }
        catch (ActivityNotFoundException e) { startActivity(i.setAction("android.settings.APP_NOTIFICATION_SETTINGS")); }
    }
}
