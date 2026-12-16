package ch.merkliste.app;

import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Nimmt Wecker, Neustart, Zeitumstellung und Tipps auf Widget oder Mitteilung entgegen. */
public final class EventReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent intent) {
        String action = intent.getAction(), id = intent.getStringExtra("id");
        if (Updates.ACTION.equals(action)) {
            Updates.result(c, intent);
            return;
        }
        String tab = intent.getStringExtra("tab");
        if ("ch.merkliste.TAB".equals(action) && tab != null) {
            Store.meta(c).edit().putString(tab, intent.getStringExtra("day")).commit();
            Widget.update(c);
            return;
        }
        if (id != null && ("ch.merkliste.TICK".equals(action) || "ch.merkliste.DONE".equals(action))) {
            Store.tick(c, id, "ch.merkliste.DONE".equals(action));
            c.getSystemService(NotificationManager.class).cancel(id, 1);
        }
        Reminders.sync(c);
    }
}
