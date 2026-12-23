package app.pocketdesk.personal;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import org.json.JSONArray;
import org.json.JSONObject;

/** Shared storage and helpers for the Home Screen widget. */
public class Store {
    static final String PREFS = "pocketdesk";

    static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /* ---- snapshot of the app data (sent by the web layer on every save) ---- */
    static synchronized JSONObject snap(Context c) {
        try {
            return new JSONObject(sp(c).getString("snap", "{}"));
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    static synchronized void saveSnap(Context c, String json) {
        sp(c).edit().putString("snap", json).apply();
    }

    /* ---- changes made from the widget, waiting for the app to pick them up ---- */
    static synchronized JSONArray readOps(Context c) {
        try {
            return new JSONArray(sp(c).getString("ops", "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    static synchronized JSONArray takeOps(Context c) {
        JSONArray a = readOps(c);
        sp(c).edit().remove("ops").apply();
        return a;
    }

    private static void pushOp(Context c, JSONObject op) {
        JSONArray a = readOps(c);
        a.put(op);
        sp(c).edit().putString("ops", a.toString()).apply();
    }

    /* ---- what each widget instance shows, e.g. "list:abc" ---- */
    static String widgetPref(Context c, int id) {
        return sp(c).getString("w" + id, "");
    }

    static void setWidgetPref(Context c, int id, String v) {
        sp(c).edit().putString("w" + id, v).apply();
    }

    static void clearWidgetPref(Context c, int id) {
        sp(c).edit().remove("w" + id).apply();
    }

    static JSONObject findById(JSONArray arr, String id) {
        if (arr == null || id == null) return null;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null && id.equals(o.optString("id"))) return o;
        }
        return null;
    }

    static String newId() {
        return Long.toString(System.nanoTime(), 36) + Integer.toString((int) (Math.random() * 46656), 36);
    }

    static synchronized boolean toggleRow(Context c, String listId, String rowId) {
        try {
            JSONObject s = snap(c);
            JSONObject l = findById(s.optJSONArray("lists"), listId);
            if (l == null) return false;
            JSONObject r = findById(l.optJSONArray("rows"), rowId);
            if (r == null) return false;
            boolean routine = l.optBoolean("routine", false);
            boolean done = !rowDone(l, r);
            long now = System.currentTimeMillis();
            r.put("done", done);
            if (routine) r.put("doneDay", done ? (Object) dateKey(Calendar.getInstance()) : JSONObject.NULL);
            r.put("doneAt", done ? (Object) now : JSONObject.NULL);
            saveSnap(c, s.toString());
            JSONObject op = new JSONObject();
            op.put("t", "toggle");
            op.put("list", listId);
            op.put("row", rowId);
            op.put("done", done);
            op.put("ts", now);
            pushOp(c, op);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    static synchronized boolean addRow(Context c, String listId, String text, String due) {
        try {
            JSONObject s = snap(c);
            JSONObject l = findById(s.optJSONArray("lists"), listId);
            if (l == null) return false;
            JSONArray rows = l.optJSONArray("rows");
            if (rows == null) {
                rows = new JSONArray();
                l.put("rows", rows);
            }
            long now = System.currentTimeMillis();
            String id = newId();
            JSONObject r = new JSONObject();
            r.put("id", id);
            r.put("text", text);
            r.put("done", false);
            r.put("due", due == null ? JSONObject.NULL : due);
            r.put("created", now);
            r.put("doneAt", JSONObject.NULL);
            rows.put(r);
            saveSnap(c, s.toString());
            JSONObject row = new JSONObject();
            row.put("id", id);
            row.put("text", text);
            row.put("created", now);
            row.put("due", due == null ? JSONObject.NULL : due);
            JSONObject op = new JSONObject();
            op.put("t", "add");
            op.put("list", listId);
            op.put("row", row);
            op.put("ts", now);
            pushOp(c, op);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    static synchronized boolean editRow(Context c, String listId, String rowId, String text, String due) {
        try {
            JSONObject s = snap(c);
            JSONObject l = findById(s.optJSONArray("lists"), listId);
            if (l == null) return false;
            JSONObject r = findById(l.optJSONArray("rows"), rowId);
            if (r == null) return false;
            r.put("text", text);
            r.put("due", due == null ? JSONObject.NULL : due);
            saveSnap(c, s.toString());
            JSONObject op = new JSONObject();
            op.put("t", "edit");
            op.put("list", listId);
            op.put("row", rowId);
            op.put("text", text);
            op.put("due", due == null ? JSONObject.NULL : due);
            op.put("ts", System.currentTimeMillis());
            pushOp(c, op);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    static synchronized boolean deleteRow(Context c, String listId, String rowId) {
        try {
            JSONObject s = snap(c);
            JSONObject l = findById(s.optJSONArray("lists"), listId);
            if (l == null) return false;
            JSONArray rows = l.optJSONArray("rows");
            JSONArray keep = new JSONArray();
            for (int i = 0; rows != null && i < rows.length(); i++) {
                JSONObject r = rows.optJSONObject(i);
                if (r != null && !rowId.equals(r.optString("id"))) keep.put(r);
            }
            l.put("rows", keep);
            saveSnap(c, s.toString());
            JSONObject op = new JSONObject();
            op.put("t", "del");
            op.put("list", listId);
            op.put("row", rowId);
            op.put("ts", System.currentTimeMillis());
            pushOp(c, op);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** A routine task counts as done only if it was ticked today. */
    static boolean rowDone(JSONObject list, JSONObject r) {
        if (list != null && list.optBoolean("routine", false)) {
            return dateKey(Calendar.getInstance()).equals(r.optString("doneDay", ""));
        }
        return r.optBoolean("done", false);
    }

    /** Open tasks of a list: oldest first; goals by days left. */
    static List<JSONObject> openRows(JSONObject list) {
        List<JSONObject> out = new ArrayList<>();
        JSONArray rows = list == null ? null : list.optJSONArray("rows");
        if (rows != null) {
            for (int i = 0; i < rows.length(); i++) {
                JSONObject r = rows.optJSONObject(i);
                if (r != null && !rowDone(list, r)) out.add(r);
            }
        }
        final boolean goal = list != null && list.optBoolean("goal", false);
        java.util.Collections.sort(out, (a, b) -> {
            if (goal) {
                String da = a.isNull("due") ? "9999" : a.optString("due", "9999");
                String db = b.isNull("due") ? "9999" : b.optString("due", "9999");
                int c = da.compareTo(db);
                if (c != 0) return c;
            }
            return Long.compare(a.optLong("created"), b.optLong("created"));
        });
        return out;
    }

    /* ---- days for goal tasks ---- */
    static String dateKey(Calendar c) {
        return String.format(Locale.US, "%04d-%02d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
    }

    static String dueKey(int days) {
        Calendar c = Calendar.getInstance();
        c.add(Calendar.DAY_OF_YEAR, days);
        return dateKey(c);
    }

    static long dayNum(String key) {
        String[] p = key.split("-");
        Calendar c = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        c.clear();
        c.set(Integer.parseInt(p[0]), Integer.parseInt(p[1]) - 1, Integer.parseInt(p[2]));
        return c.getTimeInMillis() / 86400000L;
    }

    static int daysLeft(String due) {
        return (int) (dayNum(due) - dayNum(dateKey(Calendar.getInstance())));
    }

    static String dueLabel(int n) {
        if (n < 0) return (-n) + "d late";
        if (n == 0) return "Today";
        return n + "d left";
    }

    /* ---- countdown text ---- */
    static long addYM(Calendar a, int y, int m) {
        Calendar r = (Calendar) a.clone();
        r.set(Calendar.DAY_OF_MONTH, 1);
        r.add(Calendar.YEAR, y);
        r.add(Calendar.MONTH, m);
        int dim = r.getActualMaximum(Calendar.DAY_OF_MONTH);
        r.set(Calendar.DAY_OF_MONTH, Math.min(a.get(Calendar.DAY_OF_MONTH), dim));
        return r.getTimeInMillis();
    }

    /** Next time a repeating countdown happens (anchor itself when it does not repeat or is still ahead). */
    static long nextTarget(long anchor, String repeat) {
        long now = System.currentTimeMillis();
        if (repeat == null || repeat.isEmpty() || anchor > now) return anchor;
        Calendar a = Calendar.getInstance();
        a.setTimeInMillis(anchor);
        long cur = anchor;
        for (int n = 1; cur <= now && n < 200000; n++) {
            if (repeat.equals("day")) {
                Calendar c = (Calendar) a.clone();
                c.add(Calendar.DAY_OF_YEAR, n);
                cur = c.getTimeInMillis();
            } else if (repeat.equals("week")) {
                Calendar c = (Calendar) a.clone();
                c.add(Calendar.DAY_OF_YEAR, 7 * n);
                cur = c.getTimeInMillis();
            } else if (repeat.equals("month")) {
                cur = addYM(a, 0, n);
            } else if (repeat.equals("year")) {
                cur = addYM(a, n, 0);
            } else {
                return anchor;
            }
        }
        return cur;
    }

    static String repeatWord(String repeat) {
        return repeat.equals("day") ? "every day" : repeat.equals("week") ? "every week"
                : repeat.equals("month") ? "every month" : repeat.equals("year") ? "every year" : "";
    }

    /** Calendar-aware difference: {years, months, days, hours, minutes}. */
    static long[] breakdown(long aMs, long bMs) {
        Calendar a = Calendar.getInstance();
        a.setTimeInMillis(aMs);
        Calendar b = Calendar.getInstance();
        b.setTimeInMillis(bMs);
        int y = b.get(Calendar.YEAR) - a.get(Calendar.YEAR);
        while (y > 0 && addYM(a, y, 0) > bMs) y--;
        int m = 0;
        while (m < 11 && addYM(a, y, m + 1) <= bMs) m++;
        long rest = Math.max(0, bMs - addYM(a, y, m));
        long d = rest / 86400000L;
        rest -= d * 86400000L;
        long h = rest / 3600000L;
        rest -= h * 3600000L;
        long mi = rest / 60000L;
        return new long[]{y, m, d, h, mi};
    }

    private static void part(List<String> l, long n, String unit) {
        if (n > 0) l.add(n + " " + unit + (n == 1 ? "" : "s"));
    }

    private static String join(List<String> l, int max) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < l.size() && i < max; i++) {
            if (i > 0) sb.append(", ");
            sb.append(l.get(i));
        }
        return sb.toString();
    }

    /** Two short lines such as "2 weeks, 1 day" and "10 hours". */
    static String countdownText(long target) {
        long now = System.currentTimeMillis();
        long[] p = target <= now ? breakdown(target, now) : breakdown(now, target);
        List<String> big = new ArrayList<>();
        part(big, p[0], "year");
        part(big, p[1], "month");
        part(big, p[2] / 7, "week");
        part(big, p[2] % 7, "day");
        List<String> small = new ArrayList<>();
        part(small, p[3], "hour");
        part(small, p[4], "minute");
        if (big.isEmpty()) return small.isEmpty() ? "Now" : join(small, 2);
        String l2 = join(small, 1);
        return l2.isEmpty() ? join(big, 2) : join(big, 2) + "\n" + l2;
    }

    static String dur(long sec) {
        long h = sec / 3600, m = (sec % 3600) / 60;
        if (h > 0) return h + "h " + m + "m";
        if (m > 0) return m + "m";
        return sec + "s";
    }

    static PendingIntent openApp(Context c) {
        Intent i = new Intent(c, MainActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(c, 0, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }
}
