package app.pocketdesk.personal;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;
import android.view.View;
import android.widget.RemoteViews;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class ScreenTimeWidget extends AppWidgetProvider {
    static final int[] APPS = {R.id.w_r0, R.id.w_r1, R.id.w_r2};

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) render(c, m, id);
    }

    static void render(Context c, AppWidgetManager m, int id) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_screentime);
        int shown = 0;
        if (UsageHelper.hasAccess(c)) {
            try {
                Set<String> ex = UsageHelper.excluded(c);
                long now = System.currentTimeMillis();
                Map<String, Long> map = UsageHelper.perApp(c, UsageHelper.dayStart(0), now);
                v.setTextViewText(R.id.w_big, Store.dur(UsageHelper.totalSeconds(map, ex)));
                v.setTextViewText(R.id.w_small, "Phone screen time today");
                List<Map.Entry<String, Long>> top = UsageHelper.top(map, ex, APPS.length);
                for (Map.Entry<String, Long> e : top) {
                    v.setTextViewText(APPS[shown], UsageHelper.label(c, e.getKey()) + "  " + Store.dur(e.getValue() / 1000));
                    v.setViewVisibility(APPS[shown], View.VISIBLE);
                    shown++;
                }
            } catch (Exception e) {
                v.setTextViewText(R.id.w_big, "--");
                v.setTextViewText(R.id.w_small, "Could not read usage");
            }
            v.setOnClickPendingIntent(R.id.w_root, Store.openApp(c));
        } else {
            v.setTextViewText(R.id.w_big, "Allow access");
            v.setTextViewText(R.id.w_small, "Tap, then turn on Pocket Desk under Usage access");
            Intent i = new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            v.setOnClickPendingIntent(R.id.w_root,
                    PendingIntent.getActivity(c, 1, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        }
        for (int i = shown; i < APPS.length; i++) v.setViewVisibility(APPS[i], View.GONE);
        m.updateAppWidget(id, v);
    }
}
