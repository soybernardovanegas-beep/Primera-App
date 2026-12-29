package app.cuaderno.planner;

import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import org.json.JSONArray;
import org.json.JSONObject;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Qué apps usaste y cuándo (todas las apps con icono, sin el launcher): sesiones por día para compararlas con tu plan. */
public class RealUsage {
    static final long MAX_SESSION = 3L * 3600000L, MIN_SESSION = 20000L;

    static String label(PackageManager pm, String p, Map<String, String> cache) {
        String n = cache.get(p);
        if (n != null) return n;
        try { n = String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(p, 0))); } catch (Exception e) { n = p; }
        cache.put(p, n);
        return n;
    }

    /** {"yyyy-MM-dd":[[inicioMin,finMin,"App","paquete"],...]} */
    public static String timeline(Context ctx, int days) {
        JSONObject out = new JSONObject();
        if (!SocialUsage.hasAccess(ctx)) return out.toString();
        try {
            PackageManager pm = ctx.getPackageManager();
            Set<String> skip = new HashSet<>();
            Intent home = new Intent(Intent.ACTION_MAIN); home.addCategory(Intent.CATEGORY_HOME);
            for (ResolveInfo ri : pm.queryIntentActivities(home, 0)) skip.add(ri.activityInfo.packageName);
            skip.add("com.android.systemui"); skip.add("android");
            Calendar c = Calendar.getInstance();
            c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
            c.add(Calendar.DAY_OF_MONTH, -(Math.max(1, days) - 1));
            long start = c.getTimeInMillis(), end = System.currentTimeMillis();
            SimpleDateFormat kf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            UsageStatsManager um = (UsageStatsManager) ctx.getSystemService(Context.USAGE_STATS_SERVICE);
            UsageEvents ev = um.queryEvents(start, end);
            UsageEvents.Event e = new UsageEvents.Event();
            Map<String, Long> openAt = new HashMap<>();
            Map<String, String> names = new HashMap<>();
            Map<String, Boolean> launchable = new HashMap<>();
            Calendar tmp = Calendar.getInstance();
            while (ev.hasNextEvent()) {
                ev.getNextEvent(e);
                String p = e.getPackageName();
                if (skip.contains(p)) continue;
                Boolean ok = launchable.get(p);
                if (ok == null) { ok = pm.getLaunchIntentForPackage(p) != null; launchable.put(p, ok); }
                if (!ok) continue;
                int t = e.getEventType();
                if (t == 1) { if (!openAt.containsKey(p)) openAt.put(p, e.getTimeStamp()); }
                else if (t == 2 || t == 23) {
                    Long s = openAt.remove(p);
                    if (s != null) add(out, kf, tmp, label(pm, p, names), p, s, e.getTimeStamp());
                }
            }
            for (Map.Entry<String, Long> en : openAt.entrySet()) {
                long s = en.getValue(), dur = end - s;
                if (dur >= 0 && dur <= MAX_SESSION) add(out, kf, tmp, label(pm, en.getKey(), names), en.getKey(), s, end);
            }
        } catch (Exception ex) { /* ignorar */ }
        return out.toString();
    }

    static void add(JSONObject out, SimpleDateFormat kf, Calendar tmp, String name, String pkg, long s, long e) throws Exception {
        if (e - s < MIN_SESSION) return;
        if (e - s > MAX_SESSION) e = s + MAX_SESSION;
        while (s < e) {
            tmp.setTimeInMillis(s);
            int sm = tmp.get(Calendar.HOUR_OF_DAY) * 60 + tmp.get(Calendar.MINUTE);
            tmp.set(Calendar.HOUR_OF_DAY, 0); tmp.set(Calendar.MINUTE, 0); tmp.set(Calendar.SECOND, 0); tmp.set(Calendar.MILLISECOND, 0);
            tmp.add(Calendar.DAY_OF_MONTH, 1);
            long next = tmp.getTimeInMillis(), seg = Math.min(e, next);
            String key = kf.format(new java.util.Date(s));
            int em = (int) Math.min(1440, sm + Math.max(1, Math.round((seg - s) / 60000.0)));
            JSONArray arr = out.optJSONArray(key);
            if (arr == null) { arr = new JSONArray(); out.put(key, arr); }
            JSONArray row = new JSONArray(); row.put(sm); row.put(em); row.put(name); row.put(pkg);
            arr.put(row);
            s = seg;
        }
    }
}
