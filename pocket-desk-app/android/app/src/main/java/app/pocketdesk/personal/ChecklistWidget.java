package app.pocketdesk.personal;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.view.View;
import android.widget.RemoteViews;
import org.json.JSONArray;
import org.json.JSONObject;

public class ChecklistWidget extends AppWidgetProvider {
    static final int[] ROWS = {R.id.w_r0, R.id.w_r1, R.id.w_r2, R.id.w_r3, R.id.w_r4};

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) render(c, m, id);
    }

    static void render(Context c, AppWidgetManager m, int id) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_checklist);
        String title = "No lists yet";
        String foot = "Create a list in Pocket Desk";
        int shown = 0;
        try {
            JSONObject l = Store.read(c).optJSONObject("list");
            if (l != null) {
                title = l.getString("title");
                JSONArray rows = l.optJSONArray("rows");
                int total = l.optInt("total"), done = l.optInt("done");
                for (int i = 0; rows != null && i < rows.length() && i < ROWS.length; i++) {
                    v.setTextViewText(ROWS[i], "☐  " + rows.getString(i));
                    v.setViewVisibility(ROWS[i], View.VISIBLE);
                    shown++;
                }
                foot = total == 0 ? "Empty list" : (shown == 0 ? "All done  ·  " : "") + done + " of " + total + " done";
            }
        } catch (Exception ignored) {
        }
        for (int i = shown; i < ROWS.length; i++) v.setViewVisibility(ROWS[i], View.GONE);
        v.setTextViewText(R.id.w_title, title.isEmpty() ? "Untitled" : title);
        v.setTextViewText(R.id.w_small, foot);
        v.setOnClickPendingIntent(R.id.w_root, Store.openApp(c));
        m.updateAppWidget(id, v);
    }
}
