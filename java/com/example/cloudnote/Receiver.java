package com.example.cloudnote;
import android.content.*;

public class Receiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if ("off".equals(i.getAction())) Notes.pin(c, i.getIntExtra("id", 0), false);
        else if ("remind".equals(i.getAction())) Notes.fire(c, i.getIntExtra("id", 0));
        else if ("later".equals(i.getAction())) {
            int id = i.getIntExtra("id", 0);
            c.getSystemService(android.app.NotificationManager.class).cancel("alert", id);
            Notes.remindAt(c, id, System.currentTimeMillis() + 10 * 60000);
        }
        else for (String k : Notes.prefs(c).getAll().keySet()) {
            Notes.schedule(c, Integer.parseInt(k));
            Notes.sync(c, Integer.parseInt(k));
        }
    }
}
