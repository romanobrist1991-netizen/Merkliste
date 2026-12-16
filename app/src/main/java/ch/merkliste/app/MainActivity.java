package ch.merkliste.app;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import org.json.JSONException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

/** Die App: eine mitgelieferte Seite, die über "Native" in denselben Speicher schreibt wie das Widget. */
public final class MainActivity extends Activity {
    private static final int BACKUP = 1, RESTORE = 2;
    private static final int MAX_BYTES = 5_000_000;
    private WebView web;
    private volatile String pending = "";
    private boolean ready;

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (state == null) read(getIntent());
        web = new WebView(this);
        web.setBackgroundColor(getColor(R.color.ground));
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setAllowFileAccess(false);
        web.getSettings().setAllowContentAccess(false);
        web.addJavascriptInterface(new Bridge(), "Native");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return true; // Die App öffnet keine anderen Seiten.
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                ready = true;
            }
        });
        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");
        Store.listener = () -> runOnUiThread(() -> run("reload()"));
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        read(intent);
        run("reload();route()");
    }

    @Override
    protected void onResume() {
        super.onResume();
        run("reload()");
        Reminders.sync(this);
        Updates.check(this, false, () -> runOnUiThread(() -> run("news()")));
    }

    @Override
    protected void onDestroy() {
        if (isFinishing()) Store.listener = null;
        web.destroy();
        super.onDestroy();
    }

    @SuppressLint("GestureBackNavigation")
    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() {
        if (!ready) {
            super.onBackPressed();
            return;
        }
        web.evaluateJavascript("back()", handled -> {
            if (!"true".equals(handled)) finish();
        });
    }

    private void read(Intent intent) {
        Uri data = intent == null ? null : intent.getData();
        String part = data == null || !"open".equals(data.getScheme()) ? null : data.getSchemeSpecificPart();
        pending = part == null || part.startsWith("app") ? "" : part;
    }

    private void run(String script) {
        if (ready) web.evaluateJavascript(script, null);
    }

    private void say(String text) {
        run("say('" + text + "')");
    }

    private final class Bridge {
        @JavascriptInterface
        public String load() {
            return Store.text(MainActivity.this);
        }

        @JavascriptInterface
        public void save(String id, String json) {
            Store.save(MainActivity.this, id, json);
            runOnUiThread(() -> Reminders.sync(MainActivity.this));
        }

        @JavascriptInterface
        public void remove(String id) {
            Store.remove(MainActivity.this, id);
            runOnUiThread(() -> Reminders.sync(MainActivity.this));
        }

        @JavascriptInterface
        public String takeIntent() {
            String text = pending;
            pending = "";
            return text;
        }

        @JavascriptInterface
        public void askNotify() {
            runOnUiThread(() -> {
                if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                    requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
            });
        }

        /** Nummer der neuen Version, oder 0. */
        @JavascriptInterface
        public int newest() {
            return Updates.newest;
        }

        @JavascriptInterface
        public void search() {
            Updates.check(MainActivity.this, true, () -> runOnUiThread(() -> run("news()")));
        }

        @JavascriptInterface
        public int version() {
            return Updates.current(MainActivity.this);
        }

        @JavascriptInterface
        public void update() {
            runOnUiThread(() -> {
                if (getPackageManager().canRequestPackageInstalls()) {
                    Updates.install(MainActivity.this);
                    return;
                }
                Toast.makeText(MainActivity.this, "Schalte den Schalter ein, geh zurück und tippe nochmals auf Aktualisieren.", Toast.LENGTH_LONG).show();
                try {
                    startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())));
                } catch (ActivityNotFoundException e) {
                    say("Erlaube der Merkliste in den Einstellungen, Apps zu installieren.");
                }
            });
        }

        /** Fügt kopierte Einträge ein. */
        @JavascriptInterface
        public void paste() {
            runOnUiThread(() -> {
                ClipData clip = getSystemService(ClipboardManager.class).getPrimaryClip();
                CharSequence text = clip == null || clip.getItemCount() == 0 ? null : clip.getItemAt(0).getText();
                try {
                    if (text == null) throw new JSONException("leer");
                    int n = Store.merge(MainActivity.this, text.toString().trim());
                    Reminders.sync(MainActivity.this);
                    run("reload()");
                    say(n + " Einträge eingefügt");
                } catch (JSONException | RuntimeException e) {
                    say("Kopiere zuerst den Text mit deinen Einträgen.");
                }
            });
        }

        @JavascriptInterface
        public void pinWidget() {
            runOnUiThread(() -> {
                AppWidgetManager manager = getSystemService(AppWidgetManager.class);
                if (!manager.isRequestPinAppWidgetSupported() || !manager.requestPinAppWidget(new ComponentName(MainActivity.this, Widget.class), null, null))
                    say("Halte den Startbildschirm gedrückt und wähle Widgets, dann Merkliste.");
            });
        }

        @JavascriptInterface
        public void backup() {
            runOnUiThread(() -> pick(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json").putExtra(Intent.EXTRA_TITLE, "merkliste-" + LocalDate.now() + ".json"), BACKUP));
        }

        @JavascriptInterface
        public void restore() {
            runOnUiThread(() -> pick(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*"), RESTORE));
        }
    }

    private void pick(Intent intent, int code) {
        try {
            startActivityForResult(intent.addCategory(Intent.CATEGORY_OPENABLE), code);
        } catch (ActivityNotFoundException e) {
            say("Auf diesem Handy fehlt die Dateiauswahl.");
        }
    }

    @Override
    protected void onActivityResult(int code, int result, Intent intent) {
        super.onActivityResult(code, result, intent);
        Uri uri = result == RESULT_OK && intent != null ? intent.getData() : null;
        if (uri == null) return;
        try {
            if (code == BACKUP) {
                try (OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                    if (out == null) throw new IOException();
                    out.write(Store.text(this).getBytes(StandardCharsets.UTF_8));
                }
                say("Sicherung gespeichert");
            } else if (code == RESTORE) {
                ByteArrayOutputStream text = new ByteArrayOutputStream();
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    if (in == null) throw new IOException();
                    byte[] buffer = new byte[8192];
                    for (int n; (n = in.read(buffer)) > 0; ) {
                        text.write(buffer, 0, n);
                        if (text.size() > MAX_BYTES) throw new IOException();
                    }
                }
                Store.merge(this, new String(text.toByteArray(), StandardCharsets.UTF_8));
                Reminders.sync(this);
                run("reload()");
                say("Sicherung geladen");
            }
        } catch (IOException | JSONException | RuntimeException e) {
            say(code == BACKUP ? "Die Sicherung konnte nicht gespeichert werden." : "Diese Datei ist keine Sicherung der Merkliste.");
        }
    }
}
