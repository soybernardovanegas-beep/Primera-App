package co.finanzasia.app.data

import androidx.room.withTransaction
import co.finanzasia.domain.*
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.util.UUID

data class HistoryEntry(val changedAt: Long, val action: String, val summary: String)

class FinanceRepository(
    private val db: FinanceDatabase,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val dao = db.dao()

    val movements = dao.movements().map { list -> list.map { it.fields.toDomain(it.id) } }
    val accounts = dao.accounts().map { list ->
        list.map { Account(it.id, it.name, AccountType.valueOf(it.type), it.initialBalanceCopMinor, it.archived) }
    }
    val categories = dao.categories().map { list ->
        list.map { Category(it.id, it.name, TxType.valueOf(it.type), it.archived) }
    }
    val budgets = dao.budgets().map { list ->
        list.map { Budget(it.categoryKey.ifEmpty { null }, it.monthlyCopMinor) }
    }
    val recurrences = dao.recurrences().map { list -> list.map { it.toDomain() } }
    val history = dao.history().map { list -> list.map { HistoryEntry(it.changedAt, it.action, it.summary) } }

    /** Configuración inicial: categorías y una cuenta de efectivo. Nunca crea movimientos. */
    suspend fun seedDefaults() = db.withTransaction {
        if (dao.categoryCount() == 0) {
            fun seed(type: TxType, names: List<String>) = names.map {
                CategoryEntity(UUID.nameUUIDFromBytes("$type|$it".toByteArray()).toString(), it, type.name, false)
            }
            (seed(TxType.EXPENSE, DEFAULT_EXPENSE) + seed(TxType.INCOME, DEFAULT_INCOME)).forEach { dao.upsert(it) }
        }
        if (dao.accountCount() == 0) {
            dao.upsert(AccountEntity("cash", "Efectivo", AccountType.CASH.name, 0, false))
        }
    }

    suspend fun save(movement: Movement) = db.withTransaction { write(movement) }

    private suspend fun write(movement: Movement) {
        require(Validation.check(movement) == null) { Validation.check(movement)!! }
        val old = dao.movement(movement.id)
        val fields = movement.toFields()
        if (old != null && old.fields == fields && old.deletedAt == null) return
        val time = now()
        dao.upsert(
            MovementEntity(
                id = movement.id, fields = fields,
                createdAt = old?.createdAt ?: time, updatedAt = time,
                externalId = old?.externalId, version = (old?.version ?: 0) + 1,
            ),
        )
        dao.insert(HistoryEntity(0, movement.id, time, if (old == null) "CREATE" else "UPDATE", summary(movement)))
    }

    /** Borrado lógico: el movimiento sale de los cálculos pero queda en el historial. */
    suspend fun delete(id: String) = db.withTransaction {
        val old = dao.movement(id) ?: return@withTransaction
        if (old.deletedAt != null) return@withTransaction
        val time = now()
        dao.upsert(old.copy(deletedAt = time, updatedAt = time, version = old.version + 1))
        dao.insert(HistoryEntity(0, id, time, "DELETE", summary(old.fields.toDomain(id))))
    }

    suspend fun save(account: Account) = dao.upsert(
        AccountEntity(account.id, account.name.trim(), account.type.name, account.initialBalanceCopMinor, account.archived),
    )

    /** Si tiene movimientos se archiva; si no, se elimina. */
    suspend fun remove(account: Account) = db.withTransaction {
        val entity = AccountEntity(account.id, account.name, account.type.name, account.initialBalanceCopMinor, true)
        if (dao.accountUses(account.id) == 0) dao.delete(entity) else dao.upsert(entity)
    }

    suspend fun save(category: Category) = dao.upsert(
        CategoryEntity(category.id, category.name.trim(), category.type.name, category.archived),
    )

    suspend fun remove(category: Category) = db.withTransaction {
        val entity = CategoryEntity(category.id, category.name, category.type.name, true)
        dao.deleteBudget(category.id)
        if (dao.categoryUses(category.id) == 0) dao.delete(entity) else dao.upsert(entity)
    }

    suspend fun setBudget(categoryId: String?, monthlyCopMinor: Long?) {
        val key = categoryId.orEmpty()
        if (monthlyCopMinor == null) dao.deleteBudget(key) else dao.upsert(BudgetEntity(key, monthlyCopMinor))
    }

    suspend fun save(recurrence: Recurrence) = dao.upsert(recurrence.toEntity())

    suspend fun remove(recurrence: Recurrence) = dao.delete(recurrence.toEntity())

    /** Crea como PENDIENTES los recurrentes vencidos. Seguro de ejecutar varias veces. */
    suspend fun generateDue(today: LocalDate) = db.withTransaction {
        for (entity in dao.dueRecurrences(today.toEpochDay())) {
            val (due, next) = Recurrences.due(entity.toDomain(), today)
            due.filter { dao.movement(it.id) == null }.forEach { write(it) }
            dao.upsert(entity.copy(nextEpochDay = next.toEpochDay()))
        }
    }

    private fun summary(m: Movement) =
        "${m.type.label} · ${Money.format(m.amountMinor, m.currency)} · " +
            "${m.description.ifBlank { "Sin descripción" }} · ${Periods.DATE.format(m.date)}" +
            if (m.status == TxStatus.PENDING) " · Pendiente" else ""

    companion object {
        val DEFAULT_EXPENSE = listOf(
            "Vivienda", "Alimentación", "Transporte", "Salud", "Educación", "Entretenimiento",
            "Servicios públicos", "Tecnología", "Compras personales", "Negocios", "Familia",
            "Deudas", "Impuestos", "Viajes", "Otros",
        )
        val DEFAULT_INCOME = listOf(
            "Salario", "Comisiones", "Bonificaciones", "Ventas", "Negocios", "Inversiones",
            "Rendimientos", "Ingresos extraordinarios", "Otros",
        )
    }
}

private fun Movement.toFields() = MovementFields(
    type.name, amountMinor, currency, rateToCop, amountCopMinor, description.trim(), date.toEpochDay(),
    minuteOfDay, categoryId.takeIf { type != TxType.TRANSFER }, subcategory.trim(), accountId,
    toAccountId.takeIf { type == TxType.TRANSFER }, paymentMethod?.name, expenseKind?.name, source.trim(),
    status.name, tags.joinToString("\n"), notes.trim(),
)

private fun MovementFields.toDomain(id: String) = Movement(
    id = id, type = TxType.valueOf(type), amountMinor = amountMinor, currency = currency,
    rateToCop = rateToCop, amountCopMinor = amountCopMinor, description = description,
    date = LocalDate.ofEpochDay(epochDay), minuteOfDay = minuteOfDay, categoryId = categoryId,
    subcategory = subcategory, accountId = accountId, toAccountId = toAccountId,
    paymentMethod = paymentMethod?.let(PaymentMethod::valueOf),
    expenseKind = expenseKind?.let(ExpenseKind::valueOf), source = source,
    status = TxStatus.valueOf(status), tags = tags.split('\n').filter { it.isNotEmpty() }, notes = notes,
)

private fun RecurrenceEntity.toDomain() = Recurrence(
    id, fields.toDomain(id), Frequency.valueOf(frequency), intervalDays, anchorDay,
    LocalDate.ofEpochDay(nextEpochDay), active,
)

private fun Recurrence.toEntity() = RecurrenceEntity(
    id, template.toFields(), frequency.name, intervalDays, anchorDay, nextDate.toEpochDay(), active,
)
