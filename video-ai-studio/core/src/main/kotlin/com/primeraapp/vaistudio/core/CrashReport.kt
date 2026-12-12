package com.primeraapp.vaistudio.core

import java.io.PrintWriter
import java.io.StringWriter

/**
 * Registro local de fallos (sin servicios externos). Solo guarda: fecha, versión, modelo de teléfono y el rastro del error.
 * Los mensajes de error pueden mencionar nombres de archivo; por eso el usuario decide si lo comparte.
 */
object CrashReport {
    const val MAX_CHARS = 40_000

    fun format(e: Throwable, timeIso: String, appVersion: String, device: String, thread: String): String {
        val sw = StringWriter(); e.printStackTrace(PrintWriter(sw))
        return "=== $timeIso · v$appVersion · $device · hilo $thread ===\n${sw.toString().trimEnd()}\n\n"
    }

    /** Agrega al final y conserva solo lo más reciente (corta por una entrada completa, no por la mitad). */
    fun append(existing: String, entry: String, max: Int = MAX_CHARS): String {
        val all = existing + entry
        if (all.length <= max) return all
        val cut = all.indexOf("=== ", all.length - max)
        return if (cut < 0) entry.takeLast(max) else all.substring(cut)
    }
}
