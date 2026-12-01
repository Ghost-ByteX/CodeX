package com.codex.offlineide.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.codex.offlineide.CodeXApplication
import com.codex.offlineide.data.local.db.ProjectEntity
import com.codex.offlineide.data.model.CompilationStatus
import com.codex.offlineide.data.model.ConsoleLine
import com.codex.offlineide.data.model.ConsoleLineType
import com.codex.offlineide.data.model.DiagnosticMarker
import com.codex.offlineide.data.model.EditorTab
import com.codex.offlineide.data.model.ExecutionSummary
import com.codex.offlineide.data.model.FileNode
import com.codex.offlineide.data.model.IdeSettings
import com.codex.offlineide.data.model.ProjectLanguage
import com.codex.offlineide.data.model.ProjectSearchResult
import com.codex.offlineide.engine.common.CodeFormatter
import com.codex.offlineide.engine.common.ConsoleStreamBridge
import com.codex.offlineide.engine.common.ExecutionOutputListener
import java.io.File
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class WorkspaceBottomTab {
    CONSOLE,
    WEB_PREVIEW,
}

data class IdeWorkspaceState(
    val project: ProjectEntity? = null,
    val language: ProjectLanguage = ProjectLanguage.PYTHON,
    val fileTree: List<FileNode> = emptyList(),
    val allFiles: List<FileNode> = emptyList(),
    val openTabs: List<EditorTab> = emptyList(),
    val activeTabPath: String? = null,
    val consoleLines: List<ConsoleLine> = emptyList(),
    val executionSummary: ExecutionSummary = ExecutionSummary(),
    val isWaitingForInput: Boolean = false,
    val inputPrompt: String = "",
    val diagnostics: List<DiagnosticMarker> = emptyList(),
    val bottomPanelVisible: Boolean = false,
    val bottomPanelTab: WorkspaceBottomTab = WorkspaceBottomTab.CONSOLE,
    val splitPreviewEnabled: Boolean = false,
    val fullScreenPreview: Boolean = false,
    val previewRevision: Int = 0,
    val projectSearchResults: List<ProjectSearchResult> = emptyList(),
    val toastMessage: String? = null,
) {
    val activeTab: EditorTab?
        get() = openTabs.firstOrNull { it.relativePath == activeTabPath }
}

class IdeViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as CodeXApplication
    private val repo = app.projectRepository
    private val settingsRepo = app.settingsRepository
    private val pythonEngine = app.pythonEngine
    private val javaEngine = app.javaEngine

    val settings: StateFlow<IdeSettings> = settingsRepo.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = IdeSettings(),
    )

    private val _state = MutableStateFlow(IdeWorkspaceState())
    val state: StateFlow<IdeWorkspaceState> = _state.asStateFlow()

    private val lineIdGen = AtomicLong(1L)
    private var autoSaveJob: Job? = null
    private var executionJob: Job? = null
    private var activeBridge: ConsoleStreamBridge? = null

    fun loadProject(projectId: String) {
        if (_state.value.project?.id == projectId && _state.value.openTabs.isNotEmpty()) return

        viewModelScope.launch {
            val entity = repo.getProjectById(projectId) ?: return@launch
            repo.touchProjectOpened(projectId)
            val projectDir = File(entity.rootPath).apply { mkdirs() }
            val tree = repo.listProjectTree(projectDir)
            val files = repo.listAllProjectFiles(projectDir)
            val lang = runCatching { ProjectLanguage.valueOf(entity.language) }
                .getOrDefault(ProjectLanguage.PYTHON)

            val entryToOpen = files.firstOrNull { it.relativePath == entity.entryFile }?.relativePath
                ?: files.firstOrNull()?.relativePath

            val initialTabs = if (entryToOpen != null) {
                val content = repo.readTextFile(projectDir, entryToOpen)
                listOf(
                    EditorTab(
                        relativePath = entryToOpen,
                        fileName = entryToOpen.substringAfterLast('/'),
                        content = content,
                        savedContent = content,
                    ),
                )
            } else {
                emptyList()
            }

            val isWeb = lang == ProjectLanguage.HTML || lang == ProjectLanguage.CSS
            _state.value = IdeWorkspaceState(
                project = entity,
                language = lang,
                fileTree = tree,
                allFiles = files,
                openTabs = initialTabs,
                activeTabPath = entryToOpen,
                bottomPanelVisible = isWeb,
                bottomPanelTab = if (isWeb) WorkspaceBottomTab.WEB_PREVIEW else WorkspaceBottomTab.CONSOLE,
                splitPreviewEnabled = false,
                previewRevision = 1,
                consoleLines = listOf(
                    ConsoleLine(
                        id = lineIdGen.getAndIncrement(),
                        text = "CodeX Offline Workspace ready • ${lang.runtimeLabel}",
                        type = ConsoleLineType.SYSTEM,
                    ),
                ),
            )
        }
    }

    fun openFile(relativePath: String) {
        val project = _state.value.project ?: return
        val existing = _state.value.openTabs.firstOrNull { it.relativePath == relativePath }
        if (existing != null) {
            _state.update { it.copy(activeTabPath = relativePath) }
            return
        }

        viewModelScope.launch {
            val projectDir = File(project.rootPath)
            val content = repo.readTextFile(projectDir, relativePath)
            val newTab = EditorTab(
                relativePath = relativePath,
                fileName = relativePath.substringAfterLast('/'),
                content = content,
                savedContent = content,
            )
            _state.update { current ->
                current.copy(
                    openTabs = current.openTabs + newTab,
                    activeTabPath = relativePath,
                )
            }
            repo.recordRecentFile(project.id, relativePath, 0, 0)
        }
    }

    fun closeTab(relativePath: String) {
        val current = _state.value
        val tab = current.openTabs.firstOrNull { it.relativePath == relativePath } ?: return
        if (tab.isDirty) {
            saveTabContent(tab.relativePath, tab.content)
        }
        val remaining = current.openTabs.filterNot { it.relativePath == relativePath }
        val nextActive = if (current.activeTabPath == relativePath) {
            remaining.lastOrNull()?.relativePath
        } else {
            current.activeTabPath
        }
        _state.update { it.copy(openTabs = remaining, activeTabPath = nextActive) }
    }

    fun updateActiveTabContent(newText: String) {
        val activePath = _state.value.activeTabPath ?: return
        _state.update { current ->
            val updatedTabs = current.openTabs.map { tab ->
                if (tab.relativePath == activePath) tab.copy(content = newText) else tab
            }
            current.copy(openTabs = updatedTabs)
        }

        val currentSettings = settings.value
        if (currentSettings.autoSaveEnabled) {
            autoSaveJob?.cancel()
            autoSaveJob = viewModelScope.launch {
                delay(900L)
                saveTabContent(activePath, newText)
                if (_state.value.language == ProjectLanguage.HTML ||
                    _state.value.language == ProjectLanguage.CSS
                ) {
                    _state.update { it.copy(previewRevision = it.previewRevision + 1) }
                }
            }
        }
    }

    fun saveCurrentTab() {
        val tab = _state.value.activeTab ?: return
        saveTabContent(tab.relativePath, tab.content, notify = true)
    }

    private fun saveTabContent(relativePath: String, content: String, notify: Boolean = false) {
        val project = _state.value.project ?: return
        viewModelScope.launch {
            repo.writeTextFile(project.id, File(project.rootPath), relativePath, content)
            _state.update { current ->
                current.copy(
                    openTabs = current.openTabs.map { tab ->
                        if (tab.relativePath == relativePath) tab.copy(savedContent = content) else tab
                    },
                    toastMessage = if (notify) "Saved $relativePath" else current.toastMessage,
                )
            }
            refreshTree()
        }
    }

    suspend fun saveAllDirtyTabsNow() {
        val project = _state.value.project ?: return
        val dir = File(project.rootPath)
        val dirtyTabs = _state.value.openTabs.filter { it.isDirty }
        dirtyTabs.forEach { tab ->
            repo.writeTextFile(project.id, dir, tab.relativePath, tab.content)
        }
        if (dirtyTabs.isNotEmpty()) {
            _state.update { current ->
                current.copy(
                    openTabs = current.openTabs.map { it.copy(savedContent = it.content) },
                )
            }
        }
    }

    fun formatActiveCode(): String? {
        val tab = _state.value.activeTab ?: return null
        val formatted = CodeFormatter.format(tab.content, tab.fileName, settings.value.tabSize)
        updateActiveTabContent(formatted)
        return formatted
    }

    fun runProject() {
        val current = _state.value
        val project = current.project ?: return
        if (current.executionSummary.status == CompilationStatus.COMPILING ||
            current.executionSummary.status == CompilationStatus.RUNNING
        ) {
            return
        }

        executionJob?.cancel()
        executionJob = viewModelScope.launch {
            saveAllDirtyTabsNow()
            val projectDir = File(project.rootPath)
            val activeRel = current.activeTabPath ?: project.entryFile

            if (current.language == ProjectLanguage.HTML || current.language == ProjectLanguage.CSS) {
                _state.update {
                    it.copy(
                        bottomPanelVisible = true,
                        bottomPanelTab = WorkspaceBottomTab.WEB_PREVIEW,
                        previewRevision = it.previewRevision + 1,
                        executionSummary = ExecutionSummary(
                            status = CompilationStatus.SUCCESS,
                            executionTimeMs = 12L,
                            exitCode = 0,
                        ),
                    )
                }
                appendConsoleLine("Rendered offline WebView preview (${resolveHtmlEntryPath()}).", ConsoleLineType.SUCCESS)
                return@launch
            }

            _state.update {
                it.copy(
                    bottomPanelVisible = true,
                    bottomPanelTab = WorkspaceBottomTab.CONSOLE,
                    diagnostics = emptyList(),
                    isWaitingForInput = false,
                    consoleLines = listOf(
                        ConsoleLine(
                            id = lineIdGen.getAndIncrement(),
                            text = "▶ Running ${current.language.displayName}: $activeRel",
                            type = ConsoleLineType.SYSTEM,
                        ),
                    ),
                    executionSummary = ExecutionSummary(
                        status = if (current.language == ProjectLanguage.JAVA) {
                            CompilationStatus.COMPILING
                        } else {
                            CompilationStatus.RUNNING
                        },
                    ),
                )
            }

            val bridge = ConsoleStreamBridge(
                object : ExecutionOutputListener {
                    override fun onStdout(text: String) {
                        appendConsoleChunk(text, ConsoleLineType.STDOUT)
                    }

                    override fun onStderr(text: String) {
                        appendConsoleChunk(text, ConsoleLineType.STDERR)
                    }

                    override fun onWaitingForInput(waiting: Boolean, prompt: String) {
                        _state.update {
                            it.copy(
                                isWaitingForInput = waiting,
                                inputPrompt = prompt,
                                executionSummary = if (waiting) {
                                    it.executionSummary.copy(status = CompilationStatus.WAITING_INPUT)
                                } else {
                                    it.executionSummary.copy(status = CompilationStatus.RUNNING)
                                },
                            )
                        }
                    }
                },
            )
            activeBridge = bridge

            when (current.language) {
                ProjectLanguage.PYTHON -> {
                    val pyEntry = if (activeRel.endsWith(".py", true)) activeRel else project.entryFile
                    val result = pythonEngine.execute(projectDir, pyEntry, bridge)
                    val finalStatus = when {
                        bridge.isStopRequested() || result.exitCode == 130 -> CompilationStatus.STOPPED
                        result.exitCode == 0 -> CompilationStatus.SUCCESS
                        else -> CompilationStatus.ERROR
                    }
                    _state.update {
                        it.copy(
                            isWaitingForInput = false,
                            diagnostics = result.diagnostics,
                            executionSummary = ExecutionSummary(
                                status = finalStatus,
                                executionTimeMs = result.executionTimeMs,
                                exitCode = result.exitCode,
                            ),
                        )
                    }
                    appendConsoleLine(
                        "Process finished with exit code ${result.exitCode} in ${result.executionTimeMs}ms",
                        if (result.exitCode == 0) ConsoleLineType.SUCCESS else ConsoleLineType.SYSTEM,
                    )
                }

                ProjectLanguage.JAVA -> {
                    val result = javaEngine.compileAndRun(projectDir, activeRel, bridge)
                    val totalMs = result.compileTimeMs + result.executionTimeMs
                    val finalStatus = when {
                        !result.compileSuccess -> CompilationStatus.ERROR
                        bridge.isStopRequested() || result.exitCode == 130 -> CompilationStatus.STOPPED
                        result.exitCode == 0 -> CompilationStatus.SUCCESS
                        else -> CompilationStatus.ERROR
                    }
                    _state.update {
                        it.copy(
                            isWaitingForInput = false,
                            diagnostics = result.diagnostics,
                            executionSummary = ExecutionSummary(
                                status = finalStatus,
                                executionTimeMs = totalMs,
                                exitCode = result.exitCode,
                            ),
                        )
                    }
                    appendConsoleLine(
                        if (!result.compileSuccess) {
                            "Compilation failed (${result.compileTimeMs}ms) • exit code ${result.exitCode}"
                        } else {
                            "Process finished with exit code ${result.exitCode} (compile ${result.compileTimeMs}ms, run ${result.executionTimeMs}ms)"
                        },
                        if (result.compileSuccess && result.exitCode == 0) ConsoleLineType.SUCCESS else ConsoleLineType.SYSTEM,
                    )
                }

                else -> Unit
            }
            activeBridge = null
            refreshTree()
        }
    }

    fun stopExecution() {
        activeBridge?.requestStop()
        when (_state.value.language) {
            ProjectLanguage.PYTHON -> pythonEngine.stop()
            ProjectLanguage.JAVA -> javaEngine.stop()
            else -> Unit
        }
        _state.update {
            it.copy(
                isWaitingForInput = false,
                executionSummary = it.executionSummary.copy(status = CompilationStatus.STOPPED),
            )
        }
    }

    fun submitConsoleInput(text: String) {
        val bridge = activeBridge ?: return
        appendConsoleLine("> $text", ConsoleLineType.INPUT)
        bridge.submitInput(text)
    }

    fun clearConsole() {
        _state.update { it.copy(consoleLines = emptyList()) }
    }

    fun logWebConsoleMessage(message: String, isError: Boolean) {
        appendConsoleLine(
            "[WebView] $message",
            if (isError) ConsoleLineType.STDERR else ConsoleLineType.STDOUT,
        )
    }

    fun resolveHtmlEntryPath(): String {
        val current = _state.value
        val active = current.activeTabPath
        if (active != null && (active.endsWith(".html", true) || active.endsWith(".htm", true))) {
            return active
        }
        val entry = current.project?.entryFile
        if (entry != null && (entry.endsWith(".html", true) || entry.endsWith(".htm", true))) {
            return entry
        }
        return current.allFiles.firstOrNull {
            it.name.equals("index.html", true) || it.name.endsWith(".html", true)
        }?.relativePath ?: "index.html"
    }

    private fun appendConsoleChunk(chunk: String, type: ConsoleLineType) {
        val normalized = chunk.replace("\r\n", "\n")
        val parts = normalized.split('\n')
        _state.update { current ->
            val mutable = current.consoleLines.toMutableList()
            parts.forEachIndexed { idx, part ->
                if (idx == 0 && mutable.isNotEmpty() && mutable.last().type == type && !mutable.last().text.endsWith('\n')) {
                    // Append inline chunk when previous write had no trailing newline (e.g. System.out.print)
                    val prev = mutable.removeAt(mutable.lastIndex)
                    mutable.add(prev.copy(text = prev.text + part))
                } else if (part.isNotEmpty() || idx < parts.lastIndex) {
                    mutable.add(
                        ConsoleLine(
                            id = lineIdGen.getAndIncrement(),
                            text = part,
                            type = type,
                        ),
                    )
                }
            }
            if (normalized.endsWith('\n') && mutable.isNotEmpty()) {
                val last = mutable.removeAt(mutable.lastIndex)
                mutable.add(last.copy(text = last.text + "\n"))
            }
            current.copy(consoleLines = mutable.takeLast(600))
        }
    }

    private fun appendConsoleLine(text: String, type: ConsoleLineType) {
        _state.update { current ->
            val updated = (current.consoleLines + ConsoleLine(
                id = lineIdGen.getAndIncrement(),
                text = text + "\n",
                type = type,
            )).takeLast(600)
            current.copy(consoleLines = updated)
        }
    }

    // ==================== UI PANELS & FILE TREE CRUD ====================

    fun toggleBottomPanel(tab: WorkspaceBottomTab? = null) {
        _state.update { current ->
            if (tab == null) {
                current.copy(bottomPanelVisible = !current.bottomPanelVisible)
            } else if (current.bottomPanelVisible && current.bottomPanelTab == tab) {
                current.copy(bottomPanelVisible = false)
            } else {
                current.copy(bottomPanelVisible = true, bottomPanelTab = tab)
            }
        }
    }

    fun toggleSplitPreview() {
        _state.update {
            it.copy(
                splitPreviewEnabled = !it.splitPreviewEnabled,
                bottomPanelVisible = if (!it.splitPreviewEnabled) true else it.bottomPanelVisible,
                bottomPanelTab = WorkspaceBottomTab.WEB_PREVIEW,
            )
        }
    }

    fun setFullScreenPreview(fullScreen: Boolean) {
        _state.update { it.copy(fullScreenPreview = fullScreen) }
    }

    fun refreshPreview() {
        viewModelScope.launch {
            saveAllDirtyTabsNow()
            _state.update { it.copy(previewRevision = it.previewRevision + 1) }
        }
    }

    fun refreshTree() {
        val project = _state.value.project ?: return
        viewModelScope.launch {
            val dir = File(project.rootPath)
            val tree = repo.listProjectTree(dir)
            val all = repo.listAllProjectFiles(dir)
            _state.update { it.copy(fileTree = tree, allFiles = all) }
        }
    }

    fun createFile(relativePath: String) {
        val project = _state.value.project ?: return
        viewModelScope.launch {
            runCatching {
                val starter = when (relativePath.substringAfterLast('.', "").lowercase()) {
                    "java" -> {
                        val cls = relativePath.substringAfterLast('/').substringBeforeLast('.')
                        "public class $cls {\n    public static void main(String[] args) {\n        System.out.println(\"$cls ready\");\n    }\n}\n"
                    }
                    "py" -> "# ${relativePath.substringAfterLast('/')}\n\nprint(\"Hello from CodeX\")\n"
                    "html" -> "<!DOCTYPE html>\n<html lang=\"en\">\n<head>\n  <meta charset=\"UTF-8\">\n  <title>Document</title>\n</head>\n<body>\n  <h1>Hello CodeX</h1>\n</body>\n</html>\n"
                    "css" -> "body {\n  background: #10131D;\n  color: #F8FAFC;\n}\n"
                    else -> ""
                }
                repo.createFile(File(project.rootPath), relativePath, starter)
            }.onSuccess { created ->
                refreshTree()
                openFile(created.relativePath)
            }.onFailure { err ->
                _state.update { it.copy(toastMessage = err.message) }
            }
        }
    }

    fun createFolder(relativePath: String) {
        val project = _state.value.project ?: return
        viewModelScope.launch {
            runCatching {
                repo.createFolder(File(project.rootPath), relativePath)
            }.onSuccess {
                refreshTree()
            }.onFailure { err ->
                _state.update { it.copy(toastMessage = err.message) }
            }
        }
    }

    fun renameEntry(oldRelPath: String, newName: String) {
        val project = _state.value.project ?: return
        viewModelScope.launch {
            runCatching {
                repo.renameEntry(project.id, File(project.rootPath), oldRelPath, newName)
            }.onSuccess { newRel ->
                _state.update { current ->
                    val updatedTabs = current.openTabs.map { tab ->
                        if (tab.relativePath == oldRelPath) {
                            tab.copy(relativePath = newRel, fileName = newRel.substringAfterLast('/'))
                        } else {
                            tab
                        }
                    }
                    val nextActive = if (current.activeTabPath == oldRelPath) newRel else current.activeTabPath
                    current.copy(openTabs = updatedTabs, activeTabPath = nextActive)
                }
                refreshTree()
            }.onFailure { err ->
                _state.update { it.copy(toastMessage = err.message) }
            }
        }
    }

    fun deleteEntry(relativePath: String) {
        val project = _state.value.project ?: return
        viewModelScope.launch {
            repo.deleteEntry(project.id, File(project.rootPath), relativePath)
            _state.update { current ->
                val remaining = current.openTabs.filterNot {
                    it.relativePath == relativePath || it.relativePath.startsWith("$relativePath/")
                }
                val nextActive = if (current.activeTabPath in remaining.map { it.relativePath }) {
                    current.activeTabPath
                } else {
                    remaining.lastOrNull()?.relativePath
                }
                current.copy(openTabs = remaining, activeTabPath = nextActive)
            }
            refreshTree()
        }
    }

    fun duplicateEntry(relativePath: String) {
        val project = _state.value.project ?: return
        viewModelScope.launch {
            runCatching {
                repo.duplicateEntry(File(project.rootPath), relativePath)
            }.onSuccess { copyRel ->
                refreshTree()
                val copyFile = File(project.rootPath, copyRel)
                if (copyFile.isFile) openFile(copyRel)
            }.onFailure { err ->
                _state.update { it.copy(toastMessage = err.message) }
            }
        }
    }

    fun copyOrMoveEntry(sourceRel: String, targetFolderRel: String, move: Boolean) {
        val project = _state.value.project ?: return
        viewModelScope.launch {
            runCatching {
                repo.copyOrMoveEntry(project.id, File(project.rootPath), sourceRel, targetFolderRel, move)
            }.onSuccess { newRel ->
                if (move) {
                    _state.update { current ->
                        current.copy(
                            openTabs = current.openTabs.map {
                                if (it.relativePath == sourceRel) {
                                    it.copy(relativePath = newRel, fileName = newRel.substringAfterLast('/'))
                                } else {
                                    it
                                }
                            },
                            activeTabPath = if (current.activeTabPath == sourceRel) newRel else current.activeTabPath,
                        )
                    }
                }
                refreshTree()
            }.onFailure { err ->
                _state.update { it.copy(toastMessage = err.message) }
            }
        }
    }

    fun importFileIntoProject(uri: Uri, targetFolderRel: String = "") {
        val project = _state.value.project ?: return
        viewModelScope.launch {
            runCatching {
                repo.importExternalFileIntoProject(File(project.rootPath), uri, targetFolderRel)
            }.onSuccess { node ->
                refreshTree()
                val ext = node.name.substringAfterLast('.', "").lowercase()
                if (ext !in setOf("png", "jpg", "jpeg", "webp", "gif", "ico")) {
                    openFile(node.relativePath)
                }
                _state.update { it.copy(toastMessage = "Imported ${node.name}") }
            }.onFailure { err ->
                _state.update { it.copy(toastMessage = "Import failed: ${err.message}") }
            }
        }
    }

    fun exportFileToUri(relativePath: String, destUri: Uri) {
        val project = _state.value.project ?: return
        viewModelScope.launch {
            runCatching {
                saveAllDirtyTabsNow()
                repo.exportSingleFileToUri(File(project.rootPath), relativePath, destUri)
            }.onSuccess {
                _state.update { it.copy(toastMessage = "Exported $relativePath") }
            }.onFailure { err ->
                _state.update { it.copy(toastMessage = "Export failed: ${err.message}") }
            }
        }
    }

    fun exportProjectZip(destUri: Uri) {
        val project = _state.value.project ?: return
        viewModelScope.launch {
            runCatching {
                saveAllDirtyTabsNow()
                repo.exportProjectAsZip(File(project.rootPath), destUri)
            }.onSuccess {
                _state.update { it.copy(toastMessage = "Exported ${project.name}.zip") }
            }.onFailure { err ->
                _state.update { it.copy(toastMessage = "Export ZIP failed: ${err.message}") }
            }
        }
    }

    fun searchProjectFiles(query: String) {
        val project = _state.value.project ?: return
        viewModelScope.launch {
            saveAllDirtyTabsNow()
            val results = repo.searchInProject(File(project.rootPath), query)
            _state.update { it.copy(projectSearchResults = results) }
        }
    }

    fun updateProjectSettings(newName: String, newEntryFile: String, isPinned: Boolean) {
        val project = _state.value.project ?: return
        viewModelScope.launch {
            val updated = repo.updateProjectSettings(project.id, newName, newEntryFile, isPinned)
            if (updated != null) {
                _state.update { it.copy(project = updated, toastMessage = "Project settings updated") }
            }
        }
    }

    fun buildShareCodeIntent(): Intent? {
        val project = _state.value.project ?: return null
        val tab = _state.value.activeTab ?: return null
        val file = File(project.rootPath, tab.relativePath)
        if (!file.exists()) return null
        val uri = FileProvider.getUriForFile(
            app,
            "${app.packageName}.fileprovider",
            file,
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, tab.fileName)
            putExtra(Intent.EXTRA_TEXT, tab.content)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun setEditorFontSize(sizeSp: Float) {
        viewModelScope.launch { settingsRepo.setFontSize(sizeSp) }
    }

    fun clearToast() {
        _state.update { it.copy(toastMessage = null) }
    }

    override fun onCleared() {
        super.onCleared()
        stopExecution()
    }
}
