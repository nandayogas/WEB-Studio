package com.webstudio.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.navArgument
import androidx.navigation.compose.rememberNavController
import com.webstudio.WebStudioApp
import com.webstudio.ui.theme.WsColor

private val ZIP_MIME_TYPES = arrayOf(
    "application/zip",
    "application/x-zip-compressed",
    "application/octet-stream",
)

private object Routes {
    const val DASHBOARD = "dashboard"
    const val PROJECTS = "projects"
    const val EXPLORER = "explorer/{projectId}"
    fun explorer(projectId: String) = "explorer/$projectId"
}

@Composable
fun WebStudioNavHost(vm: ProjectsViewModel = viewModel()) {
    val nav = rememberNavController()
    val state by vm.state.collectAsState()
    val storage = (LocalContext.current.applicationContext as WebStudioApp).storage
    val currentRoute = nav.currentBackStackEntryAsState().value?.destination?.route

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importZip(uri)
    }
    val onImport: () -> Unit = { importLauncher.launch(ZIP_MIME_TYPES) }

    fun goTo(route: String) {
        nav.navigate(route) {
            launchSingleTop = true
            popUpTo(Routes.DASHBOARD)
        }
    }

    Scaffold(
        bottomBar = {
            if (currentRoute == Routes.DASHBOARD || currentRoute == Routes.PROJECTS) {
                NavigationBar(containerColor = WsColor.Secondary) {
                    NavigationBarItem(
                        selected = currentRoute == Routes.DASHBOARD,
                        onClick = { goTo(Routes.DASHBOARD) },
                        icon = { Icon(Icons.Filled.Home, contentDescription = null) },
                        label = { Text("Dashboard") },
                    )
                    NavigationBarItem(
                        selected = currentRoute == Routes.PROJECTS,
                        onClick = { goTo(Routes.PROJECTS) },
                        icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = null) },
                        label = { Text("Projects") },
                    )
                }
            }
        },
    ) { inner ->
        NavHost(
            navController = nav,
            startDestination = Routes.DASHBOARD,
            modifier = Modifier.padding(inner),
        ) {
            composable(Routes.DASHBOARD) {
                DashboardScreen(
                    state = state,
                    onImport = onImport,
                    onCreate = vm::createProject,
                    onOpenProjects = { goTo(Routes.PROJECTS) },
                    onOpenProject = { nav.navigate(Routes.explorer(it.id)) },
                )
            }
            composable(Routes.PROJECTS) {
                ProjectsScreen(
                    state = state,
                    onImport = onImport,
                    onCreate = vm::createProject,
                    onOpen = { nav.navigate(Routes.explorer(it.id)) },
                    onRename = vm::renameProject,
                    onDelete = vm::deleteProject,
                )
            }
            composable(
                Routes.EXPLORER,
                arguments = listOf(navArgument("projectId") { type = NavType.StringType }),
            ) { entry ->
                val projectId = entry.arguments?.getString("projectId") ?: return@composable
                ExplorerScreen(
                    projectId = projectId,
                    storage = storage,
                    onBack = { nav.popBackStack() },
                )
            }
        }
    }
}
