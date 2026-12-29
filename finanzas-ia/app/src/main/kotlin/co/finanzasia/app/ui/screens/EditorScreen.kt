package co.finanzasia.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import co.finanzasia.app.ui.FinanzasViewModel
import co.finanzasia.app.ui.UiState
import co.finanzasia.app.ui.components.*
import co.finanzasia.app.ui.theme.Red
import co.finanzasia.domain.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID

private val CURRENCIES = listOf("COP", "USD", "EUR", "MXN", "PEN", "USDT")

@Composable
fun ScreenTitle(title: String, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") }
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
        actions()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(state: UiState, viewModel: FinanzasViewModel, type: TxType, original: Movement?, onDone: () -> Unit) {
    val id = rememberSaveable { original?.id ?: UUID.randomUUID().toString() }
    var amount by rememberSaveable { mutableStateOf(original?.let { Money.toInput(it.amountMinor) }.orEmpty()) }
    var currency by rememberSaveable { mutableStateOf(original?.currency ?: Money.COP) }
    var rate by rememberSaveable { mutableStateOf(original?.takeIf { it.currency != Money.COP }?.rateToCop?.replace('.', ',').orEmpty()) }
    var description by rememberSaveable { mutableStateOf(original?.description.orEmpty()) }
    var day by rememberSaveable { mutableLongStateOf((original?.date ?: state.today).toEpochDay()) }
    var minute by rememberSaveable { mutableIntStateOf(original?.minuteOfDay ?: viewModel.nowMinuteOfDay()) }
    val accounts = state.accounts.filter { !it.archived || it.id == original?.accountId || it.id == original?.toAccountId }
    var accountId by rememberSaveable { mutableStateOf(original?.accountId ?: accounts.firstOrNull()?.id.orEmpty()) }
    var toAccountId by rememberSaveable { mutableStateOf(original?.toAccountId.orEmpty()) }
    var categoryId by rememberSaveable { mutableStateOf(original?.categoryId.orEmpty()) }
    var subcategory by rememberSaveable { mutableStateOf(original?.subcategory.orEmpty()) }
    var method by rememberSaveable { mutableStateOf(original?.paymentMethod) }
    var kind by rememberSaveable { mutableStateOf(original?.expenseKind ?: ExpenseKind.VARIABLE) }
    var source by rememberSaveable { mutableStateOf(original?.source.orEmpty()) }
    var pending by rememberSaveable { mutableStateOf(original?.status == TxStatus.PENDING) }
    var tags by rememberSaveable { mutableStateOf(original?.tags?.joinToString(", ").orEmpty()) }
    var notes by rememberSaveable { mutableStateOf(original?.notes.orEmpty()) }
    var frequency by rememberSaveable { mutableStateOf<Frequency?>(null) }
    var interval by rememberSaveable { mutableStateOf("30") }
    var error by remember { mutableStateOf<String?>(null) }
    var pickDate by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val date = LocalDate.ofEpochDay(day)

    var saved by remember { mutableStateOf(false) }

    fun save() {
        if (saved) return
        val minor = Money.parse(amount)
            ?: return run { error = "Escribe un valor válido, por ejemplo 45.000 o 12,50." }
        val rateToCop = if (currency == Money.COP) "1"
        else Money.parseRate(rate) ?: return run { error = "Escribe a cuántos pesos equivale 1 $currency." }
        val cop = runCatching { Money.toCop(minor, rateToCop) }.getOrNull()
            ?: return run { error = "El valor convertido es demasiado grande." }
        val movement = Movement(
            id = id, type = type, amountMinor = minor, currency = currency, rateToCop = rateToCop,
            amountCopMinor = cop, description = description, date = date, minuteOfDay = minute,
            categoryId = categoryId.ifEmpty { null }, subcategory = subcategory, accountId = accountId,
            toAccountId = toAccountId.ifEmpty { null }, paymentMethod = method.takeIf { type == TxType.EXPENSE },
            expenseKind = kind.takeIf { type == TxType.EXPENSE }, source = source,
            status = if (pending) TxStatus.PENDING else TxStatus.COMPLETED,
            tags = tags.split(',').map { it.trim() }.filter { it.isNotEmpty() }, notes = notes,
        )
        Validation.check(movement)?.let { error = it; return }
        val recurrence = frequency?.let {
            val days = interval.toIntOrNull()?.takeIf { n -> n in 1..3650 }
            if (it == Frequency.CUSTOM && days == null) return run { error = "Escribe cada cuántos días se repite." }
            val base = Recurrence(UUID.randomUUID().toString(), movement, it, days ?: 0, date.dayOfMonth, date)
            base.copy(nextDate = Recurrences.next(base, date))
        }
        saved = true
        viewModel.save(movement, recurrence)
        onDone()
    }

    Column(Modifier.fillMaxSize()) {
        ScreenTitle("${if (original == null) "Nuevo" else "Editar"} ${type.label.lowercase()}", onDone) {
            if (original != null) IconButton({ confirmDelete = true }) { Icon(Icons.Filled.Delete, "Eliminar") }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp, 4.dp, 16.dp, 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    amount, { amount = it; error = null }, Modifier.weight(1.7f).testTag("amount"), singleLine = true,
                    label = { Text("Valor") }, textStyle = MaterialTheme.typography.headlineSmall,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                DropdownField("Moneda", (CURRENCIES + currency).distinct(), currency, { it }, Modifier.weight(1f)) { currency = it }
            }
            if (currency != Money.COP) {
                OutlinedTextField(
                    rate, { rate = it; error = null }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("Tasa: pesos por 1 $currency") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    supportingText = {
                        val preview = Money.parse(amount)?.let { a -> Money.parseRate(rate)?.let { r -> runCatching { Money.toCop(a, r) }.getOrNull() } }
                        Text(preview?.let { "Equivale a ${Money.format(it)}" } ?: "Usa la tasa a la que realmente se convirtió.")
                    },
                )
            }
            val sentences = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
            OutlinedTextField(
                description, { description = it }, Modifier.fillMaxWidth().testTag("description"),
                label = { Text("Descripción") }, keyboardOptions = sentences,
            )
            if (type != TxType.TRANSFER) {
                val categories = state.categories.filter { it.type == type && (!it.archived || it.id == categoryId) }
                DropdownField("Categoría", categories, categories.firstOrNull { it.id == categoryId }, { it.name }) {
                    categoryId = it.id
                    error = null
                }
            }
            if (type == TxType.EXPENSE) {
                OutlinedTextField(subcategory, { subcategory = it }, Modifier.fillMaxWidth(), label = { Text("Subcategoría (opcional)") }, keyboardOptions = sentences)
            }
            val accountLabel = when (type) {
                TxType.INCOME -> "Cuenta que recibe"
                TxType.TRANSFER -> "Desde"
                TxType.EXPENSE -> "Cuenta"
            }
            DropdownField(accountLabel, accounts, accounts.firstOrNull { it.id == accountId }, { it.name }) { accountId = it.id }
            if (type == TxType.TRANSFER) {
                DropdownField("Hacia", accounts, accounts.firstOrNull { it.id == toAccountId }, { it.name }) { toAccountId = it.id }
                Hint("El pago de una tarjeta se registra aquí: no suma como gasto nuevo.")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ pickDate = true }, Modifier.weight(1f)) { Text(Periods.DATE.format(date)) }
                OutlinedButton({ pickTime = true }, Modifier.weight(1f)) { Text("%02d:%02d".format(minute / 60, minute % 60)) }
            }
            if (type == TxType.EXPENSE) {
                DropdownField("Medio de pago", PaymentMethod.entries, method, { it.label }) { method = it }
                DropdownField("Tipo de gasto", ExpenseKind.entries, kind, { it.label }) { kind = it }
            }
            if (type == TxType.INCOME) {
                OutlinedTextField(source, { source = it }, Modifier.fillMaxWidth(), label = { Text("Fuente del ingreso") }, keyboardOptions = sentences)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (type == TxType.INCOME) "Pendiente por recibir" else "Pendiente por pagar",
                    Modifier.weight(1f),
                )
                Switch(pending, { pending = it })
            }
            if (original == null) {
                val options = listOf<Frequency?>(null) + Frequency.entries
                DropdownField("Repetir", options, frequency, { it?.label ?: "No se repite" }) { frequency = it }
                if (frequency == null) Unit else {
                    if (frequency == Frequency.CUSTOM) {
                        OutlinedTextField(
                            interval, { interval = it.filter(Char::isDigit) }, Modifier.fillMaxWidth(),
                            label = { Text("Cada cuántos días") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        )
                    }
                    Hint("Las siguientes fechas aparecerán como pendientes para que las confirmes.")
                }
            }
            OutlinedTextField(tags, { tags = it }, Modifier.fillMaxWidth(), label = { Text("Etiquetas (separadas por coma)") })
            OutlinedTextField(notes, { notes = it }, Modifier.fillMaxWidth(), label = { Text("Notas") }, minLines = 2, keyboardOptions = sentences)
        }
        Column(Modifier.padding(16.dp, 4.dp, 16.dp, 12.dp)) {
            error?.let { Text(it, color = Red) }
            Button(::save, Modifier.fillMaxWidth()) { Text("Guardar") }
        }
    }

    if (pickDate) {
        val picker = rememberDatePickerState(initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton({
                    picker.selectedDateMillis?.let { day = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay() }
                    pickDate = false
                }) { Text("Aceptar") }
            },
            dismissButton = { TextButton({ pickDate = false }) { Text("Cancelar") } },
        ) { DatePicker(picker) }
    }
    if (pickTime) {
        val picker = rememberTimePickerState(minute / 60, minute % 60, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickTime = false },
            confirmButton = { TextButton({ minute = picker.hour * 60 + picker.minute; pickTime = false }) { Text("Aceptar") } },
            dismissButton = { TextButton({ pickTime = false }) { Text("Cancelar") } },
            text = { TimeInput(picker) },
        )
    }
    if (confirmDelete && original != null) {
        ConfirmDialog(
            "¿Eliminar este movimiento?", "Saldrá de los cálculos. Quedará registrado en el historial.", "Eliminar",
            onConfirm = { viewModel.delete(original); onDone() }, onDismiss = { confirmDelete = false },
        )
    }
}
