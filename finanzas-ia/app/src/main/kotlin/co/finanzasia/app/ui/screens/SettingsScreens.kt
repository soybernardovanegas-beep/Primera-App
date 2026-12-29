package co.finanzasia.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import co.finanzasia.app.ui.FinanzasViewModel
import co.finanzasia.app.ui.UiState
import co.finanzasia.app.ui.components.*
import co.finanzasia.app.ui.theme.Red
import co.finanzasia.domain.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

@Composable
fun SettingsScreen(onOpen: (String) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Text("Ajustes", Modifier.padding(16.dp), style = MaterialTheme.typography.titleLarge)
        listOf(
            Triple("accounts", "Cuentas", "Efectivo, bancos, tarjetas, billeteras y ahorro"),
            Triple("categories", "Categorías", "Crear, renombrar y eliminar"),
            Triple("budgets", "Presupuestos", "Límite mensual general y por categoría"),
            Triple("recurrences", "Movimientos recurrentes", "Pausar o eliminar repeticiones"),
            Triple("export", "Exportar datos", "Archivo CSV para Excel o Google Sheets"),
        ).forEach { (route, title, subtitle) ->
            ListRow(title, subtitle, { onOpen(route) })
            HorizontalDivider()
        }
        Hint("Moneda principal: COP · Zona horaria: America/Bogota · Tus datos se guardan en este teléfono.", Modifier.padding(16.dp))
    }
}

@Composable
private fun FormDialog(
    title: String, onDismiss: () -> Unit, onSave: () -> String?,
    onDelete: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit,
) {
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                content()
                error?.let { Text(it, color = Red) }
            }
        },
        confirmButton = { TextButton({ error = onSave(); if (error == null) onDismiss() }) { Text("Guardar") } },
        dismissButton = {
            Row {
                if (onDelete != null) TextButton({ onDelete(); onDismiss() }) { Text("Eliminar", color = Red) }
                TextButton(onDismiss) { Text("Cancelar") }
            }
        },
    )
}

@Composable
private fun AmountField(label: String, value: String, onChange: (String) -> Unit) =
    OutlinedTextField(
        value, onChange, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    )

@Composable
private fun NameField(value: String, onChange: (String) -> Unit) =
    OutlinedTextField(value, onChange, Modifier.fillMaxWidth(), label = { Text("Nombre") }, singleLine = true)

@Composable
fun AccountsScreen(state: UiState, viewModel: FinanzasViewModel, onBack: () -> Unit) {
    var editing by remember { mutableStateOf<Account?>(null) }
    var creating by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        ScreenTitle("Cuentas", onBack) { IconButton({ creating = true }) { Icon(Icons.Filled.Add, "Nueva cuenta") } }
        LazyColumn {
            items(state.accounts.filter { !it.archived }, key = { it.id }) { account ->
                ListRow(account.name, account.type.label, { editing = account }) {
                    Text(Money.format(state.balances[account.id] ?: 0))
                }
                HorizontalDivider()
            }
        }
    }
    if (creating || editing != null) {
        val original = editing
        var name by remember { mutableStateOf(original?.name.orEmpty()) }
        var type by remember { mutableStateOf(original?.type ?: AccountType.BANK) }
        var balance by remember { mutableStateOf(original?.let { Money.toInput(it.initialBalanceCopMinor) } ?: "0") }
        FormDialog(
            if (original == null) "Nueva cuenta" else "Editar cuenta",
            onDismiss = { creating = false; editing = null },
            onDelete = original?.takeIf { state.accounts.count { a -> !a.archived } > 1 }?.let { { viewModel.remove(it) } },
            onSave = {
                val initial = Money.parse(balance, allowZero = true, allowNegative = true)
                when {
                    name.isBlank() -> "Escribe un nombre."
                    initial == null -> "Saldo inicial no válido."
                    else -> {
                        viewModel.save(Account(original?.id ?: UUID.randomUUID().toString(), name, type, initial))
                        null
                    }
                }
            },
        ) {
            NameField(name) { name = it }
            DropdownField("Tipo", AccountType.entries, type, { it.label }) { type = it }
            AmountField("Saldo inicial (COP)", balance) { balance = it }
            Hint(
                if (type == AccountType.CREDIT_CARD) "Si ya debes dinero en la tarjeta, escríbelo con signo menos."
                else "El saldo que tenía la cuenta antes del primer movimiento que registres.",
            )
        }
    }
}

@Composable
fun CategoriesScreen(state: UiState, viewModel: FinanzasViewModel, onBack: () -> Unit) {
    var type by remember { mutableStateOf(TxType.EXPENSE) }
    var editing by remember { mutableStateOf<Category?>(null) }
    var creating by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        ScreenTitle("Categorías", onBack) { IconButton({ creating = true }) { Icon(Icons.Filled.Add, "Nueva categoría") } }
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(type == TxType.EXPENSE, { type = TxType.EXPENSE }, { Text("De gastos") })
            FilterChip(type == TxType.INCOME, { type = TxType.INCOME }, { Text("De ingresos") })
        }
        LazyColumn {
            items(state.categories.filter { it.type == type && !it.archived }, key = { it.id }) { category ->
                ListItem(
                    headlineContent = { Text(category.name) },
                    trailingContent = { TextButton({ editing = category }) { Text("Editar") } },
                )
                HorizontalDivider()
            }
        }
    }
    if (creating || editing != null) {
        val original = editing
        var name by remember { mutableStateOf(original?.name.orEmpty()) }
        FormDialog(
            if (original == null) "Nueva categoría" else "Editar categoría",
            onDismiss = { creating = false; editing = null },
            onDelete = original?.let { { viewModel.remove(it) } },
            onSave = {
                val repeated = state.categories.any {
                    !it.archived && it.id != original?.id && it.type == type && it.name.equals(name.trim(), true)
                }
                when {
                    name.isBlank() -> "Escribe un nombre."
                    repeated -> "Ya existe una categoría con ese nombre."
                    else -> {
                        viewModel.save(Category(original?.id ?: UUID.randomUUID().toString(), name, original?.type ?: type))
                        null
                    }
                }
            },
        ) {
            NameField(name) { name = it }
            if (original != null) Hint("Si tiene movimientos, al eliminarla se oculta pero el historial la conserva.")
        }
    }
}

@Composable
fun BudgetsScreen(state: UiState, viewModel: FinanzasViewModel, onBack: () -> Unit) {
    // "" representa el presupuesto general.
    var editing by remember { mutableStateOf<String?>(null) }
    val budgets = state.budgets.associateBy { it.categoryId.orEmpty() }
    val rows = listOf("" to "Presupuesto general del mes") +
        state.categories.filter { it.type == TxType.EXPENSE && !it.archived }.map { it.id to it.name }
    Column(Modifier.fillMaxSize()) {
        ScreenTitle("Presupuestos", onBack)
        LazyColumn {
            items(rows, key = { it.first }) { (key, name) ->
                ListRow(name, "Toca para definir el límite mensual", { editing = key }) {
                    Text(budgets[key]?.let { Money.format(it.monthlyCopMinor) } ?: "—")
                }
                HorizontalDivider()
            }
        }
    }
    editing?.let { key ->
        var amount by remember(key) { mutableStateOf(budgets[key]?.let { Money.toInput(it.monthlyCopMinor) }.orEmpty()) }
        FormDialog(
            rows.first { it.first == key }.second,
            onDismiss = { editing = null },
            onDelete = budgets[key]?.let { { viewModel.setBudget(key.ifEmpty { null }, null) } },
            onSave = {
                val value = Money.parse(amount)
                if (value == null) "Escribe un valor mayor que cero."
                else {
                    viewModel.setBudget(key.ifEmpty { null }, value)
                    null
                }
            },
        ) { AmountField("Límite mensual (COP)", amount) { amount = it } }
    }
}

@Composable
fun RecurrencesScreen(state: UiState, viewModel: FinanzasViewModel, onBack: () -> Unit) {
    var deleting by remember { mutableStateOf<Recurrence?>(null) }
    Column(Modifier.fillMaxSize()) {
        ScreenTitle("Movimientos recurrentes", onBack)
        if (state.recurrences.isEmpty()) {
            Hint("Al registrar un gasto o ingreso, elige una opción en «Repetir».", Modifier.padding(16.dp))
        }
        LazyColumn {
            items(state.recurrences, key = { it.id }) { r ->
                val t = r.template
                ListItem(
                    headlineContent = {
                        Text("${t.description.ifBlank { state.categoryName(t.categoryId) }} · ${Money.format(t.amountMinor, t.currency)}")
                    },
                    supportingContent = {
                        val every = if (r.frequency == Frequency.CUSTOM) "Cada ${r.intervalDays} días" else r.frequency.label
                        Column {
                            Text("${t.type.label} · $every · " + if (r.active) "próximo ${Periods.DATE.format(r.nextDate)}" else "en pausa")
                            TextButton({ deleting = r }) { Text("Eliminar", color = Red) }
                        }
                    },
                    trailingContent = {
                        Switch(r.active, { on ->
                            // Al reactivar no se generan las fechas que pasaron durante la pausa.
                            var next = r.nextDate
                            if (on) while (next.isBefore(state.today)) next = Recurrences.next(r, next)
                            viewModel.save(r.copy(active = on, nextDate = next))
                        })
                    },
                )
                HorizontalDivider()
            }
        }
    }
    deleting?.let {
        ConfirmDialog(
            "¿Eliminar la repetición?", "Los movimientos ya creados se conservan.", "Eliminar",
            onConfirm = { viewModel.remove(it) }, onDismiss = { deleting = null },
        )
    }
}

@Composable
fun ExportScreen(state: UiState, viewModel: FinanzasViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val csv = Csv.export(state.movements, state.categories, state.accounts)
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(csv.toByteArray()) }
                }
            }
            viewModel.showMessage(if (result.isSuccess) "Archivo guardado." else "No se pudo guardar el archivo.")
        }
    }
    Column(Modifier.fillMaxSize()) {
        ScreenTitle("Exportar datos", onBack)
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Se exportan ${state.movements.size} movimientos con sus categorías y cuentas.")
            Hint("El archivo contiene tu información financiera sin cifrar. Guárdalo en un lugar privado.")
            Button(
                { launcher.launch("finanzas-ia-${state.today}.csv") },
                Modifier.fillMaxWidth(), enabled = state.movements.isNotEmpty(),
            ) { Text("Guardar archivo CSV") }
        }
    }
}
