package ch.merkliste.app;

import android.Manifest;
import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;

import org.json.JSONObject;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;

/** Ein einziger Wecker für das nächste Ereignis: eine Erinnerung oder der neue Tag. */
final class Reminders {
    private static final String CHANNEL = "aufgaben";
    private static final long DAYS_30 = 30 * 24 * 3600_000L;
    private static final long HOURS_12 = 12 * 3600_000L;

    private Reminders() {}

    /** Zeitpunkt der Erinnerung in ms, oder -1. */
    static long at(JSONObject t, String today) {
        try {
            LocalDateTime when;
            if (t.optString("kind").equals("sub")) {
                String quit = t.optString("quit");
                if (quit.isEmpty() || t.optBoolean("off")) return -1;
                when = LocalDate.parse(quit).minusDays(3).atTime(9, 0);
            } else {
                String rem = t.optString("rem"), due = t.optString("due"), time = t.optString("time");
                if (rem.isEmpty() || due.isEmpty()) return -1;
                if (t.optString("rep").isEmpty() && !t.optString("done").isEmpty()) return -1;
                when = LocalDate.parse(due).atTime(time.isEmpty() ? LocalTime.of(9, 0) : LocalTime.parse(time)).minusMinutes(Long.parseLong(rem));
            }
            return when.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        } catch (RuntimeException e) {
            return -1;
        }
    }

    /** Zeigt fällige Erinnerungen, zeichnet das Widget neu und stellt den nächsten Wecker. */
    static synchronized void sync(Context c) {
        long now = System.currentTimeMillis();
        long seen = Store.meta(c).getLong("seen", now);
        if (seen > now) seen = now;
        long from = Math.max(seen, now - HOURS_12);
        String today = LocalDate.now().toString();
        long next = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() + 1000;
        for (JSONObject t : Store.all(c)) {
            long doneAt = t.optLong("doneAt");
            if (doneAt > 0 && Store.fresh(t, now) && t.optString("kind").equals("task")) next = Math.min(next, Math.max(now, doneAt) + Store.KEEP + 500); // dann verschwindet sie aus dem Widget
            if (doneAt > 0 && now - doneAt > DAYS_30 && t.optString("rep").isEmpty() && !t.optString("done").isEmpty()) {
                Store.remove(c, t.optString("id"));
                continue;
            }
            if (t.optString("kind").equals("buy")) {
                if (t.optBoolean("got") && doneAt > 0 && now - doneAt > 4 * DAYS_30) Store.remove(c, t.optString("id"));
                continue;
            }
            long at = at(t, today);
            if (at < 0) continue;
            if (at > now) next = Math.min(next, at);
            else if (at > from) show(c, t);
        }
        Store.meta(c).edit().putLong("seen", now).commit();
        AlarmManager alarms = c.getSystemService(AlarmManager.class);
        PendingIntent wake = PendingIntent.getBroadcast(c, 1, new Intent(c, EventReceiver.class).setAction("ch.merkliste.WAKE"), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        if (alarms.canScheduleExactAlarms()) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, wake);
        else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, wake);
        Widget.update(c);
    }

    private static void show(Context c, JSONObject t) {
        if (Build.VERSION.SDK_INT >= 33 && c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return;
        NotificationManager manager = c.getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel(CHANNEL, "Erinnerungen", NotificationManager.IMPORTANCE_HIGH));
        String id = t.optString("id");
        boolean sub = t.optString("kind").equals("sub");
        StringBuilder info = new StringBuilder();
        if (sub) {
            info.append("Kündigen bis ").append(Widget.day(t.optString("quit")));
        } else {
            info.append(Widget.day(t.optString("due")));
            if (!t.optString("time").isEmpty()) info.append(", ").append(t.optString("time"));
            if (!t.optString("place").isEmpty()) info.append(" · ").append(t.optString("place"));
        }
        Notification.Builder b = new Notification.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_check)
                .setColor(c.getColor(R.color.sky))
                .setContentTitle(t.optString("name"))
                .setContentText(info)
                .setCategory(Notification.CATEGORY_REMINDER)
                .setAutoCancel(true)
                .setContentIntent(Widget.open(c, "edit", id));
        if (!sub) {
            PendingIntent done = PendingIntent.getBroadcast(c, 0, new Intent(c, EventReceiver.class).setAction("ch.merkliste.DONE").setData(Uri.fromParts("done", id, null)).putExtra("id", id), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            b.addAction(new Notification.Action.Builder(null, "Erledigt", done).build());
        }
        manager.notify(id, 1, b.build());
    }
}
