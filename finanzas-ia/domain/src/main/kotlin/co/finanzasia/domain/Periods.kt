package co.finanzasia.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

enum class PeriodKind(val label: String) {
    WEEK("Semana"), MONTH("Mes"), QUARTER("Trimestre"), SEMESTER("Semestre"), YEAR("Año"), CUSTOM("Rango")
}

data class DateRange(val start: LocalDate, val endInclusive: LocalDate) {
    operator fun contains(date: LocalDate) = !date.isBefore(start) && !date.isAfter(endInclusive)
    val days: Long get() = ChronoUnit.DAYS.between(start, endInclusive) + 1
}

object Periods {
    val DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    private val MONTHS = listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic")

    fun monthName(date: LocalDate) = MONTHS[date.monthValue - 1]

    /** [offset] 0 = periodo que contiene [today]; -1 = el anterior. */
    fun range(kind: PeriodKind, today: LocalDate, offset: Int = 0): DateRange {
        fun months(size: Int): DateRange {
            val firstMonth = ((today.monthValue - 1) / size) * size + 1
            val start = LocalDate.of(today.year, firstMonth, 1).plusMonths(size.toLong() * offset)
            return DateRange(start, start.plusMonths(size.toLong()).minusDays(1))
        }
        return when (kind) {
            PeriodKind.WEEK -> {
                val start = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).plusWeeks(offset.toLong())
                DateRange(start, start.plusDays(6))
            }
            PeriodKind.MONTH -> months(1)
            PeriodKind.QUARTER -> months(3)
            PeriodKind.SEMESTER -> months(6)
            PeriodKind.YEAR -> months(12)
            PeriodKind.CUSTOM -> error("Un rango personalizado se construye con DateRange")
        }
    }

    /** Divide un rango en tramos para graficar: días, semanas o meses. */
    fun buckets(range: DateRange): List<Pair<String, DateRange>> {
        val result = mutableListOf<Pair<String, DateRange>>()
        var start = range.start
        while (!start.isAfter(range.endInclusive)) {
            val (label, next) = when {
                range.days <= 14 -> "${start.dayOfMonth}/${start.monthValue}" to start.plusDays(1)
                range.days <= 100 -> "${start.dayOfMonth}/${start.monthValue}" to start.plusDays(7)
                else -> monthName(start) to start.withDayOfMonth(1).plusMonths(1)
            }
            val end = minOf(next.minusDays(1), range.endInclusive)
            result += label to DateRange(start, end)
            start = next
        }
        return result
    }
}
