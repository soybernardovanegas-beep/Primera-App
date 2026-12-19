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
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Tiempo de pantalla en apps de redes sociales (necesita "Acceso a datos de uso"): por día, por hora y por app. */
public class SocialUsage {
    public static final String PREFS = "cuaderno_social";
    static final long MAX_SESSION = 3L * 3600000L;

    public static class Row { public String name; public long ms; }
    public static class DayData {
        public long[] h = new long[24];
        public Map<String, Long> a = new HashMap<>();
        public Map<String, Integer> o = new HashMap<>();
        long total() { long t = 0; for (long x : h) t += x; return t; }
    }
    public static class Hist {
        public Map<String, DayData> days = new HashMap<>();
        public String openName; public long openStart;
    }
    public static class Result {
        public boolean access; public long total, yesterday; public int limitMin;
        public List<Row> rows = new ArrayList<>();
        public long[] hoursToday = new long[24];
        public int peak = -1;
        public String openName; public long openMs;
    }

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

    static Map<String, String> nameMap(SharedPreferences sp) {
        Map<String, String> nameOf = new HashMap<>();
        try {
            JSONArray cfg = new JSONArray(sp.getString("apps", "[]"));
            for (int i = 0; i < cfg.length(); i++) {
                JSONObject o = cfg.getJSONObject(i);
                JSONArray ps = o.getJSONArray("p");
                for (int j = 0; j < ps.length(); j++) nameOf.put(ps.getString(j), o.getString("n"));
            }
        } catch (Exception e) { /* ignorar */ }
        return nameOf;
    }

    static void addInterval(Hist H, SimpleDateFormat kf, Calendar c, String name, long s, long e) {
        if (e - s > MAX_SESSION) e = s + MAX_SESSION;
        while (s < e) {
            c.setTimeInMillis(s);
            int hr = c.get(Calendar.HOUR_OF_DAY);
            c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
            c.add(Calendar.HOUR_OF_DAY, 1);
            long next = c.getTimeInMillis();
            long seg = Math.min(e, next) - s;
            String key = kf.format(new java.util.Date(s));
            DayData d = H.days.get(key);
            if (d == null) { d = new DayData(); H.days.put(key, d); }
            d.h[hr] += seg;
            d.a.put(name, (d.a.containsKey(name) ? d.a.get(name) : 0L) + seg);
            s = Math.min(e, next);
        }
    }

    /** Recorre los eventos de los últimos `days` días (Android solo conserva ~7-10) y los reparte por día y por hora. */
    public static Hist history(Context ctx, int days) {
        Hist H = new Hist();
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        Map<String, String> nameOf = nameMap(sp);
        if (nameOf.isEmpty() || !hasAccess(ctx)) return H;
        try {
            Calendar c = Calendar.getInstance();
            c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
            c.add(Calendar.DAY_OF_MONTH, -(Math.max(1, days) - 1));
            long start = c.getTimeInMillis(), end = System.currentTimeMillis();
            SimpleDateFormat kf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            UsageStatsManager um = (UsageStatsManager) ctx.getSystemService(Context.USAGE_STATS_SERVICE);
            UsageEvents ev = um.queryEvents(start, end);
            UsageEvents.Event e = new UsageEvents.Event();
            Map<String, Long> openAt = new HashMap<>();
            Calendar tmp = Calendar.getInstance();
            while (ev.hasNextEvent()) {
                ev.getNextEvent(e);
                String p = e.getPackageName();
                String name = nameOf.get(p);
                if (name == null) continue;
                int t = e.getEventType();
                if (t == 1) {
                    if (!openAt.containsKey(p)) {
                        openAt.put(p, e.getTimeStamp());
                        String key = kf.format(new java.util.Date(e.getTimeStamp()));
                        DayData d = H.days.get(key);
                        if (d == null) { d = new DayData(); H.days.put(key, d); }
                        d.o.put(name, (d.o.containsKey(name) ? d.o.get(name) : 0) + 1);
                    }
                } else if (t == 2 || t == 23) {
                    Long s = openAt.remove(p);
                    if (s != null && e.getTimeStamp() > s) addInterval(H, kf, tmp, name, s, e.getTimeStamp());
                }
            }
            for (Map.Entry<String, Long> en : openAt.entrySet()) {
                long s = en.getValue(), dur = end - s;
                if (dur < 0 || dur > MAX_SESSION) continue;
                String name = nameOf.get(en.getKey());
                addInterval(H, kf, tmp, name, s, end);
                if (H.openName == null || s < H.openStart) { H.openName = name; H.openStart = s; }
            }
        } catch (Exception ex) { /* ignorar */ }
        return H;
    }

    /** Resumen para el widget y los avisos. */
    public static Result today(Context ctx) {
        Result r = new Result();
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        r.limitMin = sp.getInt("limit", 0);
        r.access = hasAccess(ctx);
        if (!r.access) return r;
        Hist H = history(ctx, 7);
        SimpleDateFormat kf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        Calendar c = Calendar.getInstance();
        String tk = kf.format(c.getTime());
        c.add(Calendar.DAY_OF_MONTH, -1);
        String yk = kf.format(c.getTime());
        long[] sum = new long[24];
        for (Map.Entry<String, DayData> en : H.days.entrySet()) for (int i = 0; i < 24; i++) sum[i] += en.getValue().h[i];
        long best = 0;
        for (int i = 0; i < 24; i++) if (sum[i] > best) { best = sum[i]; r.peak = i; }
        DayData d = H.days.get(tk);
        if (d != null) {
            r.hoursToday = d.h; r.total = d.total();
            for (Map.Entry<String, Long> en : d.a.entrySet()) {
                if (en.getValue() < 30000) continue;
                Row row = new Row(); row.name = en.getKey(); row.ms = en.getValue(); r.rows.add(row);
            }
            Collections.sort(r.rows, new Comparator<Row>() { public int compare(Row a, Row b) { return Long.compare(b.ms, a.ms); } });
        }
        DayData y = H.days.get(yk);
        r.yesterday = y == null ? 0 : y.total();
        if (H.openName != null) { r.openName = H.openName; r.openMs = System.currentTimeMillis() - H.openStart; }
        return r;
    }

    /** Historial como JSON para la app: {"2026-12-19":{"h":[24 segundos],"a":{"Instagram":seg},"o":{"Instagram":n}}} */
    public static String historyJson(Context ctx, int days) {
        Hist H = history(ctx, days);
        JSONObject out = new JSONObject();
        try {
            for (Map.Entry<String, DayData> en : H.days.entrySet()) {
                DayData d = en.getValue();
                JSONObject o = new JSONObject();
                JSONArray h = new JSONArray();
                for (long x : d.h) h.put(Math.round(x / 1000.0));
                JSONObject a = new JSONObject();
                for (Map.Entry<String, Long> x : d.a.entrySet()) a.put(x.getKey(), Math.round(x.getValue() / 1000.0));
                JSONObject op = new JSONObject();
                for (Map.Entry<String, Integer> x : d.o.entrySet()) op.put(x.getKey(), x.getValue());
                o.put("h", h); o.put("a", a); o.put("o", op);
                out.put(en.getKey(), o);
            }
        } catch (Exception e) { /* ignorar */ }
        return out.toString();
    }

    public static String fmt(long ms) {
        long m = Math.round(ms / 60000.0);
        if (m < 60) return m + " min";
        return (m / 60) + " h " + (m % 60 < 10 ? "0" : "") + (m % 60) + " min";
    }
}
