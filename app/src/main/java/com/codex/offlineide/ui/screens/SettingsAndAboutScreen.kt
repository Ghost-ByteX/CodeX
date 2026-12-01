package com.codex.offlineide.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.codex.offlineide.BuildConfig
import com.codex.offlineide.R
import com.codex.offlineide.data.model.AccentColorOption
import com.codex.offlineide.data.model.EditorFontOption
import com.codex.offlineide.data.model.EditorThemeOption
import com.codex.offlineide.data.model.IdeSettings
import com.codex.offlineide.ui.theme.CodeXColors
import com.codex.offlineide.ui.viewmodel.SettingsViewModel
import java.text.DateFormat
import java.util.Date

@Composable
fun SettingsAndAboutScreen(
    settings: IdeSettings,
    viewModel: SettingsViewModel,
    onExportBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
    onExportAllSourceZip: () -> Unit = {},
    onOpenOfflineDocs: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 800.dp)
                .testTag("settings_about_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Text(
                    text = "Settings & About",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
            }

            // 1. Appearance & Accent Colors
            item {
                SettingsSectionCard(title = "Appearance & Theme") {
                    SettingSwitchRow(
                        title = "Dark Obsidian Theme",
                        subtitle = "Premium low-glare coding interface",
                        checked = settings.isDarkTheme,
                        onCheckedChange = viewModel::setDarkTheme,
                        tag = "setting_dark_theme",
                    )
                    Spacer(Modifier.height(10.dp))
                    Text("Custom Accent Color", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        AccentColorOption.entries.forEach { option ->
                            val selected = settings.accentColor == option
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(option.neonColor)
                                    .border(
                                        width = if (selected) 2.5.dp else 0.dp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        shape = CircleShape,
                                    )
                                    .clickable { viewModel.setAccentColor(option) },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (selected) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = option.label,
                                        tint = CodeXColors.ObsidianBg,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Editor Syntax Theme", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(EditorThemeOption.entries) { themeOpt ->
                            FilterChip(
                                selected = settings.editorTheme == themeOpt,
                                onClick = { viewModel.setEditorTheme(themeOpt) },
                                label = { Text(themeOpt.displayName) },
                            )
                        }
                    }
                }
            }

            // 2. Editor Typography & Behavior
            item {
                SettingsSectionCard(title = "Editor & Code Formatting") {
                    Text("Editor Font Family", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(EditorFontOption.entries) { fontOpt ->
                            FilterChip(
                                selected = settings.editorFont == fontOpt,
                                onClick = { viewModel.setEditorFont(fontOpt) },
                                label = { Text(fontOpt.displayName) },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Font Size", style = MaterialTheme.typography.bodyMedium)
                        Text("${settings.editorFontSizeSp.toInt()} sp", color = MaterialTheme.colorScheme.primary)
                    }
                    Slider(
                        value = settings.editorFontSizeSp,
                        onValueChange = viewModel::setFontSize,
                        valueRange = 10f..24f,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Indentation Size", style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(2, 4).forEach { size ->
                                FilterChip(
                                    selected = settings.tabSize == size,
                                    onClick = { viewModel.setTabSize(size) },
                                    label = { Text("$size spaces") },
                                )
                            }
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    SettingSwitchRow("Line Numbers", "Show line gutter in editor", settings.showLineNumbers, viewModel::setLineNumbers, "setting_line_numbers")
                    SettingSwitchRow("Word Wrap", "Wrap long lines inside viewport", settings.wordWrap, viewModel::setWordWrap, "setting_word_wrap")
                    SettingSwitchRow("Auto Save", "Save edits automatically offline", settings.autoSaveEnabled, viewModel::setAutoSave, "setting_auto_save")
                    SettingSwitchRow("Auto-Close Brackets", "Pair (), {}, [], quotes", settings.autoCloseBrackets, viewModel::setAutoCloseBrackets, "setting_auto_close")
                    SettingSwitchRow("Auto Indentation", "Preserve block indentation", settings.autoIndent, viewModel::setAutoIndent, "setting_auto_indent")
                    SettingSwitchRow("Code Completion", "Suggest keywords & identifiers", settings.codeCompletionEnabled, viewModel::setCodeCompletion, "setting_code_completion")
                }
            }

            // 3. Offline Backup & Restore + Offline Docs
            item {
                SettingsSectionCard(title = "Backup, Restore & Offline Docs") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = onExportBackup,
                            modifier = Modifier.weight(1f).testTag("backup_export_button"),
                        ) {
                            Icon(Icons.Rounded.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Backup ZIP")
                        }
                        OutlinedButton(
                            onClick = onRestoreBackup,
                            modifier = Modifier.weight(1f).testTag("backup_restore_button"),
                        ) {
                            Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Restore")
                        }
                    }
                    if (settings.lastBackupTimestamp > 0L) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Last backup: ${DateFormat.getDateTimeInstance().format(Date(settings.lastBackupTimestamp))}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onExportAllSourceZip,
                        modifier = Modifier.fillMaxWidth().testTag("export_full_source_zip_button"),
                    ) {
                        Icon(Icons.Rounded.FolderZip, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Export Full Source Code as ZIP")
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onOpenOfflineDocs,
                        modifier = Modifier.fillMaxWidth().testTag("open_offline_docs_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Offline Help & Documentation (EN / বাংলা)")
                    }
                }
            }

            // 4. Developer Credit & About Section (Spec 16)
            item {
                DeveloperProfileCard()
            }
        }
    }
}

@Composable
private fun DeveloperProfileCard() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.surface,
                        CodeXColors.NeonViolet.copy(alpha = 0.16f),
                    ),
                ),
            )
            .border(
                width = 1.2.dp,
                brush = Brush.linearGradient(listOf(CodeXColors.PrimaryPurple, CodeXColors.AccentBlue)),
                shape = RoundedCornerShape(20.dp),
            )
            .padding(20.dp)
            .testTag("about_developer_card"),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(listOf(CodeXColors.NeonViolet, CodeXColors.AccentBlue)),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = "Developer Emon",
                        tint = CodeXColors.ObsidianBg,
                        modifier = Modifier.size(28.dp),
                    )
                }
                Column {
                    Text(
                        text = stringResource(R.string.developer_credit_full),
                        style = MaterialTheme.typography.titleLarge.copy(
                            brush = Brush.horizontalGradient(
                                listOf(CodeXColors.PrimaryPurple, CodeXColors.NeonViolet, CodeXColors.AccentBlue),
                            ),
                        ),
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "${stringResource(R.string.developer_name)} • ${stringResource(R.string.developer_role)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text("Application", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Version • Year", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("v${BuildConfig.VERSION_NAME} • 2026", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                Text(
                    text = stringResource(R.string.copyright_notice),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                .padding(16.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag),
        )
    }
}
