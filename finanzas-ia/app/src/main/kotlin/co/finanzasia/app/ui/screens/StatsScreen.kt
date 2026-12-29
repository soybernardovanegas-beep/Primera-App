package co.finanzasia.app.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import co.finanzasia.app.ui.UiState
import co.finanzasia.app.ui.components.*
import co.finanzasia.app.ui.theme.Green
import co.finanzasia.app.ui.theme.Red
import co.finanzasia.domain.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(state: UiState) {
    var kind by rememberSaveable { mutableStateOf(PeriodKind.MONTH) }
    var offset by rememberSaveable { mutableIntStateOf(0) }
    var customStart by rememberSaveable { mutableLongStateOf(state.today.minusDays(29).toEpochDay()) }
    var customEnd by rememberSaveable { mutableLongStateOf(state.today.toEpochDay()) }
    var picking by remember { mutableStateOf(false) }

    val range = if (kind == PeriodKind.CUSTOM) {
        DateRange(LocalDate.ofEpochDay(customStart), LocalDate.ofEpochDay(customEnd))
    } else {
        Periods.range(kind, state.today, offset)
    }
    val totals = Finance.totals(state.movements, range)
    val buckets = Periods.buckets(range).filter { !it.second.start.isAfter(state.today) }
    val bucketTotals = buckets.map { it.first to Finance.totals(state.movements, it.second) }

    // Saldos acumulados al final de cada tramo, usando solo lo ocurrido hasta esa fecha.
    val balancesAt = buckets.map { (label, bucket) ->
        label to Finance.accountBalances(state.accounts, state.movements.filter { !it.date.isAfter(bucket.endInclusive) })
    }

    LazyColumn(
        Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PeriodKind.entries.forEach {
                    FilterChip(kind == it, {
                        kind = it
                        offset = 0
                        if (it == PeriodKind.CUSTOM) picking = true
                    }, { Text(it.label) })
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (kind != PeriodKind.CUSTOM) IconButton({ offset-- }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Periodo anterior") }
                Text(
                    "${Periods.DATE.format(range.start)} – ${Periods.DATE.format(range.endInclusive)}",
                    Modifier.weight(1f), textAlign = TextAlign.Center,
                )
                if (kind != PeriodKind.CUSTOM) IconButton({ offset++ }, enabled = offset < 0) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Periodo siguiente") }
                else TextButton({ picking = true }) { Text("Cambiar") }
            }
        }
        item {
            StatRow(
                { StatCard("Ingresos", Money.format(totals.incomeCopMinor), it, Green) },
                { StatCard("Gastos", Money.format(totals.expenseCopMinor), it, Red) },
            )
        }
        item { StatCard("Balance del periodo", Money.format(totals.balanceCopMinor), Modifier.fillMaxWidth()) }
        item {
            SectionCard("Ingresos vs. gastos") {
                IncomeExpenseChart(bucketTotals.map { BarGroup(it.first, it.second.incomeCopMinor, it.second.expenseCopMinor) })
            }
        }
        item { CategoryCard(state, range, "Distribución de gastos") }
        item {
            SectionCard("Flujo de caja acumulado") {
                var sum = 0L
                LineChart(bucketTotals.map { (label, t) -> sum += t.balanceCopMinor; label to sum })
            }
        }
        item {
            SectionCard("Evolución de ingresos") {
                LineChart(bucketTotals.map { it.first to it.second.incomeCopMinor }, Green)
            }
        }
        item {
            SectionCard("Evolución del ahorro (cuentas de ahorro)") {
                LineChart(balancesAt.map { it.first to Finance.savings(state.accounts, it.second) }, Green)
            }
        }
        item {
            SectionCard("Evolución patrimonial (todas las cuentas)") {
                LineChart(balancesAt.map { it.first to it.second.values.sum() })
            }
        }
        item {
            val month = Periods.range(PeriodKind.MONTH, range.endInclusive.coerceAtMost(state.today))
            SectionCard("Presupuesto vs. gasto real · ${Periods.monthName(month.start)} ${month.start.year}") {
                val statuses = Finance.budgetStatuses(state.budgets, state.movements, month)
                if (statuses.isEmpty()) Hint("Define presupuestos en Ajustes para compararlos aquí.")
                statuses.forEach {
                    ProportionRow(
                        it.budget.categoryId?.let(state::categoryName) ?: "General",
                        "${Money.format(it.spentCopMinor)} de ${Money.format(it.budget.monthlyCopMinor)}",
                        (it.percent / 100).toFloat(), levelColor(it.level),
                    )
                }
            }
        }
    }

    if (picking) {
        fun millis(day: Long) = LocalDate.ofEpochDay(day).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        fun day(millis: Long) = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
        val picker = rememberDateRangePickerState(millis(customStart), millis(customEnd))
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton({
                    picker.selectedStartDateMillis?.let { start ->
                        customStart = day(start)
                        customEnd = day(picker.selectedEndDateMillis ?: start)
                    }
                    picking = false
                }) { Text("Aceptar") }
            },
            dismissButton = { TextButton({ picking = false }) { Text("Cancelar") } },
        ) { DateRangePicker(picker, Modifier.weight(1f)) }
    }
}
