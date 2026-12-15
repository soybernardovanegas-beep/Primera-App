package com.primeraapp.vaistudio.core

/**
 * Elige 1 o 2 palabras de un subtítulo para resaltarlas en color. Sin IA: números, cifras y montos primero; después las palabras más largas
 * que no sean de relleno (artículos, preposiciones, conectores). Siempre da el mismo resultado para el mismo texto.
 */
object KeyWords {
    private val STOP = setOf(
        "para", "pero", "como", "cuando", "donde", "porque", "entonces", "también", "tambien", "aunque", "sobre", "entre", "hasta", "desde", "sino", "cada",
        "esto", "esta", "este", "estos", "estas", "eso", "esa", "ese", "esos", "esas", "aquí", "aqui", "allí", "alli", "ahora", "bueno", "pues", "muy", "mucho", "mucha",
        "tengo", "tiene", "tienen", "tenemos", "estoy", "está", "esta", "están", "estan", "hacer", "hace", "puede", "pueden", "podemos", "vamos", "quiero", "quieres",
        "ellos", "ellas", "nosotros", "ustedes", "tiempo", "algo", "todo", "toda", "todos", "todas", "otra", "otro", "otros", "otras", "siempre", "nunca", "solo", "sólo",
    )

    /** Índices (de las palabras separadas por espacios) a resaltar. [max] como mucho; con 3 palabras o menos, una sola. */
    fun pick(text: String, max: Int = 2): Set<Int> {
        val words = text.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.size < 2) return emptySet()
        val limit = if (words.size <= 3) 1 else max
        val scored = words.mapIndexedNotNull { i, raw ->
            val w = raw.trim { !it.isLetterOrDigit() && it != '$' && it != '%' }
            if (w.isEmpty()) return@mapIndexedNotNull null
            val score = when {
                w.any { it.isDigit() } || w.contains('$') || w.contains('%') -> 1000 + w.length
                w.length >= 5 && w.lowercase() !in STOP -> w.length
                else -> return@mapIndexedNotNull null
            }
            i to score
        }
        return scored.sortedWith(compareByDescending<Pair<Int, Int>> { it.second }.thenBy { it.first }).take(limit).map { it.first }.toSet()
    }
}
