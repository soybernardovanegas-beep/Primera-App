package com.primeraapp.vaistudio.core

/** Registro de diagnóstico: una línea por tarea (qué se hizo, cuánto tardó y cómo terminó). Solo texto, nada de rutas ni datos del usuario. */
object DiagLog {
    const val MAX_LINES = 80

    fun line(timeHm: String, label: String, ms: Long, outcome: String): String =
        "$timeHm | ${label.replace('\n', ' ').take(60)} | ${"%.1f".format(ms / 1000.0)} s | ${outcome.replace('\n', ' ').take(140)}"

    /** Agrega una línea y conserva solo las [max] más recientes. */
    fun append(existing: String, line: String, max: Int = MAX_LINES): String =
        (existing.lines().filter { it.isNotBlank() } + line).takeLast(max).joinToString("\n") + "\n"

    /** Resumen para pegar o compartir: cabecera del equipo + las líneas. */
    fun report(header: String, lines: String): String = "$header\n\n${lines.ifBlank { "(sin tareas registradas todavía)" }}"
}
