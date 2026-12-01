package com.codex.offlineide

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.codex.offlineide.ui.navigation.CodeXAppRoot
import com.codex.offlineide.ui.theme.CodeXColors
import com.codex.offlineide.ui.theme.CodeXTheme
import com.codex.offlineide.ui.viewmodel.SettingsViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(CodeXColors.ObsidianBg.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(CodeXColors.ObsidianBg.toArgb()),
        )
        setContent {
            val settingsViewModel: SettingsViewModel = viewModel()
            val settings by settingsViewModel.settings.collectAsStateWithLifecycle()

            LaunchedEffect(settings.isDarkTheme) {
                val style = if (settings.isDarkTheme) {
                    SystemBarStyle.dark(CodeXColors.ObsidianBg.toArgb())
                } else {
                    SystemBarStyle.light(CodeXColors.LightBg.toArgb(), CodeXColors.LightBg.toArgb())
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            CodeXTheme(settings = settings) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useRail = maxWidth >= 600.dp
                    CodeXAppRoot(
                        useRailLayout = useRail,
                        settingsViewModel = settingsViewModel,
                    )
                }
            }
        }
    }
}
