package app.cuaderno.planner;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Tras reiniciar el teléfono, vuelve a activar el cálculo periódico y los avisos de redes. */
public class SocialBootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context ctx, Intent intent) {
        try { if (ctx.getSharedPreferences(SocialUsage.PREFS, Context.MODE_PRIVATE).contains("apps")) SocialWidgetProvider.tick(ctx); } catch (Exception e) { /* ignorar */ }
    }
}
