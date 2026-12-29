package co.finanzasia.app

import android.content.Context
import android.os.Looper
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import co.finanzasia.app.data.FinanceDatabase
import co.finanzasia.app.data.FinanceRepository
import co.finanzasia.app.ui.FinanzasRoot
import co.finanzasia.app.ui.FinanzasViewModel
import co.finanzasia.domain.*
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** Recorre la app real (Compose + ViewModel + Room) como lo haría una persona. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "es-rCO-w393dp-h851dp-xhdpi")
class AppUiTest {
    @get:Rule val compose = createComposeRule()

    private val today = LocalDate.parse("2026-03-20")
    private val db = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext<Context>(), FinanceDatabase::class.java,
    ).build()
    private val repo = FinanceRepository(db)

    @After fun tearDown() = db.close()

    private fun start() {
        val viewModel = FinanzasViewModel(repo) { today }
        compose.setContent { FinanzasRoot(viewModel) }
        waitForText("MI RESUMEN FINANCIERO")
    }

    private fun waitForText(text: String, substring: Boolean = false) = compose.waitUntil(10_000) {
        compose.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty()
    }

    private fun shot(name: String) {
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screenshots/$name.png")
    }

    private fun newMovement(type: String) {
        compose.onNodeWithContentDescription("Registrar").performClick()
        compose.onNodeWithText(type).performClick()
        waitForText("Guardar")
    }

    private fun choose(field: String, option: String) {
        compose.onNodeWithText(field).performScrollTo().performClick()
        compose.onNodeWithText(option).performScrollTo().performClick()
        compose.waitForIdle()
    }

    private fun movements() = runBlocking { repo.movements.first() }

    @Test fun registerIncomeAndExpenseThenEditAndDelete() {
        start()
        shot("01-inicio-vacio")

        newMovement("Ingreso")
        compose.onNodeWithText("Guardar").performClick()
        compose.onNodeWithText("Escribe un valor válido", substring = true).assertIsDisplayed()
        compose.onNodeWithTag("amount").performTextInput("3.000.000")
        compose.onNodeWithTag("description").performTextInput("Pago quincena")
        choose("Categoría", "Salario")
        compose.onNodeWithText("Guardar").performClick()
        waitForText("$ 3.000.000")

        newMovement("Gasto")
        compose.onNodeWithTag("amount").performTextInput("45.000")
        compose.onNodeWithTag("description").performTextInput("Almuerzo")
        choose("Categoría", "Alimentación")
        shot("02-nuevo-gasto")
        compose.onNodeWithText("Guardar").performClick()
        waitForText("$ 45.000")
        waitForText("$ 2.955.000") // saldo y balance
        shot("03-inicio-con-datos")

        compose.onNodeWithText("Movimientos").performClick()
        waitForText("Almuerzo")
        shot("04-movimientos")
        compose.onNodeWithText("Almuerzo").performClick()
        compose.onNodeWithTag("amount").performTextReplacement("52.000")
        compose.onNodeWithText("Guardar").performClick()
        waitForText("$ 52.000")

        compose.onNodeWithText("Almuerzo").performClick()
        compose.onNodeWithContentDescription("Eliminar").performClick()
        compose.onNode(hasText("Eliminar") and hasClickAction()).performClick()
        compose.waitUntil(10_000) { movements().size == 1 }

        compose.onNodeWithText("Historial").performClick()
        waitForText("Eliminado", substring = true)
        shot("05-historial")
        assertEquals(TxType.INCOME, movements().single().type)
    }

    @Test fun statisticsAndSettingsScreens() {
        runBlocking {
            repo.seedDefaults()
            repo.save(Account("bank", "Banco", AccountType.BANK, 100_000_000))
            repo.save(Account("save", "Ahorro", AccountType.SAVINGS))
            val categories = repo.categories.first()
            fun cat(name: String, type: TxType) = categories.first { it.name == name && it.type == type }.id
            suspend fun add(id: String, type: TxType, amount: Long, date: String, category: String, description: String) =
                repo.save(
                    Movement(
                        id, type, amount * 100, "COP", "1", amount * 100, description, LocalDate.parse(date), 600,
                        cat(category, type), accountId = "bank",
                        expenseKind = if (type == TxType.EXPENSE) ExpenseKind.VARIABLE else null,
                    ),
                )
            listOf("2026-01-05", "2026-02-05", "2026-03-05").forEachIndexed { i, date ->
                add("i$i", TxType.INCOME, 3_000_000L + i * 400_000, date, "Salario", "Salario")
                add("h$i", TxType.EXPENSE, 900_000, date, "Vivienda", "Arriendo")
                add("f$i", TxType.EXPENSE, 350_000L + i * 90_000, date, "Alimentación", "Mercado")
                add("t$i", TxType.EXPENSE, 150_000, date, "Transporte", "Gasolina")
            }
            repo.save(
                Movement("tr", TxType.TRANSFER, 50_000_000, "COP", "1", 50_000_000, "", today, 0, null, accountId = "bank", toAccountId = "save"),
            )
            repo.setBudget(null, 180_000_000)
            repo.setBudget(cat("Alimentación", TxType.EXPENSE), 50_000_000)
        }
        start()
        shot("06-inicio-con-historial")
        compose.onNodeWithText("Estadísticas").performClick()
        waitForText("Trimestre")
        compose.onNodeWithText("Trimestre").performClick()
        shot("07-estadisticas")
        compose.onNodeWithText("Ajustes").performClick()
        compose.onNodeWithText("Cuentas").performClick()
        waitForText("Ahorro")
        shot("08-cuentas")
        compose.onNodeWithContentDescription("Volver").performClick()
        compose.onNodeWithText("Presupuestos").performClick()
        waitForText("Presupuesto general del mes")
        shot("09-presupuestos")
    }

    /**
     * Un diálogo de Material con un campo de texto nunca queda "en reposo" bajo Robolectric,
     * así que aquí el reloj de la interfaz se avanza a mano.
     */
    @Test fun createCategoryBudgetAndAccountFromDialogs() {
        start()
        compose.onNodeWithText("Ajustes").performClick()
        compose.waitForIdle()

        openSetting("Categorías")
        inDialog { compose.onNodeWithContentDescription("Nueva categoría").performClick() }
        compose.onNodeWithText("Nombre").performTextInput("Mascotas")
        saveDialog { runBlocking { repo.categories.first().any { it.name == "Mascotas" } } }

        openSetting("Presupuestos")
        inDialog { compose.onNodeWithText("Presupuesto general del mes").performClick() }
        compose.onNodeWithText("Límite mensual (COP)").performTextInput("2.000.000")
        saveDialog { runBlocking { repo.budgets.first().singleOrNull()?.monthlyCopMinor == 200_000_000L } }

        openSetting("Cuentas")
        inDialog { compose.onNodeWithContentDescription("Nueva cuenta").performClick() }
        compose.onNodeWithText("Nombre").performTextInput("Nequi")
        compose.onNodeWithText("Saldo inicial (COP)").performTextReplacement("150.000")
        saveDialog { runBlocking { repo.accounts.first().any { it.name == "Nequi" && it.initialBalanceCopMinor == 15_000_000L } } }
    }

    private fun openSetting(title: String) {
        compose.onNodeWithText(title).performClick()
        compose.waitForIdle()
    }

    private fun inDialog(open: () -> Unit) {
        compose.mainClock.autoAdvance = false
        open()
        advance()
    }

    private fun advance() = repeat(10) {
        compose.mainClock.advanceTimeBy(100)
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun saveDialog(saved: () -> Boolean) {
        compose.onNodeWithText("Guardar").performClick()
        advance()
        compose.mainClock.autoAdvance = true
        compose.waitUntil(10_000, saved)
        compose.onNodeWithContentDescription("Volver").performClick()
        compose.waitForIdle()
    }
}
