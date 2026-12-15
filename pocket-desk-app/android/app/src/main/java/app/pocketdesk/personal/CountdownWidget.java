package app.pocketdesk.personal;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.widget.RemoteViews;
import java.text.DateFormat;
import java.util.Date;
import org.json.JSONObject;

public class CountdownWidget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) render(c, m, id);
    }

    static void render(Context c, AppWidgetManager m, int id) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_countdown);
        String title = "No countdown yet";
        String big = "Open Pocket Desk";
        String small = "Add a countdown in the Countdowns tab";
        try {
            JSONObject t = Store.read(c).optJSONObject("timer");
            if (t != null) {
                title = t.getString("title");
                long target = t.getLong("target");
                long now = System.currentTimeMillis();
                boolean past = target <= now;
                long[] p = past ? Store.breakdown(target, now) : Store.breakdown(now, target);
                String s = (p[0] > 0 ? p[0] + "y " : "") + ((p[0] > 0 || p[1] > 0) ? p[1] + "m " : "") + p[2] + "d";
                big = past ? "Reached" : s;
                small = (past ? s + " ago" : p[3] + "h " + p[4] + "m more") + "  ·  "
                        + DateFormat.getDateInstance(DateFormat.MEDIUM).format(new Date(target));
            }
        } catch (Exception ignored) {
        }
        v.setTextViewText(R.id.w_title, title);
        v.setTextViewText(R.id.w_big, big);
        v.setTextViewText(R.id.w_small, small);
        v.setOnClickPendingIntent(R.id.w_root, Store.openApp(c));
        m.updateAppWidget(id, v);
    }
}
