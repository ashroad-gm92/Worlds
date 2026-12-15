package app.pocketdesk.personal;

import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Process;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Reads phone-wide app usage through UsageStatsManager (needs Usage access). */
public class UsageHelper {

    public static boolean hasAccess(Context c) {
        try {
            AppOpsManager ops = (AppOpsManager) c.getSystemService(Context.APP_OPS_SERVICE);
            int mode = ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.getPackageName());
            if (mode == AppOpsManager.MODE_DEFAULT) {
                return c.checkCallingOrSelfPermission("android.permission.PACKAGE_USAGE_STATS") == PackageManager.PERMISSION_GRANTED;
            }
            return mode == AppOpsManager.MODE_ALLOWED;
        } catch (Exception e) {
            return false;
        }
    }

    /** Foreground milliseconds per package between start and end. */
    @SuppressWarnings("deprecation")
    public static Map<String, Long> perApp(Context c, long start, long end) {
        Map<String, Long> res = new HashMap<>();
        UsageStatsManager m = (UsageStatsManager) c.getSystemService(Context.USAGE_STATS_SERVICE);
        UsageEvents ev = m.queryEvents(start, end);
        Map<String, Long> open = new HashMap<>();
        UsageEvents.Event e = new UsageEvents.Event();
        while (ev.hasNextEvent()) {
            ev.getNextEvent(e);
            String p = e.getPackageName();
            int t = e.getEventType();
            long ts = e.getTimeStamp();
            if (t == UsageEvents.Event.MOVE_TO_FOREGROUND) {
                if (!open.containsKey(p)) open.put(p, ts);
            } else if (t == UsageEvents.Event.MOVE_TO_BACKGROUND) {
                Long s = open.remove(p);
                if (s != null && ts > s) res.merge(p, ts - s, Long::sum);
            }
        }
        for (Map.Entry<String, Long> o : open.entrySet()) {
            if (end > o.getValue()) res.merge(o.getKey(), end - o.getValue(), Long::sum);
        }
        return res;
    }

    public static Set<String> excluded(Context c) {
        Set<String> s = new HashSet<>();
        try {
            Intent i = new Intent(Intent.ACTION_MAIN);
            i.addCategory(Intent.CATEGORY_HOME);
            for (ResolveInfo r : c.getPackageManager().queryIntentActivities(i, 0)) {
                s.add(r.activityInfo.packageName);
            }
        } catch (Exception ignored) {
        }
        s.add("com.android.systemui");
        return s;
    }

    public static long dayStart(int daysAgo) {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        cal.add(Calendar.DAY_OF_YEAR, -daysAgo);
        return cal.getTimeInMillis();
    }

    public static long totalSeconds(Map<String, Long> m, Set<String> ex) {
        long t = 0;
        for (Map.Entry<String, Long> e : m.entrySet()) if (!ex.contains(e.getKey())) t += e.getValue();
        return t / 1000;
    }

    public static List<Map.Entry<String, Long>> top(Map<String, Long> m, Set<String> ex, int n) {
        List<Map.Entry<String, Long>> l = new ArrayList<>();
        for (Map.Entry<String, Long> e : m.entrySet()) if (!ex.contains(e.getKey()) && e.getValue() >= 1000) l.add(e);
        Collections.sort(l, (a, b) -> Long.compare(b.getValue(), a.getValue()));
        return l.size() > n ? l.subList(0, n) : l;
    }

    public static String label(Context c, String pkg) {
        try {
            PackageManager pm = c.getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (Exception e) {
            return pkg;
        }
    }
}
