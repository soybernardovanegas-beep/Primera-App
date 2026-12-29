package app.cuaderno.planner;

import android.content.Context;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/** Recibe de la app web el resumen del día y actualiza el widget de la pantalla de inicio. */
@CapacitorPlugin(name = "WidgetBridge")
public class WidgetBridgePlugin extends Plugin {
    @PluginMethod
    public void setData(PluginCall call) {
        Context ctx = getContext();
        ctx.getSharedPreferences(TodayWidgetProvider.PREFS, Context.MODE_PRIVATE).edit()
            .putString("title", call.getString("title", ""))
            .putString("items", call.getString("items", "[]"))
            .putString("day", call.getString("day", ""))
            .putBoolean("cierre_on", Boolean.TRUE.equals(call.getBoolean("cierre_on", false)))
            .putString("cierre_hour", call.getString("cierre_hour", "22:00"))
            .putString("cierre_done", call.getString("cierre_done", ""))
            .apply();
        int n = TodayWidgetProvider.renderAll(ctx);
        JSObject r = new JSObject();
        r.put("widgets", n);
        call.resolve(r);
    }

    /** Devuelve (y vacía) las tareas que se marcaron desde el widget con la app cerrada. */
    @PluginMethod
    public void getActions(PluginCall call) {
        android.content.SharedPreferences sp = getContext().getSharedPreferences(TodayWidgetProvider.PREFS, Context.MODE_PRIVATE);
        String a = sp.getString("actions", "[]");
        sp.edit().putString("actions", "[]").apply();
        JSObject r = new JSObject();
        r.put("actions", a);
        call.resolve(r);
    }

    /** ¿Se abrió la app desde el widget? (y limpia la marca). */
    @PluginMethod
    public void getLaunch(PluginCall call) {
        android.content.SharedPreferences sp = getContext().getSharedPreferences(TodayWidgetProvider.PREFS, Context.MODE_PRIVATE);
        boolean d = sp.getBoolean("launch_day", false);
        if (d) sp.edit().putBoolean("launch_day", false).apply();
        JSObject r = new JSObject();
        r.put("day", d);
        boolean c = sp.getBoolean("launch_cierre", false);
        if (c) sp.edit().putBoolean("launch_cierre", false).apply();
        r.put("cierre", c);
        boolean so = sp.getBoolean("launch_social", false);
        if (so) sp.edit().putBoolean("launch_social", false).apply();
        r.put("social", so);
        String q = sp.getString("launch_quick", "");
        if (!q.isEmpty()) sp.edit().putString("launch_quick", "").apply();
        r.put("quick", q);
        call.resolve(r);
    }

    /** Sesiones de uso de todas las apps por día (para comparar lo real con el plan). */
    @PluginMethod
    public void realTimeline(PluginCall call) {
        int days = call.getInt("days", 7);
        JSObject r = new JSObject();
        boolean ok = SocialUsage.hasAccess(getContext());
        r.put("access", ok);
        r.put("data", ok ? RealUsage.timeline(getContext(), days) : "{}");
        call.resolve(r);
    }

    /** Guarda qué apps cuentan como "redes sociales" y el límite diario. */
    @PluginMethod
    public void socialConfig(PluginCall call) {
        Context ctx = getContext();
        Integer lim = call.getInt("limit", 0);
        ctx.getSharedPreferences(SocialUsage.PREFS, Context.MODE_PRIVATE).edit()
            .putString("apps", call.getString("apps", "[]"))
            .putInt("limit", lim == null ? 0 : lim)
            .putBoolean("alerts", !Boolean.FALSE.equals(call.getBoolean("alerts", true)))
            .putInt("long", call.getInt("longMin", 20) == null ? 20 : call.getInt("longMin", 20))
            .apply();
        SocialWidgetProvider.renderAll(ctx);
        call.resolve();
    }

    /** ¿Hay permiso de uso? y el tiempo de hoy por app. */
    @PluginMethod
    public void socialStatus(PluginCall call) {
        Context ctx = getContext();
        SocialUsage.Result r = SocialUsage.today(ctx);
        JSObject o = new JSObject();
        o.put("access", r.access);
        o.put("total", r.total);
        org.json.JSONArray a = new org.json.JSONArray();
        try { for (SocialUsage.Row w : r.rows) { org.json.JSONObject j = new org.json.JSONObject(); j.put("n", w.name); j.put("ms", w.ms); a.put(j); } } catch (Exception e) { /* ignorar */ }
        o.put("rows", a.toString());
        SocialWidgetProvider.renderAll(ctx);
        call.resolve(o);
    }

    /** Abre la pantalla de Android donde se da el "Acceso a datos de uso". */
    @PluginMethod
    public void socialOpenSettings(PluginCall call) {
        try {
            android.content.Intent s = new android.content.Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS);
            s.setFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(s);
            call.resolve();
        } catch (Exception e) { call.reject(String.valueOf(e.getMessage())); }
    }

    /** Historial por día y por hora (Android solo conserva unos 7-10 días de eventos). */
    @PluginMethod
    public void socialHistory(PluginCall call) {
        Context ctx = getContext();
        Integer days = call.getInt("days", 14);
        JSObject o = new JSObject();
        o.put("access", SocialUsage.hasAccess(ctx));
        o.put("data", SocialUsage.historyJson(ctx, days == null ? 14 : days));
        SocialWidgetProvider.tick(ctx);
        call.resolve(o);
    }
}
