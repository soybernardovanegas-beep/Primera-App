package co.finanzasia.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

private fun d(text: String) = LocalDate.parse(text)

private fun mv(
    type: TxType, amount: Long, date: String = "2026-03-10", account: String = "bank",
    to: String? = null, status: TxStatus = TxStatus.COMPLETED, category: String? = "food",
    kind: ExpenseKind? = null, id: String = "$type-$amount-$date", description: String = "x",
) = Movement(
    id, type, amount, "COP", "1", amount, description, d(date), 0, category,
    accountId = account, toAccountId = to, status = status, expenseKind = kind,
)

class MoneyTest {
    @Test fun parsesColombianAndPlainFormats() {
        assertEquals(4_500_000L, Money.parse("45.000"))
        assertEquals(4_500_000L, Money.parse("45000"))
        assertEquals(4_500_000L, Money.parse("$ 45.000"))
        assertEquals(125_050L, Money.parse("1.250,50"))
        assertEquals(1_250L, Money.parse("12.5"))
        assertEquals(100_000_000L, Money.parse("1.000.000"))
    }

    @Test fun rejectsInvalidOrAmbiguous() {
        listOf("", "0", "-5", "abc", "1.00.000", "1,234,5", "12,345", "0.500", "9999999999999999999")
            .forEach { assertNull(it, Money.parse(it)) }
    }

    @Test fun formatsAndRoundTrips() {
        assertEquals("$ 45.000", Money.format(4_500_000))
        assertEquals("-$ 1.250,50", Money.format(-125_050))
        assertEquals("US$ 500,00", Money.format(50_000, "USD"))
        listOf(1L, 99L, 100L, 4_500_050L).forEach { assertEquals(it, Money.parse(Money.toInput(it))) }
    }

    @Test fun convertsWithRecordedRate() {
        val rate = Money.parseRate("4.150,25")!!
        assertEquals("4150.25", rate)
        assertEquals(207_512_500L, Money.toCop(50_000, rate))
    }
}

class PeriodsTest {
    private val today = d("2026-12-29")

    @Test fun ranges() {
        assertEquals(DateRange(d("2026-12-28"), d("2027-01-03")), Periods.range(PeriodKind.WEEK, today))
        assertEquals(DateRange(d("2026-11-01"), d("2026-11-30")), Periods.range(PeriodKind.MONTH, today, -1))
        assertEquals(DateRange(d("2026-10-01"), d("2026-12-31")), Periods.range(PeriodKind.QUARTER, today))
        assertEquals(DateRange(d("2026-07-01"), d("2026-12-31")), Periods.range(PeriodKind.SEMESTER, today))
        assertEquals(DateRange(d("2025-01-01"), d("2025-12-31")), Periods.range(PeriodKind.YEAR, today, -1))
    }

    @Test fun bucketsCoverTheWholeRangeWithoutOverlap() {
        PeriodKind.entries.filter { it != PeriodKind.CUSTOM }.forEach { kind ->
            val range = Periods.range(kind, today)
            assertEquals(kind.name, range.days, Periods.buckets(range).sumOf { it.second.days })
        }
    }
}

class FinanceTest {
    private val march = Periods.range(PeriodKind.MONTH, d("2026-03-10"))
    private val accounts = listOf(
        Account("bank", "Banco", AccountType.BANK, 1_000),
        Account("card", "Visa", AccountType.CREDIT_CARD),
        Account("save", "Ahorro", AccountType.SAVINGS),
    )

    @Test fun cardPaymentIsNotCountedTwice() {
        val movements = listOf(
            mv(TxType.EXPENSE, 300, account = "card"),
            mv(TxType.TRANSFER, 300, account = "bank", to = "card", category = null),
        )
        assertEquals(300L, Finance.totals(movements, march).expenseCopMinor)
        val balances = Finance.accountBalances(accounts, movements)
        assertEquals(700L, balances["bank"])
        assertEquals(0L, balances["card"])
        assertEquals(0L, Finance.cardDebt(accounts, balances))
    }

    @Test fun pendingDoesNotCountAsMoney() {
        val movements = listOf(
            mv(TxType.INCOME, 5_000), mv(TxType.INCOME, 900, status = TxStatus.PENDING),
            mv(TxType.EXPENSE, 2_000), mv(TxType.EXPENSE, 100, date = "2026-02-28"),
        )
        val totals = Finance.totals(movements, march)
        assertEquals(5_000L, totals.incomeCopMinor)
        assertEquals(900L, totals.pendingIncomeCopMinor)
        assertEquals(3_000L, totals.balanceCopMinor)
        assertEquals(60.0, totals.savingsRate!!, 0.001)
        assertNull(Finance.totals(emptyList(), march).savingsRate)
    }

    @Test fun availableExcludesSavingsAndCards() {
        val movements = listOf(mv(TxType.TRANSFER, 400, to = "save", category = null))
        val balances = Finance.accountBalances(accounts, movements)
        assertEquals(600L, Finance.available(accounts, balances))
        assertEquals(400L, Finance.savings(accounts, balances))
    }

    @Test fun budgetLevels() {
        fun level(spent: Long) = Finance.budgetStatuses(
            listOf(Budget(null, 1_000)), listOf(mv(TxType.EXPENSE, spent)), march,
        ).single().level
        assertEquals(BudgetLevel.OK, level(699))
        assertEquals(BudgetLevel.WARNING_70, level(700))
        assertEquals(BudgetLevel.WARNING_90, level(900))
        assertEquals(BudgetLevel.EXCEEDED, level(1_000))
    }

    @Test fun projectionExtrapolatesOnlyVariableExpenses() {
        val movements = listOf(
            mv(TxType.EXPENSE, 1_000, kind = ExpenseKind.VARIABLE),
            mv(TxType.EXPENSE, 8_000, kind = ExpenseKind.FIXED, date = "2026-03-01"),
        )
        val p = Finance.projectMonth(movements, emptyList(), d("2026-03-10"))!!
        assertEquals(9_000L, p.spentCopMinor)
        assertEquals(2_100L, p.variableEstimateCopMinor) // 1000/10 * 21 días
        assertNull(Finance.projectMonth(emptyList(), emptyList(), d("2026-03-10")))
    }
}

class RecurrenceTest {
    private val monthly = Recurrence(
        "r1", mv(TxType.EXPENSE, 500), Frequency.MONTHLY, 0, anchorDay = 31, nextDate = d("2026-01-31"),
    )

    @Test fun monthlyKeepsAnchorDayAndStaysPending() {
        val (list, next) = Recurrences.due(monthly, d("2026-03-31"))
        assertEquals(listOf(d("2026-01-31"), d("2026-02-28"), d("2026-03-31")), list.map { it.date })
        assertTrue(list.all { it.status == TxStatus.PENDING })
        assertEquals(d("2026-04-30"), next)
    }

    @Test fun generationIsIdempotent() {
        val first = Recurrences.due(monthly, d("2026-02-28")).first.map { it.id }
        assertEquals(first, Recurrences.due(monthly, d("2026-02-28")).first.map { it.id })
        assertEquals(2, first.toSet().size)
    }
}

class CsvTest {
    @Test fun escapesSeparatorsAndFormulas() {
        val csv = Csv.export(
            listOf(mv(TxType.EXPENSE, 4_500_050, description = "=HYPERLINK(\"x\");y")),
            listOf(Category("food", "Alimentación", TxType.EXPENSE)),
            listOf(Account("bank", "Banco", AccountType.BANK)),
        )
        assertTrue(csv.contains("\"'=HYPERLINK(\"\"x\"\");y\""))
        assertTrue(csv.contains(";45000,50;COP;"))
        assertTrue(csv.contains("Alimentación"))
    }
}
