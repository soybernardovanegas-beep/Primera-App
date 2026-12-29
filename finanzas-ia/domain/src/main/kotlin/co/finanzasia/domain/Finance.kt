package co.finanzasia.domain

import java.time.LocalDate

data class Totals(val incomeCopMinor: Long, val expenseCopMinor: Long, val pendingIncomeCopMinor: Long) {
    val balanceCopMinor: Long get() = incomeCopMinor - expenseCopMinor

    /** Porcentaje de los ingresos que no se gastó; null si no hubo ingresos. */
    val savingsRate: Double? get() =
        if (incomeCopMinor > 0) balanceCopMinor * 100.0 / incomeCopMinor else null
}

enum class BudgetLevel { OK, WARNING_70, WARNING_90, EXCEEDED }

data class BudgetStatus(val budget: Budget, val spentCopMinor: Long) {
    val remainingCopMinor: Long get() = budget.monthlyCopMinor - spentCopMinor
    val percent: Double get() =
        if (budget.monthlyCopMinor > 0) spentCopMinor * 100.0 / budget.monthlyCopMinor else 0.0
    val level: BudgetLevel get() = when {
        percent >= 100 -> BudgetLevel.EXCEEDED
        percent >= 90 -> BudgetLevel.WARNING_90
        percent >= 70 -> BudgetLevel.WARNING_70
        else -> BudgetLevel.OK
    }
}

data class MonthProjection(
    val spentCopMinor: Long,
    val scheduledCopMinor: Long,
    val variableEstimateCopMinor: Long,
) {
    val totalCopMinor: Long get() = spentCopMinor + scheduledCopMinor + variableEstimateCopMinor
}

/**
 * Cálculos financieros puros. Las transferencias (incluido el pago de una tarjeta)
 * nunca cuentan como ingreso ni gasto; solo mueven saldo entre cuentas.
 */
object Finance {
    fun totals(movements: List<Movement>, range: DateRange): Totals {
        var income = 0L
        var expense = 0L
        var pending = 0L
        for (m in movements) {
            if (m.date !in range) continue
            val done = m.status == TxStatus.COMPLETED
            when (m.type) {
                TxType.INCOME -> if (done) income += m.amountCopMinor else pending += m.amountCopMinor
                TxType.EXPENSE -> if (done) expense += m.amountCopMinor
                TxType.TRANSFER -> Unit
            }
        }
        return Totals(income, expense, pending)
    }

    fun accountBalances(accounts: List<Account>, movements: List<Movement>): Map<String, Long> {
        val balances = accounts.associate { it.id to it.initialBalanceCopMinor }.toMutableMap()
        fun add(id: String?, delta: Long) {
            if (id != null && id in balances) balances[id] = balances.getValue(id) + delta
        }
        for (m in movements) {
            if (m.status != TxStatus.COMPLETED) continue
            when (m.type) {
                TxType.INCOME -> add(m.accountId, m.amountCopMinor)
                TxType.EXPENSE -> add(m.accountId, -m.amountCopMinor)
                TxType.TRANSFER -> {
                    add(m.accountId, -m.amountCopMinor)
                    add(m.toAccountId, m.amountCopMinor)
                }
            }
        }
        return balances
    }

    /** Dinero disponible: todo menos ahorro y tarjetas de crédito. */
    fun available(accounts: List<Account>, balances: Map<String, Long>): Long = accounts
        .filter { it.type != AccountType.SAVINGS && it.type != AccountType.CREDIT_CARD }
        .sumOf { balances[it.id] ?: 0 }

    fun savings(accounts: List<Account>, balances: Map<String, Long>): Long =
        accounts.filter { it.type == AccountType.SAVINGS }.sumOf { balances[it.id] ?: 0 }

    fun cardDebt(accounts: List<Account>, balances: Map<String, Long>): Long = accounts
        .filter { it.type == AccountType.CREDIT_CARD }
        .sumOf { maxOf(0, -(balances[it.id] ?: 0)) }

    fun expensesByCategory(movements: List<Movement>, range: DateRange): List<Pair<String?, Long>> = movements
        .filter { it.type == TxType.EXPENSE && it.status == TxStatus.COMPLETED && it.date in range }
        .groupBy { it.categoryId }
        .map { (id, list) -> id to list.sumOf { it.amountCopMinor } }
        .sortedByDescending { it.second }

    fun budgetStatuses(budgets: List<Budget>, movements: List<Movement>, month: DateRange): List<BudgetStatus> =
        budgets.map { budget ->
            val spent = movements.filter {
                it.type == TxType.EXPENSE && it.status == TxStatus.COMPLETED && it.date in month &&
                    (budget.categoryId == null || it.categoryId == budget.categoryId)
            }.sumOf { it.amountCopMinor }
            BudgetStatus(budget, spent)
        }

    /**
     * Estimación del gasto al cierre del mes de [today]:
     * lo ya gastado + lo pendiente y recurrente programado + el promedio diario de
     * gasto *variable* extendido a los días que faltan. Los gastos fijos y
     * extraordinarios no se extrapolan. Es una estimación, no un dato real.
     */
    fun projectMonth(movements: List<Movement>, recurrences: List<Recurrence>, today: LocalDate): MonthProjection? {
        val month = Periods.range(PeriodKind.MONTH, today)
        val expenses = movements.filter { it.type == TxType.EXPENSE && it.date in month }
        val done = expenses.filter { it.status == TxStatus.COMPLETED && !it.date.isAfter(today) }
        var scheduled = expenses.filter { it.status == TxStatus.PENDING || it.date.isAfter(today) }
            .sumOf { it.amountCopMinor }
        for (r in recurrences) {
            if (!r.active || r.template.type != TxType.EXPENSE) continue
            var date = r.nextDate
            while (!date.isAfter(month.endInclusive)) {
                if (date in month) scheduled += r.template.amountCopMinor
                date = Recurrences.next(r, date)
            }
        }
        val spent = done.sumOf { it.amountCopMinor }
        if (spent == 0L && scheduled == 0L) return null
        val variable = done.filter { it.expenseKind == null || it.expenseKind == ExpenseKind.VARIABLE }
            .sumOf { it.amountCopMinor }
        val remainingDays = (month.days - today.dayOfMonth).toInt()
        return MonthProjection(spent, scheduled, variable / today.dayOfMonth * remainingDays)
    }
}
