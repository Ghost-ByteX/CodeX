package com.codex.offlineide.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.codex.offlineide.CodeXApplication
import com.codex.offlineide.data.model.AccentColorOption
import com.codex.offlineide.data.model.EditorFontOption
import com.codex.offlineide.data.model.EditorThemeOption
import com.codex.offlineide.data.model.IdeSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as CodeXApplication
    private val settingsRepo = app.settingsRepository
    private val projectRepo = app.projectRepository

    val settings: StateFlow<IdeSettings> = settingsRepo.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = IdeSettings(),
    )

    private val _backupMessage = MutableStateFlow<String?>(null)
    val backupMessage: StateFlow<String?> = _backupMessage.asStateFlow()

    fun setDarkTheme(isDark: Boolean) = viewModelScope.launch { settingsRepo.setDarkTheme(isDark) }
    fun setAccentColor(option: AccentColorOption) = viewModelScope.launch { settingsRepo.setAccentColor(option) }
    fun setEditorTheme(option: EditorThemeOption) = viewModelScope.launch { settingsRepo.setEditorTheme(option) }
    fun setEditorFont(option: EditorFontOption) = viewModelScope.launch { settingsRepo.setEditorFont(option) }
    fun setFontSize(sizeSp: Float) = viewModelScope.launch { settingsRepo.setFontSize(sizeSp) }
    fun setTabSize(size: Int) = viewModelScope.launch { settingsRepo.setTabSize(size) }
    fun setWordWrap(enabled: Boolean) = viewModelScope.launch { settingsRepo.setWordWrap(enabled) }
    fun setLineNumbers(enabled: Boolean) = viewModelScope.launch { settingsRepo.setLineNumbers(enabled) }
    fun setAutoSave(enabled: Boolean) = viewModelScope.launch { settingsRepo.setAutoSave(enabled) }
    fun setAutoCloseBrackets(enabled: Boolean) = viewModelScope.launch { settingsRepo.setAutoCloseBrackets(enabled) }
    fun setAutoIndent(enabled: Boolean) = viewModelScope.launch { settingsRepo.setAutoIndent(enabled) }
    fun setCodeCompletion(enabled: Boolean) = viewModelScope.launch { settingsRepo.setCodeCompletion(enabled) }

    fun exportFullBackup(uri: Uri) {
        viewModelScope.launch {
            runCatching { projectRepo.exportFullBackup(uri) }
                .onSuccess { count ->
                    settingsRepo.recordBackupTimestamp()
                    _backupMessage.value = "Backup saved ($count project(s) archived offline)."
                }
                .onFailure { err ->
                    _backupMessage.value = "Backup failed: ${err.message}"
                }
        }
    }

    fun restoreFullBackup(uri: Uri) {
        viewModelScope.launch {
            runCatching { projectRepo.restoreFullBackup(uri) }
                .onSuccess { count ->
                    _backupMessage.value = "Restored $count project(s) from backup."
                }
                .onFailure { err ->
                    _backupMessage.value = "Restore failed: ${err.message}"
                }
        }
    }

    fun clearBackupMessage() {
        _backupMessage.value = null
    }
}
