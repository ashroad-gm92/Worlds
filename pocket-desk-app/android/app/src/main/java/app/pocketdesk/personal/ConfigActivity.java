package app.pocketdesk.personal;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** Shown when a widget is added: pick what it shows, by name. */
public class ConfigActivity extends Activity {
    private void add(List<String> labels, List<String> keys, JSONArray arr, String tag, String kind, String nameField, Boolean goal) {
        for (int i = 0; arr != null && i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            if (goal != null && (o.optBoolean("goal") != goal || o.optBoolean("routine"))) continue;
            String folder = o.optString("folder", "");
            labels.add(tag + "  ·  " + o.optString(nameField, "Untitled") + (folder.isEmpty() ? "" : "   (in " + folder + ")"));
            keys.add(kind + ":" + o.optString("id"));
        }
    }

    private void addRoutine(List<String> labels, List<String> keys, JSONArray arr) {
        for (int i = 0; arr != null && i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null || !o.optBoolean("routine")) continue;
            String folder = o.optString("folder", "");
            labels.add("Routine  ·  " + o.optString("title", "Untitled") + (folder.isEmpty() ? "" : "   (in " + folder + ")"));
            keys.add("list:" + o.optString("id"));
        }
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        final int id = getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish();
            return;
        }
        setResult(RESULT_CANCELED, new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id));
        JSONObject snap = Store.snap(this);
        final List<String> labels = new ArrayList<>();
        final List<String> keys = new ArrayList<>();
        labels.add("Phone  ·  Screen time");
        keys.add("screen:");
        add(labels, keys, snap.optJSONArray("lists"), "List", "list", "title", false);
        add(labels, keys, snap.optJSONArray("lists"), "Goal list", "list", "title", true);
        addRoutine(labels, keys, snap.optJSONArray("lists"));
        add(labels, keys, snap.optJSONArray("timers"), "Timer", "timer", "title", null);
        add(labels, keys, snap.optJSONArray("notes"), "Note", "note", "title", null);
        add(labels, keys, snap.optJSONArray("folders"), "Folder", "folder", "name", null);
        if (labels.size() == 1) {
            Toast.makeText(this, "Open Pocket Desk once so your lists and notes show up here", Toast.LENGTH_LONG).show();
        }
        setTitle("What should this widget show?");
        ListView lv = new ListView(this);
        lv.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, labels));
        lv.setOnItemClickListener((p, v, pos, rid) -> {
            Store.setWidgetPref(this, id, keys.get(pos));
            AppWidgetManager m = AppWidgetManager.getInstance(this);
            PocketWidget.render(this, m, id);
            m.notifyAppWidgetViewDataChanged(id, R.id.w_list);
            m.notifyAppWidgetViewDataChanged(id, R.id.w_flist);
            setResult(RESULT_OK, new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id));
            finish();
        });
        setContentView(lv);
    }
}
