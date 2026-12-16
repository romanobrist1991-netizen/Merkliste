package ch.merkliste.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.RemoteViews;

import org.json.JSONObject;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Das Widget. Es liest denselben Speicher wie die App. */
public final class Widget extends AppWidgetProvider {
    private static final Locale CH = new Locale("de", "CH");

    @Override
    public void onUpdate(Context c, AppWidgetManager manager, int[] ids) {
        Reminders.sync(c);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager manager, int id, Bundle options) {
        draw(c, manager, id);
    }

    static void update(Context c) {
        AppWidgetManager manager = AppWidgetManager.getInstance(c);
        for (int id : manager.getAppWidgetIds(new ComponentName(c, Widget.class))) draw(c, manager, id);
    }

    static String day(String date) {
        LocalDate d = LocalDate.parse(date);
        long n = ChronoUnit.DAYS.between(LocalDate.now(), d);
        if (n == 0) return "Heute";
        if (n == 1) return "Morgen";
        return d.format(DateTimeFormatter.ofPattern(n > 1 && n < 7 ? "EEEE" : "d. MMM", CH));
    }

    static PendingIntent open(Context c, String what, String id) {
        Intent i = new Intent(c, MainActivity.class).setAction("ch.merkliste.OPEN").setData(Uri.fromParts("open", what + "|" + id, null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(c, 0, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent quick(Context c, String action) {
        Intent i = new Intent(c, QuickActivity.class).setAction(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(c, 3, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static String key(JSONObject t) {
        String due = t.optString("due"), time = t.optString("time");
        return (due.isEmpty() ? "9999" : due) + (time.isEmpty() ? "99" : time) + String.format(Locale.ROOT, "%015d", t.optLong("at"));
    }

    private static void draw(Context c, AppWidgetManager manager, int widget) {
        Bundle o = manager.getAppWidgetOptions(widget);
        int height = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
        if (height <= 0) height = 300;
        int width = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
        if (width <= 0) width = 320;
        String today = LocalDate.now().toString();
        List<JSONObject> open = new ArrayList<>(), done = new ArrayList<>(), soon = new ArrayList<>(), buy = new ArrayList<>();
        long now = System.currentTimeMillis();
        int finished = 0;
        for (JSONObject t : Store.all(c)) {
            if (t.optString("kind").equals("buy") && (!t.optBoolean("got") || Store.fresh(t, now))) buy.add(t);
            if (!t.optString("kind").equals("task")) continue;
            String due = t.optString("due");
            if (Store.doneToday(t, today)) finished++;
            if (Store.ticked(t, today, now)) {
                if (Store.fresh(t, now)) done.add(t);
            } else if (!due.isEmpty() && due.compareTo(today) <= 0) open.add(t);
            else soon.add(t);
        }
        Comparator<JSONObject> order = Comparator.comparing(Widget::key);
        open.sort(order);
        done.sort(order);
        soon.sort(order);
        buy.sort(Comparator.comparingLong(t -> t.optLong("at")));

        int columns = width < 250 ? 1 : 2;
        int[] plan = plan(height, open.size(), soon.size(), (buy.size() + columns - 1) / columns);
        int below = plan[0], rows = plan[1], lines = plan[2];

        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
        v.setTextViewText(R.id.date, LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d. MMMM", CH)));
        v.setOnClickPendingIntent(R.id.head, open(c, "app", ""));
        v.setOnClickPendingIntent(R.id.plus, quick(c, "ch.merkliste.ADD"));
        v.setViewVisibility(R.id.below, below > 0 ? View.VISIBLE : View.GONE);

        v.removeAllViews(R.id.today);
        List<JSONObject> list = new ArrayList<>(open);
        list.addAll(done);
        boolean cut = open.size() > lines;
        int shown = cut ? lines - 1 : Math.min(lines, list.size());
        for (int i = 0; i < shown; i++) v.addView(R.id.today, row(c, list.get(i), today, i >= open.size()));
        if (cut || list.isEmpty()) {
            RemoteViews note = new RemoteViews(c.getPackageName(), R.layout.row_note);
            note.setTextViewText(R.id.name, cut ? "Noch mehr in der App" : finished > 0 ? "Alles erledigt" : "Heute hast du frei");
            note.setOnClickPendingIntent(R.id.name, open(c, "app", ""));
            v.addView(R.id.today, note);
        }
        // Das Bild endet dort, wo die erste Karte beginnt. Die Sonne steigt mit jeder erledigten Aufgabe.
        int cards = shown + (cut || list.isEmpty() ? 1 : 0);
        float top = height - 6 - soonHeight(below) - buyHeight(rows) - 56 * cards + 3;
        float zoom = Math.min(c.getResources().getDisplayMetrics().density, 900f / Math.max(width, height));
        float progress = open.isEmpty() ? 1 : finished / (float) (open.size() + finished);
        v.setImageViewBitmap(R.id.scene, Scene.draw(Math.round(width * zoom), Math.round(height * zoom), 72 * zoom, top * zoom, progress));
        v.removeAllViews(R.id.soon);
        for (int i = 0; i < below; i++) {
            JSONObject t = soon.get(i);
            RemoteViews r = new RemoteViews(c.getPackageName(), R.layout.row_soon);
            r.setTextViewText(R.id.name, t.optString("name"));
            r.setTextViewText(R.id.info, t.optString("due").isEmpty() ? "" : day(t.optString("due")));
            r.setOnClickPendingIntent(R.id.row, open(c, "edit", t.optString("id")));
            v.addView(R.id.soon, r);
        }
        buys(c, v, buy, rows, columns);
        manager.updateAppWidget(widget, v);
    }

    private static int soonHeight(int n) {
        return n > 0 ? 40 + 30 * n : 0;
    }

    /** rows: -1 ohne Einkauf, 0 nur der Titel mit dem +. */
    private static int buyHeight(int rows) {
        return rows < 0 ? 0 : 44 + 44 * rows;
    }

    /** Verteilt den Platz in dp: Zeilen für Demnächst, für den Einkauf und für heute. Kopf 72, Zeile 56. */
    static int[] plan(int height, int open, int soon, int buyRows) {
        int rest = height - 72 - 6, free = rest - (height < 400 ? 0 : 70) - 56 * Math.max(1, Math.min(open, 3));
        int below = height < 200 ? 0 : Math.min(soon, height < 320 ? 1 : height < 430 ? 2 : 4);
        int rows = height < 320 && buyRows == 0 ? -1 : Math.min(buyRows, 5);
        while (soonHeight(below) + buyHeight(rows) > free && (below > 0 || rows >= 0)) {
            if (below > 1) below--;
            else if (rows > 1) rows--;
            else if (below > 0) below--;
            else rows = -1;
        }
        return new int[]{below, rows, Math.max(1, (rest - soonHeight(below) - buyHeight(rows)) / 56)};
    }

    private static void buys(Context c, RemoteViews v, List<JSONObject> buy, int rows, int columns) {
        v.setViewVisibility(R.id.buyBox, rows < 0 ? View.GONE : View.VISIBLE);
        if (rows < 0) return;
        v.setOnClickPendingIntent(R.id.buyTitle, open(c, "tab", "e"));
        v.setOnClickPendingIntent(R.id.buyPlus, quick(c, "ch.merkliste.BUY"));
        v.removeAllViews(R.id.buys);
        List<JSONObject> list = new ArrayList<>(buy);
        int cells = rows * columns;
        for (int i = list.size() - 1; i >= 0 && list.size() > cells; i--) if (list.get(i).optBoolean("got")) list.remove(i);
        boolean cut = list.size() > cells;
        for (int row = 0; row < rows; row++) {
            RemoteViews line = new RemoteViews(c.getPackageName(), R.layout.buy_line);
            for (int i = row * columns; i < (row + 1) * columns; i++) {
                RemoteViews cell;
                if (cut && i == cells - 1) {
                    cell = new RemoteViews(c.getPackageName(), R.layout.buy_more);
                    cell.setTextViewText(R.id.name, "+ " + (list.size() - i) + " weitere");
                    cell.setOnClickPendingIntent(R.id.name, open(c, "tab", "e"));
                } else if (i < list.size()) {
                    JSONObject b = list.get(i);
                    boolean got = b.optBoolean("got");
                    cell = new RemoteViews(c.getPackageName(), got ? R.layout.buy_done : R.layout.buy_open);
                    cell.setTextViewText(R.id.name, b.optString("name"));
                    cell.setContentDescription(R.id.cell, b.optString("name") + (got ? ", zurück auf die Liste" : ", gekauft"));
                    cell.setOnClickPendingIntent(R.id.cell, tick(c, b.optString("id")));
                } else cell = new RemoteViews(c.getPackageName(), R.layout.buy_none);
                line.addView(R.id.line, cell);
            }
            v.addView(R.id.buys, line);
        }
    }

    private static PendingIntent tick(Context c, String id) {
        Intent tick = new Intent(c, EventReceiver.class).setAction("ch.merkliste.TICK").setData(Uri.fromParts("tick", id, null)).putExtra("id", id);
        return PendingIntent.getBroadcast(c, 0, tick, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static RemoteViews row(Context c, JSONObject t, String today, boolean done) {
        String id = t.optString("id"), name = t.optString("name");
        RemoteViews r = new RemoteViews(c.getPackageName(), done ? R.layout.row_done : R.layout.row_open);
        r.setTextViewText(R.id.name, name);
        r.setContentDescription(R.id.ring, name + (done ? ", wieder öffnen" : ", erledigen"));
        r.setOnClickPendingIntent(R.id.ring, tick(c, id));
        r.setOnClickPendingIntent(R.id.text, open(c, "edit", id));
        if (!done) {
            long late = ChronoUnit.DAYS.between(LocalDate.parse(t.optString("due")), LocalDate.parse(today));
            String time = t.optString("time"), place = t.optString("place");
            String info = time + (!time.isEmpty() && !place.isEmpty() ? " · " : "") + place;
            r.setViewVisibility(R.id.late, late > 0 ? View.VISIBLE : View.GONE);
            r.setTextViewText(R.id.late, late == 1 ? "Seit gestern" : late + " Tage überfällig");
            r.setViewVisibility(R.id.info, late <= 0 && !info.isEmpty() ? View.VISIBLE : View.GONE);
            r.setTextViewText(R.id.info, info);
        }
        return r;
    }
}
