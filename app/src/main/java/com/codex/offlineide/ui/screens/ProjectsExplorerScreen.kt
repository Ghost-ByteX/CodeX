package com.codex.offlineide.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.codex.offlineide.data.local.db.ProjectEntity
import com.codex.offlineide.data.model.ProjectLanguage
import com.codex.offlineide.ui.viewmodel.HomeUiState

@Composable
fun ProjectsExplorerScreen(
    state: HomeUiState,
    onSearchChange: (String) -> Unit,
    onSelectLanguage: (ProjectLanguage?) -> Unit,
    onNewProjectClick: () -> Unit,
    onImportProjectClick: () -> Unit,
    onOpenProject: (ProjectEntity) -> Unit,
    onTogglePin: (String) -> Unit,
    onDuplicateProject: (String) -> Unit,
    onExportProjectZip: (ProjectEntity) -> Unit,
    onExportAllSourceZip: () -> Unit = {},
    onDeleteProject: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = onNewProjectClick,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("projects_fab_new"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Create project")
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "All Projects & Files",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "${state.projects.size} project(s) stored locally",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onExportAllSourceZip,
                            modifier = Modifier.testTag("projects_export_all_zip_button"),
                        ) {
                            Icon(
                                Icons.Rounded.FolderZip,
                                contentDescription = "Export full source code as ZIP",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        IconButton(
                            onClick = onImportProjectClick,
                            modifier = Modifier.testTag("projects_import_saf_button"),
                        ) {
                            Icon(Icons.Rounded.FileOpen, contentDescription = "Import file or ZIP")
                        }
                    }
                }

                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = onSearchChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("projects_search_input"),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Search") },
                    placeholder = { Text("Filter by project name or entry file...") },
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = state.selectedLanguageFilter == null,
                            onClick = { onSelectLanguage(null) },
                            label = { Text("All") },
                        )
                    }
                    items(ProjectLanguage.entries) { lang ->
                        FilterChip(
                            selected = state.selectedLanguageFilter == lang,
                            onClick = {
                                onSelectLanguage(if (state.selectedLanguageFilter == lang) null else lang)
                            },
                            label = { Text(lang.displayName) },
                        )
                    }
                }

                if (state.projects.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .background(MaterialTheme.colorScheme.background),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "No projects match this filter. Tap + to create one.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        contentPadding = PaddingValues(bottom = 80.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(state.projects, key = { it.id }) { project ->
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
                }
            }
        }
    }
}
