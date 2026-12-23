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
                intent.getStringExtra("kind"));
    }

    static class Factory implements RemoteViewsFactory {
        final Context c;
        final int id;
        final boolean folder;
        final boolean screen;
        List<String[]> apps = new ArrayList<>();
        List<JSONObject> rows = new ArrayList<>();
        String listId = "";
        boolean goal = false;

        Factory(Context c, int id, String kind) {
            this.c = c;
            this.id = id;
            this.folder = "folder".equals(kind);
            this.screen = "screen".equals(kind);
        }

        @Override public void onCreate() { }

        @Override
        public void onDataSetChanged() {
            rows = new ArrayList<>();
            apps = new ArrayList<>();
            if (screen) {
                try {
                    if (!UsageHelper.hasAccess(c)) return;
                    java.util.Set<String> ex = UsageHelper.excluded(c);
                    java.util.Map<String, Long> map = UsageHelper.perApp(c, UsageHelper.dayStart(0), System.currentTimeMillis());
                    for (java.util.Map.Entry<String, Long> e : UsageHelper.top(map, ex, 15)) {
                        apps.add(new String[]{UsageHelper.label(c, e.getKey()), Store.dur(e.getValue() / 1000)});
                    }
                } catch (Exception ignored) {
                }
                return;
            }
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

        @Override public int getCount() { return screen ? apps.size() : rows.size(); }

        @Override
        public RemoteViews getViewAt(int i) {
            if (screen) {
                if (i < 0 || i >= apps.size()) return null;
                RemoteViews sv = new RemoteViews(c.getPackageName(), R.layout.widget_app_row);
                sv.setTextViewText(R.id.r_name, apps.get(i)[0]);
                sv.setTextViewText(R.id.r_dur, apps.get(i)[1]);
                sv.setOnClickFillInIntent(R.id.r_root, new Intent());
                return sv;
            }
            if (i < 0 || i >= rows.size()) return null;
            JSONObject r = rows.get(i);
            if (folder) {
                RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.widget_folder_row);
                String type = r.optString("type");
                String tag = type.equals("list") ? (r.optBoolean("routine") ? "Routine" : r.optBoolean("goal") ? "Goals" : "To-do")
                        : type.equals("note") ? "Note" : type.equals("journal") ? "Journal" : type.equals("timer") ? "Countdown" : type;
                rv.setTextViewText(R.id.r_type, tag);
                rv.setTextViewText(R.id.r_text, r.optString("title", "Untitled"));
                rv.setOnClickFillInIntent(R.id.r_root, new Intent());
                return rv;
            }
            RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.widget_check_row);
            rv.setTextViewText(R.id.r_text, r.optString("text"));
            if (goal && !r.isNull("due")) {
                int n = Store.daysLeft(r.optString("due"));
                rv.setTextViewText(R.id.r_chip, (n < 0 ? "\u2715 " : n == 0 ? "! " : "") + Store.dueLabel(n));
                rv.setInt(R.id.r_chip, "setBackgroundResource", n < 0 ? R.color.pd_bad_bg : n == 0 ? R.color.pd_warn_bg : R.color.pd_neu_bg);
                rv.setTextColor(R.id.r_chip, c.getColor(n < 0 ? R.color.pd_bad_fg : n == 0 ? R.color.pd_warn_fg : R.color.pd_neu_fg));
                rv.setViewVisibility(R.id.r_chip, android.view.View.VISIBLE);
            } else {
                rv.setViewVisibility(R.id.r_chip, android.view.View.GONE);
            }
            Intent tick = new Intent();
            tick.putExtra("list", listId);
            tick.putExtra("row", r.optString("id"));
            tick.putExtra("mode", "tick");
            rv.setOnClickFillInIntent(R.id.r_box, tick);
            Intent edit = new Intent();
            edit.putExtra("list", listId);
            edit.putExtra("row", r.optString("id"));
            edit.putExtra("mode", "edit");
            rv.setOnClickFillInIntent(R.id.r_text, edit);
            rv.setOnClickFillInIntent(R.id.r_chip, edit);
            return rv;
        }

        @Override public RemoteViews getLoadingView() { return null; }
        @Override public int getViewTypeCount() { return 1; }
        @Override public long getItemId(int i) { return screen || i >= rows.size() ? i : rows.get(i).optString("id").hashCode(); }
        @Override public boolean hasStableIds() { return !screen; }
    }
}
