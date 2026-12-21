package app.cuaderno.planner;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(WidgetBridgePlugin.class);
        super.onCreate(savedInstanceState);
        handleOpenDay(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleOpenDay(intent);
    }

    /** Si se abrió desde el widget, deja la marca para que la app abra el día de hoy. */
    private void handleOpenDay(Intent intent) {
        if (intent != null && intent.getBooleanExtra("open_cierre", false)) {
            getSharedPreferences(TodayWidgetProvider.PREFS, Context.MODE_PRIVATE).edit().putBoolean("launch_cierre", true).apply();
            intent.removeExtra("open_cierre");
        }
        if (intent != null && intent.getBooleanExtra("open_social", false)) {
            getSharedPreferences(TodayWidgetProvider.PREFS, Context.MODE_PRIVATE).edit().putBoolean("launch_social", true).apply();
            intent.removeExtra("open_social");
        }
        if (intent != null && intent.getStringExtra("quick") != null) {
            getSharedPreferences(TodayWidgetProvider.PREFS, Context.MODE_PRIVATE).edit().putString("launch_quick", intent.getStringExtra("quick")).apply();
            intent.removeExtra("quick");
        }
        if (intent != null && intent.getBooleanExtra("open_day", false)) {
            getSharedPreferences(TodayWidgetProvider.PREFS, Context.MODE_PRIVATE).edit().putBoolean("launch_day", true).apply();
            intent.removeExtra("open_day");
        }
    }
}
