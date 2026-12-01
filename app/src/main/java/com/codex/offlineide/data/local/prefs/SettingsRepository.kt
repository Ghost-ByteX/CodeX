package com.codex.offlineide.data.local.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.codex.offlineide.data.model.AccentColorOption
import com.codex.offlineide.data.model.EditorFontOption
import com.codex.offlineide.data.model.EditorThemeOption
import com.codex.offlineide.data.model.IdeSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.codexDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "codex_ide_settings",
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val IS_DARK_THEME = booleanPreferencesKey("is_dark_theme")
        val ACCENT_COLOR = stringPreferencesKey("accent_color")
        val EDITOR_THEME = stringPreferencesKey("editor_theme")
        val EDITOR_FONT = stringPreferencesKey("editor_font")
        val FONT_SIZE_SP = floatPreferencesKey("font_size_sp")
        val TAB_SIZE = intPreferencesKey("tab_size")
        val WORD_WRAP = booleanPreferencesKey("word_wrap")
        val LINE_NUMBERS = booleanPreferencesKey("line_numbers")
        val AUTO_SAVE = booleanPreferencesKey("auto_save")
        val AUTO_CLOSE_BRACKETS = booleanPreferencesKey("auto_close_brackets")
        val AUTO_INDENT = booleanPreferencesKey("auto_indent")
        val CODE_COMPLETION = booleanPreferencesKey("code_completion")
        val LAST_BACKUP_TS = longPreferencesKey("last_backup_ts")
    }

    val settingsFlow: Flow<IdeSettings> = context.codexDataStore.data.map { prefs ->
        IdeSettings(
            isDarkTheme = prefs[Keys.IS_DARK_THEME] ?: true,
            accentColor = AccentColorOption.fromId(prefs[Keys.ACCENT_COLOR] ?: "violet"),
            editorTheme = EditorThemeOption.fromId(prefs[Keys.EDITOR_THEME] ?: "codex_obsidian"),
            editorFont = EditorFontOption.fromId(prefs[Keys.EDITOR_FONT] ?: "jetbrains_mono"),
            editorFontSizeSp = (prefs[Keys.FONT_SIZE_SP] ?: 14f).coerceIn(10f, 26f),
            tabSize = (prefs[Keys.TAB_SIZE] ?: 4).coerceIn(2, 8),
            wordWrap = prefs[Keys.WORD_WRAP] ?: false,
            showLineNumbers = prefs[Keys.LINE_NUMBERS] ?: true,
            autoSaveEnabled = prefs[Keys.AUTO_SAVE] ?: true,
            autoCloseBrackets = prefs[Keys.AUTO_CLOSE_BRACKETS] ?: true,
            autoIndent = prefs[Keys.AUTO_INDENT] ?: true,
            codeCompletionEnabled = prefs[Keys.CODE_COMPLETION] ?: true,
            lastBackupTimestamp = prefs[Keys.LAST_BACKUP_TS] ?: 0L,
        )
    }

    suspend fun setDarkTheme(isDark: Boolean) {
        context.codexDataStore.edit {
            it[Keys.IS_DARK_THEME] = isDark
            val currentEditorTheme = EditorThemeOption.fromId(it[Keys.EDITOR_THEME] ?: "codex_obsidian")
            if (isDark && !currentEditorTheme.isDark) {
                it[Keys.EDITOR_THEME] = EditorThemeOption.CODEX_OBSIDIAN.id
            } else if (!isDark && currentEditorTheme.isDark) {
                it[Keys.EDITOR_THEME] = EditorThemeOption.QUIET_LIGHT.id
            }
        }
    }

    suspend fun setAccentColor(option: AccentColorOption) {
        context.codexDataStore.edit { it[Keys.ACCENT_COLOR] = option.id }
    }

    suspend fun setEditorTheme(option: EditorThemeOption) {
        context.codexDataStore.edit { it[Keys.EDITOR_THEME] = option.id }
    }

    suspend fun setEditorFont(option: EditorFontOption) {
        context.codexDataStore.edit { it[Keys.EDITOR_FONT] = option.id }
    }

    suspend fun setFontSize(sizeSp: Float) {
        context.codexDataStore.edit { it[Keys.FONT_SIZE_SP] = sizeSp.coerceIn(10f, 26f) }
    }

    suspend fun setTabSize(tabSize: Int) {
        context.codexDataStore.edit { it[Keys.TAB_SIZE] = tabSize.coerceIn(2, 8) }
    }

    suspend fun setWordWrap(enabled: Boolean) {
        context.codexDataStore.edit { it[Keys.WORD_WRAP] = enabled }
    }

    suspend fun setLineNumbers(enabled: Boolean) {
        context.codexDataStore.edit { it[Keys.LINE_NUMBERS] = enabled }
    }

    suspend fun setAutoSave(enabled: Boolean) {
        context.codexDataStore.edit { it[Keys.AUTO_SAVE] = enabled }
    }

    suspend fun setAutoCloseBrackets(enabled: Boolean) {
        context.codexDataStore.edit { it[Keys.AUTO_CLOSE_BRACKETS] = enabled }
    }

    suspend fun setAutoIndent(enabled: Boolean) {
        context.codexDataStore.edit { it[Keys.AUTO_INDENT] = enabled }
    }

    suspend fun setCodeCompletion(enabled: Boolean) {
        context.codexDataStore.edit { it[Keys.CODE_COMPLETION] = enabled }
    }

    suspend fun recordBackupTimestamp(ts: Long = System.currentTimeMillis()) {
        context.codexDataStore.edit { it[Keys.LAST_BACKUP_TS] = ts }
    }
}
