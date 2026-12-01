package com.codex.offlineide.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.codex.offlineide.data.model.AccentColorOption
import com.codex.offlineide.data.model.IdeSettings

data class CodeXExtendedColors(
    val editorBackground: Color,
    val surfaceElevated: Color,
    val borderSubtle: Color,
    val neonGlow: Color,
    val success: Color,
    val warning: Color,
)

val LocalCodeXColors = staticCompositionLocalOf {
    CodeXExtendedColors(
        editorBackground = CodeXColors.EditorBg,
        surfaceElevated = CodeXColors.SurfaceElevated,
        borderSubtle = CodeXColors.BorderSubtle,
        neonGlow = CodeXColors.NeonViolet,
        success = CodeXColors.SuccessGreen,
        warning = CodeXColors.WarningAmber,
    )
}

private val CodeXShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp),
)

@Composable
fun CodeXTheme(
    settings: IdeSettings = IdeSettings(),
    content: @Composable () -> Unit,
) {
    val accent: AccentColorOption = settings.accentColor
    val isDark = settings.isDarkTheme

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = accent.primaryColor,
            onPrimary = Color(0xFF0B0D14),
            primaryContainer = accent.neonColor.copy(alpha = 0.22f),
            onPrimaryContainer = accent.primaryColor,
            secondary = accent.secondaryAccent,
            onSecondary = Color(0xFF0B0D14),
            secondaryContainer = accent.secondaryAccent.copy(alpha = 0.16f),
            onSecondaryContainer = accent.secondaryAccent,
            tertiary = accent.neonColor,
            background = CodeXColors.ObsidianBg,
            onBackground = CodeXColors.TextPrimary,
            surface = CodeXColors.EditorBg,
            onSurface = CodeXColors.TextPrimary,
            surfaceVariant = CodeXColors.SurfaceElevated,
            onSurfaceVariant = CodeXColors.TextSecondary,
            outline = CodeXColors.BorderSubtle,
            error = CodeXColors.ErrorRose,
            onError = Color(0xFF0B0D14),
        )
    } else {
        lightColorScheme(
            primary = accent.neonColor,
            onPrimary = Color.White,
            primaryContainer = accent.primaryColor.copy(alpha = 0.22f),
            onPrimaryContainer = accent.neonColor,
            secondary = Color(0xFF0284C7),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFE0F2FE),
            onSecondaryContainer = Color(0xFF0369A1),
            tertiary = accent.primaryColor,
            background = CodeXColors.LightBg,
            onBackground = CodeXColors.LightTextPrimary,
            surface = CodeXColors.LightSurface,
            onSurface = CodeXColors.LightTextPrimary,
            surfaceVariant = CodeXColors.LightSurfaceVariant,
            onSurfaceVariant = CodeXColors.LightTextSecondary,
            outline = CodeXColors.LightBorder,
            error = Color(0xFFE11D48),
            onError = Color.White,
        )
    }

    val extended = if (isDark) {
        CodeXExtendedColors(
            editorBackground = settings.editorTheme.previewBg,
            surfaceElevated = CodeXColors.SurfaceElevated,
            borderSubtle = CodeXColors.BorderSubtle,
            neonGlow = accent.neonColor,
            success = CodeXColors.SuccessGreen,
            warning = CodeXColors.WarningAmber,
        )
    } else {
        CodeXExtendedColors(
            editorBackground = if (settings.editorTheme.isDark) CodeXColors.EditorBg else settings.editorTheme.previewBg,
            surfaceElevated = CodeXColors.LightSurfaceVariant,
            borderSubtle = CodeXColors.LightBorder,
            neonGlow = accent.neonColor,
            success = Color(0xFF059669),
            warning = Color(0xFFD97706),
        )
    }

    CompositionLocalProvider(LocalCodeXColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = CodeXTypography,
            shapes = CodeXShapes,
            content = content,
        )
    }
}
