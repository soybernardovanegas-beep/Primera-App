package com.primeraapp.mi_red

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Widget de la pantalla de inicio: cuántos faltan del bloque de hoy, los
 * seguimientos y un botón para empezar la sesión de llamadas. Los números
 * los guarda la app cada vez que carga "Hoy".
 */
class MiRedWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, mgr: AppWidgetManager, ids: IntArray) {
        update(context, mgr, ids)
    }

    companion object {
        const val ACTION_SESSION = "com.primeraapp.mi_red.SESION"
        const val PREFS = "mi_red_widget"

        fun update(context: Context, mgr: AppWidgetManager, ids: IntArray) {
            val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val hoy = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val alDia = p.getString("fecha", "") == hoy
            val faltan = p.getInt("faltan", 0)
            val seguimientos = p.getInt("seguimientos", 0)
            val citas = p.getInt("citas", 0)
            val titulo = when {
                !alDia -> "Abre Mi Red para ver el bloque de hoy"
                faltan == 0 -> "¡Bloque de hoy completo! 🎉"
                faltan == 1 -> "Falta 1 del bloque"
                else -> "Faltan $faltan del bloque"
            }
            val detalle = if (!alDia) "" else listOfNotNull(
                if (seguimientos == 1) "1 seguimiento" else "$seguimientos seguimientos",
                if (citas == 0) null else if (citas == 1) "1 cita hoy" else "$citas citas hoy"
            ).joinToString(" · ")
            for (id in ids) {
                val v = RemoteViews(context.packageName, R.layout.mi_red_widget)
                v.setTextViewText(R.id.widget_title, titulo)
                v.setTextViewText(R.id.widget_detail, detalle)
                v.setOnClickPendingIntent(R.id.widget_root, abrir(context, null, 0))
                v.setOnClickPendingIntent(R.id.widget_button, abrir(context, ACTION_SESSION, 1))
                mgr.updateAppWidget(id, v)
            }
        }

        private fun abrir(context: Context, action: String?, code: Int): PendingIntent {
            val i = Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            if (action != null) i.action = action
            return PendingIntent.getActivity(
                context, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
