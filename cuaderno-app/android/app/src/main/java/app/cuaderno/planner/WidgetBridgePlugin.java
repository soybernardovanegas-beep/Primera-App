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
        call.resolve(r);
    }
}
