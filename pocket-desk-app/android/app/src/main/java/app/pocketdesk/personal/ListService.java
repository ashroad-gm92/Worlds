package app.pocketdesk.personal;

import android.content.Context;
import android.content.Intent;
import android.appwidget.AppWidgetManager;
import android.graphics.Color;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** Feeds the scrolling lists inside the widget (tasks of a list, or items of a folder). */
public class ListService extends RemoteViewsService {
    @Override
    public RemoteViewsFactory onGetViewFactory(Intent intent) {
        return new Factory(getApplicationContext(),
                intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0),
                "folder".equals(intent.getStringExtra("kind")));
    }

    static class Factory implements RemoteViewsFactory {
        final Context c;
        final int id;
        final boolean folder;
        List<JSONObject> rows = new ArrayList<>();
        String listId = "";
        boolean goal = false;

        Factory(Context c, int id, boolean folder) {
            this.c = c;
            this.id = id;
            this.folder = folder;
        }

        @Override public void onCreate() { }

        @Override
        public void onDataSetChanged() {
            rows = new ArrayList<>();
            String pref = Store.widgetPref(c, id);
            int ix = pref.indexOf(':');
            if (ix < 0) return;
            String key = pref.substring(ix + 1);
            JSONObject snap = Store.snap(c);
            if (folder) {
                JSONObject f = Store.findById(snap.optJSONArray("folders"), key);
                JSONArray items = f == null ? null : f.optJSONArray("items");
                for (int i = 0; items != null && i < items.length(); i++) {
                    JSONObject o = items.optJSONObject(i);
                    if (o != null) rows.add(o);
                }
            } else {
                JSONObject l = Store.findById(snap.optJSONArray("lists"), key);
                listId = key;
                goal = l != null && l.optBoolean("goal");
                rows = Store.openRows(l);
            }
        }

        @Override public void onDestroy() { }

        @Override public int getCount() { return rows.size(); }

        @Override
        public RemoteViews getViewAt(int i) {
            if (i < 0 || i >= rows.size()) return null;
            JSONObject r = rows.get(i);
            if (folder) {
                RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.widget_folder_row);
                String type = r.optString("type");
                String tag = type.equals("list") ? (r.optBoolean("goal") ? "Goal list" : "List")
                        : type.equals("note") ? "Note" : type.equals("journal") ? "Journal" : type.equals("timer") ? "Timer" : type;
                rv.setTextViewText(R.id.r_type, tag);
                rv.setTextViewText(R.id.r_text, r.optString("title", "Untitled"));
                rv.setOnClickFillInIntent(R.id.r_root, new Intent());
                return rv;
            }
            RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.widget_check_row);
            rv.setTextViewText(R.id.r_text, r.optString("text"));
            if (goal && !r.isNull("due")) {
                int n = Store.daysLeft(r.optString("due"));
                rv.setTextViewText(R.id.r_chip, Store.dueLabel(n));
                rv.setTextColor(R.id.r_chip, c.getColor(n < 0 ? R.color.pd_red : R.color.pd_blue));
                rv.setViewVisibility(R.id.r_chip, android.view.View.VISIBLE);
            } else {
                rv.setViewVisibility(R.id.r_chip, android.view.View.GONE);
            }
            Intent fill = new Intent();
            fill.putExtra("list", listId);
            fill.putExtra("row", r.optString("id"));
            rv.setOnClickFillInIntent(R.id.r_root, fill);
            return rv;
        }

        @Override public RemoteViews getLoadingView() { return null; }
        @Override public int getViewTypeCount() { return 1; }
        @Override public long getItemId(int i) { return i < rows.size() ? rows.get(i).optString("id").hashCode() : i; }
        @Override public boolean hasStableIds() { return true; }
    }
}
