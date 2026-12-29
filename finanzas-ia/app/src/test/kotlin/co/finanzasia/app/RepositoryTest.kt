package co.finanzasia.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import co.finanzasia.app.data.FinanceDatabase
import co.finanzasia.app.data.FinanceRepository
import co.finanzasia.domain.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class RepositoryTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var db: FinanceDatabase
    private lateinit var repo: FinanceRepository
    private var clock = 1_000L

    @Before fun setUp() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(context, FinanceDatabase::class.java).allowMainThreadQueries().build()
        repo = FinanceRepository(db) { clock++ }
        repo.seedDefaults()
    }

    @After fun tearDown() = db.close()

    private suspend fun category(type: TxType) = repo.categories.first().first { it.type == type }.id

    private suspend fun expense(id: String = "e1", amount: Long = 4_500_000) = Movement(
        id, TxType.EXPENSE, amount, "COP", "1", amount, "Almuerzo", LocalDate.parse("2026-03-10"), 750,
        category(TxType.EXPENSE), accountId = "cash", paymentMethod = PaymentMethod.CASH,
        expenseKind = ExpenseKind.VARIABLE, tags = listOf("oficina", "diario"), notes = "nota",
    )

    @Test fun seedsConfigurationButNoMovements() = runBlocking {
        repo.seedDefaults()
        assertEquals(15 + 9, repo.categories.first().size)
        assertEquals(1, repo.accounts.first().size)
        assertTrue(repo.movements.first().isEmpty())
    }

    @Test fun savesAndReadsBackEveryField() = runBlocking {
        val original = expense()
        repo.save(original)
        assertEquals(original, repo.movements.first().single())
    }

    @Test fun editAndDeleteKeepHistory() = runBlocking {
        val original = expense()
        repo.save(original)
        repo.save(original) // guardar sin cambios no agrega versión
        repo.save(original.copy(amountMinor = 100, amountCopMinor = 100))
        repo.delete(original.id)
        repo.delete(original.id)
        assertTrue(repo.movements.first().isEmpty())
        assertEquals(listOf("DELETE", "UPDATE", "CREATE"), repo.history.first().map { it.action })
        val row = db.dao().movement(original.id)!!
        assertEquals(3, row.version)
        assertNotNull(row.deletedAt)
    }

    @Test fun rejectsInvalidMovements() = runBlocking {
        val bad = expense().copy(type = TxType.TRANSFER, toAccountId = "cash", categoryId = null)
        assertTrue(runCatching { repo.save(bad) }.isFailure)
        assertTrue(runCatching { repo.save(expense().copy(accountId = "no-existe")) }.isFailure)
        assertTrue(repo.movements.first().isEmpty())
    }

    @Test fun usedAccountsAndCategoriesAreArchivedNotDeleted() = runBlocking {
        val e = expense()
        repo.save(e)
        repo.remove(repo.accounts.first().single())
        repo.remove(repo.categories.first().first { it.id == e.categoryId })
        assertTrue(repo.accounts.first().single().archived)
        assertTrue(repo.categories.first().first { it.id == e.categoryId }.archived)
        val unused = Account("tmp", "Temporal", AccountType.BANK)
        repo.save(unused)
        repo.remove(unused)
        assertTrue(repo.accounts.first().none { it.id == "tmp" })
    }

    @Test fun recurrencesGenerateOnceAndDeletedOnesDoNotReturn() = runBlocking {
        val start = LocalDate.parse("2026-01-15")
        val template = expense().copy(date = start)
        val r = Recurrence("r", template, Frequency.MONTHLY, 0, 15, LocalDate.parse("2026-02-15"))
        repo.save(r)
        repo.generateDue(LocalDate.parse("2026-03-20"))
        repo.generateDue(LocalDate.parse("2026-03-20"))
        val generated = repo.movements.first()
        assertEquals(2, generated.size)
        assertTrue(generated.all { it.status == TxStatus.PENDING })
        repo.delete(generated.first().id)
        repo.save(r) // volver la fecha atrás no revive el eliminado
        repo.generateDue(LocalDate.parse("2026-03-20"))
        assertEquals(1, repo.movements.first().size)
    }

    @Test fun dataSurvivesReopeningTheDatabase() = runBlocking {
        context.deleteDatabase("finanzas.db")
        val first = FinanceDatabase.open(context)
        FinanceRepository(first).apply { seedDefaults(); save(expense()) }
        first.close()
        val second = FinanceDatabase.open(context)
        assertEquals(4_500_000L, FinanceRepository(second).movements.first().single().amountCopMinor)
        second.close()
    }
}
