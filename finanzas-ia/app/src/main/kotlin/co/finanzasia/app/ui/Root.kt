package co.finanzasia.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import co.finanzasia.app.ui.screens.*
import co.finanzasia.app.ui.theme.FinanzasTheme
import co.finanzasia.domain.TxType

private data class Tab(val route: String, val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

private val TABS = listOf(
    Tab("home", "Inicio", Icons.Filled.Home),
    Tab("movements", "Movimientos", Icons.AutoMirrored.Filled.List),
    Tab("stats", "Estadísticas", Icons.Filled.DateRange),
    Tab("settings", "Ajustes", Icons.Filled.Settings),
)

@Composable
fun FinanzasRoot(viewModel: FinanzasViewModel) = FinanzasTheme {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    val snackbar = remember { SnackbarHostState() }
    var menu by remember { mutableStateOf(false) }

    LaunchedEffect(message) {
        message?.let {
            viewModel.showMessage(null)
            snackbar.showSnackbar(it)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (TABS.any { it.route == route }) NavigationBar {
                TABS.forEach { tab ->
                    NavigationBarItem(
                        selected = route == tab.route,
                        onClick = {
                            nav.navigate(tab.route) {
                                popUpTo("home") { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(tab.icon, null) },
                        label = { Text(tab.label, maxLines = 1) },
                    )
                }
            }
        },
        floatingActionButton = {
            if (route == "home" || route == "movements") Box {
                FloatingActionButton({ menu = true }) { Icon(Icons.Filled.Add, "Registrar") }
                DropdownMenu(menu, { menu = false }) {
                    TxType.entries.forEach { type ->
                        DropdownMenuItem({ Text(type.label) }, { menu = false; nav.navigate("editor/${type.name}") })
                    }
                }
            }
        },
    ) { padding ->
        if (!state.loaded) {
            Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        fun edit(id: String) = nav.navigate("edit/$id")
        // Un doble toque en "Volver" no debe vaciar la pila y dejar la pantalla en blanco.
        val back: () -> Unit = { if (nav.previousBackStackEntry != null) nav.popBackStack() }
        NavHost(nav, "home", Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()) {
            composable("home") { DashboardScreen(state) }
            composable("movements") { MovementsScreen(state, viewModel, ::edit) }
            composable("stats") { StatsScreen(state) }
            composable("settings") { SettingsScreen { nav.navigate(it) } }
            composable("editor/{type}") { entry ->
                val type = TxType.valueOf(entry.arguments!!.getString("type")!!)
                EditorScreen(state, viewModel, type, null, back)
            }
            composable("edit/{id}") { entry ->
                val id = entry.arguments!!.getString("id")
                val movement = state.movements.firstOrNull { it.id == id }
                if (movement == null) LaunchedEffect(id) { nav.popBackStack("edit/{id}", inclusive = true) }
                else EditorScreen(state, viewModel, movement.type, movement, back)
            }
            composable("accounts") { AccountsScreen(state, viewModel, back) }
            composable("categories") { CategoriesScreen(state, viewModel, back) }
            composable("budgets") { BudgetsScreen(state, viewModel, back) }
            composable("recurrences") { RecurrencesScreen(state, viewModel, back) }
            composable("export") { ExportScreen(state, viewModel, back) }
        }
    }
}
