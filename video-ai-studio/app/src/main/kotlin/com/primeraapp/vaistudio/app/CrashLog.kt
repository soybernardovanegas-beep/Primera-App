package com.primeraapp.vaistudio.app

import android.content.Context
import android.os.Build
import com.primeraapp.vaistudio.core.CrashReport
import java.io.File
import java.time.Instant

/** Guarda en el teléfono los fallos de la app. No envía nada: la persona decide si comparte el registro. */
object CrashLog {
    private fun file(c: Context) = File(c.filesDir, "fallos.log")

    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching {
                val version = app.packageManager.getPackageInfo(app.packageName, 0).versionName ?: "?"
                val f = file(app)
                f.writeText(CrashReport.append(if (f.exists()) f.readText() else "", CrashReport.format(e, Instant.now().toString(), version, "${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})", t.name)))
            }
            previous?.uncaughtException(t, e)
        }
    }

    /** Anota un evento (por ejemplo una exportación fallida) sin que la app se haya cerrado. */
    fun append(c: Context, text: String) {
        runCatching {
            val f = file(c)
            f.writeText(CrashReport.append(if (f.exists()) f.readText() else "", "=== ${Instant.now()} · ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}) ===\n$text\n\n"))
        }
    }

    fun read(c: Context): String = file(c).takeIf { it.exists() }?.readText().orEmpty()
    fun clear(c: Context) { file(c).delete() }
}
