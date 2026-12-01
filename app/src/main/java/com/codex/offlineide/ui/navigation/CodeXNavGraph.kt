package com.codex.offlineide.ui.navigation

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.codex.offlineide.data.local.db.ProjectEntity
import com.codex.offlineide.data.model.ProjectLanguage
import com.codex.offlineide.ui.components.NewProjectDialog
import com.codex.offlineide.ui.screens.HomeDashboardScreen
import com.codex.offlineide.ui.screens.IdeWorkspaceScreen
import com.codex.offlineide.ui.screens.OfflineDocsScreen
import com.codex.offlineide.ui.screens.ProjectsExplorerScreen
import com.codex.offlineide.ui.screens.SettingsAndAboutScreen
import com.codex.offlineide.ui.viewmodel.HomeViewModel
import com.codex.offlineide.ui.viewmodel.IdeViewModel
import com.codex.offlineide.ui.viewmodel.SettingsViewModel
import kotlinx.serialization.Serializable

@Serializable object HomeRoute
@Serializable object ProjectsRoute
@Serializable data class IdeRoute(val projectId: String)
@Serializable object SettingsRoute
@Serializable object DocsRoute

@Composable
fun CodeXAppRoot(
    useRailLayout: Boolean,
    settingsViewModel: SettingsViewModel = viewModel(),
    homeViewModel: HomeViewModel = viewModel(),
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val settings by settingsViewModel.settings.collectAsStateWithLifecycle()
    val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
    val homeEvent by homeViewModel.statusEvent.collectAsStateWithLifecycle()
    val backupMessage by settingsViewModel.backupMessage.collectAsStateWithLifecycle()

    var newProjectLanguageDialog by remember { mutableStateOf<ProjectLanguage?>(null) }
    var pendingZipExportProject by remember { mutableStateOf<ProjectEntity?>(null) }

    val openSafProjectLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            homeViewModel.importExternalAsProject(uri) { entity ->
                navController.navigate(IdeRoute(entity.id))
            }
        }
    }

    val homeZipExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        val project = pendingZipExportProject
        pendingZipExportProject = null
        if (uri != null && project != null) {
            homeViewModel.exportProjectZip(project, uri)
        }
    }

    val backupExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        if (uri != null) settingsViewModel.exportFullBackup(uri)
    }

    val backupRestoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) settingsViewModel.restoreFullBackup(uri)
    }

    val fullSourceZipLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        if (uri != null) homeViewModel.exportAllSourceZip(uri)
    }

    LaunchedEffect(homeEvent) {
        homeEvent?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            homeViewModel.clearStatusEvent()
        }
    }

    LaunchedEffect(backupMessage) {
        backupMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            settingsViewModel.clearBackupMessage()
            homeViewModel.refreshStorage()
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route.orEmpty()
    val showTopLevelNav = !currentRoute.contains("IdeRoute") && !currentRoute.contains("DocsRoute")

    val navigateTopLevel: (Any) -> Unit = { dest ->
        navController.navigate(dest) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val navContent: @Composable (Modifier) -> Unit = { contentModifier ->
        NavHost(
            navController = navController,
            startDestination = HomeRoute,
            modifier = contentModifier,
        ) {
            composable<HomeRoute> {
                HomeDashboardScreen(
                    state = homeState,
                    onSearchChange = homeViewModel::updateSearchQuery,
                    onNewProjectClick = { lang -> newProjectLanguageDialog = lang },
                    onOpenSafProjectClick = { openSafProjectLauncher.launch(arrayOf("*/*")) },
                    onOpenAllFiles = { navigateTopLevel(ProjectsRoute) },
                    onOpenSettings = { navigateTopLevel(SettingsRoute) },
                    onOpenProject = { project -> navController.navigate(IdeRoute(project.id)) },
                    onTogglePin = homeViewModel::togglePin,
                    onDuplicateProject = homeViewModel::duplicateProject,
                    onExportProjectZip = { project ->
                        pendingZipExportProject = project
                        homeZipExportLauncher.launch("${project.name}.zip")
                    },
                    onExportAllSourceZip = {
                        fullSourceZipLauncher.launch("CodeX_Full_Source_${System.currentTimeMillis()}.zip")
                    },
                    onDeleteProject = homeViewModel::deleteProject,
                )
            }

            composable<ProjectsRoute> {
                ProjectsExplorerScreen(
                    state = homeState,
                    onSearchChange = homeViewModel::updateSearchQuery,
                    onSelectLanguage = homeViewModel::selectLanguageFilter,
                    onNewProjectClick = { newProjectLanguageDialog = ProjectLanguage.PYTHON },
                    onImportProjectClick = { openSafProjectLauncher.launch(arrayOf("*/*")) },
                    onOpenProject = { project -> navController.navigate(IdeRoute(project.id)) },
                    onTogglePin = homeViewModel::togglePin,
                    onDuplicateProject = homeViewModel::duplicateProject,
                    onExportProjectZip = { project ->
                        pendingZipExportProject = project
                        homeZipExportLauncher.launch("${project.name}.zip")
                    },
                    onExportAllSourceZip = {
                        fullSourceZipLauncher.launch("CodeX_Full_Source_${System.currentTimeMillis()}.zip")
                    },
                    onDeleteProject = homeViewModel::deleteProject,
                )
            }

            composable<SettingsRoute> {
                SettingsAndAboutScreen(
                    settings = settings,
                    viewModel = settingsViewModel,
                    onExportBackup = {
                        backupExportLauncher.launch("CodeX_Backup_${System.currentTimeMillis()}.zip")
                    },
                    onRestoreBackup = {
                        backupRestoreLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
                    },
                    onExportAllSourceZip = {
                        fullSourceZipLauncher.launch("CodeX_Full_Source_${System.currentTimeMillis()}.zip")
                    },
                    onOpenOfflineDocs = { navController.navigate(DocsRoute) },
                )
            }

            composable<DocsRoute> {
                OfflineDocsScreen(
                    onBack = { navController.popBackStack() },
                )
            }

            composable<IdeRoute> { entry ->
                val route: IdeRoute = entry.toRoute()
                val ideViewModel: IdeViewModel = viewModel(viewModelStoreOwner = entry)
                val ideState by ideViewModel.state.collectAsStateWithLifecycle()
                val ideSettings by ideViewModel.settings.collectAsStateWithLifecycle()

                var pendingImportFolder by remember { mutableStateOf("") }
                var pendingExportFile by remember { mutableStateOf<String?>(null) }

                val importIntoProjectLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenDocument(),
                ) { uri ->
                    if (uri != null) {
                        ideViewModel.importFileIntoProject(uri, pendingImportFolder)
                    }
                }

                val exportFileLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.CreateDocument("text/plain"),
                ) { uri ->
                    val rel = pendingExportFile
                    pendingExportFile = null
                    if (uri != null && rel != null) {
                        ideViewModel.exportFileToUri(rel, uri)
                    }
                }

                val exportZipLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.CreateDocument("application/zip"),
                ) { uri ->
                    if (uri != null) ideViewModel.exportProjectZip(uri)
                }

                LaunchedEffect(route.projectId) {
                    ideViewModel.loadProject(route.projectId)
                }

                IdeWorkspaceScreen(
                    state = ideState,
                    settings = ideSettings,
                    viewModel = ideViewModel,
                    onBack = {
                        homeViewModel.refreshStorage()
                        navController.popBackStack()
                    },
                    onImportFileIntoFolder = { folderRel ->
                        pendingImportFolder = folderRel
                        importIntoProjectLauncher.launch(arrayOf("*/*"))
                    },
                    onExportSingleFile = { rel ->
                        pendingExportFile = rel
                        exportFileLauncher.launch(rel.substringAfterLast('/'))
                    },
                    onExportProjectZip = {
                        val name = ideState.project?.name ?: "CodeXProject"
                        exportZipLauncher.launch("$name.zip")
                    },
                    onShareCode = {
                        val intent = ideViewModel.buildShareCodeIntent()
                        if (intent != null) {
                            context.startActivity(android.content.Intent.createChooser(intent, "Share source file"))
                        }
                    },
                )
            }
        }
    }

    if (useRailLayout && showTopLevelNav) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                NavigationRailItem(
                    selected = currentRoute.contains("HomeRoute"),
                    onClick = { navigateTopLevel(HomeRoute) },
                    icon = { Icon(Icons.Rounded.Home, contentDescription = "Home") },
                    label = { Text("Home") },
                    modifier = Modifier.testTag("nav_home"),
                )
                NavigationRailItem(
                    selected = currentRoute.contains("ProjectsRoute"),
                    onClick = { navigateTopLevel(ProjectsRoute) },
                    icon = { Icon(Icons.Rounded.FolderCopy, contentDescription = "Projects") },
                    label = { Text("Files") },
                    modifier = Modifier.testTag("nav_projects"),
                )
                NavigationRailItem(
                    selected = currentRoute.contains("SettingsRoute"),
                    onClick = { navigateTopLevel(SettingsRoute) },
                    icon = { Icon(Icons.Rounded.Settings, contentDescription = "Settings") },
                    label = { Text("Settings") },
                    modifier = Modifier.testTag("nav_settings"),
                )
            }
            navContent(Modifier.weight(1f).fillMaxSize())
        }
    } else if (showTopLevelNav) {
        Scaffold(
            bottomBar = {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                ) {
                    NavigationBarItem(
                        selected = currentRoute.contains("HomeRoute"),
                        onClick = { navigateTopLevel(HomeRoute) },
                        icon = { Icon(Icons.Rounded.Home, contentDescription = "Home") },
                        label = { Text("Home") },
                        modifier = Modifier.testTag("nav_home"),
                    )
                    NavigationBarItem(
                        selected = currentRoute.contains("ProjectsRoute"),
                        onClick = { navigateTopLevel(ProjectsRoute) },
                        icon = { Icon(Icons.Rounded.FolderCopy, contentDescription = "All Files") },
                        label = { Text("Files") },
                        modifier = Modifier.testTag("nav_projects"),
                    )
                    NavigationBarItem(
                        selected = currentRoute.contains("SettingsRoute"),
                        onClick = { navigateTopLevel(SettingsRoute) },
                        icon = { Icon(Icons.Rounded.Settings, contentDescription = "Settings") },
                        label = { Text("Settings") },
                        modifier = Modifier.testTag("nav_settings"),
                    )
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(innerPadding),
            ) {
                navContent(Modifier.fillMaxSize())
            }
        }
    } else {
        navContent(Modifier.fillMaxSize())
    }

    newProjectLanguageDialog?.let { initialLang ->
        NewProjectDialog(
            initialLanguage = initialLang,
            onDismiss = { newProjectLanguageDialog = null },
            onCreate = { name, lang, tpl ->
                newProjectLanguageDialog = null
                homeViewModel.createProject(name, lang, tpl) { created ->
                    navController.navigate(IdeRoute(created.id))
                }
            },
        )
    }
}
