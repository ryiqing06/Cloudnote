package com.example.cloudnote;
import android.app.*;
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

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if (Build.VERSION.SDK_INT >= 33)
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        LinearLayout root = column();
        int w = getResources().getDisplayMetrics().widthPixels;
        int side = Math.max(dp(20), (w - dp(600)) / 2);
        root.setPadding(side, dp(24), side, dp(16));
        root.addView(text(Notes.tr("流体云笔记", "Cloud Notes"), 30, R.color.ink, true));
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        count = text("", 14, R.color.mute, false);
        bar.addView(count, new LinearLayout.LayoutParams(0, -2, 1));
        TextView set = text(Notes.tr("实时活动开关", "Live Update settings"), 14, R.color.accent, true);
        set.setPadding(dp(8), dp(12), 0, dp(12));
        set.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { settings(); } });
        TextView bgBtn = text(Notes.tr("背景", "Background"), 14, R.color.accent, true);
        bgBtn.setPadding(dp(8), dp(12), dp(16), dp(12));
        bgBtn.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { chooseBackground(); } });
        bar.addView(bgBtn);
        bar.addView(set);
        root.addView(bar);
        list = column();
        ScrollView s = new ScrollView(this);
        s.setVerticalScrollBarEnabled(false);
        s.addView(list);
        root.addView(s, new LinearLayout.LayoutParams(-1, 0, 1));
        pill(root, Notes.tr("＋ 新建笔记", "+ New note"), R.color.accent, R.color.card,
                new View.OnClickListener() { public void onClick(View v) { edit(newId(), ""); } });
        FrameLayout stage = new FrameLayout(this);
        Glass.wallpaper(this, stage);
        stage.setBackground(Glass.backdrop());
        FrameLayout safe = new FrameLayout(this);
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
        list.removeAllViews();
        int up = 0;
        for (String k : new TreeSet<>(Notes.prefs(this).getAll().keySet()).descendingSet()) {
            final int id = Integer.parseInt(k);
            JSONObject o = Notes.get(this, id);
            boolean on = o.optBoolean("p");
            if (on) up++;
            LinearLayout card = column();
            card.setPadding(dp(18), dp(16), dp(14), dp(12));
            Glass.apply(card, 24, tint(R.color.card));
            card.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { edit(id, ""); } });
            card.addView(text(o.optString("t"), 18, R.color.ink, true));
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
            Switch s = new Switch(this);
            s.setChecked(on);
            s.setContentDescription(Notes.tr("上岛", "Pin"));
            s.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                public void onCheckedChanged(CompoundButton v, boolean checked) {
                    Notes.pin(MainActivity.this, id, checked);
                    if (checked) check();
                    refresh();
                }
            });
            Glass.light(s);
            row.addView(s);
            card.addView(row, gap(8));
            list.addView(card, gap(12));
        }
        count.setText(up + Notes.tr(" 条在岛上", " pinned"));
        if (list.getChildCount() == 0) {
            TextView empty = text(Notes.tr("还没有笔记\n新建一条，把它放上流体云", "No notes yet\nCreate one and pin it"), 16, R.color.mute, false);
            empty.setGravity(Gravity.CENTER);
            list.addView(empty, gap(120));
        }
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
