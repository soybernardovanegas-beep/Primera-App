package com.primeraapp.vaistudio.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

/**
 * Mantiene vivo el proceso mientras hay una tarea larga (transcribir, exportar, analizar…).
 * Sin esto, al abrir otra app o bloquear el teléfono Android puede congelar la app o cortarle la red.
 * Muestra una notificación con el avance y toma un wake lock parcial (CPU despierta, pantalla no).
 */
class TaskService : Service() {
    private var wake: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val label = intent?.getStringExtra(EXTRA_LABEL) ?: "Trabajando…"
        val progress = intent?.getFloatExtra(EXTRA_PROGRESS, -1f) ?: -1f
        ensureChannel()
        val n = notification(label, progress)
        try {
            if (android.os.Build.VERSION.SDK_INT >= 29) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            else startForeground(ID, n)
        } catch (e: Exception) {
            stopSelf(); return START_NOT_STICKY
        }
        if (wake == null) {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wake = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "vaistudio:tarea").apply {
                setReferenceCounted(false); acquire(4 * 60 * 60 * 1000L)
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        wake?.let { if (it.isHeld) it.release() }
        wake = null
        super.onDestroy()
    }

    private fun ensureChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null)
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Tareas en curso", NotificationManager.IMPORTANCE_LOW))
    }

    private fun notification(label: String, progress: Float): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val b = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_task)
            .setContentTitle("Video AI Studio")
            .setContentText(label)
            .setContentIntent(open)
            .setOngoing(true).setOnlyAlertOnce(true).setSilent(true)
        if (progress in 0f..1f) b.setProgress(100, (progress * 100).toInt(), false) else b.setProgress(0, 0, true)
        return b.build()
    }

    companion object {
        private const val CHANNEL = "tareas"
        private const val ID = 4001
        private const val EXTRA_LABEL = "label"
        private const val EXTRA_PROGRESS = "progress"

        /** Cierto mientras la app está a la vista (lo marca MainActivity). */
        @Volatile var inForeground = false

        /** Aviso de «tarea terminada» cuando la app no está a la vista. Sin permiso de notificaciones no pasa nada. */
        fun notifyDone(ctx: Context, ok: Boolean, text: String) {
            if (inForeground) return
            try {
                val nm = ctx.getSystemService(NotificationManager::class.java)
                if (nm.getNotificationChannel(DONE_CHANNEL) == null)
                    nm.createNotificationChannel(NotificationChannel(DONE_CHANNEL, "Tareas terminadas", NotificationManager.IMPORTANCE_DEFAULT))
                val open = PendingIntent.getActivity(ctx, 1, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
                val n = NotificationCompat.Builder(ctx, DONE_CHANNEL).setSmallIcon(R.drawable.ic_stat_task)
                    .setContentTitle(if (ok) "Video AI Studio: listo" else "Video AI Studio: hubo un problema")
                    .setContentText(text.take(120)).setStyle(NotificationCompat.BigTextStyle().bigText(text.take(300)))
                    .setContentIntent(open).setAutoCancel(true).build()
                nm.notify(DONE_ID, n)
            } catch (_: Exception) { /* sin permiso de notificaciones: se omite */ }
        }

        private const val DONE_CHANNEL = "terminadas"
        private const val DONE_ID = 4002

        /** Con una tarea activa arranca/actualiza el servicio; con null lo detiene. */
        fun sync(ctx: Context, busy: Busy?) {
            try {
                val i = Intent(ctx, TaskService::class.java)
                if (busy == null) ctx.stopService(i)
                else ContextCompat.startForegroundService(ctx, i.putExtra(EXTRA_LABEL, busy.label).putExtra(EXTRA_PROGRESS, busy.progress))
            } catch (_: Exception) { /* la app ya está en segundo plano sin permiso de arrancarlo: se sigue sin servicio */ }
        }
    }
}
