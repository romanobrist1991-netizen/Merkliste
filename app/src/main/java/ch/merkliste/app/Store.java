package ch.merkliste.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Der gemeinsame Speicher von App, Widget und Erinnerungen: ein JSON-Text pro Eintrag. */
final class Store {
    /** Wird gerufen, wenn das Widget oder eine Mitteilung etwas ändert, während die App offen ist. */
    static volatile Runnable listener;

    private Store() {}

    static SharedPreferences items(Context c) {
        return c.getSharedPreferences("items", Context.MODE_PRIVATE);
    }

    static SharedPreferences meta(Context c) {
        return c.getSharedPreferences("meta", Context.MODE_PRIVATE);
    }

    static synchronized List<JSONObject> all(Context c) {
        if (!meta(c).getBoolean("started", false)) {
            try (InputStream in = c.getAssets().open("start.json")) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buffer = new byte[4096];
                for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
                merge(c, new String(out.toByteArray(), StandardCharsets.UTF_8));
            } catch (IOException | JSONException e) {
                // Ohne Startdaten beginnt die App leer.
            }
            meta(c).edit().putBoolean("started", true).commit();
        }
        List<JSONObject> list = new ArrayList<>();
        for (Object value : items(c).getAll().values()) {
            try {
                list.add(new JSONObject(String.valueOf(value)));
            } catch (JSONException e) {
                // Einen unlesbaren Eintrag überspringen, die anderen bleiben nutzbar.
            }
        }
        return list;
    }

    static String text(Context c) {
        JSONArray array = new JSONArray();
        for (JSONObject item : all(c)) array.put(item);
        return array.toString();
    }

    static synchronized void save(Context c, String id, String json) {
        items(c).edit().putString(id, json).commit();
    }

    /** Eine einfache Aufgabe für heute, ohne Uhrzeit. */
    static void quick(Context c, String name) {
        try {
            String id = "q" + Long.toString(System.currentTimeMillis(), 36), today = LocalDate.now().toString();
            JSONObject t = new JSONObject();
            for (String key : new String[]{"rep", "last", "done", "note", "time", "place", "rem"}) t.put(key, "");
            t.put("id", id);
            t.put("kind", "task");
            t.put("name", name);
            t.put("due", today);
            t.put("start", today);
            t.put("days", new JSONArray());
            t.put("steps", new JSONArray());
            t.put("doneAt", 0);
            t.put("at", System.currentTimeMillis());
            save(c, id, t.toString());
        } catch (JSONException e) {
            return;
        }
        Runnable r = listener;
        if (r != null) r.run();
    }

    /** Setzt Sachen auf die Einkaufsliste, getrennt durch Komma. Dieselben Regeln wie addBuy in index.html. */
    static synchronized void quickBuy(Context c, String text) {
        long at = System.currentTimeMillis();
        try {
            for (String part : text.split("[,;\\n]+")) {
                String name = part.trim();
                if (name.isEmpty()) continue;
                JSONObject b = null;
                for (JSONObject t : all(c)) if (t.optString("kind").equals("buy") && t.optString("name").equalsIgnoreCase(name)) b = t;
                if (b != null && !b.optBoolean("got")) continue;
                if (b == null) {
                    b = new JSONObject();
                    b.put("id", "b" + Long.toString(at, 36));
                    b.put("kind", "buy");
                    b.put("name", name);
                    b.put("n", 0);
                }
                b.put("got", false);
                b.put("doneAt", 0);
                b.put("at", at++);
                save(c, b.getString("id"), b.toString());
            }
        } catch (JSONException e) {
            return;
        }
        Runnable r = listener;
        if (r != null) r.run();
    }

    static synchronized void remove(Context c, String id) {
        items(c).edit().remove(id).commit();
    }

    /** Fügt die Einträge einer Sicherung ein. Gleiche Einträge werden ersetzt. */
    static synchronized int merge(Context c, String json) throws JSONException {
        JSONArray array = new JSONArray(json);
        SharedPreferences.Editor editor = items(c).edit();
        for (int i = 0; i < array.length(); i++) {
            JSONObject item = array.getJSONObject(i);
            String kind = item.getString("kind");
            item.getString("name");
            if (!kind.equals("task") && !kind.equals("sub") && !kind.equals("buy")) throw new JSONException("kind");
            editor.putString(item.getString("id"), item.toString());
        }
        editor.commit();
        return array.length();
    }

    /** So lange bleibt Erledigtes sichtbar. */
    static final long KEEP = 5 * 60_000L;

    static boolean fresh(JSONObject t, long now) {
        return now - t.optLong("doneAt") < KEEP;
    }

    static boolean doneToday(JSONObject t, String today) {
        return today.equals(t.optString(t.optString("rep").isEmpty() ? "done" : "last"));
    }

    /** Eine wiederkehrende Aufgabe zählt nach 5 Minuten wieder als offen, für ihren nächsten Termin. */
    static boolean ticked(JSONObject t, String today, long now) {
        if (t.optString("rep").isEmpty()) return !t.optString("done").isEmpty();
        return today.equals(t.optString("last")) && t.optJSONObject("prev") != null && fresh(t, now);
    }

    /** Hakt eine Aufgabe ab oder öffnet sie wieder. Dieselben Regeln wie tickOf in index.html. */
    static void flip(JSONObject t, String today, long now) throws JSONException {
        String rep = t.optString("rep");
        if (rep.isEmpty()) {
            boolean done = !t.optString("done").isEmpty();
            t.put("done", done ? "" : today);
            t.put("doneAt", done ? 0 : now);
            return;
        }
        if (ticked(t, today, now)) {
            t.put("doneAt", 0);
            JSONObject prev = t.getJSONObject("prev");
            t.put("due", prev.optString("due"));
            t.put("last", prev.optString("last"));
            JSONArray steps = prev.optJSONArray("steps");
            t.put("steps", steps == null ? new JSONArray() : steps);
            t.put("prev", JSONObject.NULL);
            return;
        }
        JSONArray steps = t.optJSONArray("steps");
        if (steps == null) steps = new JSONArray();
        String due = t.optString("due");
        if (due.isEmpty()) due = today;
        String start = t.optString("start");
        if (start.isEmpty()) start = due;
        JSONObject prev = new JSONObject();
        prev.put("due", due);
        prev.put("last", t.optString("last"));
        prev.put("steps", steps);
        JSONArray open = new JSONArray();
        for (int i = 0; i < steps.length(); i++) {
            JSONObject step = new JSONObject();
            step.put("t", steps.getJSONObject(i).optString("t"));
            step.put("d", false);
            open.put(step);
        }
        t.put("prev", prev);
        t.put("due", Dates.nextAfter(start, rep, due.compareTo(today) > 0 ? due : today, days(t)));
        t.put("last", today);
        t.put("doneAt", now);
        t.put("steps", open);
    }

    static List<Integer> days(JSONObject t) {
        List<Integer> list = new ArrayList<>();
        JSONArray array = t.optJSONArray("days");
        for (int i = 0; array != null && i < array.length(); i++) list.add(array.optInt(i));
        return list;
    }

    static synchronized void tick(Context c, String id, boolean onlyDone) {
        String json = items(c).getString(id, null);
        if (json == null) return;
        try {
            JSONObject t = new JSONObject(json);
            String today = LocalDate.now().toString();
            if (t.optString("kind").equals("buy")) {
                boolean got = !t.optBoolean("got");
                t.put("got", got);
                t.put("doneAt", got ? System.currentTimeMillis() : 0);
                t.put("n", Math.max(0, t.optLong("n") + (got ? 1 : -1)));
            } else {
                if (onlyDone && doneToday(t, today)) return;
                flip(t, today, System.currentTimeMillis());
            }
            save(c, id, t.toString());
        } catch (JSONException | RuntimeException e) {
            return;
        }
        Runnable r = listener;
        if (r != null) r.run();
    }
}
