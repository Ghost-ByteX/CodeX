package com.codex.offlineide.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.FindReplace
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Web
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.codex.offlineide.CodeXApplication
import com.codex.offlineide.data.model.CompilationStatus
import com.codex.offlineide.data.model.IdeSettings
import com.codex.offlineide.data.model.ProjectLanguage
import com.codex.offlineide.ui.components.ConsolePanel
import com.codex.offlineide.ui.components.ProjectTreeDrawer
import com.codex.offlineide.ui.components.SoraCodeEditorView
import com.codex.offlineide.ui.components.SoraEditorController
import com.codex.offlineide.ui.components.WebPreviewPanel
import com.codex.offlineide.ui.theme.CodeXColors
import com.codex.offlineide.ui.theme.JetBrainsMonoFamily
import com.codex.offlineide.ui.theme.LocalCodeXColors
import com.codex.offlineide.ui.viewmodel.IdeViewModel
import com.codex.offlineide.ui.viewmodel.IdeWorkspaceState
import com.codex.offlineide.ui.viewmodel.WorkspaceBottomTab
import java.io.File
import kotlinx.coroutines.launch

@Composable
fun IdeWorkspaceScreen(
    state: IdeWorkspaceState,
    settings: IdeSettings,
    viewModel: IdeViewModel,
    onBack: () -> Unit,
    onImportFileIntoFolder: (targetFolderRel: String) -> Unit,
    onExportSingleFile: (relativePath: String) -> Unit,
    onExportProjectZip: () -> Unit,
    onShareCode: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val isTextMateReady = (context.applicationContext as? CodeXApplication)?.isTextMateReady == true
    val extended = LocalCodeXColors.current
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val editorController = remember { SoraEditorController() }

    var showFindReplace by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showProjectSearchDialog by remember { mutableStateOf(false) }
    var showProjectSettingsDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = drawerState.isOpen || state.fullScreenPreview) {
        when {
            state.fullScreenPreview -> viewModel.setFullScreenPreview(false)
            drawerState.isOpen -> scope.launch { drawerState.close() }
        }
    }

    LaunchedEffect(state.toastMessage) {
        state.toastMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    val isWebProject = state.language == ProjectLanguage.HTML || state.language == ProjectLanguage.CSS
    val isRunning = state.executionSummary.status == CompilationStatus.COMPILING ||
        state.executionSummary.status == CompilationStatus.RUNNING ||
        state.executionSummary.status == CompilationStatus.WAITING_INPUT

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.width(300.dp),
            ) {
                ProjectTreeDrawer(
                    projectName = state.project?.name ?: "Workspace",
                    tree = state.fileTree,
                    activeFilePath = state.activeTabPath,
                    onOpenFile = { rel ->
                        viewModel.openFile(rel)
                        scope.launch { drawerState.close() }
                    },
                    onCreateFile = viewModel::createFile,
                    onCreateFolder = viewModel::createFolder,
                    onRenameEntry = viewModel::renameEntry,
                    onDuplicateEntry = viewModel::duplicateEntry,
                    onCopyOrMoveEntry = viewModel::copyOrMoveEntry,
                    onDeleteEntry = viewModel::deleteEntry,
                    onImportFile = onImportFileIntoFolder,
                    onExportFile = onExportSingleFile,
                    onExportProjectZip = {
                        scope.launch { drawerState.close() }
                        onExportProjectZip()
                    },
                )
            }
        },
    ) {
        Scaffold(
            modifier = modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("ide_back_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to dashboard")
                        }
                        IconButton(
                            onClick = { scope.launch { drawerState.open() } },
                            modifier = Modifier.testTag("ide_explorer_button"),
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = "Project explorer")
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.project?.name ?: "Project",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (state.activeTab?.isDirty == true) "Unsaved changes" else "Saved offline",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (state.activeTab?.isDirty == true) {
                                    extended.warning
                                } else {
                                    extended.success
                                },
                            )
                        }

                        if (isRunning) {
                            IconButton(
                                onClick = viewModel::stopExecution,
                                modifier = Modifier.testTag("ide_stop_button"),
                            ) {
                                Icon(
                                    Icons.Rounded.Stop,
                                    contentDescription = "Stop execution",
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        } else {
                            IconButton(
                                onClick = viewModel::runProject,
                                modifier = Modifier.testTag("ide_run_button"),
                            ) {
                                Icon(
                                    Icons.Rounded.PlayArrow,
                                    contentDescription = "Run project",
                                    tint = extended.success,
                                )
                            }
                        }

                        IconButton(
                            onClick = viewModel::saveCurrentTab,
                            modifier = Modifier.testTag("ide_save_button"),
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = "Save file")
                        }

                        IconButton(
                            onClick = onExportProjectZip,
                            modifier = Modifier.testTag("ide_export_zip_button"),
                        ) {
                            Icon(
                                Icons.Rounded.FolderZip,
                                contentDescription = "Export project source code as ZIP",
                            )
                        }

                        if (isWebProject) {
                            IconButton(
                                onClick = { viewModel.toggleSplitPreview() },
                                modifier = Modifier.testTag("ide_split_preview_button"),
                            ) {
                                Icon(
                                    Icons.Rounded.Splitscreen,
                                    contentDescription = "Split editor and preview",
                                    tint = if (state.splitPreviewEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }

                        Box {
                            IconButton(
                                onClick = { showOverflowMenu = true },
                                modifier = Modifier.testTag("ide_overflow_button"),
                            ) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "More tools")
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Format Code") },
                                    leadingIcon = { Icon(Icons.Rounded.AutoFixHigh, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        viewModel.formatActiveCode()?.let { formatted ->
                                            editorController.setTextFromOutside(formatted)
                                        }
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Find & Replace") },
                                    leadingIcon = { Icon(Icons.Rounded.FindReplace, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        showFindReplace = !showFindReplace
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Search in Project") },
                                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        showProjectSearchDialog = true
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Toggle Console") },
                                    leadingIcon = { Icon(Icons.Rounded.Terminal, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        viewModel.toggleBottomPanel(WorkspaceBottomTab.CONSOLE)
                                    },
                                )
                                if (isWebProject) {
                                    DropdownMenuItem(
                                        text = { Text("Toggle Web Preview") },
                                        leadingIcon = { Icon(Icons.Rounded.Web, contentDescription = null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            viewModel.toggleBottomPanel(WorkspaceBottomTab.WEB_PREVIEW)
                                        },
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Font Size -") },
                                    onClick = {
                                        showOverflowMenu = false
                                        viewModel.setEditorFontSize((settings.editorFontSizeSp - 1f).coerceAtLeast(10f))
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Font Size +") },
                                    onClick = {
                                        showOverflowMenu = false
                                        viewModel.setEditorFontSize((settings.editorFontSizeSp + 1f).coerceAtMost(26f))
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Share Current File") },
                                    onClick = {
                                        showOverflowMenu = false
                                        onShareCode()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Export Project as ZIP") },
                                    onClick = {
                                        showOverflowMenu = false
                                        onExportProjectZip()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Project Settings") },
                                    onClick = {
                                        showOverflowMenu = false
                                        showProjectSettingsDialog = true
                                    },
                                )
                            }
                        }
                    }

                    // Multi-tab bar
                    if (state.openTabs.isNotEmpty()) {
                        LazyRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.background)
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            items(state.openTabs, key = { it.relativePath }) { tab ->
                                val selected = tab.relativePath == state.activeTabPath
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (selected) extended.editorBackground
                                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                        )
                                        .border(
                                            1.dp,
                                            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                            RoundedCornerShape(10.dp),
                                        )
                                        .clickable { viewModel.openFile(tab.relativePath) }
                                        .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = if (tab.isDirty) "${tab.fileName} •" else tab.fileName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Close ${tab.fileName}",
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable { viewModel.closeTab(tab.relativePath) },
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = showFindReplace) {
                        FindAndReplaceBar(
                            controller = editorController,
                            onClose = {
                                editorController.stopSearch()
                                showFindReplace = false
                            },
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                }
            },
        ) { innerPadding ->
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                val isWide = maxWidth >= 660.dp
                val showSplitSideBySide = isWide && state.bottomPanelVisible

                val editorPane: @Composable (Modifier) -> Unit = { paneModifier ->
                    Column(modifier = paneModifier) {
                        val activeTab = state.activeTab
                        if (activeTab == null) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .background(extended.editorBackground),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "Open a file from Explorer to start editing",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            SoraCodeEditorView(
                                filePath = activeTab.relativePath,
                                text = activeTab.content,
                                settings = settings,
                                diagnostics = state.diagnostics,
                                controller = editorController,
                                isTextMateReady = isTextMateReady,
                                onTextChanged = viewModel::updateActiveTabContent,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .testTag("sora_code_editor"),
                            )
                        }

                        // Quick Editor Action & Symbol Bar
                        EditorAccessoryBar(
                            controller = editorController,
                            onToggleBottomPanel = { viewModel.toggleBottomPanel() },
                            bottomPanelVisible = state.bottomPanelVisible,
                        )
                    }
                }

                val bottomOrSidePane: @Composable (Modifier) -> Unit = { paneModifier ->
                    Column(modifier = paneModifier) {
                        if (isWebProject) {
                            TabRow(
                                selectedTabIndex = if (state.bottomPanelTab == WorkspaceBottomTab.WEB_PREVIEW) 0 else 1,
                                containerColor = MaterialTheme.colorScheme.surface,
                            ) {
                                Tab(
                                    selected = state.bottomPanelTab == WorkspaceBottomTab.WEB_PREVIEW,
                                    onClick = { viewModel.toggleBottomPanel(WorkspaceBottomTab.WEB_PREVIEW) },
                                    text = { Text("Live Preview") },
                                )
                                Tab(
                                    selected = state.bottomPanelTab == WorkspaceBottomTab.CONSOLE,
                                    onClick = { viewModel.toggleBottomPanel(WorkspaceBottomTab.CONSOLE) },
                                    text = { Text("Console") },
                                )
                            }
                        }

                        if (isWebProject && state.bottomPanelTab == WorkspaceBottomTab.WEB_PREVIEW && state.project != null) {
                            WebPreviewPanel(
                                projectDir = File(state.project.rootPath),
                                entryHtmlRelativePath = viewModel.resolveHtmlEntryPath(),
                                revision = state.previewRevision,
                                isFullScreen = false,
                                onToggleFullScreen = { viewModel.setFullScreenPreview(true) },
                                onRefresh = viewModel::refreshPreview,
                                onConsoleLog = viewModel::logWebConsoleMessage,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            ConsolePanel(
                                lines = state.consoleLines,
                                summary = state.executionSummary,
                                isWaitingForInput = state.isWaitingForInput,
                                inputPrompt = state.inputPrompt,
                                onRun = viewModel::runProject,
                                onStop = viewModel::stopExecution,
                                onClear = viewModel::clearConsole,
                                onSubmitInput = viewModel::submitConsoleInput,
                                diagnostics = state.diagnostics,
                                onJumpToLine = { line -> editorController.jumpToLine(line) },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }

                if (showSplitSideBySide) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        editorPane(Modifier.weight(1f).fillMaxHeight())
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.outline),
                        )
                        bottomOrSidePane(Modifier.weight(1f).fillMaxHeight())
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        val editorWeight = if (state.bottomPanelVisible) {
                            if (state.splitPreviewEnabled) 0.50f else 0.56f
                        } else {
                            1f
                        }
                        editorPane(Modifier.weight(editorWeight).fillMaxWidth())
                        if (state.bottomPanelVisible) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                            bottomOrSidePane(Modifier.weight(1f - editorWeight).fillMaxWidth())
                        }
                    }
                }
            }
        }
    }

    // Full-screen WebView Preview Modal
    if (state.fullScreenPreview && state.project != null) {
        Dialog(
            onDismissRequest = { viewModel.setFullScreenPreview(false) },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(modifier = Modifier.fillMaxSize()) {
                WebPreviewPanel(
                    projectDir = File(state.project.rootPath),
                    entryHtmlRelativePath = viewModel.resolveHtmlEntryPath(),
                    revision = state.previewRevision,
                    isFullScreen = true,
                    onToggleFullScreen = { viewModel.setFullScreenPreview(false) },
                    onRefresh = viewModel::refreshPreview,
                    onConsoleLog = viewModel::logWebConsoleMessage,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }

    if (showProjectSearchDialog) {
        ProjectSearchDialog(
            state = state,
            onQuery = viewModel::searchProjectFiles,
            onResultClick = { res ->
                viewModel.openFile(res.relativePath)
                editorController.jumpToLine(res.lineNumber)
                showProjectSearchDialog = false
            },
            onDismiss = { showProjectSearchDialog = false },
        )
    }

    if (showProjectSettingsDialog && state.project != null) {
        ProjectSettingsDialog(
            currentName = state.project.name,
            currentEntryFile = state.project.entryFile,
            currentPinned = state.project.isPinned,
            onSave = { name, entry, pinned ->
                viewModel.updateProjectSettings(name, entry, pinned)
                showProjectSettingsDialog = false
            },
            onDismiss = { showProjectSettingsDialog = false },
        )
    }
}

@Composable
private fun EditorAccessoryBar(
    controller: SoraEditorController,
    onToggleBottomPanel: () -> Unit,
    bottomPanelVisible: Boolean,
) {
    val symbols = listOf("Tab" to "    ", "{" to "{", "}" to "}", "(" to "(", ")" to ")", "[" to "[", "]" to "]", ";" to ";", ":" to ":", "\"" to "\"", "'" to "'", "=" to "=", "<" to "<", ">" to ">", "/" to "/", "." to ".", "_" to "_")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        IconButton(
            onClick = { controller.undo() },
            enabled = controller.canUndo,
            modifier = Modifier.size(36.dp).testTag("editor_undo_button"),
        ) {
            Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo", modifier = Modifier.size(18.dp))
        }
        IconButton(
            onClick = { controller.redo() },
            enabled = controller.canRedo,
            modifier = Modifier.size(36.dp).testTag("editor_redo_button"),
        ) {
            Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo", modifier = Modifier.size(18.dp))
        }
        IconButton(
            onClick = { controller.copy() },
            modifier = Modifier.size(36.dp).testTag("editor_copy_button"),
        ) {
            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", modifier = Modifier.size(17.dp))
        }
        IconButton(
            onClick = { controller.cut() },
            modifier = Modifier.size(36.dp).testTag("editor_cut_button"),
        ) {
            Icon(Icons.Rounded.ContentCut, contentDescription = "Cut", modifier = Modifier.size(17.dp))
        }
        IconButton(
            onClick = { controller.paste() },
            modifier = Modifier.size(36.dp).testTag("editor_paste_button"),
        ) {
            Icon(Icons.Rounded.ContentPaste, contentDescription = "Paste", modifier = Modifier.size(17.dp))
        }
        IconButton(
            onClick = { controller.selectAll() },
            modifier = Modifier.size(36.dp).testTag("editor_select_all_button"),
        ) {
            Icon(Icons.Rounded.SelectAll, contentDescription = "Select all", modifier = Modifier.size(18.dp))
        }
        IconButton(
            onClick = onToggleBottomPanel,
            modifier = Modifier.size(36.dp).testTag("editor_toggle_console_button"),
        ) {
            Icon(
                Icons.Rounded.Terminal,
                contentDescription = "Toggle console",
                tint = if (bottomPanelVisible) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp),
            )
        }

        symbols.forEach { (label, value) ->
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { controller.insertSymbol(value) }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Text(
                    text = label,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun FindAndReplaceBar(
    controller: SoraEditorController,
    onClose: () -> Unit,
) {
    var findQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    var matchCase by remember { mutableStateOf(false) }
    var useRegex by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OutlinedTextField(
                value = findQuery,
                onValueChange = {
                    findQuery = it
                    controller.search(it, matchCase, useRegex)
                },
                placeholder = { Text("Find...") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { controller.findPrev() }) {
                Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Previous match")
            }
            IconButton(onClick = { controller.findNext() }) {
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Next match")
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = "Close find bar")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OutlinedTextField(
                value = replaceQuery,
                onValueChange = { replaceQuery = it },
                placeholder = { Text("Replace with...") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { controller.replaceCurrent(replaceQuery) }) { Text("Replace") }
            TextButton(onClick = { controller.replaceAll(replaceQuery) }) { Text("All") }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = matchCase,
                    onCheckedChange = {
                        matchCase = it
                        controller.search(findQuery, it, useRegex)
                    },
                )
                Text("Match Case", style = MaterialTheme.typography.bodySmall)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = useRegex,
                    onCheckedChange = {
                        useRegex = it
                        controller.search(findQuery, matchCase, it)
                    },
                )
                Text("Regex", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun ProjectSearchDialog(
    state: IdeWorkspaceState,
    onQuery: (String) -> Unit,
    onResultClick: (com.codex.offlineide.data.model.ProjectSearchResult) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Search Across Project") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = {
                        query = it
                        onQuery(it)
                    },
                    label = { Text("Search keyword") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(modifier = Modifier.height(220.dp)) {
                    items(state.projectSearchResults) { item ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onResultClick(item) }
                                .padding(vertical = 6.dp),
                        ) {
                            Text(
                                text = "${item.relativePath}:${item.lineNumber}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = item.previewLine,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
private fun ProjectSettingsDialog(
    currentName: String,
    currentEntryFile: String,
    currentPinned: Boolean,
    onSave: (String, String, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(currentName) }
    var entryFile by remember { mutableStateOf(currentEntryFile) }
    var pinned by remember { mutableStateOf(currentPinned) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Project Settings") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Project Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = entryFile,
                    onValueChange = { entryFile = it },
                    label = { Text("Default Entry File") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Pin Project to Top", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = pinned, onCheckedChange = { pinned = it })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name, entryFile, pinned) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
