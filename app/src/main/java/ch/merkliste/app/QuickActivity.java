package ch.merkliste.app;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.EditText;

/** Das kleine Eingabefeld hinter dem + im Widget: nur "Was", für heute. */
public final class QuickActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.quick);
        getWindow().setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
        getWindow().setGravity(Gravity.BOTTOM);
        EditText text = findViewById(R.id.what);
        text.requestFocus();
        text.setOnEditorActionListener((view, action, event) -> {
            save(text);
            return true;
        });
        findViewById(R.id.save).setOnClickListener(view -> save(text));
    }

    private void save(EditText text) {
        String name = text.getText().toString().trim();
        if (name.isEmpty() || isFinishing()) return;
        Store.quick(this, name);
        Reminders.sync(this);
        finish();
    }
}
