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

    static void render(Context ctx, AppWidgetManager mgr, int[] ids) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String title = sp.getString("title", "Cuaderno");
        boolean has = sp.contains("body");
        String body = sp.getString("body", "Abre la app para ver tus tareas de hoy");
        String day = sp.getString("day", "");
        String today = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(new java.util.Date());
        if (has && !day.isEmpty() && !day.equals(today)) body = "Abre la app para actualizar las tareas de hoy";
        else if (has && body.isEmpty()) body = "Nada para hoy 🎉";
        Intent open = new Intent(ctx, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(ctx, 0, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        for (int id : ids) {
            RemoteViews v = new RemoteViews(ctx.getPackageName(), R.layout.widget_today);
            v.setTextViewText(R.id.w_title, title);
            v.setTextViewText(R.id.w_body, styled(body));
            v.setOnClickPendingIntent(R.id.w_root, pi);
            mgr.updateAppWidget(id, v);
        }
    }
}
