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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Web
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.codex.offlineide.R
import com.codex.offlineide.data.local.db.ProjectEntity
import com.codex.offlineide.data.model.ProjectLanguage
import com.codex.offlineide.data.model.StorageSummary
import com.codex.offlineide.ui.components.CodeXBrandHeader
import com.codex.offlineide.ui.components.LanguageBadge
import com.codex.offlineide.ui.theme.CodeXColors
import com.codex.offlineide.ui.viewmodel.HomeUiState
import java.text.DateFormat
import java.util.Date

@Composable
fun HomeDashboardScreen(
    state: HomeUiState,
    onSearchChange: (String) -> Unit,
    onNewProjectClick: (ProjectLanguage) -> Unit,
    onOpenSafProjectClick: () -> Unit,
    onOpenAllFiles: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenProject: (ProjectEntity) -> Unit,
    onTogglePin: (String) -> Unit,
    onDuplicateProject: (String) -> Unit,
    onExportProjectZip: (ProjectEntity) -> Unit,
    onExportAllSourceZip: () -> Unit = {},
    onDeleteProject: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val displayProjects = if (state.searchQuery.isBlank()) state.recentProjects else state.projects

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
                .testTag("home_dashboard_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // 1. Header with CodeX Logo & Settings
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CodeXBrandHeader()
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .testTag("home_settings_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Settings",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            // 2. Search Bar
            item {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = onSearchChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_search_input"),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = "Search")
                    },
                    placeholder = { Text("Search projects, languages, or entry files...") },
                )
            }

            // 3. Quick Action Row (New Project, Open Project, All Files, Settings)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    QuickActionTile(
                        title = "New Project",
                        icon = Icons.Rounded.Add,
                        accent = MaterialTheme.colorScheme.primary,
                        onClick = { onNewProjectClick(ProjectLanguage.PYTHON) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_new_project"),
                    )
                    QuickActionTile(
                        title = "Open File",
                        icon = Icons.Rounded.FileOpen,
                        accent = MaterialTheme.colorScheme.secondary,
                        onClick = onOpenSafProjectClick,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_open_project"),
                    )
                    QuickActionTile(
                        title = "All Files",
                        icon = Icons.Rounded.FolderCopy,
                        accent = CodeXColors.SuccessGreen,
                        onClick = onOpenAllFiles,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_all_files"),
                    )
                    QuickActionTile(
                        title = "Export ZIP",
                        icon = Icons.Rounded.FolderZip,
                        accent = CodeXColors.JavaOrange,
                        onClick = onExportAllSourceZip,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_export_full_zip"),
                    )
                }
            }

            // 4. Separate Project Creation Cards (Java, Python, HTML, CSS)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Create by Language",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        LanguageCreateCard(
                            language = ProjectLanguage.JAVA,
                            subtitle = "Java 8 • DEX",
                            accent = CodeXColors.JavaOrange,
                            onClick = { onNewProjectClick(ProjectLanguage.JAVA) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("create_java_card"),
                        )
                        LanguageCreateCard(
                            language = ProjectLanguage.PYTHON,
                            subtitle = "Python 3.11",
                            accent = CodeXColors.PythonYellow,
                            onClick = { onNewProjectClick(ProjectLanguage.PYTHON) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("create_python_card"),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        LanguageCreateCard(
                            language = ProjectLanguage.HTML,
                            subtitle = "Live WebView",
                            accent = CodeXColors.HtmlCoral,
                            onClick = { onNewProjectClick(ProjectLanguage.HTML) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("create_html_card"),
                        )
                        LanguageCreateCard(
                            language = ProjectLanguage.CSS,
                            subtitle = "Style Lab",
                            accent = CodeXColors.CssCyan,
                            onClick = { onNewProjectClick(ProjectLanguage.CSS) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("create_css_card"),
                        )
                    }
                }
            }

            // 5. Recent Projects
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (state.searchQuery.isBlank()) "Recent Projects" else "Matching Projects",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    FilledTonalButton(
                        onClick = onOpenAllFiles,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text("View All (${state.storageSummary.totalProjects})", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            if (displayProjects.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ),
                        shape = RoundedCornerShape(18.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Code,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp),
                            )
                            Text(
                                text = if (state.searchQuery.isBlank()) "No offline projects yet" else "No matching projects",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = "Choose Java, Python, HTML, or CSS above to create a real runnable project offline.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(displayProjects, key = { it.id }) { project ->
                    ProjectCard(
                        project = project,
                        onOpen = { onOpenProject(project) },
                        onTogglePin = { onTogglePin(project.id) },
                        onDuplicate = { onDuplicateProject(project.id) },
                        onExportZip = { onExportProjectZip(project) },
                        onDelete = { onDeleteProject(project.id) },
                    )
                }
            }

            // 6. Supported Languages Strip
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Bundled Offline Runtimes",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(ProjectLanguage.entries) { lang ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 2.dp,
                                modifier = Modifier.border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                                    RoundedCornerShape(14.dp),
                                ),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    LanguageBadge(lang)
                                    Column {
                                        Text(lang.displayName, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            lang.runtimeLabel,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 7. Storage Information Card
            item {
                StorageInfoCard(summary = state.storageSummary)
            }

            // 8. Minimal Developer Credit Footer (Required by spec 16)
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.developer_credit_short),
                        style = MaterialTheme.typography.labelLarge.copy(
                            brush = Brush.horizontalGradient(
                                colors = listOf(CodeXColors.PrimaryPurple, CodeXColors.NeonViolet, CodeXColors.AccentBlue),
                            ),
                        ),
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.testTag("home_developer_credit"),
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        tonalElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                .padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(22.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun LanguageCreateCard(
    language: ProjectLanguage,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.surface,
                        accent.copy(alpha = 0.12f),
                    ),
                ),
            )
            .border(1.dp, accent.copy(alpha = 0.38f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = when (language) {
                    ProjectLanguage.PYTHON, ProjectLanguage.JAVA -> Icons.Rounded.Terminal
                    ProjectLanguage.HTML, ProjectLanguage.CSS -> Icons.Rounded.Web
                },
                contentDescription = language.displayName,
                tint = accent,
                modifier = Modifier.size(26.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "New ${language.displayName}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun ProjectCard(
    project: ProjectEntity,
    onOpen: () -> Unit,
    onTogglePin: () -> Unit,
    onDuplicate: () -> Unit,
    onExportZip: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lang = runCatching { ProjectLanguage.valueOf(project.language) }.getOrDefault(ProjectLanguage.PYTHON)
    var menuExpanded by remember(project.id) { mutableStateOf(false) }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpen)
            .testTag("project_card_${project.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LanguageBadge(language = lang)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = project.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (project.isPinned) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = "Pinned",
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Text(
                    text = "${project.entryFile} • ${formatTimestamp(project.lastOpenedAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Project options")
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(if (project.isPinned) "Unpin" else "Pin to Top") },
                        onClick = {
                            menuExpanded = false
                            onTogglePin()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Duplicate") },
                        onClick = {
                            menuExpanded = false
                            onDuplicate()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Export as ZIP") },
                        onClick = {
                            menuExpanded = false
                            onExportZip()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun StorageInfoCard(summary: StorageSummary) {
    val totalSpaceRatio = remember(summary) {
        if (summary.deviceFreeBytes <= 0L) 0.01f
        else (summary.ideUsedBytes.toFloat() / (summary.ideUsedBytes + summary.deviceFreeBytes).toFloat())
            .coerceIn(0.01f, 1f)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.Storage, contentDescription = "Storage", tint = MaterialTheme.colorScheme.secondary)
                Text("Offline Workspace Storage", style = MaterialTheme.typography.titleSmall)
            }
            LinearProgressIndicator(
                progress = { totalSpaceRatio },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "${summary.totalProjects} projects • ${summary.totalFiles} files (${formatBytes(summary.ideUsedBytes)})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "${formatBytes(summary.deviceFreeBytes)} free",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

private fun formatTimestamp(ms: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(ms))

fun formatBytes(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format("%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format("%.1f MB", mb)
    return String.format("%.2f GB", mb / 1024.0)
}
