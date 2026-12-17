package app.pocketdesk.personal;

import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;

public class WidgetUpdater {
    /** Redraws every Pocket Desk widget from the latest data. */
    public static void updateAll(Context c) {
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            for (int id : m.getAppWidgetIds(new ComponentName(c, PocketWidget.class))) {
                PocketWidget.render(c, m, id);
                m.notifyAppWidgetViewDataChanged(id, R.id.w_list);
                m.notifyAppWidgetViewDataChanged(id, R.id.w_flist);
            }
        } catch (Exception ignored) {
        }
    }
}
