package app.pocketdesk.personal;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.text.InputType;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONObject;

/** Small popup opened by the + on a list widget. Adds a task without opening the app. */
public class QuickAddActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        final String listId = getIntent().getStringExtra("list");
        JSONObject l = Store.findById(Store.snap(this).optJSONArray("lists"), listId);
        if (l == null) {
            finish();
            return;
        }
        final boolean goal = l.optBoolean("goal");
        float d = getResources().getDisplayMetrics().density;
        int pad = (int) (20 * d);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);
        TextView title = new TextView(this);
        title.setText("Add to " + l.optString("title", "list"));
        title.setTextSize(18);
        root.addView(title);
        final EditText text = new EditText(this);
        text.setHint("New task");
        text.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        text.setImeOptions(EditorInfo.IME_ACTION_DONE);
        text.setSingleLine(true);
        root.addView(text);
        final EditText days = new EditText(this);
        if (goal) {
            days.setHint("Days to do it in (optional)");
            days.setInputType(InputType.TYPE_CLASS_NUMBER);
            root.addView(days);
        }
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.END);
        Button cancel = new Button(this);
        cancel.setText("Cancel");
        Button add = new Button(this);
        add.setText("Add");
        row.addView(cancel);
        row.addView(add);
        root.addView(row);
        setContentView(root);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        text.requestFocus();
        cancel.setOnClickListener(v -> finish());
        final Runnable submit = () -> {
            String t = text.getText().toString().trim();
            if (t.isEmpty()) {
                finish();
                return;
            }
            String due = null;
            String dv = days.getText().toString().trim();
            if (goal && !dv.isEmpty()) {
                try {
                    due = Store.dueKey(Math.min(36500, Integer.parseInt(dv)));
                } catch (Exception ignored) {
                }
            }
            Store.addRow(this, listId, t, due);
            WidgetUpdater.updateAll(this);
            Toast.makeText(this, "Added", Toast.LENGTH_SHORT).show();
            finish();
        };
        add.setOnClickListener(v -> submit.run());
        text.setOnEditorActionListener((v, actionId, ev) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submit.run();
                return true;
            }
            return false;
        });
    }
}
