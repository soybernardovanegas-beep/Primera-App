package app.cuaderno.planner;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.graphics.Typeface;
import android.widget.RemoteViews;

/** Widget "Hoy": muestra las tareas del día; al tocarlo abre la app. */
public class TodayWidgetProvider extends AppWidgetProvider {
    public static final String PREFS = "cuaderno_widget";

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        render(ctx, mgr, ids);
    }

    /** Dibuja el widget con lo último que guardó la app. Devuelve cuántos widgets actualizó. */
    public static int renderAll(Context ctx) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, TodayWidgetProvider.class));
        render(ctx, mgr, ids);
        return ids.length;
    }

    /** Las líneas que empiezan con "*|" (actividades con hora puesta a mano) van en negrita y color. */
    static CharSequence styled(String body) {
        SpannableStringBuilder sb = new SpannableStringBuilder();
        String[] lines = body.split("\n");
        for (int i = 0; i < lines.length; i++) {
            String ln = lines[i];
            boolean bold = ln.startsWith("*|");
            if (bold) ln = ln.substring(2);
            int s = sb.length();
            sb.append(ln);
            if (bold) {
                sb.setSpan(new StyleSpan(Typeface.BOLD), s, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                sb.setSpan(new ForegroundColorSpan(Color.parseColor("#4B1FA8")), s, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            if (i < lines.length - 1) sb.append("\n");
        }
        return sb;
    }

    public static final String ACTION_TOGGLE = "app.cuaderno.planner.WIDGET_TOGGLE";

    static String today() {
        return new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(new java.util.Date());
    }

    static boolean isFresh(SharedPreferences sp) {
        String day = sp.getString("day", "");
        return !day.isEmpty() && day.equals(today());
    }

    /** Tocar una tarea en el widget: la marca/desmarca y guarda la acción para que la app la aplique. */
    @Override
    public void onReceive(Context ctx, Intent intent) {
        if (ACTION_TOGGLE.equals(intent.getAction())) {
            String k = intent.getStringExtra("k"), id = intent.getStringExtra("id");
            if (k != null && id != null) {
                SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
                try {
                    org.json.JSONArray items = new org.json.JSONArray(sp.getString("items", "[]"));
                    boolean nd = false;
                    for (int i = 0; i < items.length(); i++) {
                        org.json.JSONObject o = items.getJSONObject(i);
                        if (id.equals(o.optString("id")) && k.equals(o.optString("k"))) { nd = !o.optBoolean("d"); o.put("d", nd); break; }
                    }
                    org.json.JSONArray acts = new org.json.JSONArray(sp.getString("actions", "[]"));
                    org.json.JSONObject a = new org.json.JSONObject();
                    a.put("k", k); a.put("id", id); a.put("d", nd);
                    acts.put(a);
                    sp.edit().putString("items", items.toString()).putString("actions", acts.toString()).apply();
                } catch (Exception e) { /* ignorar */ }
                AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
                mgr.notifyAppWidgetViewDataChanged(mgr.getAppWidgetIds(new ComponentName(ctx, TodayWidgetProvider.class)), R.id.w_list);
            }
            return;
        }
        super.onReceive(ctx, intent);
    }

    static void render(Context ctx, AppWidgetManager mgr, int[] ids) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String title = sp.getString("title", "Cuaderno");
        boolean has = sp.contains("items");
        boolean fresh = isFresh(sp);
        String empty;
        if (!has) empty = "Abre la app para ver tus tareas de hoy";
        else if (!fresh) empty = "Abre la app para actualizar las tareas de hoy";
        else empty = "Nada para hoy 🎉";
        Intent open = new Intent(ctx, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        open.putExtra("open_day", true);
        PendingIntent pi = PendingIntent.getActivity(ctx, 0, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Intent tg = new Intent(ctx, TodayWidgetProvider.class);
        tg.setAction(ACTION_TOGGLE);
        PendingIntent tpl = PendingIntent.getBroadcast(ctx, 1, tg, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE);
        boolean showCierre = cierreDue(sp);
        Intent oc = new Intent(ctx, MainActivity.class);
        oc.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        oc.putExtra("open_cierre", true);
        PendingIntent pic = PendingIntent.getActivity(ctx, 2, oc, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        for (int id : ids) {
            RemoteViews v = new RemoteViews(ctx.getPackageName(), R.layout.widget_today);
            v.setTextViewText(R.id.w_title, title);
            v.setTextViewText(R.id.w_empty, empty);
            Intent svc = new Intent(ctx, WidgetService.class);
            svc.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
            svc.setData(android.net.Uri.parse(svc.toUri(Intent.URI_INTENT_SCHEME)));
            v.setRemoteAdapter(R.id.w_list, svc);
            v.setEmptyView(R.id.w_list, R.id.w_empty);
            v.setPendingIntentTemplate(R.id.w_list, tpl);
            v.setOnClickPendingIntent(R.id.w_title, pi);
            v.setOnClickPendingIntent(R.id.w_empty, pi);
            v.setOnClickPendingIntent(R.id.w_root, pi);
            v.setViewVisibility(R.id.w_cierre, showCierre ? android.view.View.VISIBLE : android.view.View.GONE);
            v.setOnClickPendingIntent(R.id.w_cierre, pic);
            mgr.updateAppWidget(id, v);
        }
        mgr.notifyAppWidgetViewDataChanged(ids, R.id.w_list);
        scheduleNext(ctx, sp, ids);
    }

    /** ¿Toca mostrar "Revisar tu día"? Activo, ya pasó la hora (hasta las 03:00) y hoy aún no se respondió. */
    static boolean cierreDue(SharedPreferences sp) {
        if (!sp.getBoolean("cierre_on", false)) return false;
        java.util.Calendar c = java.util.Calendar.getInstance();
        int now = c.get(java.util.Calendar.HOUR_OF_DAY) * 60 + c.get(java.util.Calendar.MINUTE);
        int[] hm = parseHour(sp.getString("cierre_hour", "22:00"));
        String key = today();
        if (now < 3 * 60) { // madrugada: sigue contando el día anterior
            c.add(java.util.Calendar.DAY_OF_MONTH, -1);
            key = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(c.getTime());
            return !key.equals(sp.getString("cierre_done", ""));
        }
        return now >= hm[0] * 60 + hm[1] && !key.equals(sp.getString("cierre_done", ""));
    }

    static int[] parseHour(String h) {
        try { String[] p = h.split(":"); return new int[]{Integer.parseInt(p[0]), Integer.parseInt(p[1])}; }
        catch (Exception e) { return new int[]{22, 0}; }
    }

    /** Programa un refresco del widget a la hora del cierre (y a las 03:00 para ocultarlo). */
    static void scheduleNext(Context ctx, SharedPreferences sp, int[] ids) {
        try {
            if (!sp.getBoolean("cierre_on", false) || ids.length == 0) return;
            int[] hm = parseHour(sp.getString("cierre_hour", "22:00"));
            java.util.Calendar t = java.util.Calendar.getInstance();
            t.set(java.util.Calendar.HOUR_OF_DAY, hm[0]); t.set(java.util.Calendar.MINUTE, hm[1]); t.set(java.util.Calendar.SECOND, 0);
            if (t.getTimeInMillis() <= System.currentTimeMillis() + 1000) t.add(java.util.Calendar.DAY_OF_MONTH, 1);
            Intent up = new Intent(ctx, TodayWidgetProvider.class);
            up.setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE);
            up.putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids);
            PendingIntent p = PendingIntent.getBroadcast(ctx, 3, up, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            android.app.AlarmManager am = (android.app.AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
            am.setAndAllowWhileIdle(android.app.AlarmManager.RTC, t.getTimeInMillis(), p);
        } catch (Exception e) { /* ignorar */ }
    }
}
