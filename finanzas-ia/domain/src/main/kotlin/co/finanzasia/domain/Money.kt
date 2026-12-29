package co.finanzasia.domain

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

/** Todo el dinero se maneja en centavos (Long) para no perder precisión. */
object Money {
    const val COP = "COP"
    private const val MAX_MINOR = 100_000_000_000_000_00L

    /**
     * Interpreta un valor escrito al estilo colombiano ("45.000", "1.250,50") o
     * simple ("45000", "12.5"). Devuelve null si es ambiguo, inválido o no positivo.
     */
    fun parse(text: String, allowZero: Boolean = false, allowNegative: Boolean = false): Long? {
        var s = text.trim().replace("$", "").replace(" ", "")
        var negative = false
        if (s.startsWith("-")) {
            if (!allowNegative) return null
            negative = true
            s = s.substring(1)
        }
        if (s.isEmpty() || s.any { !it.isDigit() && it != '.' && it != ',' }) return null
        val normalized = when {
            ',' in s -> {
                val parts = s.split(',')
                if (parts.size != 2 || parts[1].length > 2 || !validGrouping(parts[0])) return null
                parts[0].replace(".", "") + "." + parts[1]
            }
            '.' in s -> when {
                validGrouping(s) -> s.replace(".", "")
                s.count { it == '.' } == 1 && s.substringAfter('.').length in 1..2 -> s
                else -> return null
            }
            else -> s
        }
        val value = normalized.toBigDecimalOrNull() ?: return null
        val minor = value.movePointRight(2).setScale(0, RoundingMode.HALF_UP)
        if (minor > BigDecimal.valueOf(MAX_MINOR)) return null
        val result = minor.toLong()
        if (result == 0L && !allowZero) return null
        return if (negative) -result else result
    }

    private fun validGrouping(s: String): Boolean {
        if (s.isEmpty()) return false
        if ('.' !in s) return true
        val groups = s.split('.')
        return groups.first().length in 1..3 && groups.first() != "0" &&
            groups.drop(1).all { it.length == 3 }
    }

    /** Tasa de cambio: "4.150,25" → "4150.25". */
    fun parseRate(text: String): String? =
        parse(text)?.let { BigDecimal.valueOf(it, 2).stripTrailingZeros().toPlainString() }

    fun toCop(amountMinor: Long, rateToCop: String): Long =
        BigDecimal.valueOf(amountMinor).multiply(BigDecimal(rateToCop))
            .setScale(0, RoundingMode.HALF_UP).longValueExact()

    /** "$ 45.000" · "US$ 12,50". */
    fun format(minor: Long, currency: String = COP): String {
        val units = abs(minor) / 100
        val cents = abs(minor) % 100
        val grouped = units.toString().reversed().chunked(3).joinToString(".").reversed()
        val decimals = if (cents == 0L && currency == COP) "" else "," + cents.toString().padStart(2, '0')
        val symbol = when (currency) {
            COP -> "$"
            "USD" -> "US$"
            else -> currency
        }
        return (if (minor < 0) "-" else "") + "$symbol $grouped$decimals"
    }

    /** Texto editable equivalente, que [parse] vuelve a leer sin cambios. */
    fun toInput(minor: Long): String {
        val cents = abs(minor) % 100
        val sign = if (minor < 0) "-" else ""
        return sign + (abs(minor) / 100).toString() +
            if (cents == 0L) "" else "," + cents.toString().padStart(2, '0')
    }
}
