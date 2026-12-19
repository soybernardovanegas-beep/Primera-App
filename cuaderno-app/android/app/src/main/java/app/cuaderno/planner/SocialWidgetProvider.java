package app.cuaderno.planner;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;
import android.widget.RemoteViews;

/** Widget "Redes hoy": tiempo total, comparación con ayer, hora pico, franja por horas y apps con más uso. */
public class SocialWidgetProvider extends AppWidgetProvider {
    public static final String ACTION_REFRESH = "app.cuaderno.planner.SOCIAL_REFRESH";

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) { tick(ctx); }

    @Override
    public void onReceive(Context ctx, Intent intent) {
        super.onReceive(ctx, intent);
        if (ACTION_REFRESH.equals(intent.getAction())) tick(ctx);
    }

    @Override
    public void onDisabled(Context ctx) {
        // sigue vivo si hay avisos activos; si no, se apaga
        if (!ctx.getSharedPreferences(SocialUsage.PREFS, Context.MODE_PRIVATE).getBoolean("alerts", true)) {
            try { ((android.app.AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE)).cancel(refreshIntent(ctx)); } catch (Exception e) { /* ignorar */ }
        }
    }

    /** Recalcula, redibuja el widget (si existe), manda avisos y programa la siguiente vuelta. */
    public static int tick(Context ctx) {
        SocialUsage.Result r = SocialUsage.today(ctx);
        int n = 0;
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, SocialWidgetProvider.class));
        if (ids.length > 0) { render(ctx, mgr, ids, r); n = ids.length; }
        SocialAlerts.check(ctx, r);
        scheduleNext(ctx);
        return n;
    }

    public static int renderAll(Context ctx) { return tick(ctx); }

    static PendingIntent refreshIntent(Context ctx) {
        Intent up = new Intent(ctx, SocialWidgetProvider.class);
        up.setAction(ACTION_REFRESH);
        return PendingIntent.getBroadcast(ctx, 11, up, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static String hourLabel(int h) { return h + ":00"; }

    static String strip(long[] hrs) {
        long mx = 0;
        for (long x : hrs) mx = Math.max(mx, x);
        String bars = "▁▂▃▄▅▆▇█";
        StringBuilder s = new StringBuilder();
        for (long x : hrs) {
            if (x < 60000 || mx == 0) s.append('·');
            else s.append(bars.charAt((int) Math.min(7, Math.round(x * 7.0 / mx))));
        }
        return s.toString();
    }

    static void render(Context ctx, AppWidgetManager mgr, int[] ids, SocialUsage.Result r) {
        PendingIntent click;
        if (!r.access) {
            Intent s = new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS);
            s.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            click = PendingIntent.getActivity(ctx, 12, s, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        } else {
            Intent o = new Intent(ctx, MainActivity.class);
            o.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            o.putExtra("open_social", true);
            click = PendingIntent.getActivity(ctx, 13, o, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        }
        long limMs = r.limitMin * 60000L;
        boolean over = limMs > 0 && r.total > limMs;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < r.rows.size() && i < 3; i++) {
            if (i > 0) sb.append("\n");
            sb.append(r.rows.get(i).name).append("  ·  ").append(SocialUsage.fmt(r.rows.get(i).ms));
        }
        String cmp = "";
        if (r.yesterday > 0) {
            long diff = Math.round((r.total - r.yesterday) / 60000.0);
            cmp = diff == 0 ? "igual que ayer" : (diff > 0 ? "▲ " + diff + " min más que ayer" : "▼ " + (-diff) + " min menos que ayer");
        }
        String peak = r.peak >= 0 ? "Hora pico: " + hourLabel(r.peak) + "–" + hourLabel((r.peak + 1) % 24) : "";
        for (int id : ids) {
            RemoteViews v = new RemoteViews(ctx.getPackageName(), R.layout.widget_social);
            v.setOnClickPendingIntent(R.id.s_root, click);
            if (!r.access) {
                v.setTextViewText(R.id.s_total, "Falta un permiso");
                v.setTextColor(R.id.s_total, 0xFF444444);
                v.setTextViewText(R.id.s_list, "Toca aquí y activa \"Cuaderno\" en Acceso a datos de uso.");
                v.setViewVisibility(R.id.s_bar, android.view.View.GONE);
                v.setTextViewText(R.id.s_sub, "");
                v.setTextViewText(R.id.s_strip, "");
                v.setTextViewText(R.id.s_extra, "");
            } else {
                v.setTextViewText(R.id.s_total, SocialUsage.fmt(r.total));
                v.setTextColor(R.id.s_total, over ? 0xFFD33A3A : 0xFF4B1FA8);
                String sub = limMs > 0 ? ("Límite " + SocialUsage.fmt(limMs) + (over ? " · te pasaste" : "")) : "hoy";
                if (!cmp.isEmpty()) sub += " · " + cmp;
                v.setTextViewText(R.id.s_sub, sub);
                v.setTextViewText(R.id.s_strip, strip(r.hoursToday) + "\n0     6     12    18   23h");
                v.setTextViewText(R.id.s_extra, peak);
                v.setTextViewText(R.id.s_list, r.rows.isEmpty() ? "Sin uso registrado todavía 🎉" : sb.toString());
                if (limMs > 0) {
                    v.setViewVisibility(R.id.s_bar, android.view.View.VISIBLE);
                    v.setProgressBar(R.id.s_bar, 100, (int) Math.min(100, r.total * 100 / limMs), false);
                } else v.setViewVisibility(R.id.s_bar, android.view.View.GONE);
            }
            mgr.updateAppWidget(id, v);
        }
    }

    /** Vuelve a calcular cada ~15 minutos aunque la app esté cerrada. */
    static void scheduleNext(Context ctx) {
        try {
            ((android.app.AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE))
                .setAndAllowWhileIdle(android.app.AlarmManager.RTC, System.currentTimeMillis() + 15 * 60000L, refreshIntent(ctx));
        } catch (Exception e) { /* ignorar */ }
    }
}
