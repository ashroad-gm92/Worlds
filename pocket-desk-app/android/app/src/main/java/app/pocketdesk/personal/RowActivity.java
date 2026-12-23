package app.pocketdesk.personal;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;
import org.json.JSONObject;

/** Opened from a list widget row. Box = tick it; text = edit or delete it. No visible window for a tick. */
public class RowActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        final String listId = getIntent().getStringExtra("list");
        final String rowId = getIntent().getStringExtra("row");
        if (listId == null || rowId == null) {
            finish();
            return;
        }
        if (!"edit".equals(getIntent().getStringExtra("mode"))) {
            if (Store.toggleRow(this, listId, rowId)) PocketWidget.refreshList(this, listId);
            finish();
            return;
        }
        JSONObject l = Store.findById(Store.snap(this).optJSONArray("lists"), listId);
        JSONObject r = l == null ? null : Store.findById(l.optJSONArray("rows"), rowId);
        if (r == null) {
            finish();
            return;
        }
        final boolean goal = l.optBoolean("goal");
        float d = getResources().getDisplayMetrics().density;
        int pad = (int) (20 * d);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, pad / 2, pad, 0);
        final EditText text = new EditText(this);
        text.setText(r.optString("text"));
        text.setSelection(text.getText().length());
        text.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        box.addView(text);
        final EditText days = new EditText(this);
        if (goal) {
            days.setHint("Days from today (empty = no day limit)");
            days.setInputType(InputType.TYPE_CLASS_NUMBER);
            if (!r.isNull("due") && !r.optString("due").isEmpty()) {
                days.setText(String.valueOf(Math.max(0, Store.daysLeft(r.optString("due")))));
            }
            box.addView(days);
        }
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Light_Dialog_Alert)
                .setTitle("Edit task")
                .setView(box)
                .setPositiveButton("Save", (dlg, w) -> {
                    String t = text.getText().toString().trim();
                    if (t.isEmpty()) return;
                    String due = null;
                    String dv = days.getText().toString().trim();
                    if (goal && !dv.isEmpty()) {
                        try {
                            due = Store.dueKey(Math.min(36500, Integer.parseInt(dv)));
                        } catch (Exception ignored) {
                        }
                    }
                    Store.editRow(this, listId, rowId, t, due);
                    PocketWidget.refreshList(this, listId);
                    Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show();
                })
                .setNeutralButton("Delete", (dlg, w) -> {
                    Store.deleteRow(this, listId, rowId);
                    PocketWidget.refreshList(this, listId);
                    Toast.makeText(this, "Deleted", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .setOnDismissListener(dlg -> finish())
                .show();
    }
}
