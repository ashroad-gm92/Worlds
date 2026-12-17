package app.pocketdesk.personal;

import android.app.Activity;
import android.content.Intent;
import androidx.activity.result.ActivityResult;
import com.getcapacitor.annotation.ActivityCallback;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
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

    /** The web layer sends a snapshot of all data; the widget draws from it. */
    @PluginMethod
    public void saveWidgetData(PluginCall call) {
        Store.saveSnap(getContext(), call.getString("json", "{}"));
        WidgetUpdater.updateAll(getContext());
        call.resolve();
    }

    /** Changes made from the widget (ticks, new tasks) that the app has not seen yet. */
    @PluginMethod
    public void takeOps(PluginCall call) {
        JSObject r = new JSObject();
        r.put("ops", Store.takeOps(getContext()));
        call.resolve(r);
    }

    /** Opens Android's "save as" screen so the backup lands in a folder the person picks. */
    @PluginMethod
    public void saveFile(PluginCall call) {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/json");
        i.putExtra(Intent.EXTRA_TITLE, call.getString("name", "PocketDesk-backup.json"));
        startActivityForResult(call, i, "saveFileResult");
    }

    @ActivityCallback
    private void saveFileResult(PluginCall call, ActivityResult result) {
        if (call == null) return;
        JSObject r = new JSObject();
        Intent d = result.getData();
        if (result.getResultCode() != Activity.RESULT_OK || d == null || d.getData() == null) {
            r.put("saved", false);
            call.resolve(r);
            return;
        }
        try (OutputStream os = getContext().getContentResolver().openOutputStream(d.getData(), "wt")) {
            os.write(call.getString("data", "").getBytes(StandardCharsets.UTF_8));
            r.put("saved", true);
            call.resolve(r);
        } catch (Exception e) {
            call.reject("Could not write the file: " + e.getMessage());
        }
    }

    /** Opens Android's file picker and returns the text of the chosen backup file. */
    @PluginMethod
    public void openFile(PluginCall call) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        startActivityForResult(call, i, "openFileResult");
    }

    @ActivityCallback
    private void openFileResult(PluginCall call, ActivityResult result) {
        if (call == null) return;
        JSObject r = new JSObject();
        Intent d = result.getData();
        if (result.getResultCode() != Activity.RESULT_OK || d == null || d.getData() == null) {
            call.resolve(r);
            return;
        }
        try (InputStream in = getContext().getContentResolver().openInputStream(d.getData())) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                if (out.size() > 20 * 1024 * 1024) throw new Exception("File is too large");
            }
            r.put("data", new String(out.toByteArray(), StandardCharsets.UTF_8));
            call.resolve(r);
        } catch (Exception e) {
            call.reject("Could not read the file: " + e.getMessage());
        }
    }
}
