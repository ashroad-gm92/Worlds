package app.pocketdesk.personal;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.RemoteViews;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

/** One widget that can show a list, goal list, note, folder, timer or phone screen time. */
public class PocketWidget extends AppWidgetProvider {
    static final String ACT_TOGGLE = "app.pocketdesk.personal.TOGGLE";
    static final String ACT_REFRESH = "app.pocketdesk.personal.REFRESH";
    static final String ACT_TICK = "app.pocketdesk.personal.TICK";
    private static final long TICK_MS = 5 * 60 * 1000L;

    private static PendingIntent tickIntent(Context c) {
        Intent i = new Intent(c, PocketWidget.class).setAction(ACT_TICK);
        return PendingIntent.getBroadcast(c, 7, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** Redraws widgets every 5 minutes while the phone is awake (no wake-ups, so no battery cost when idle). */
    static void scheduleTick(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am != null) am.setInexactRepeating(AlarmManager.RTC, System.currentTimeMillis() + TICK_MS, TICK_MS, tickIntent(c));
    }

    @Override
    public void onEnabled(Context c) {
        scheduleTick(c);
    }

    @Override
    public void onDisabled(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am != null) am.cancel(tickIntent(c));
    }

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        scheduleTick(c);
        for (int id : ids) render(c, m, id);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) {
        render(c, m, id);
    }

    @Override
    public void onDeleted(Context c, int[] ids) {
        for (int id : ids) Store.clearWidgetPref(c, id);
    }

    @Override
    public void onReceive(Context c, Intent i) {
        String a = i.getAction();
        if (ACT_TOGGLE.equals(a)) {
            String list = i.getStringExtra("list");
            if (Store.toggleRow(c, list, i.getStringExtra("row"))) refreshList(c, list);
        } else if (ACT_REFRESH.equals(a) || ACT_TICK.equals(a) || Intent.ACTION_DATE_CHANGED.equals(a)
                || "android.intent.action.TIME_SET".equals(a) || Intent.ACTION_TIMEZONE_CHANGED.equals(a)) {
            WidgetUpdater.updateAll(c);
        } else {
            super.onReceive(c, i);
        }
    }

    /** After a tick on the widget: update counts and list data without redrawing (keeps scroll position). */
    static void refreshList(Context c, String listId) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        JSONObject l = Store.findById(Store.snap(c).optJSONArray("lists"), listId);
        for (int id : m.getAppWidgetIds(new ComponentName(c, PocketWidget.class))) {
            if (!("list:" + listId).equals(Store.widgetPref(c, id))) continue;
            RemoteViews p = new RemoteViews(c.getPackageName(), R.layout.widget_pd);
            p.setTextViewText(R.id.w_foot, listFooter(l));
            p.setTextViewText(R.id.w_empty, listEmpty(l));
            m.partiallyUpdateAppWidget(id, p);
            m.notifyAppWidgetViewDataChanged(id, R.id.w_list);
        }
    }

    static String listFooter(JSONObject l) {
        int open = Store.openRows(l).size();
        JSONArray rows = l == null ? null : l.optJSONArray("rows");
        int total = rows == null ? 0 : rows.length();
        int done = total - open;
        boolean routine = l != null && l.optBoolean("routine");
        return open + (routine ? " left today" : " open") + (done > 0 ? "  ·  " + done + " done" : "");
    }

    static String listEmpty(JSONObject l) {
        JSONArray rows = l == null ? null : l.optJSONArray("rows");
        boolean routine = l != null && l.optBoolean("routine");
        return rows == null || rows.length() == 0 ? "No tasks yet. Tap + to add." : routine ? "All done for today." : "All done.";
    }

    private static PendingIntent pick(Context c, int id) {
        Intent ci = new Intent(c, ConfigActivity.class);
        ci.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
        ci.setData(Uri.parse("pd://config/" + id));
        ci.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(c, 100000 + id, ci, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    static void render(Context c, AppWidgetManager m, int id) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_pd);
        int[] body = {R.id.w_list, R.id.w_flist, R.id.w_empty, R.id.w_text, R.id.w_cd, R.id.w_screen, R.id.w_add, R.id.w_refresh};
        for (int b : body) v.setViewVisibility(b, View.GONE);
        v.setTextViewText(R.id.w_foot, "");
        v.setOnClickPendingIntent(R.id.w_root, Store.openApp(c));

        String pref = Store.widgetPref(c, id);
        int ix = pref.indexOf(':');
        String kind = ix < 0 ? "" : pref.substring(0, ix);
        String key = ix < 0 ? "" : pref.substring(ix + 1);
        JSONObject snap = Store.snap(c);
        boolean ok = false;
        try {
            if (kind.equals("list")) ok = renderList(c, v, id, snap, key);
            else if (kind.equals("folder")) ok = renderFolder(c, v, id, snap, key);
            else if (kind.equals("note")) ok = renderNote(v, snap, key);
            else if (kind.equals("timer")) ok = renderTimer(v, snap, key);
            else if (kind.equals("screen")) ok = renderScreen(c, m, v, id);
        } catch (Exception e) {
            ok = false;
        }
        if (!ok) {
            v.setTextViewText(R.id.w_title, "Helm");
            v.setTextViewText(R.id.w_empty, kind.isEmpty() ? "Tap to choose what to show" : "That item is gone. Tap to choose again.");
            v.setViewVisibility(R.id.w_empty, View.VISIBLE);
            v.setViewVisibility(R.id.w_list, View.GONE);
            v.setOnClickPendingIntent(R.id.w_root, pick(c, id));
            v.setOnClickPendingIntent(R.id.w_empty, pick(c, id));
        }
        m.updateAppWidget(id, v);
    }

    private static boolean renderList(Context c, RemoteViews v, int id, JSONObject snap, String key) {
        JSONObject l = Store.findById(snap.optJSONArray("lists"), key);
        if (l == null) return false;
        v.setTextViewText(R.id.w_title, l.optString("title", "List"));
        Intent svc = new Intent(c, ListService.class);
        svc.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
        svc.putExtra("kind", "list");
        svc.setData(Uri.parse(svc.toUri(Intent.URI_INTENT_SCHEME)));
        v.setRemoteAdapter(R.id.w_list, svc);
        v.setEmptyView(R.id.w_list, R.id.w_empty);
        v.setViewVisibility(R.id.w_list, View.VISIBLE);
        v.setTextViewText(R.id.w_empty, listEmpty(l));
        Intent t = new Intent(c, RowActivity.class);
        t.setData(Uri.parse("pd://row/" + id));
        t.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        v.setPendingIntentTemplate(R.id.w_list, PendingIntent.getActivity(c, id, t, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE));
        Intent a = new Intent(c, QuickAddActivity.class);
        a.putExtra("list", key);
        a.setData(Uri.parse("pd://add/" + id));
        a.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        v.setOnClickPendingIntent(R.id.w_add, PendingIntent.getActivity(c, 200000 + id, a, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        v.setViewVisibility(R.id.w_add, View.VISIBLE);
        v.setTextViewText(R.id.w_foot, listFooter(l));
        return true;
    }

    private static boolean renderFolder(Context c, RemoteViews v, int id, JSONObject snap, String key) {
        JSONObject f = Store.findById(snap.optJSONArray("folders"), key);
        if (f == null) return false;
        v.setTextViewText(R.id.w_title, f.optString("name", "Folder"));
        Intent svc = new Intent(c, ListService.class);
        svc.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
        svc.putExtra("kind", "folder");
        svc.setData(Uri.parse(svc.toUri(Intent.URI_INTENT_SCHEME)));
        v.setRemoteAdapter(R.id.w_flist, svc);
        v.setEmptyView(R.id.w_flist, R.id.w_empty);
        v.setViewVisibility(R.id.w_flist, View.VISIBLE);
        v.setTextViewText(R.id.w_empty, "This folder is empty.");
        v.setPendingIntentTemplate(R.id.w_flist, Store.openApp(c));
        JSONArray items = f.optJSONArray("items");
        int n = items == null ? 0 : items.length();
        v.setTextViewText(R.id.w_foot, n + (n == 1 ? " item" : " items"));
        return true;
    }

    private static boolean renderNote(RemoteViews v, JSONObject snap, String key) {
        JSONObject n = Store.findById(snap.optJSONArray("notes"), key);
        if (n == null) return false;
        v.setTextViewText(R.id.w_title, n.optString("title", "Note"));
        String body = n.optString("body", "").trim();
        v.setTextViewText(R.id.w_text, body.isEmpty() ? "Empty note" : body);
        v.setViewVisibility(R.id.w_text, View.VISIBLE);
        return true;
    }

    private static boolean renderTimer(RemoteViews v, JSONObject snap, String key) {
        JSONObject t = Store.findById(snap.optJSONArray("timers"), key);
        if (t == null) return false;
        String repeat = t.optString("repeat", "");
        long target = repeat.isEmpty() ? t.optLong("target") : Store.nextTarget(t.optLong("anchor", t.optLong("target")), repeat);
        v.setTextViewText(R.id.w_title, t.optString("title", "Timer"));
        v.setTextViewText(R.id.w_cd, Store.countdownText(target));
        v.setViewVisibility(R.id.w_cd, View.VISIBLE);
        String date = java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(new java.util.Date(target));
        v.setTextViewText(R.id.w_foot, (target <= System.currentTimeMillis() ? "Reached " : "") + date
                + (repeat.isEmpty() ? "" : "  ·  repeats " + Store.repeatWord(repeat)));
        return true;
    }

    private static boolean renderScreen(Context c, AppWidgetManager m, RemoteViews v, int id) {
        v.setTextViewText(R.id.w_title, "Screen time");
        v.setViewVisibility(R.id.w_screen, View.VISIBLE);
        v.setViewVisibility(R.id.w_refresh, View.VISIBLE);
        Intent r = new Intent(c, PocketWidget.class);
        r.setAction(ACT_REFRESH);
        r.setData(Uri.parse("pd://refresh/" + id));
        v.setOnClickPendingIntent(R.id.w_refresh, PendingIntent.getBroadcast(c, 300000 + id, r, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        Intent svc = new Intent(c, ListService.class);
        svc.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
        svc.putExtra("kind", "screen");
        svc.setData(Uri.parse(svc.toUri(Intent.URI_INTENT_SCHEME)));
        v.setRemoteAdapter(R.id.w_flist, svc);
        v.setEmptyView(R.id.w_flist, R.id.w_empty);
        v.setViewVisibility(R.id.w_flist, View.VISIBLE);
        v.setPendingIntentTemplate(R.id.w_flist, Store.openApp(c));
        if (!UsageHelper.hasAccess(c)) {
            v.setTextViewText(R.id.w_stbig, "Allow");
            v.setTextViewText(R.id.w_stsub, "Tap to turn on usage access");
            v.setViewVisibility(R.id.w_flist, View.GONE);
            Intent i = new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            v.setOnClickPendingIntent(R.id.w_root, PendingIntent.getActivity(c, 400000 + id, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
            return true;
        }
        Set<String> ex = UsageHelper.excluded(c);
        Map<String, Long> map = UsageHelper.perApp(c, UsageHelper.dayStart(0), System.currentTimeMillis());
        v.setTextViewText(R.id.w_stbig, Store.dur(UsageHelper.totalSeconds(map, ex)));
        v.setTextViewText(R.id.w_stsub, "Phone time today");
        v.setTextViewText(R.id.w_empty, "No app use yet today.");
        return true;
    }
}
