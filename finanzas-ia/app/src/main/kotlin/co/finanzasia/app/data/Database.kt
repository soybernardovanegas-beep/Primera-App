package co.finanzasia.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** Campos de un movimiento, compartidos por los movimientos y las plantillas recurrentes. */
data class MovementFields(
    val type: String,
    val amountMinor: Long,
    val currency: String,
    val rateToCop: String,
    val amountCopMinor: Long,
    val description: String,
    val epochDay: Long,
    val minuteOfDay: Int,
    val categoryId: String?,
    val subcategory: String,
    val accountId: String,
    val toAccountId: String?,
    val paymentMethod: String?,
    val expenseKind: String?,
    val source: String,
    val status: String,
    val tags: String,
    val notes: String,
)

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(AccountEntity::class, ["id"], ["accountId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(AccountEntity::class, ["id"], ["toAccountId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(CategoryEntity::class, ["id"], ["categoryId"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index("epochDay"), Index("externalId"), Index("accountId"), Index("toAccountId"), Index("categoryId")],
)
data class MovementEntity(
    @PrimaryKey val id: String,
    @Embedded val fields: MovementFields,
    val createdAt: Long,
    val updatedAt: Long,
    /** Los cuatro campos siguientes los usará la sincronización (fase 2). */
    val externalId: String? = null,
    val version: Int = 1,
    val syncState: String = "LOCAL",
    val deletedAt: Long? = null,
)

@Entity(tableName = "transaction_history", indices = [Index("transactionId"), Index("changedAt")])
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val transactionId: String,
    val changedAt: Long,
    /** CREATE, UPDATE o DELETE. */
    val action: String,
    /** Resumen legible del movimiento tal como quedó. */
    val summary: String,
)

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String,
    val initialBalanceCopMinor: Long,
    val archived: Boolean,
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String,
    val archived: Boolean,
)

@Entity(tableName = "budgets")
data class BudgetEntity(
    /** "" = presupuesto general. */
    @PrimaryKey val categoryKey: String,
    val monthlyCopMinor: Long,
)

@Entity(tableName = "recurring_transactions")
data class RecurrenceEntity(
    @PrimaryKey val id: String,
    @Embedded val fields: MovementFields,
    val frequency: String,
    val intervalDays: Int,
    val anchorDay: Int,
    val nextEpochDay: Long,
    val active: Boolean,
)

@Dao
interface FinanceDao {
    @Query("SELECT * FROM transactions WHERE deletedAt IS NULL ORDER BY epochDay DESC, minuteOfDay DESC, createdAt DESC")
    fun movements(): Flow<List<MovementEntity>>

    /** Incluye eliminados, para no recrear un recurrente que el usuario borró. */
    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun movement(id: String): MovementEntity?

    @Upsert suspend fun upsert(entity: MovementEntity)

    @Query("SELECT * FROM transaction_history ORDER BY changedAt DESC, id DESC LIMIT 500")
    fun history(): Flow<List<HistoryEntity>>

    @androidx.room.Insert suspend fun insert(entry: HistoryEntity)

    @Query("SELECT * FROM accounts ORDER BY name COLLATE NOCASE")
    fun accounts(): Flow<List<AccountEntity>>

    @Upsert suspend fun upsert(entity: AccountEntity)
    @Delete suspend fun delete(entity: AccountEntity)

    @Query("SELECT COUNT(*) FROM accounts")
    suspend fun accountCount(): Int

    @Query(
        "SELECT (SELECT COUNT(*) FROM transactions WHERE accountId = :id OR toAccountId = :id) + " +
            "(SELECT COUNT(*) FROM recurring_transactions WHERE accountId = :id OR toAccountId = :id)",
    )
    suspend fun accountUses(id: String): Int

    @Query("SELECT * FROM categories ORDER BY name COLLATE NOCASE")
    fun categories(): Flow<List<CategoryEntity>>

    @Upsert suspend fun upsert(entity: CategoryEntity)
    @Delete suspend fun delete(entity: CategoryEntity)

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun categoryCount(): Int

    @Query(
        "SELECT (SELECT COUNT(*) FROM transactions WHERE categoryId = :id) + " +
            "(SELECT COUNT(*) FROM recurring_transactions WHERE categoryId = :id)",
    )
    suspend fun categoryUses(id: String): Int

    @Query("SELECT * FROM budgets")
    fun budgets(): Flow<List<BudgetEntity>>

    @Upsert suspend fun upsert(entity: BudgetEntity)

    @Query("DELETE FROM budgets WHERE categoryKey = :key")
    suspend fun deleteBudget(key: String)

    @Query("SELECT * FROM recurring_transactions ORDER BY nextEpochDay")
    fun recurrences(): Flow<List<RecurrenceEntity>>

    @Query("SELECT * FROM recurring_transactions WHERE active = 1 AND nextEpochDay <= :epochDay")
    suspend fun dueRecurrences(epochDay: Long): List<RecurrenceEntity>

    @Upsert suspend fun upsert(entity: RecurrenceEntity)
    @Delete suspend fun delete(entity: RecurrenceEntity)
}

/** Las tablas de fases posteriores se agregan con migraciones; el esquema se exporta en app/schemas. */
@Database(
    entities = [
        MovementEntity::class, HistoryEntity::class, AccountEntity::class,
        CategoryEntity::class, BudgetEntity::class, RecurrenceEntity::class,
    ],
    version = 1,
)
abstract class FinanceDatabase : RoomDatabase() {
    abstract fun dao(): FinanceDao

    companion object {
        fun open(context: Context): FinanceDatabase =
            Room.databaseBuilder(context, FinanceDatabase::class.java, "finanzas.db").build()
    }
}
