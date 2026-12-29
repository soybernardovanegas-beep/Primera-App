package co.finanzasia.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import co.finanzasia.app.ui.UiState
import co.finanzasia.app.ui.components.*
import co.finanzasia.app.ui.theme.*
import co.finanzasia.domain.*
import java.util.Locale
import kotlin.math.abs

internal fun percent(value: Double) = String.format(Locale.forLanguageTag("es-CO"), "%.1f %%", value)

internal fun change(current: Long, previous: Long): String =
    if (previous == 0L) "Sin datos del mes anterior"
    else {
        val delta = (current - previous) * 100.0 / abs(previous)
        "${if (delta >= 0) "▲" else "▼"} ${percent(abs(delta))} vs. mes anterior"
    }

internal fun levelColor(level: BudgetLevel) = when (level) {
    BudgetLevel.OK -> Green
    BudgetLevel.WARNING_70, BudgetLevel.WARNING_90 -> Amber
    BudgetLevel.EXCEEDED -> Red
}

@Composable
fun DashboardScreen(state: UiState) {
    val today = state.today
    val month = Periods.range(PeriodKind.MONTH, today)
    val totals = Finance.totals(state.movements, month)
    val previous = Finance.totals(state.movements, Periods.range(PeriodKind.MONTH, today, -1))
    val year = Finance.totals(state.movements, Periods.range(PeriodKind.YEAR, today))
    val balances = state.balances
    val budgets = Finance.budgetStatuses(state.budgets, state.movements, month)
    val general = budgets.firstOrNull { it.budget.categoryId == null }
    val projection = Finance.projectMonth(state.movements, state.recurrences, today)
    val pendingExpenses = state.movements.filter { it.type == TxType.EXPENSE && it.status == TxStatus.PENDING }
    val debt = Finance.cardDebt(state.accounts, balances)

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Column {
                Text("MI RESUMEN FINANCIERO", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Hint("${Periods.monthName(today).replaceFirstChar { it.uppercase() }} ${today.year} · hoy ${Periods.DATE.format(today)}")
            }
        }
        item {
            val available = Finance.available(state.accounts, balances)
            StatCard(
                "Saldo disponible", Money.format(available), Modifier.fillMaxWidth(),
                if (available < 0) Red else Green, "Efectivo, bancos y billeteras. No incluye ahorro ni tarjetas.",
            )
        }
        item {
            StatRow(
                { StatCard("Ingresos del mes", Money.format(totals.incomeCopMinor), it, Green, change(totals.incomeCopMinor, previous.incomeCopMinor)) },
                { StatCard("Gastos del mes", Money.format(totals.expenseCopMinor), it, Red, change(totals.expenseCopMinor, previous.expenseCopMinor)) },
            )
        }
        item {
            StatRow(
                { StatCard("Balance del mes", Money.format(totals.balanceCopMinor), it, if (totals.balanceCopMinor < 0) Red else Green, change(totals.balanceCopMinor, previous.balanceCopMinor)) },
                { StatCard("Porcentaje de ahorro", totals.savingsRate?.let(::percent) ?: "—", it, note = "Balance sobre ingresos") },
            )
        }
        item {
            StatRow(
                { StatCard("Ahorro acumulado", Money.format(Finance.savings(state.accounts, balances)), it, Blue, "Cuentas de ahorro") },
                { StatCard("Ingresos del año", Money.format(year.incomeCopMinor), it, note = "${today.year}") },
            )
        }
        item {
            val left = month.days - today.dayOfMonth + 1
            StatRow(
                {
                    StatCard(
                        "Presupuesto restante", general?.let { s -> Money.format(s.remainingCopMinor) } ?: "Sin definir", it,
                        general?.let { s -> levelColor(s.level) } ?: TextSecondary,
                        general?.let { s -> "Hasta ${Money.format(maxOf(0, s.remainingCopMinor) / left / 100 * 100)} por día" } ?: "Defínelo en Ajustes",
                    )
                },
                {
                    StatCard(
                        "Gasto estimado al cierre", projection?.let { p -> Money.format(p.totalCopMinor) } ?: "—", it,
                        note = "Estimación: gastado + programado + ritmo variable",
                    )
                },
            )
        }
        if (totals.pendingIncomeCopMinor > 0 || pendingExpenses.isNotEmpty() || debt > 0) {
            item {
                SectionCard("Por atender") {
                    if (totals.pendingIncomeCopMinor > 0) Text("Ingresos pendientes del mes: ${Money.format(totals.pendingIncomeCopMinor)}")
                    if (pendingExpenses.isNotEmpty()) Text("Gastos pendientes de pago: ${Money.format(pendingExpenses.sumOf { it.amountCopMinor })}")
                    if (debt > 0) Text("Deuda en tarjetas: ${Money.format(debt)}")
                }
            }
        }
        val alerts = budgets.filter { it.level != BudgetLevel.OK }
        if (alerts.isNotEmpty()) {
            item {
                SectionCard("Alertas de presupuesto") {
                    alerts.forEach {
                        val name = it.budget.categoryId?.let(state::categoryName) ?: "Presupuesto general"
                        Text("$name: ${percent(it.percent)} usado", color = levelColor(it.level))
                    }
                }
            }
        }
        item {
            SectionCard("Ingresos vs. gastos (6 meses)") {
                IncomeExpenseChart(
                    (-5..0).map {
                        val range = Periods.range(PeriodKind.MONTH, today, it)
                        val t = Finance.totals(state.movements, range)
                        BarGroup(Periods.monthName(range.start), t.incomeCopMinor, t.expenseCopMinor)
                    },
                )
            }
        }
        item { CategoryCard(state, month, "Gastos del mes por categoría", limit = 5) }
    }
}

@Composable
internal fun CategoryCard(state: UiState, range: DateRange, title: String, limit: Int = Int.MAX_VALUE) {
    val byCategory = Finance.expensesByCategory(state.movements, range)
    val total = byCategory.sumOf { it.second }
    SectionCard(title) {
        if (total == 0L) Hint("Sin gastos en este periodo.")
        byCategory.take(limit).forEach { (id, amount) ->
            ProportionRow(
                state.categoryName(id), "${Money.format(amount)} · ${percent(amount * 100.0 / total)}",
                amount.toFloat() / total, Blue,
            )
        }
    }
}
