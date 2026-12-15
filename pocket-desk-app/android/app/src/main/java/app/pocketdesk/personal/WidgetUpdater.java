package app.pocketdesk.personal;

import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;

public class WidgetUpdater {
    public static void updateAll(Context c) {
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            for (int id : m.getAppWidgetIds(new ComponentName(c, CountdownWidget.class))) CountdownWidget.render(c, m, id);
            for (int id : m.getAppWidgetIds(new ComponentName(c, ChecklistWidget.class))) ChecklistWidget.render(c, m, id);
            for (int id : m.getAppWidgetIds(new ComponentName(c, ScreenTimeWidget.class))) ScreenTimeWidget.render(c, m, id);
        } catch (Exception ignored) {
        }
    }
}
