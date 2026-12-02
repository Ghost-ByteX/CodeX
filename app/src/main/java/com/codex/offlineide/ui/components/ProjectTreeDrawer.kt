package com.codex.offlineide.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.codex.offlineide.data.model.FileNode
import com.codex.offlineide.ui.theme.CodeXColors

@Composable
fun ProjectTreeDrawer(
    projectName: String,
    tree: List<FileNode>,
    activeFilePath: String?,
    onOpenFile: (String) -> Unit,
    onCreateFile: (String) -> Unit,
    onCreateFolder: (String) -> Unit,
    onRenameEntry: (String, String) -> Unit,
    onDuplicateEntry: (String) -> Unit,
    onCopyOrMoveEntry: (sourceRel: String, targetFolderRel: String, move: Boolean) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onImportFile: (targetFolderRel: String) -> Unit,
    onExportFile: (String) -> Unit,
    onExportProjectZip: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val expandedFolders = remember { mutableStateMapOf<String, Boolean>() }
    var newFileParent by remember { mutableStateOf<String?>(null) }
    var newFolderParent by remember { mutableStateOf<String?>(null) }
    var renameTarget by remember { mutableStateOf<FileNode?>(null) }
    var deleteTarget by remember { mutableStateOf<FileNode?>(null) }
    var transferTarget by remember { mutableStateOf<Pair<FileNode, Boolean>?>(null) } // node to isMove

    fun flattenVisible(nodes: List<FileNode>): List<FileNode> {
        val out = mutableListOf<FileNode>()
        val seen = HashSet<String>()
        fun walk(list: List<FileNode>) {
            list.forEach { node ->
                if (seen.add(node.relativePath)) {
                    out.add(node)
                    if (node.isDirectory && (expandedFolders[node.relativePath] ?: true)) {
                        walk(node.children)
                    }
                }
            }
        }
        walk(nodes)
        return out
    }

    val visibleNodes = flattenVisible(tree)

    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surface)
            .padding(top = 12.dp, bottom = 12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "EXPLORER",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = projectName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row {
                IconButton(
                    onClick = { newFileParent = "" },
                    modifier = Modifier.size(40.dp).testTag("tree_new_file_button"),
                ) {
                    Icon(Icons.Rounded.NoteAdd, contentDescription = "New file", modifier = Modifier.size(20.dp))
                }
                IconButton(
                    onClick = { newFolderParent = "" },
                    modifier = Modifier.size(40.dp).testTag("tree_new_folder_button"),
                ) {
                    Icon(Icons.Rounded.CreateNewFolder, contentDescription = "New folder", modifier = Modifier.size(20.dp))
                }
                IconButton(
                    onClick = { onImportFile("") },
                    modifier = Modifier.size(40.dp).testTag("tree_import_file_button"),
                ) {
                    Icon(Icons.Rounded.FileUpload, contentDescription = "Import file", modifier = Modifier.size(20.dp))
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
        Spacer(Modifier.height(6.dp))

        LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f)) {
            items(visibleNodes, key = { it.relativePath }) { node ->
                val isSelected = node.relativePath == activeFilePath
                var menuOpen by remember(node.relativePath) { mutableStateOf(false) }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 1.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                            else androidx.compose.ui.graphics.Color.Transparent,
                        )
                        .clickable {
                            if (node.isDirectory) {
                                val current = expandedFolders[node.relativePath] ?: true
                                expandedFolders[node.relativePath] = !current
                            } else {
                                onOpenFile(node.relativePath)
                            }
                        }
                        .padding(
                            start = (10 + node.depth * 14).dp,
                            end = 4.dp,
                            top = 8.dp,
                            bottom = 8.dp,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (node.isDirectory) {
                        val isOpen = expandedFolders[node.relativePath] ?: true
                        Icon(
                            imageVector = if (isOpen) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Rounded.Folder,
                            contentDescription = "Folder",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    } else {
                        Spacer(Modifier.width(20.dp))
                        Icon(
                            imageVector = if (node.name.endsWith(".md") || node.name.endsWith(".txt")) {
                                Icons.Rounded.Description
                            } else {
                                Icons.Rounded.Code
                            },
                            contentDescription = "File",
                            modifier = Modifier.size(17.dp),
                            tint = fileAccentColor(node.name),
                        )
                    }

                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = node.name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )

                    Box {
                        IconButton(
                            onClick = { menuOpen = true },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "File actions",
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        DropdownMenu(
                            expanded = menuOpen,
                            onDismissRequest = { menuOpen = false },
                        ) {
                            if (node.isDirectory) {
                                DropdownMenuItem(
                                    text = { Text("New File Here") },
                                    onClick = {
                                        menuOpen = false
                                        newFileParent = node.relativePath
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("New Subfolder") },
                                    onClick = {
                                        menuOpen = false
                                        newFolderParent = node.relativePath
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Import File Here") },
                                    onClick = {
                                        menuOpen = false
                                        onImportFile(node.relativePath)
                                    },
                                )
                            } else {
                                DropdownMenuItem(
                                    text = { Text("Export File") },
                                    onClick = {
                                        menuOpen = false
                                        onExportFile(node.relativePath)
                                    },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Rename") },
                                onClick = {
                                    menuOpen = false
                                    renameTarget = node
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Duplicate") },
                                onClick = {
                                    menuOpen = false
                                    onDuplicateEntry(node.relativePath)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Copy To...") },
                                onClick = {
                                    menuOpen = false
                                    transferTarget = node to false
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Move To...") },
                                onClick = {
                                    menuOpen = false
                                    transferTarget = node to true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                                onClick = {
                                    menuOpen = false
                                    deleteTarget = node
                                },
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
        OutlinedButton(
            onClick = onExportProjectZip,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .testTag("tree_export_zip_button"),
        ) {
            Icon(Icons.Rounded.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Export Source Code as ZIP")
        }
    }

    // Dialogs for file/folder actions
    newFileParent?.let { parent ->
        SingleNameDialog(
            title = "Create New File",
            label = "File name (e.g. Helper.java, utils.py, about.html)",
            initialValue = "",
            onDismiss = { newFileParent = null },
            onConfirm = { name ->
                val cleanName = name.replace('\\', '/').trim().trimStart('/')
                if (cleanName.isNotEmpty()) {
                    val cleanParent = parent.trimEnd('/')
                    val rel = if (cleanParent.isBlank()) cleanName else "$cleanParent/$cleanName"
                    onCreateFile(rel)
                }
                newFileParent = null
            },
        )
    }

    newFolderParent?.let { parent ->
        SingleNameDialog(
            title = "Create New Folder",
            label = "Folder name",
            initialValue = "",
            onDismiss = { newFolderParent = null },
            onConfirm = { name ->
                val cleanName = name.replace('\\', '/').trim().trim('/')
                if (cleanName.isNotEmpty()) {
                    val cleanParent = parent.trimEnd('/')
                    val rel = if (cleanParent.isBlank()) cleanName else "$cleanParent/$cleanName"
                    onCreateFolder(rel)
                }
                newFolderParent = null
            },
        )
    }

    renameTarget?.let { node ->
        SingleNameDialog(
            title = "Rename '${node.name}'",
            label = "New name",
            initialValue = node.name,
            onDismiss = { renameTarget = null },
            onConfirm = { newName ->
                onRenameEntry(node.relativePath, newName)
                renameTarget = null
            },
        )
    }

    transferTarget?.let { (node, isMove) ->
        SingleNameDialog(
            title = if (isMove) "Move '${node.name}'" else "Copy '${node.name}'",
            label = "Target folder path (leave empty for project root)",
            initialValue = "",
            allowEmpty = true,
            onDismiss = { transferTarget = null },
            onConfirm = { targetFolder ->
                onCopyOrMoveEntry(node.relativePath, targetFolder.trim(), isMove)
                transferTarget = null
            },
        )
    }

    deleteTarget?.let { node ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete ${node.name}?") },
            text = { Text("This permanently removes '${node.relativePath}' from this offline project.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteEntry(node.relativePath)
                        deleteTarget = null
                    },
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun SingleNameDialog(
    title: String,
    label: String,
    initialValue: String,
    allowEmpty: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var value by remember { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                label = { Text(label) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                enabled = allowEmpty || value.trim().isNotEmpty(),
                onClick = { onConfirm(value.trim()) },
            ) {
                Text("Confirm")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

internal fun fileAccentColor(name: String) = when (name.substringAfterLast('.', "").lowercase()) {
    "py", "pyw" -> CodeXColors.PythonYellow
    "java" -> CodeXColors.JavaOrange
    "html", "htm", "svg", "xml" -> CodeXColors.HtmlCoral
    "css" -> CodeXColors.CssCyan
    "js", "mjs" -> CodeXColors.WarningAmber
    "json" -> CodeXColors.SuccessGreen
    "md", "txt" -> CodeXColors.TextSecondary
    else -> CodeXColors.PrimaryPurple
}
