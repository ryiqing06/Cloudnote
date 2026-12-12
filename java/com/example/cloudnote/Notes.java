package com.example.cloudnote;
import android.app.*;
import android.content.*;
import android.os.Bundle;
import org.json.JSONObject;

public class Notes {
    // 跟随系统语言：中文显示中文，其他显示英文
    static String tr(String zh, String en) {
        return java.util.Locale.getDefault().getLanguage().equals("zh") ? zh : en;
    }
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("notes", 0); }

    static JSONObject get(Context c, int id) {
        try { return new JSONObject(prefs(c).getString("" + id, "{}")); }
        catch (Exception e) { return new JSONObject(); }
    }
    static void put(Context c, int id, String title, String body, String chip, boolean pinned) {
        try {
            JSONObject old = get(c, id);
            JSONObject o = new JSONObject().put("r", old.optLong("r"))
                    .put("a", old.optBoolean("a") && !pinned).put("top", old.optBoolean("top")).put("t", title).put("b", body).put("c", chip).put("p", pinned);
            prefs(c).edit().putString("" + id, o.toString()).commit();
        } catch (Exception e) { throw new RuntimeException(e); }
        sync(c, id);
    }
    static void pin(Context c, int id, boolean on) {
        JSONObject o = get(c, id);
        if (o.length() > 0) put(c, id, o.optString("t"), o.optString("b"), o.optString("c"), on);
    }
    static void flag(Context c, int id, String key, boolean on) {
        try { prefs(c).edit().putString("" + id, get(c, id).put(key, on).toString()).commit(); }
        catch (Exception e) { throw new RuntimeException(e); }
    }
    static void delete(Context c, int id) {
        c.getSystemService(AlarmManager.class).cancel(alarm(c, id));
        c.getSystemService(NotificationManager.class).cancel("alert", id);
        prefs(c).edit().remove("" + id).commit();
        sync(c, id);
    }
    static PendingIntent alarm(Context c, int id) {
        return PendingIntent.getBroadcast(c, id, new Intent(c, Receiver.class).setAction("remind").putExtra("id", id),
                PendingIntent.FLAG_IMMUTABLE);
    }
    static PendingIntent open(Context c, int id) {
        return PendingIntent.getActivity(c, id, new Intent(c, MainActivity.class).putExtra("id", id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK), PendingIntent.FLAG_IMMUTABLE);
    }
    static String time(long when) {
        return new java.text.SimpleDateFormat("MM-dd HH:mm").format(new java.util.Date(when));
    }
    // when = 0 表示取消提醒
    static void remindAt(Context c, int id, long when) {
        JSONObject o = get(c, id);
        if (o.length() == 0) return;
        try { o.put("r", when); } catch (Exception e) { return; }
        prefs(c).edit().putString("" + id, o.toString()).commit();
        schedule(c, id);
        sync(c, id);
    }
    static void schedule(Context c, int id) {
        AlarmManager m = c.getSystemService(AlarmManager.class);
        m.cancel(alarm(c, id));
        long when = get(c, id).optLong("r");
        if (when == 0) return;
        try {
            m.setAlarmClock(new AlarmManager.AlarmClockInfo(when, open(c, id)), alarm(c, id));
        } catch (SecurityException e) {
            android.widget.Toast.makeText(c, tr("请在系统设置中允许“闹钟和提醒”", "Allow “Alarms & reminders” in system settings"), 1).show();
        }
    }
    // 到点：上岛并响一次提示音
    static void fire(Context c, int id) {
        if (get(c, id).length() == 0) return;
        remindAt(c, id, 0);
        pin(c, id, true);
        JSONObject o = get(c, id);
        NotificationManager m = c.getSystemService(NotificationManager.class);
        NotificationChannel ch = new NotificationChannel("remind", tr("笔记提醒", "Reminders"), NotificationManager.IMPORTANCE_HIGH);
        ch.enableVibration(true);
        m.createNotificationChannel(ch);
        PendingIntent later = PendingIntent.getBroadcast(c, id,
                new Intent(c, Receiver.class).setAction("later").putExtra("id", id), PendingIntent.FLAG_IMMUTABLE);
        m.notify("alert", id, new Notification.Builder(c, "remind")
                .setSmallIcon(R.drawable.icon)
                .setContentTitle("⏰ " + o.optString("t"))
                .setContentText(o.optString("b"))
                .setCategory(Notification.CATEGORY_REMINDER)
                .setContentIntent(open(c, id)).setAutoCancel(true)
                .addAction(new Notification.Action.Builder(null, tr("10 分钟后", "In 10 min"), later).build())
                .build());
    }
    static PendingIntent off(Context c, int id) {
        return PendingIntent.getBroadcast(c, id, new Intent(c, Receiver.class).setAction("off").putExtra("id", id),
                PendingIntent.FLAG_IMMUTABLE);
    }
    // 按保存状态发布或撤下实时活动
    static void sync(Context c, int id) {
        NotificationManager m = c.getSystemService(NotificationManager.class);
        JSONObject o = get(c, id);
        if (!o.optBoolean("p")) { m.cancel(id); return; }
        NotificationChannel ch = new NotificationChannel("note", Notes.tr("上岛笔记", "Pinned notes"), NotificationManager.IMPORTANCE_DEFAULT);
        ch.setSound(null, null);
        ch.enableVibration(false);
        m.createNotificationChannel(ch);
        PendingIntent open = open(c, id);
        Bundle x = new Bundle();
        x.putBoolean("android.requestPromotedOngoing", true);
        Notification.Builder b = new Notification.Builder(c, "note")
                .setSmallIcon(R.drawable.icon)
                .setContentTitle(o.optString("t"))
                .setContentText(o.optString("b"))
                .setStyle(new Notification.BigTextStyle().bigText(o.optString("b")))
                .setOngoing(true).setOnlyAlertOnce(true).setShowWhen(false)
                .setSubText(o.optLong("r") > 0 ? "⏰ " + time(o.optLong("r")) : null)
                .setGroup("n" + id)
                .setContentIntent(open)
                .setDeleteIntent(off(c, id))
                .addAction(new Notification.Action.Builder(null, Notes.tr("下岛", "Unpin"), off(c, id)).build())
                .addExtras(x);
        // Android 16 状态栏胶囊短文字
        try {
            Notification.Builder.class.getMethod("setShortCriticalText", String.class).invoke(b, o.optString("c"));
        } catch (Exception ignored) { }
        m.notify(id, b.build());
    }
}
