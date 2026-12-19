package app.cuaderno.planner;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import androidx.core.app.NotificationCompat;

/** Avisos: 80 % y 100 % del límite diario, y "llevas X min seguidos en una app". */
public class SocialAlerts {
    static final String CH = "social_alerts";

    static void post(Context ctx, int id, String title, String body) {
        try {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CH) == null)
                nm.createNotificationChannel(new NotificationChannel(CH, "Avisos de redes sociales", NotificationManager.IMPORTANCE_DEFAULT));
            Intent o = new Intent(ctx, MainActivity.class);
            o.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent pi = PendingIntent.getActivity(ctx, 21, o, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            NotificationCompat.Builder b = new NotificationCompat.Builder(ctx, CH)
                .setSmallIcon(R.drawable.ic_stat_icon).setContentTitle(title).setContentText(body)
                .setAutoCancel(true).setContentIntent(pi).setPriority(NotificationCompat.PRIORITY_DEFAULT);
            nm.notify(id, b.build());
        } catch (Exception e) { /* sin permiso de notificaciones u otro error: ignorar */ }
    }

    static void check(Context ctx, SocialUsage.Result r) {
        SharedPreferences sp = ctx.getSharedPreferences(SocialUsage.PREFS, Context.MODE_PRIVATE);
        if (!r.access || !sp.getBoolean("alerts", true)) return;
        String day = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(new java.util.Date());
        SharedPreferences.Editor ed = sp.edit();
        if (r.limitMin > 0) {
            long lim = r.limitMin * 60000L;
            if (r.total >= lim) {
                if (!day.equals(sp.getString("a100", ""))) { post(ctx, 9101, "📱 Llegaste a tu límite de redes", SocialUsage.fmt(r.total) + " hoy · límite " + SocialUsage.fmt(lim)); ed.putString("a100", day).putString("a80", day); }
            } else if (r.total >= lim * 0.8 && !day.equals(sp.getString("a80", ""))) {
                post(ctx, 9102, "📱 Casi llegas a tu límite de redes", SocialUsage.fmt(r.total) + " de " + SocialUsage.fmt(lim)); ed.putString("a80", day);
            }
        }
        int longMin = sp.getInt("long", 20);
        if (longMin > 0 && r.openName != null && r.openMs >= longMin * 60000L) {
            String id = r.openName + "|" + (System.currentTimeMillis() - r.openMs) / 600000L;
            String last = sp.getString("long_id", "");
            if (!last.startsWith(r.openName + "|") || !id.equals(last)) {
                // un aviso por sesión: se identifica por app + inicio aproximado (ventana de 10 min)
                boolean same = last.startsWith(r.openName + "|") && Math.abs(Long.parseLong(last.substring(last.indexOf('|') + 1)) - (System.currentTimeMillis() - r.openMs) / 600000L) <= 1;
                if (!same) { post(ctx, 9103, "⏱ Llevas " + SocialUsage.fmt(r.openMs) + " seguidos en " + r.openName, "Haz una pausa 🙂"); ed.putString("long_id", id); }
            }
        }
        ed.apply();
    }
}
