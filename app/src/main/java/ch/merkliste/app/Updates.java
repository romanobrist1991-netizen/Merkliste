package ch.merkliste.app;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Schaut bei GitHub nach einer neuen Version und installiert sie. Es werden keine Daten des Benutzers gesendet. */
final class Updates {
    static final String ACTION = "ch.merkliste.INSTALL";
    private static final String REPO = "romanobrist1991-netizen/Merkliste";
    private static final int MAX_BYTES = 50_000_000;
    private static final ExecutorService WORK = Executors.newSingleThreadExecutor();
    /** Nummer der neuen Version, oder 0. */
    static volatile int newest;
    private static volatile boolean busy;
    private static long checked;

    private Updates() {}

    static int current(Context c) {
        try {
            return (int) c.getPackageManager().getPackageInfo(c.getPackageName(), 0).getLongVersionCode();
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            return Integer.MAX_VALUE;
        }
    }

    /** Aus "v1.12" wird 12. Alles andere ergibt 0. */
    static int number(String tag) {
        return tag.matches("v1\\.\\d{1,8}") ? Integer.parseInt(tag.substring(3)) : 0;
    }

    /** Sucht höchstens einmal pro Minute, mit loud sofort und mit einer Antwort für den Benutzer. */
    static void check(Context context, boolean loud, Runnable found) {
        Context c = context.getApplicationContext();
        long now = System.currentTimeMillis();
        if (!loud && Math.abs(now - checked) < 60_000L) return;
        checked = now;
        int have = current(c);
        WORK.execute(() -> {
            try {
                int n = latest();
                if (n > have) {
                    newest = n;
                    found.run();
                }
                if (loud) say(c, n > have ? "Version 1." + n + " ist da. Tippe oben auf Aktualisieren." : "Du hast die neuste Version.");
            } catch (IOException | RuntimeException e) {
                checked = 0; // Ohne Netz beim nächsten Öffnen nochmals schauen.
                if (loud) say(c, "Die Suche hat nicht geklappt. Prüfe dein Internet.");
            }
        });
    }

    /** GitHub leitet "latest" auf die Seite der neusten Version weiter, zum Beispiel .../tag/v1.12 */
    private static int latest() throws IOException {
        HttpURLConnection http = (HttpURLConnection) new URL("https://github.com/" + REPO + "/releases/latest").openConnection();
        try {
            http.setInstanceFollowRedirects(false);
            http.setUseCaches(false);
            http.setConnectTimeout(15_000);
            http.setReadTimeout(15_000);
            http.setRequestProperty("User-Agent", "Merkliste");
            String target = http.getResponseCode() / 100 == 3 ? http.getHeaderField("Location") : null;
            int n = target == null ? 0 : number(target.substring(target.lastIndexOf('/') + 1));
            if (n == 0) throw new IOException("keine Version");
            return n;
        } finally {
            http.disconnect();
        }
    }

    static void install(Context context) {
        Context c = context.getApplicationContext();
        int version = newest;
        if (busy || version == 0) return;
        busy = true;
        say(c, "Update wird geladen …");
        WORK.execute(() -> {
            PackageInstaller installer = c.getPackageManager().getPackageInstaller();
            int id = -1;
            try {
                PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                params.setAppPackageName(c.getPackageName());
                params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
                id = installer.createSession(params);
                try (PackageInstaller.Session session = installer.openSession(id)) {
                    try (InputStream in = open("https://github.com/" + REPO + "/releases/download/v1." + version + "/Merkliste.apk");
                         OutputStream out = session.openWrite("app", 0, -1)) {
                        copy(in, out, MAX_BYTES);
                        session.fsync(out);
                    }
                    Intent result = new Intent(c, EventReceiver.class).setAction(ACTION);
                    session.commit(PendingIntent.getBroadcast(c, 2, result, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE).getIntentSender());
                }
            } catch (IOException | RuntimeException e) {
                if (id != -1) {
                    try {
                        installer.abandonSession(id);
                    } catch (RuntimeException ignored) {
                        // Die Sitzung ist schon beendet.
                    }
                }
                say(c, "Das Update hat nicht geklappt. Prüfe dein Internet und versuche es nochmals.");
            } finally {
                busy = false;
            }
        });
    }

    /** Antwort von Android auf die Installation. */
    @SuppressWarnings("deprecation")
    static void result(Context c, Intent intent) {
        int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent confirm = intent.getParcelableExtra(Intent.EXTRA_INTENT);
            if (confirm != null) c.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } else if (status == PackageInstaller.STATUS_FAILURE_BLOCKED) {
            say(c, "Samsung blockiert das Update. Schalte den Automatischen Blocker kurz aus.");
        } else if (status != PackageInstaller.STATUS_SUCCESS && status != PackageInstaller.STATUS_FAILURE_ABORTED) {
            say(c, "Das Update konnte nicht installiert werden.");
        }
    }

    private static InputStream open(String address) throws IOException {
        HttpURLConnection http = (HttpURLConnection) new URL(address).openConnection();
        http.setConnectTimeout(15_000);
        http.setReadTimeout(30_000);
        http.setRequestProperty("User-Agent", "Merkliste");
        if (http.getResponseCode() != 200) {
            http.disconnect();
            throw new IOException("HTTP");
        }
        return http.getInputStream();
    }

    private static void copy(InputStream in, OutputStream out, int max) throws IOException {
        byte[] buffer = new byte[16384];
        long sum = 0;
        for (int n; (n = in.read(buffer)) > 0; ) {
            sum += n;
            if (sum > max) throw new IOException("zu gross");
            out.write(buffer, 0, n);
        }
    }

    private static void say(Context c, String text) {
        new Handler(Looper.getMainLooper()).post(() -> Toast.makeText(c, text, Toast.LENGTH_LONG).show());
    }
}
