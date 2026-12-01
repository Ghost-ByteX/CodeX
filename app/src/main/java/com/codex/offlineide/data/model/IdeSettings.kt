package com.codex.offlineide.data.model

import androidx.compose.ui.graphics.Color

enum class AccentColorOption(
    val id: String,
    val label: String,
    val primaryColor: Color,
    val neonColor: Color,
    val secondaryAccent: Color,
) {
    VIOLET(
        id = "violet",
        label = "Neon Violet",
        primaryColor = Color(0xFFA78BFA),
        neonColor = Color(0xFF8B5CF6),
        secondaryAccent = Color(0xFF38BDF8),
    ),
    ELECTRIC_BLUE(
        id = "blue",
        label = "Electric Cyan",
        primaryColor = Color(0xFF38BDF8),
        neonColor = Color(0xFF0EA5E9),
        secondaryAccent = Color(0xFFA78BFA),
    ),
    EMERALD(
        id = "emerald",
        label = "Matrix Emerald",
        primaryColor = Color(0xFF34D399),
        neonColor = Color(0xFF10B981),
        secondaryAccent = Color(0xFF38BDF8),
    ),
    ROSE(
        id = "rose",
        label = "Cyber Rose",
        primaryColor = Color(0xFFFB7185),
        neonColor = Color(0xFFF43F5E),
        secondaryAccent = Color(0xFFA78BFA),
    ),
    AMBER(
        id = "amber",
        label = "Solar Amber",
        primaryColor = Color(0xFFFBBF24),
        neonColor = Color(0xFFF59E0B),
        secondaryAccent = Color(0xFF38BDF8),
    );

    companion object {
        fun fromId(id: String): AccentColorOption =
            entries.firstOrNull { it.id == id } ?: VIOLET
    }
}

enum class EditorThemeOption(
    val id: String,
    val displayName: String,
    val assetPath: String,
    val isDark: Boolean,
    val previewBg: Color,
) {
    CODEX_OBSIDIAN(
        id = "codex_obsidian",
        displayName = "CodeX Obsidian",
        assetPath = "textmate/themes/codex_obsidian.json",
        isDark = true,
        previewBg = Color(0xFF10131D),
    ),
    DARCULA_VIOLET(
        id = "darcula_violet",
        displayName = "Darcula Violet",
        assetPath = "textmate/themes/darcula_violet.json",
        isDark = true,
        previewBg = Color(0xFF161422),
    ),
    MONOKAI_PRO(
        id = "monokai_pro",
        displayName = "Monokai Pro",
        assetPath = "textmate/themes/monokai_pro.json",
        isDark = true,
        previewBg = Color(0xFF1B191E),
    ),
    QUIET_LIGHT(
        id = "quiet_light",
        displayName = "Quiet Light",
        assetPath = "textmate/themes/quiet_light.json",
        isDark = false,
        previewBg = Color(0xFFF8FAFC),
    ),
    SOLARIZED_LIGHT(
        id = "solarized_light",
        displayName = "Solarized Light",
        assetPath = "textmate/themes/solarized_light.json",
        isDark = false,
        previewBg = Color(0xFFFDF6E3),
    );

    companion object {
        fun fromId(id: String): EditorThemeOption =
            entries.firstOrNull { it.id == id } ?: CODEX_OBSIDIAN
    }
}

enum class EditorFontOption(
    val id: String,
    val displayName: String,
) {
    JETBRAINS_MONO("jetbrains_mono", "JetBrains Mono"),
    FIRA_CODE("fira_code", "Fira Code"),
    ROBOTO_MONO("roboto_mono", "Roboto Mono");

    companion object {
        fun fromId(id: String): EditorFontOption =
            entries.firstOrNull { it.id == id } ?: JETBRAINS_MONO
    }
}

data class IdeSettings(
    val isDarkTheme: Boolean = true,
    val accentColor: AccentColorOption = AccentColorOption.VIOLET,
    val editorTheme: EditorThemeOption = EditorThemeOption.CODEX_OBSIDIAN,
    val editorFont: EditorFontOption = EditorFontOption.JETBRAINS_MONO,
    val editorFontSizeSp: Float = 14f,
    val tabSize: Int = 4,
    val wordWrap: Boolean = false,
    val showLineNumbers: Boolean = true,
    val autoSaveEnabled: Boolean = true,
    val autoCloseBrackets: Boolean = true,
    val autoIndent: Boolean = true,
    val codeCompletionEnabled: Boolean = true,
    val lastBackupTimestamp: Long = 0L,
)
