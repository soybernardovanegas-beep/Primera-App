package com.primeraapp.vaistudio.app

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Environment
import com.primeraapp.vaistudio.core.DiagLog
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Diagnóstico en el teléfono: qué tareas se hicieron, cuánto tardaron y cómo terminaron. No envía nada; la persona decide si lo comparte. */
object Diag {
    private fun file(c: Context) = File(c.filesDir, "diagnostico.log")

    fun record(c: Context, label: String, ms: Long, outcome: String) {
        runCatching {
            val f = file(c)
            f.writeText(DiagLog.append(if (f.exists()) f.readText() else "", DiagLog.line(SimpleDateFormat("d/MM HH:mm", Locale.US).format(Date()), label, ms, outcome)))
        }
    }

    fun report(c: Context): String {
        val version = runCatching { c.packageManager.getPackageInfo(c.packageName, 0).versionName }.getOrNull() ?: "?"
        val am = c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mem = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        val free = runCatching { Environment.getDataDirectory().usableSpace / 1_048_576 }.getOrDefault(-1)
        val header = "Video AI Studio v$version · ${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\n" +
            "RAM total ${mem.totalMem / 1_048_576} MB, libre ${mem.availMem / 1_048_576} MB · almacenamiento libre $free MB"
        return DiagLog.report(header, file(c).takeIf { it.exists() }?.readText().orEmpty())
    }

    fun clear(c: Context) { file(c).delete() }
}
