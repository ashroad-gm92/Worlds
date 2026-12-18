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

/** Shown when a widget is added: pick what it shows, by name. Folders open to show what is inside. */
public class ConfigActivity extends Activity {
    private int widgetId;
    private JSONObject snap;
    private final List<String> labels = new ArrayList<>();
    private final List<String> keys = new ArrayList<>();
    private ListView lv;
    private String openFolder = null;

    private static String kindLabel(JSONObject o, String kind) {
        if (kind.equals("list")) return o.optBoolean("routine") ? "Routine" : o.optBoolean("goal") ? "Goals" : "To-do";
        if (kind.equals("timer")) return "Countdown";
        return "Note";
    }

    /** Adds items of one kind whose folder id equals fid ("" means outside any folder). */
    private void addItems(JSONArray arr, String kind, String fid) {
        for (int i = 0; arr != null && i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null || !o.optString("fid", "").equals(fid)) continue;
            labels.add(kindLabel(o, kind) + "  ·  " + o.optString("title", "Untitled"));
            keys.add(kind + ":" + o.optString("id"));
        }
    }

    private void show() {
        labels.clear();
        keys.clear();
        if (openFolder == null) {
            labels.add("Phone  ·  Screen time");
            keys.add("screen:");
            addItems(snap.optJSONArray("lists"), "list", "");
            addItems(snap.optJSONArray("timers"), "timer", "");
            addItems(snap.optJSONArray("notes"), "note", "");
            JSONArray fs = snap.optJSONArray("folders");
            for (int i = 0; fs != null && i < fs.length(); i++) {
                JSONObject f = fs.optJSONObject(i);
                if (f == null) continue;
                labels.add("Folder  ·  " + f.optString("name", "Folder") + "   ›");
                keys.add("open:" + f.optString("id"));
            }
            setTitle("What should this widget show?");
        } else {
            JSONObject f = Store.findById(snap.optJSONArray("folders"), openFolder);
            labels.add("‹  Back");
            keys.add("back:");
            labels.add("Show the whole folder");
            keys.add("folder:" + openFolder);
            addItems(snap.optJSONArray("lists"), "list", openFolder);
            addItems(snap.optJSONArray("timers"), "timer", openFolder);
            addItems(snap.optJSONArray("notes"), "note", openFolder);
            setTitle(f == null ? "Folder" : f.optString("name", "Folder"));
        }
        lv.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, new ArrayList<>(labels)));
    }

    private void choose(String key) {
        Store.setWidgetPref(this, widgetId, key);
        AppWidgetManager m = AppWidgetManager.getInstance(this);
        PocketWidget.render(this, m, widgetId);
        m.notifyAppWidgetViewDataChanged(widgetId, R.id.w_list);
        m.notifyAppWidgetViewDataChanged(widgetId, R.id.w_flist);
        setResult(RESULT_OK, new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId));
        finish();
    }

    @Override
    public void onBackPressed() {
        if (openFolder != null) {
            openFolder = null;
            show();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        widgetId = getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish();
            return;
        }
        setResult(RESULT_CANCELED, new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId));
        snap = Store.snap(this);
        if (snap.optJSONArray("lists") == null && snap.optJSONArray("folders") == null) {
            Toast.makeText(this, "Open Helm once so your lists and notes show up here", Toast.LENGTH_LONG).show();
        }
        lv = new ListView(this);
        lv.setOnItemClickListener((p, v, pos, rid) -> {
            String k = keys.get(pos);
            if (k.startsWith("open:")) {
                openFolder = k.substring(5);
                show();
            } else if (k.startsWith("back:")) {
                openFolder = null;
                show();
            } else {
                choose(k);
            }
        });
        setContentView(lv);
        show();
    }
}
