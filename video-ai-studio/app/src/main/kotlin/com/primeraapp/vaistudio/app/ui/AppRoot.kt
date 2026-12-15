package com.primeraapp.vaistudio.app.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.primeraapp.vaistudio.app.ProjectViewModel
import com.primeraapp.vaistudio.design.VaiColors

private enum class Dest(val route: String, val label: String, val icon: ImageVector) {
    Home("inicio", "Inicio", Icons.Filled.Home),
    Editor("editor", "Editor", Icons.Filled.ContentCut),
    Ai("ia", "IA", Icons.Filled.AutoAwesome),
    Templates("plantillas", "Plantillas", Icons.Filled.Dashboard),
    Projects("proyectos", "Proyectos", Icons.Filled.Folder),
}

@Composable
fun AppRoot(vm: ProjectViewModel) {
    val nav = rememberNavController()
    val state by vm.state.collectAsStateWithLifecycle()
    val edScroll = androidx.compose.runtime.saveable.rememberSaveable(saver = androidx.compose.foundation.ScrollState.Saver) { androidx.compose.foundation.ScrollState(0) }
    val aiScroll = androidx.compose.runtime.saveable.rememberSaveable(saver = androidx.compose.foundation.ScrollState.Saver) { androidx.compose.foundation.ScrollState(0) }
    val tplScroll = androidx.compose.runtime.saveable.rememberSaveable(saver = androidx.compose.foundation.ScrollState.Saver) { androidx.compose.foundation.ScrollState(0) }
    val projList = androidx.compose.foundation.lazy.rememberLazyListState()
    val current = nav.currentBackStackEntryAsState().value?.destination?.route

    Scaffold(
        containerColor = VaiColors.Charcoal,
        bottomBar = {
            NavigationBar(containerColor = VaiColors.Graphite) {
                Dest.entries.forEach { d ->
                    NavigationBarItem(
                        selected = current == d.route,
                        onClick = {
                            nav.navigate(d.route) {
                                popUpTo(Dest.Home.route); launchSingleTop = true
                            }
                        },
                        icon = { Icon(d.icon, contentDescription = d.label) },
                        label = { Text(d.label) },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = VaiColors.GraphiteHigh,
                            selectedIconColor = VaiColors.Violet,
                            selectedTextColor = VaiColors.Violet,
                        ),
                    )
                }
            }
        },
    ) { pad ->
        NavHost(nav, startDestination = Dest.Home.route, modifier = Modifier.padding(pad)) {
            composable(Dest.Home.route) {
                HomeScreen(state, vm, onOpenEditor = { nav.navigate(Dest.Editor.route) })
            }
            composable(Dest.Editor.route) { EditorScreen(state, vm, edScroll) }
            composable(Dest.Ai.route) { AiScreen(state, vm, onEditor = { nav.navigate(Dest.Editor.route) }, scroll = aiScroll) }
            composable(Dest.Templates.route) { TemplatesScreen(state, vm, onEditor = { nav.navigate(Dest.Editor.route) }, scroll = tplScroll) }
            composable(Dest.Projects.route) { ProjectsScreen(state, vm, onOpened = { nav.navigate(Dest.Editor.route) }, listState = projList) }
        }
    }
}
