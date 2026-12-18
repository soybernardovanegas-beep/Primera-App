package app.cuaderno.planner;

import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Process;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Tiempo de pantalla de hoy en las apps de redes sociales (necesita "Acceso a datos de uso"). */
public class SocialUsage {
    public static final String PREFS = "cuaderno_social";

    public static class Row { public String name; public long ms; }
    public static class Result { public boolean access; public long total; public int limitMin; public List<Row> rows = new ArrayList<>(); }

    public static boolean hasAccess(Context ctx) {
        try {
            AppOpsManager ops = (AppOpsManager) ctx.getSystemService(Context.APP_OPS_SERVICE);
            int mode = Build.VERSION.SDK_INT >= 29
                ? ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.getPackageName())
                : ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.getPackageName());
            if (mode == AppOpsManager.MODE_DEFAULT) return ctx.checkCallingOrSelfPermission("android.permission.PACKAGE_USAGE_STATS") == android.content.pm.PackageManager.PERMISSION_GRANTED;
            return mode == AppOpsManager.MODE_ALLOWED;
        } catch (Exception e) { return false; }
    }

    /** Suma, por red social, el tiempo que estuvo en primer plano desde las 00:00 de hoy. */
    public static Result today(Context ctx) {
        Result r = new Result();
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        r.limitMin = sp.getInt("limit", 0);
        r.access = hasAccess(ctx);
        if (!r.access) return r;
        try {
            JSONArray cfg = new JSONArray(sp.getString("apps", "[]"));
            Map<String, String> nameOf = new HashMap<>();
            Map<String, Long> byName = new HashMap<>();
            for (int i = 0; i < cfg.length(); i++) {
                JSONObject o = cfg.getJSONObject(i);
                JSONArray ps = o.getJSONArray("p");
                for (int j = 0; j < ps.length(); j++) nameOf.put(ps.getString(j), o.getString("n"));
            }
            if (nameOf.isEmpty()) return r;
            Calendar c = Calendar.getInstance();
            c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
            long start = c.getTimeInMillis(), end = System.currentTimeMillis();
            UsageStatsManager um = (UsageStatsManager) ctx.getSystemService(Context.USAGE_STATS_SERVICE);
            UsageEvents ev = um.queryEvents(start, end);
            UsageEvents.Event e = new UsageEvents.Event();
            Map<String, Long> openAt = new HashMap<>();
            Map<String, Long> tot = new HashMap<>();
            while (ev.hasNextEvent()) {
                ev.getNextEvent(e);
                String p = e.getPackageName();
                if (!nameOf.containsKey(p)) continue;
                int t = e.getEventType();
                if (t == 1) { if (!openAt.containsKey(p)) openAt.put(p, e.getTimeStamp()); }
                else if (t == 2 || t == 23) {
                    Long s = openAt.remove(p);
                    if (s != null && e.getTimeStamp() > s) tot.put(p, (tot.containsKey(p) ? tot.get(p) : 0L) + (e.getTimeStamp() - s));
                }
            }
            for (Map.Entry<String, Long> en : openAt.entrySet()) tot.put(en.getKey(), (tot.containsKey(en.getKey()) ? tot.get(en.getKey()) : 0L) + Math.max(0, end - en.getValue()));
            for (Map.Entry<String, Long> en : tot.entrySet()) {
                String n = nameOf.get(en.getKey());
                byName.put(n, (byName.containsKey(n) ? byName.get(n) : 0L) + en.getValue());
            }
            for (Map.Entry<String, Long> en : byName.entrySet()) {
                if (en.getValue() < 30000) continue;
                Row row = new Row(); row.name = en.getKey(); row.ms = en.getValue(); r.rows.add(row); r.total += row.ms;
            }
            Collections.sort(r.rows, new Comparator<Row>() { public int compare(Row a, Row b) { return Long.compare(b.ms, a.ms); } });
        } catch (Exception ex) { /* ignorar */ }
        return r;
    }

    public static String fmt(long ms) {
        long m = Math.round(ms / 60000.0);
        if (m < 60) return m + " min";
        return (m / 60) + " h " + (m % 60 < 10 ? "0" : "") + (m % 60) + " min";
    }
}
