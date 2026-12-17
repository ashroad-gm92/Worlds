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

/** Phone-wide app usage from UsageStatsManager (needs Usage access). */
public class UsageHelper {
    // Event types (numeric so they work on every Android version)
    private static final int RESUMED = 1, PAUSED = 2, STOPPED = 23, SCREEN_OFF = 16, SHUTDOWN = 26;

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

    /**
     * Foreground milliseconds per package between start and end.
     * A session ends when the app pauses, when the screen turns off, or at shutdown,
     * so apps left "open" behind a locked screen are not counted.
     */
    public static Map<String, Long> perApp(Context c, long start, long end) {
        Map<String, Long> res = new HashMap<>();
        UsageStatsManager m = (UsageStatsManager) c.getSystemService(Context.USAGE_STATS_SERVICE);
        UsageEvents ev = m.queryEvents(start - 12L * 3600000L, end);
        Map<String, Set<String>> acts = new HashMap<>();
        Map<String, Long> since = new HashMap<>();
        UsageEvents.Event e = new UsageEvents.Event();
        while (ev.hasNextEvent()) {
            ev.getNextEvent(e);
            String p = e.getPackageName();
            int t = e.getEventType();
            long ts = e.getTimeStamp();
            String cls = e.getClassName() == null ? "" : e.getClassName();
            if (t == RESUMED) {
                Set<String> s = acts.get(p);
                if (s == null) {
                    s = new HashSet<>();
                    acts.put(p, s);
                }
                if (s.isEmpty()) since.put(p, ts);
                s.add(cls);
            } else if (t == PAUSED || t == STOPPED) {
                Set<String> s = acts.get(p);
                if (s != null) {
                    s.remove(cls);
                    if (s.isEmpty()) close(res, since, p, ts, start, end);
                }
            } else if (t == SCREEN_OFF || t == SHUTDOWN) {
                for (String pk : new ArrayList<>(since.keySet())) close(res, since, pk, ts, start, end);
                acts.clear();
            }
        }
        for (String pk : new ArrayList<>(since.keySet())) close(res, since, pk, end, start, end);
        return res;
    }

    private static void close(Map<String, Long> res, Map<String, Long> since, String pk, long ts, long start, long end) {
        Long s = since.remove(pk);
        if (s == null) return;
        long a = Math.max(s, start), b = Math.min(ts, end);
        if (b > a) {
            Long old = res.get(pk);
            res.put(pk, (old == null ? 0L : old) + (b - a));
        }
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
        s.add("android");
        s.add("com.android.systemui");
        s.add("com.android.permissioncontroller");
        s.add("com.google.android.permissioncontroller");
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

    /** App name, or a readable guess from the package name if Android hides it. */
    public static String label(Context c, String pkg) {
        try {
            PackageManager pm = c.getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (Exception e) {
            String[] parts = pkg.split("\\.");
            String last = parts[parts.length - 1].replace('_', ' ');
            return last.isEmpty() ? pkg : last.substring(0, 1).toUpperCase() + last.substring(1);
        }
    }
}
