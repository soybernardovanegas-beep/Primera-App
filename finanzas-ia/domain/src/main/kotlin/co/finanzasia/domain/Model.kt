package co.finanzasia.domain

import java.time.LocalDate

enum class TxType(val label: String) { EXPENSE("Gasto"), INCOME("Ingreso"), TRANSFER("Transferencia") }

/** COMPLETED: dinero efectivamente pagado o recibido. PENDING: todavía no mueve saldos. */
enum class TxStatus { COMPLETED, PENDING }

enum class ExpenseKind(val label: String) {
    VARIABLE("Variable"), FIXED("Fijo"), EXTRAORDINARY("Extraordinario"), RECURRING("Recurrente")
}

enum class PaymentMethod(val label: String) {
    CASH("Efectivo"), DEBIT("Tarjeta débito"), CREDIT("Tarjeta de crédito"),
    BANK_TRANSFER("Transferencia"), WALLET("Billetera digital"), OTHER("Otro")
}

enum class AccountType(val label: String) {
    CASH("Efectivo"), BANK("Cuenta bancaria"), CREDIT_CARD("Tarjeta de crédito"),
    DEBIT_CARD("Tarjeta débito"), WALLET("Billetera digital"), SAVINGS("Cuenta de ahorro"), OTHER("Otra")
}

enum class Frequency(val label: String) {
    WEEKLY("Semanal"), BIWEEKLY("Quincenal"), MONTHLY("Mensual"), CUSTOM("Personalizado")
}

data class Movement(
    val id: String,
    val type: TxType,
    /** Valor en centavos de la moneda original. Siempre positivo. */
    val amountMinor: Long,
    val currency: String,
    /** Pesos colombianos por una unidad de [currency]. "1" para COP. */
    val rateToCop: String,
    val amountCopMinor: Long,
    val description: String,
    val date: LocalDate,
    val minuteOfDay: Int,
    val categoryId: String?,
    val subcategory: String = "",
    val accountId: String,
    val toAccountId: String? = null,
    val paymentMethod: PaymentMethod? = null,
    val expenseKind: ExpenseKind? = null,
    val source: String = "",
    val status: TxStatus = TxStatus.COMPLETED,
    val tags: List<String> = emptyList(),
    val notes: String = "",
)

data class Account(
    val id: String,
    val name: String,
    val type: AccountType,
    val initialBalanceCopMinor: Long = 0,
    val archived: Boolean = false,
)

data class Category(
    val id: String,
    val name: String,
    val type: TxType,
    val archived: Boolean = false,
)

/** [categoryId] nulo = presupuesto mensual general. */
data class Budget(val categoryId: String?, val monthlyCopMinor: Long)

data class Recurrence(
    val id: String,
    val template: Movement,
    val frequency: Frequency,
    val intervalDays: Int,
    /** Día del mes deseado, para que 31 → 28 feb → 31 mar no se desplace. */
    val anchorDay: Int,
    val nextDate: LocalDate,
    val active: Boolean = true,
)
