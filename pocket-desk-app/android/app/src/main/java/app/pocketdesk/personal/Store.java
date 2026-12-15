package app.pocketdesk.personal;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import java.util.Calendar;
import org.json.JSONObject;

/** Shared helpers: widget data storage, date maths, tap intents. */
public class Store {
    static final String PREFS = "pocketdesk";

    static JSONObject read(Context c) {
        try {
            String s = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("widget", "{}");
            return new JSONObject(s);
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    static PendingIntent openApp(Context c) {
        Intent i = new Intent(c, MainActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(c, 0, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    static long addYM(Calendar a, int y, int m) {
        Calendar r = (Calendar) a.clone();
        r.set(Calendar.DAY_OF_MONTH, 1);
        r.add(Calendar.YEAR, y);
        r.add(Calendar.MONTH, m);
        int dim = r.getActualMaximum(Calendar.DAY_OF_MONTH);
        r.set(Calendar.DAY_OF_MONTH, Math.min(a.get(Calendar.DAY_OF_MONTH), dim));
        return r.getTimeInMillis();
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
        long d = rest / 86400000L; rest -= d * 86400000L;
        long h = rest / 3600000L; rest -= h * 3600000L;
        long mi = rest / 60000L;
        return new long[]{y, m, d, h, mi};
    }

    static String dur(long sec) {
        long h = sec / 3600, m = (sec % 3600) / 60;
        if (h > 0) return h + "h " + m + "m";
        if (m > 0) return m + "m";
        return sec + "s";
    }
}
