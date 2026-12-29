package co.finanzasia.domain

import java.time.LocalDate
import java.util.UUID

object Recurrences {
    fun next(r: Recurrence, from: LocalDate): LocalDate = when (r.frequency) {
        Frequency.WEEKLY -> from.plusWeeks(1)
        Frequency.BIWEEKLY -> from.plusDays(15)
        Frequency.CUSTOM -> from.plusDays(r.intervalDays.coerceAtLeast(1).toLong())
        Frequency.MONTHLY -> from.plusMonths(1).let { it.withDayOfMonth(minOf(r.anchorDay, it.lengthOfMonth())) }
    }

    /**
     * Movimientos vencidos hasta [today]. Quedan PENDIENTES: la app no asume que el
     * dinero se movió. El id depende de la recurrencia y la fecha, así que generar
     * dos veces no duplica.
     */
    fun due(r: Recurrence, today: LocalDate): Pair<List<Movement>, LocalDate> {
        val result = mutableListOf<Movement>()
        var date = r.nextDate
        if (!r.active) return result to date
        while (!date.isAfter(today) && result.size < MAX_PER_RUN) {
            result += r.template.copy(
                id = UUID.nameUUIDFromBytes("${r.id}|$date".toByteArray()).toString(),
                date = date,
                status = TxStatus.PENDING,
            )
            date = next(r, date)
        }
        return result to date
    }

    private const val MAX_PER_RUN = 120
}
