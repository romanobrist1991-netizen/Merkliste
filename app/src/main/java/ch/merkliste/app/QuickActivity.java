package ch.merkliste.app;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.TextView;

/** Das kleine Eingabefeld hinter den + im Widget: eine Aufgabe für heute oder Sachen zum Einkaufen. */
public final class QuickActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.quick);
        getWindow().setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
        getWindow().setGravity(Gravity.BOTTOM);
        EditText text = findViewById(R.id.what);
        if (buy()) {
            ((TextView) findViewById(R.id.title)).setText("Was brauchst du?");
            text.setHint("Milch, Brot, 6 Eier");
        }
        text.requestFocus();
        text.setOnEditorActionListener((view, action, event) -> {
            save(text);
            return true;
        });
        findViewById(R.id.save).setOnClickListener(view -> save(text));
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        recreate();
    }

    private boolean buy() {
        return "ch.merkliste.BUY".equals(getIntent().getAction());
    }

    private void save(EditText text) {
        String name = text.getText().toString().trim();
        if (name.isEmpty() || isFinishing()) return;
        if (buy()) Store.quickBuy(this, name);
        else Store.quick(this, name);
        Reminders.sync(this);
        finish();
    }
}
