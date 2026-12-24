package com.webstudio.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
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
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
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
    const val EDITOR = "editor/{projectId}?path={path}"
    const val DETECT = "detect/{projectId}"
    const val ENV = "env/{projectId}"
    const val SERVICES = "services/{projectId}"
    const val PREVIEW = "preview/{projectId}"
    const val DATABASE = "database/{projectId}"

    fun database(projectId: String) = "database/$projectId"

    fun env(projectId: String) = "env/$projectId"

    fun services(projectId: String) = "services/$projectId"

    fun preview(projectId: String) = "preview/$projectId"

    fun detect(projectId: String) = "detect/$projectId"

    fun explorer(projectId: String) = "explorer/$projectId"

    /** Path file dikodekan agar karakter seperti "/" dan spasi aman di dalam rute. */
    fun editor(projectId: String, path: String) = "editor/$projectId?path=${Uri.encode(path)}"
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

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val drawerScope = rememberCoroutineScope()
    val latestId = state.projects.firstOrNull()?.id

    fun pickFromDrawer(route: String?) {
        drawerScope.launch { drawerState.close() }
        if (route != null) goTo(route)
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(drawerContainerColor = WsColor.Secondary) {
                Text(
                    "WEB STUDIO",
                    style = MaterialTheme.typography.titleLarge,
                    color = WsColor.TextPrimary,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                )
                DrawerRow("Dashboard") { pickFromDrawer(Routes.DASHBOARD) }
                DrawerRow("Projects") { pickFromDrawer(Routes.PROJECTS) }
                // Menu per project dibuka dari project terbaru. Tanpa project, menunya nonaktif.
                DrawerRow("Editor", enabled = latestId != null) { pickFromDrawer(latestId?.let { Routes.explorer(it) }) }
                DrawerRow("Environment", enabled = latestId != null) { pickFromDrawer(latestId?.let { Routes.env(it) }) }
                DrawerRow("Secrets", enabled = latestId != null) { pickFromDrawer(latestId?.let { Routes.env(it) }) }
                DrawerRow("Database", enabled = latestId != null) { pickFromDrawer(latestId?.let { Routes.database(it) }) }
                DrawerRow("Dependencies", enabled = latestId != null) { pickFromDrawer(latestId?.let { Routes.detect(it) }) }
                DrawerRow("Preview", enabled = latestId != null) { pickFromDrawer(latestId?.let { Routes.preview(it) }) }
                DrawerRow("Terminal (belum tersedia)", enabled = false) {}
                DrawerRow("Settings (belum tersedia)", enabled = false) {}
            }
        },
    ) {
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
                    onMenu = { drawerScope.launch { drawerState.open() } },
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
                    onOpenFile = { path -> nav.navigate(Routes.editor(projectId, path)) },
                    onDetect = { nav.navigate(Routes.detect(projectId)) },
                    onEnv = { nav.navigate(Routes.env(projectId)) },
                    onServices = { nav.navigate(Routes.services(projectId)) },
                    onPreview = { nav.navigate(Routes.preview(projectId)) },
                    onDatabase = { nav.navigate(Routes.database(projectId)) },
                )
            }
            composable(
                Routes.DETECT,
                arguments = listOf(navArgument("projectId") { type = NavType.StringType }),
            ) { entry ->
                val projectId = entry.arguments?.getString("projectId") ?: return@composable
                DetectionScreen(
                    projectId = projectId,
                    storage = storage,
                    onBack = { nav.popBackStack() },
                )
            }
            composable(
                Routes.ENV,
                arguments = listOf(navArgument("projectId") { type = NavType.StringType }),
            ) { entry ->
                val projectId = entry.arguments?.getString("projectId") ?: return@composable
                EnvScreen(
                    projectId = projectId,
                    storage = storage,
                    onBack = { nav.popBackStack() },
                )
            }
            composable(
                Routes.SERVICES,
                arguments = listOf(navArgument("projectId") { type = NavType.StringType }),
            ) { entry ->
                val projectId = entry.arguments?.getString("projectId") ?: return@composable
                ServicesScreen(
                    projectId = projectId,
                    storage = storage,
                    onBack = { nav.popBackStack() },
                )
            }
            composable(
                Routes.PREVIEW,
                arguments = listOf(navArgument("projectId") { type = NavType.StringType }),
            ) { entry ->
                val projectId = entry.arguments?.getString("projectId") ?: return@composable
                PreviewScreen(
                    projectId = projectId,
                    storage = storage,
                    onBack = { nav.popBackStack() },
                )
            }
            composable(
                Routes.DATABASE,
                arguments = listOf(navArgument("projectId") { type = NavType.StringType }),
            ) { entry ->
                val projectId = entry.arguments?.getString("projectId") ?: return@composable
                DatabaseScreen(
                    projectId = projectId,
                    storage = storage,
                    onBack = { nav.popBackStack() },
                )
            }
            composable(
                Routes.EDITOR,
                arguments = listOf(
                    navArgument("projectId") { type = NavType.StringType },
                    navArgument("path") {
                        type = NavType.StringType
                        defaultValue = ""
                    },
                ),
            ) { entry ->
                val projectId = entry.arguments?.getString("projectId") ?: return@composable
                val path = entry.arguments?.getString("path").orEmpty()
                EditorScreen(
                    projectId = projectId,
                    storage = storage,
                    initialPath = path,
                    onBack = { nav.popBackStack() },
                )
            }
        }
    }
    }
}

@Composable
private fun DrawerRow(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (enabled) WsColor.TextPrimary else WsColor.TextSecondary,
        )
    }
}
