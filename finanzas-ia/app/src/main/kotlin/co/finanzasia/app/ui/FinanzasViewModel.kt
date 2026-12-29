package co.finanzasia.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import co.finanzasia.app.data.FinanceRepository
import co.finanzasia.app.data.HistoryEntry
import co.finanzasia.domain.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

val BOGOTA: ZoneId = ZoneId.of("America/Bogota")

data class UiState(
    val loaded: Boolean = false,
    val today: LocalDate,
    val movements: List<Movement> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),
    val budgets: List<Budget> = emptyList(),
    val recurrences: List<Recurrence> = emptyList(),
    val history: List<HistoryEntry> = emptyList(),
) {
    fun categoryName(id: String?) = categories.firstOrNull { it.id == id }?.name ?: "Sin categoría"
    fun accountName(id: String?) = accounts.firstOrNull { it.id == id }?.name ?: "—"
    val balances by lazy { Finance.accountBalances(accounts, movements) }
}

class FinanzasViewModel(
    private val repository: FinanceRepository,
    private val todayProvider: () -> LocalDate = { LocalDate.now(BOGOTA) },
) : ViewModel() {
    private val today = MutableStateFlow(todayProvider())

    private val data = combine(
        repository.movements, repository.accounts, repository.categories, repository.budgets,
        combine(repository.recurrences, repository.history, ::Pair),
    ) { movements, accounts, categories, budgets, (recurrences, history) ->
        UiState(true, today.value, movements, accounts, categories, budgets, recurrences, history)
    }

    val state: StateFlow<UiState> = combine(data, today) { state, day -> state.copy(today = day) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, UiState(today = today.value))

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    init {
        launch {
            repository.seedDefaults()
            repository.generateDue(today.value)
        }
    }

    fun nowMinuteOfDay(): Int = LocalTime.now(BOGOTA).let { it.hour * 60 + it.minute }

    fun refreshToday() {
        today.value = todayProvider()
        launch { repository.generateDue(today.value) }
    }

    fun save(movement: Movement, recurrence: Recurrence? = null) = launch {
        repository.save(movement)
        if (recurrence != null) {
            repository.save(recurrence)
            repository.generateDue(today.value)
        }
    }

    fun confirm(movement: Movement) = launch {
        repository.save(movement.copy(status = TxStatus.COMPLETED))
    }

    fun delete(movement: Movement) = launch { repository.delete(movement.id) }
    fun save(account: Account) = launch { repository.save(account) }
    fun remove(account: Account) = launch { repository.remove(account) }
    fun save(category: Category) = launch { repository.save(category) }
    fun remove(category: Category) = launch { repository.remove(category) }
    fun setBudget(categoryId: String?, amount: Long?) = launch { repository.setBudget(categoryId, amount) }
    fun save(recurrence: Recurrence) = launch {
        repository.save(recurrence)
        repository.generateDue(today.value)
    }
    fun remove(recurrence: Recurrence) = launch { repository.remove(recurrence) }

    fun showMessage(text: String?) {
        _message.value = text
    }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch {
            runCatching { block() }.onFailure {
                if (it is kotlinx.coroutines.CancellationException) throw it
                _message.value = "No se pudo guardar: ${it.message}"
            }
        }
    }

    companion object {
        fun factory(repository: FinanceRepository): ViewModelProvider.Factory = viewModelFactory {
            initializer { FinanzasViewModel(repository) }
        }
    }
}
