package co.finanzasia.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import co.finanzasia.app.ui.BOGOTA
import co.finanzasia.app.ui.FinanzasViewModel
import co.finanzasia.app.ui.UiState
import co.finanzasia.app.ui.components.Hint
import co.finanzasia.app.ui.components.ListRow
import co.finanzasia.app.ui.theme.Green
import co.finanzasia.app.ui.theme.Red
import co.finanzasia.app.ui.theme.TextSecondary
import co.finanzasia.domain.*
import java.time.Instant
import java.time.format.DateTimeFormatter

private val TABS = listOf("Gastos", "Ingresos", "Traslados", "Historial")

@Composable
fun MovementsScreen(state: UiState, viewModel: FinanzasViewModel, onEdit: (String) -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    Column(Modifier.fillMaxSize()) {
        PrimaryScrollableTabRow(tab, edgePadding = 0.dp) {
            TABS.forEachIndexed { i, label -> Tab(tab == i, { tab = i }, text = { Text(label) }) }
        }
        if (tab == 3) {
            HistoryList(state)
            return@Column
        }
        val type = TxType.entries[tab]
        OutlinedTextField(
            query, { query = it }, Modifier.fillMaxWidth().padding(16.dp, 8.dp), singleLine = true,
            label = { Text("Buscar por descripción, categoría o etiqueta") },
        )
        val list = state.movements.filter { m ->
            m.type == type && (query.isBlank() || listOf(
                m.description, state.categoryName(m.categoryId), m.subcategory, m.source, m.notes, m.tags.joinToString(" "),
            ).any { it.contains(query.trim(), ignoreCase = true) })
        }
        if (list.isEmpty()) {
            Hint(
                if (query.isBlank()) "Todavía no hay registros. Usa el botón + para agregar el primero."
                else "Sin resultados.",
                Modifier.padding(16.dp),
            )
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
            items(list, key = { it.id }) { m ->
                MovementRow(state, m, { onEdit(m.id) }) { viewModel.confirm(m) }
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun MovementRow(state: UiState, m: Movement, onClick: () -> Unit, onConfirm: () -> Unit) {
    val title = m.description.ifBlank {
        if (m.type == TxType.TRANSFER) "Transferencia" else state.categoryName(m.categoryId)
    }
    val detail = if (m.type == TxType.TRANSFER) {
        "${state.accountName(m.accountId)} → ${state.accountName(m.toAccountId)}"
    } else {
        "${state.categoryName(m.categoryId)} · ${state.accountName(m.accountId)}"
    }
    ListRow(title, "${Periods.DATE.format(m.date)} · $detail", onClick) {
        Column(horizontalAlignment = Alignment.End) {
            Text(
                Money.format(m.amountMinor, m.currency), style = MaterialTheme.typography.titleSmall,
                color = when (m.type) {
                    TxType.INCOME -> Green
                    TxType.EXPENSE -> Red
                    TxType.TRANSFER -> TextSecondary
                },
            )
            if (m.currency != Money.COP) Hint(Money.format(m.amountCopMinor))
            if (m.status == TxStatus.PENDING) {
                TextButton(onConfirm, contentPadding = PaddingValues(4.dp)) {
                    Text(if (m.type == TxType.INCOME) "Marcar recibido" else "Marcar pagado")
                }
            }
        }
    }
}

@Composable
private fun HistoryList(state: UiState) {
    val format = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
    if (state.history.isEmpty()) Hint("Aquí verás cada creación, edición y eliminación.", Modifier.padding(16.dp))
    LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
        items(state.history) { entry ->
            val action = when (entry.action) {
                "CREATE" -> "Creado"
                "UPDATE" -> "Editado"
                else -> "Eliminado"
            }
            ListItem(
                headlineContent = { Text(entry.summary) },
                supportingContent = {
                    Text("$action · ${format.format(Instant.ofEpochMilli(entry.changedAt).atZone(BOGOTA))}", color = TextSecondary)
                },
            )
            HorizontalDivider()
        }
    }
}
