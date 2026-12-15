package app.pocketdesk.personal;

import android.content.Intent;
import android.provider.Settings;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@CapacitorPlugin(name = "DeskBridge")
public class DeskBridgePlugin extends Plugin {

    @PluginMethod
    public void hasUsageAccess(PluginCall call) {
        JSObject r = new JSObject();
        r.put("granted", UsageHelper.hasAccess(getContext()));
        call.resolve(r);
    }

    @PluginMethod
    public void openUsageSettings(PluginCall call) {
        Intent i = new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        getContext().startActivity(i);
        call.resolve();
    }

    /** Last 7 days of phone screen time plus today's top apps. */
    @PluginMethod
    public void getUsage(PluginCall call) {
        JSObject out = new JSObject();
        boolean ok = UsageHelper.hasAccess(getContext());
        out.put("granted", ok);
        if (!ok) {
            call.resolve(out);
            return;
        }
        try {
            Set<String> ex = UsageHelper.excluded(getContext());
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            JSArray days = new JSArray();
            long now = System.currentTimeMillis();
            for (int i = 6; i >= 0; i--) {
                long s = UsageHelper.dayStart(i);
                long e = i == 0 ? now : UsageHelper.dayStart(i - 1);
                Map<String, Long> m = UsageHelper.perApp(getContext(), s, e);
                JSObject d = new JSObject();
                d.put("date", f.format(new Date(s)));
                d.put("sec", UsageHelper.totalSeconds(m, ex));
                days.put(d);
                if (i == 0) {
                    JSArray apps = new JSArray();
                    for (Map.Entry<String, Long> en : UsageHelper.top(m, ex, 8)) {
                        JSObject a = new JSObject();
                        a.put("name", UsageHelper.label(getContext(), en.getKey()));
                        a.put("sec", en.getValue() / 1000);
                        apps.put(a);
                    }
                    out.put("apps", apps);
                }
            }
            out.put("days", days);
            call.resolve(out);
        } catch (Exception e) {
            call.reject("Could not read usage: " + e.getMessage());
        }
    }

    /** The web layer sends the data the Home Screen widgets display. */
    @PluginMethod
    public void saveWidgetData(PluginCall call) {
        String json = call.getString("json", "{}");
        getContext().getSharedPreferences(Store.PREFS, android.content.Context.MODE_PRIVATE)
                .edit().putString("widget", json).apply();
        WidgetUpdater.updateAll(getContext());
        call.resolve();
    }
}
