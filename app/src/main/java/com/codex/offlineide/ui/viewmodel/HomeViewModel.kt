package com.codex.offlineide.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.codex.offlineide.CodeXApplication
import com.codex.offlineide.data.local.db.ProjectEntity
import com.codex.offlineide.data.model.ProjectLanguage
import com.codex.offlineide.data.model.ProjectTemplate
import com.codex.offlineide.data.model.StorageSummary
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val projects: List<ProjectEntity> = emptyList(),
    val recentProjects: List<ProjectEntity> = emptyList(),
    val searchQuery: String = "",
    val selectedLanguageFilter: ProjectLanguage? = null,
    val storageSummary: StorageSummary = StorageSummary(),
    val bannerMessage: String? = null,
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as CodeXApplication
    private val repo = app.projectRepository

    private val searchQuery = MutableStateFlow("")
    private val selectedLanguage = MutableStateFlow<ProjectLanguage?>(null)
    private val storageSummary = MutableStateFlow(StorageSummary())
    private val bannerMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<HomeUiState> = combine(
        repo.observeAllProjects(),
        repo.observeRecentProjects(6),
        searchQuery,
        selectedLanguage,
        storageSummary,
    ) { all, recent, query, lang, storage ->
        val filtered = all.filter { project ->
            val matchesLang = lang == null || project.language.equals(lang.name, ignoreCase = true)
            val matchesQuery = query.isBlank() ||
                project.name.contains(query, ignoreCase = true) ||
                project.language.contains(query, ignoreCase = true) ||
                project.entryFile.contains(query, ignoreCase = true)
            matchesLang && matchesQuery
        }
        HomeUiState(
            projects = filtered,
            recentProjects = recent,
            searchQuery = query,
            selectedLanguageFilter = lang,
            storageSummary = storage,
            bannerMessage = bannerMessage.value,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HomeUiState(),
    )

    private val _statusEvent = MutableStateFlow<String?>(null)
    val statusEvent: StateFlow<String?> = _statusEvent.asStateFlow()

    init {
        refreshStorage()
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun selectLanguageFilter(language: ProjectLanguage?) {
        selectedLanguage.value = language
    }

    fun refreshStorage() {
        viewModelScope.launch {
            storageSummary.value = repo.computeStorageSummary()
        }
    }

    fun createProject(
        name: String,
        language: ProjectLanguage,
        template: ProjectTemplate,
        onCreated: (ProjectEntity) -> Unit,
    ) {
        viewModelScope.launch {
            val entity = repo.createProject(name, language, template)
            refreshStorage()
            onCreated(entity)
        }
    }

    fun importExternalAsProject(uri: Uri, onImported: (ProjectEntity) -> Unit) {
        viewModelScope.launch {
            runCatching { repo.importExternalFileAsNewProject(uri) }
                .onSuccess { entity ->
                    refreshStorage()
                    _statusEvent.value = "Imported '${entity.name}'"
                    onImported(entity)
                }
                .onFailure { err ->
                    _statusEvent.value = "Import failed: ${err.message}"
                }
        }
    }

    fun duplicateProject(projectId: String) {
        viewModelScope.launch {
            repo.duplicateProject(projectId)
            refreshStorage()
            _statusEvent.value = "Project duplicated"
        }
    }

    fun togglePin(projectId: String) {
        viewModelScope.launch {
            repo.togglePinProject(projectId)
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            repo.deleteProject(projectId)
            refreshStorage()
            _statusEvent.value = "Project deleted"
        }
    }

    fun exportProjectZip(project: ProjectEntity, destUri: Uri) {
        viewModelScope.launch {
            runCatching {
                repo.exportProjectAsZip(File(project.rootPath), destUri)
            }.onSuccess {
                _statusEvent.value = "Exported '${project.name}.zip'"
            }.onFailure { err ->
                _statusEvent.value = "ZIP export failed: ${err.message}"
            }
        }
    }

    fun exportAllSourceZip(destUri: Uri) {
        viewModelScope.launch {
            runCatching {
                repo.exportAllSourceZip(destUri)
            }.onSuccess { count ->
                _statusEvent.value = "Exported source ZIP ($count project(s))."
            }.onFailure { err ->
                _statusEvent.value = "Full source ZIP export failed: ${err.message}"
            }
        }
    }

    fun clearStatusEvent() {
        _statusEvent.value = null
    }
}
