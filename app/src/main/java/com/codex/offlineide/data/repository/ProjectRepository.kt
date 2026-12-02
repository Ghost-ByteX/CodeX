package com.codex.offlineide.data.repository

import android.content.Context
import android.net.Uri
import android.os.StatFs
import android.provider.OpenableColumns
import com.codex.offlineide.data.local.db.ProjectDao
import com.codex.offlineide.data.local.db.ProjectEntity
import com.codex.offlineide.data.local.db.RecentFileEntity
import com.codex.offlineide.data.model.BackupManifest
import com.codex.offlineide.data.model.BackupProjectMeta
import com.codex.offlineide.data.model.FileNode
import com.codex.offlineide.data.model.ProjectLanguage
import com.codex.offlineide.data.model.ProjectSearchResult
import com.codex.offlineide.data.model.ProjectTemplate
import com.codex.offlineide.data.model.StorageSummary
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

class ProjectRepository(
    private val context: Context,
    private val projectDao: ProjectDao,
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    val projectsRootDir: File by lazy {
        File(context.filesDir, "projects").apply { mkdirs() }
    }

    fun observeAllProjects(): Flow<List<ProjectEntity>> = projectDao.observeAllProjects()

    fun observeRecentProjects(limit: Int = 8): Flow<List<ProjectEntity>> =
        projectDao.observeRecentProjects(limit)

    fun observeRecentFiles(projectId: String): Flow<List<RecentFileEntity>> =
        projectDao.observeRecentFiles(projectId)

    fun observeGlobalRecentFiles(limit: Int = 25): Flow<List<RecentFileEntity>> =
        projectDao.observeGlobalRecentFiles(limit)

    suspend fun getProjectById(id: String): ProjectEntity? = projectDao.getProjectById(id)

    suspend fun createProject(
        name: String,
        language: ProjectLanguage,
        template: ProjectTemplate,
    ): ProjectEntity = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        val safeName = name.trim().ifEmpty { "${language.displayName} Project" }
        val projectDir = File(projectsRootDir, id).apply { mkdirs() }

        template.files.forEach { (relPath, content) ->
            val target = resolveSafeFile(projectDir, relPath)
            target.parentFile?.mkdirs()
            target.writeText(content, Charsets.UTF_8)
        }

        val entity = ProjectEntity(
            id = id,
            name = safeName,
            language = language.name,
            rootPath = projectDir.absolutePath,
            entryFile = template.entryFile,
            templateId = template.id,
            createdAt = now,
            updatedAt = now,
            lastOpenedAt = now,
            isPinned = false,
        )
        projectDao.upsertProject(entity)
        entity
    }

    suspend fun touchProjectOpened(projectId: String) {
        val existing = projectDao.getProjectById(projectId) ?: return
        projectDao.updateProject(existing.copy(lastOpenedAt = System.currentTimeMillis()))
    }

    suspend fun updateProjectSettings(
        projectId: String,
        newName: String,
        newEntryFile: String,
        isPinned: Boolean,
    ): ProjectEntity? {
        val existing = projectDao.getProjectById(projectId) ?: return null
        val updated = existing.copy(
            name = newName.trim().ifEmpty { existing.name },
            entryFile = newEntryFile.trim().ifEmpty { existing.entryFile },
            isPinned = isPinned,
            updatedAt = System.currentTimeMillis(),
        )
        projectDao.updateProject(updated)
        return updated
    }

    suspend fun togglePinProject(projectId: String) {
        val existing = projectDao.getProjectById(projectId) ?: return
        projectDao.updateProject(existing.copy(isPinned = !existing.isPinned))
    }

    suspend fun deleteProject(projectId: String) = withContext(Dispatchers.IO) {
        val existing = projectDao.getProjectById(projectId)
        if (existing != null) {
            File(existing.rootPath).deleteRecursively()
        } else {
            File(projectsRootDir, projectId).deleteRecursively()
        }
        projectDao.deleteProjectById(projectId)
    }

    suspend fun duplicateProject(projectId: String): ProjectEntity? = withContext(Dispatchers.IO) {
        val existing = projectDao.getProjectById(projectId) ?: return@withContext null
        val srcDir = File(existing.rootPath)
        val newId = UUID.randomUUID().toString()
        val dstDir = File(projectsRootDir, newId).apply { mkdirs() }
        if (srcDir.exists()) {
            srcDir.copyRecursively(dstDir, overwrite = true)
        }
        val now = System.currentTimeMillis()
        val copyEntity = existing.copy(
            id = newId,
            name = "${existing.name} (Copy)",
            rootPath = dstDir.absolutePath,
            createdAt = now,
            updatedAt = now,
            lastOpenedAt = now,
            isPinned = false,
        )
        projectDao.upsertProject(copyEntity)
        copyEntity
    }

    // ==================== SAFE SANDBOXED FILE OPERATIONS ====================

    private fun normalizeRelativePath(relativePath: String): String =
        relativePath
            .replace('\\', '/')
            .split('/')
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != "." }
            .joinToString("/")

    fun resolveSafeFile(projectDir: File, relativePath: String): File {
        val cleaned = normalizeRelativePath(relativePath)
        val rootCanonical = projectDir.canonicalFile.apply { mkdirs() }
        val target = if (cleaned.isEmpty()) rootCanonical else File(rootCanonical, cleaned).canonicalFile
        val rootPathWithSep = rootCanonical.path.trimEnd(File.separatorChar) + File.separatorChar
        require(target == rootCanonical || target.path.startsWith(rootPathWithSep)) {
            "Access outside project workspace is blocked for security."
        }
        return target
    }

    suspend fun listProjectTree(projectDir: File): List<FileNode> = withContext(Dispatchers.IO) {
        val rootCanonical = projectDir.canonicalFile
        if (!rootCanonical.exists() || !rootCanonical.isDirectory) return@withContext emptyList()
        buildTree(rootCanonical, rootCanonical, depth = 0)
    }

    private fun buildTree(root: File, dir: File, depth: Int): List<FileNode> {
        val children = dir.listFiles()
            ?.filter { it.name != ".codex_build" && it.name != "__pycache__" }
            ?.sortedWith(compareBy<File> { !it.isDirectory }.thenBy { it.name.lowercase() })
            ?: return emptyList()

        return children.mapNotNull { file ->
            val canonicalFile = file.canonicalFile
            val rel = runCatching { canonicalFile.relativeTo(root).path.replace('\\', '/') }.getOrNull()
                ?: return@mapNotNull null
            FileNode(
                name = canonicalFile.name,
                relativePath = rel,
                absolutePath = canonicalFile.absolutePath,
                isDirectory = canonicalFile.isDirectory,
                sizeBytes = if (canonicalFile.isDirectory) 0L else canonicalFile.length(),
                lastModified = canonicalFile.lastModified(),
                depth = depth,
                children = if (canonicalFile.isDirectory) buildTree(root, canonicalFile, depth + 1) else emptyList(),
            )
        }
    }

    suspend fun listAllProjectFiles(projectDir: File): List<FileNode> = withContext(Dispatchers.IO) {
        val rootCanonical = projectDir.canonicalFile
        if (!rootCanonical.exists()) return@withContext emptyList()
        rootCanonical.walkTopDown()
            .filter { file ->
                file.isFile &&
                    !file.path.contains("${File.separator}.codex_build") &&
                    !file.path.contains("${File.separator}__pycache__")
            }
            .mapNotNull { file ->
                val canonicalFile = file.canonicalFile
                val rel = runCatching { canonicalFile.relativeTo(rootCanonical).path.replace('\\', '/') }
                    .getOrNull() ?: return@mapNotNull null
                FileNode(
                    name = canonicalFile.name,
                    relativePath = rel,
                    absolutePath = canonicalFile.absolutePath,
                    isDirectory = false,
                    sizeBytes = canonicalFile.length(),
                    lastModified = canonicalFile.lastModified(),
                )
            }
            .sortedBy { it.relativePath.lowercase() }
            .toList()
    }

    suspend fun readTextFile(projectDir: File, relativePath: String): String = withContext(Dispatchers.IO) {
        val target = resolveSafeFile(projectDir, relativePath)
        if (!target.exists() || !target.isFile) "" else target.readText(Charsets.UTF_8)
    }

    suspend fun writeTextFile(
        projectId: String,
        projectDir: File,
        relativePath: String,
        content: String,
    ) = withContext(Dispatchers.IO) {
        val target = resolveSafeFile(projectDir, relativePath)
        target.parentFile?.let { parent ->
            if (!parent.exists()) {
                check(parent.mkdirs() || parent.isDirectory) { "Unable to create parent folder '${parent.name}'." }
            }
        }
        target.writeText(content, Charsets.UTF_8)
        projectDao.getProjectById(projectId)?.let {
            projectDao.updateProject(it.copy(updatedAt = System.currentTimeMillis()))
        }
    }

    suspend fun createFile(
        projectDir: File,
        relativePath: String,
        initialContent: String = "",
    ): FileNode = withContext(Dispatchers.IO) {
        val rootCanonical = projectDir.canonicalFile.apply { mkdirs() }
        val cleaned = normalizeRelativePath(relativePath)
        require(cleaned.isNotEmpty()) { "File name cannot be empty." }
        val target = resolveSafeFile(rootCanonical, cleaned)
        require(target != rootCanonical) { "Invalid file path." }
        require(!target.exists()) { "A file or folder named '${target.name}' already exists." }
        val parent = target.parentFile
        if (parent != null && !parent.exists()) {
            check(parent.mkdirs() || parent.isDirectory) {
                "Could not create parent directory '${parent.name}'."
            }
        }
        target.writeText(initialContent, Charsets.UTF_8)
        val rel = target.relativeTo(rootCanonical).path.replace('\\', '/')
        FileNode(
            name = target.name,
            relativePath = rel,
            absolutePath = target.absolutePath,
            isDirectory = false,
            sizeBytes = target.length(),
            lastModified = target.lastModified(),
            depth = rel.count { it == '/' },
        )
    }

    suspend fun createFolder(projectDir: File, relativePath: String) = withContext(Dispatchers.IO) {
        val rootCanonical = projectDir.canonicalFile.apply { mkdirs() }
        val cleaned = normalizeRelativePath(relativePath)
        require(cleaned.isNotEmpty()) { "Folder name cannot be empty." }
        val target = resolveSafeFile(rootCanonical, cleaned)
        require(target != rootCanonical) { "Invalid folder path." }
        require(!target.exists()) { "Folder '${target.name}' already exists." }
        check(target.mkdirs() || target.isDirectory) { "Could not create folder '${target.name}'." }
    }

    suspend fun renameEntry(
        projectId: String,
        projectDir: File,
        oldRelativePath: String,
        newName: String,
    ): String = withContext(Dispatchers.IO) {
        val cleanNew = newName.trim()
        require(cleanNew.isNotEmpty() && !cleanNew.contains('/') && !cleanNew.contains('\\')) {
            "Invalid file or folder name."
        }
        val oldFile = resolveSafeFile(projectDir, oldRelativePath)
        require(oldFile.exists()) { "Target does not exist." }
        val parentRel = oldRelativePath.substringBeforeLast('/', "")
        val newRelativePath = if (parentRel.isEmpty()) cleanNew else "$parentRel/$cleanNew"
        val newFile = resolveSafeFile(projectDir, newRelativePath)
        require(!newFile.exists()) { "'$cleanNew' already exists." }
        check(oldFile.renameTo(newFile)) { "Could not rename entry." }
        projectDao.deleteRecentFile(projectId, oldRelativePath)
        newRelativePath
    }

    suspend fun deleteEntry(
        projectId: String,
        projectDir: File,
        relativePath: String,
    ) = withContext(Dispatchers.IO) {
        val target = resolveSafeFile(projectDir, relativePath)
        if (target.exists() && target != projectDir.canonicalFile) {
            target.deleteRecursively()
            projectDao.deleteRecentFile(projectId, relativePath)
        }
    }

    suspend fun duplicateEntry(
        projectDir: File,
        relativePath: String,
    ): String = withContext(Dispatchers.IO) {
        val rootCanonical = projectDir.canonicalFile
        val source = resolveSafeFile(rootCanonical, relativePath)
        require(source.exists()) { "Source file does not exist." }
        val parentDir = source.parentFile ?: rootCanonical
        val base = source.nameWithoutExtension
        val ext = source.extension
        var index = 1
        var candidate: File
        do {
            val suffix = if (index == 1) "_copy" else "_copy$index"
            val name = if (source.isDirectory || ext.isEmpty()) "${source.name}$suffix" else "$base$suffix.$ext"
            candidate = File(parentDir, name)
            index++
        } while (candidate.exists())

        if (source.isDirectory) {
            source.copyRecursively(candidate, overwrite = false)
        } else {
            source.copyTo(candidate, overwrite = false)
        }
        candidate.canonicalFile.relativeTo(rootCanonical).path.replace('\\', '/')
    }

    suspend fun copyOrMoveEntry(
        projectId: String,
        projectDir: File,
        sourceRelativePath: String,
        targetFolderRelativePath: String,
        move: Boolean,
    ): String = withContext(Dispatchers.IO) {
        val rootCanonical = projectDir.canonicalFile
        val source = resolveSafeFile(rootCanonical, sourceRelativePath)
        val destFolder = resolveSafeFile(rootCanonical, targetFolderRelativePath)
        require(source.exists()) { "Source does not exist." }
        destFolder.mkdirs()
        val cleanTargetFolder = normalizeRelativePath(targetFolderRelativePath)
        val dest = resolveSafeFile(
            rootCanonical,
            if (cleanTargetFolder.isBlank()) source.name else "$cleanTargetFolder/${source.name}",
        )
        require(!dest.exists()) { "Destination already contains '${source.name}'." }
        if (source.isDirectory) {
            source.copyRecursively(dest, overwrite = false)
            if (move) source.deleteRecursively()
        } else {
            source.copyTo(dest, overwrite = false)
            if (move) {
                source.delete()
                projectDao.deleteRecentFile(projectId, sourceRelativePath)
            }
        }
        dest.canonicalFile.relativeTo(rootCanonical).path.replace('\\', '/')
    }

    suspend fun searchInProject(
        projectDir: File,
        query: String,
    ): List<ProjectSearchResult> = withContext(Dispatchers.IO) {
        val rootCanonical = projectDir.canonicalFile
        val q = query.trim()
        if (q.isEmpty() || !rootCanonical.exists()) return@withContext emptyList()
        val results = mutableListOf<ProjectSearchResult>()
        val textExtensions = setOf("py", "pyw", "java", "html", "htm", "css", "js", "json", "md", "txt", "svg", "xml")
        rootCanonical.walkTopDown()
            .filter { it.isFile && it.extension.lowercase() in textExtensions && it.length() < 1_000_000L }
            .forEach { file ->
                val rel = file.canonicalFile.relativeTo(rootCanonical).path.replace('\\', '/')
                file.bufferedReader(Charsets.UTF_8).useLines { lines ->
                    lines.forEachIndexed { idx, line ->
                        if (line.contains(q, ignoreCase = true)) {
                            results.add(
                                ProjectSearchResult(
                                    relativePath = rel,
                                    fileName = file.name,
                                    lineNumber = idx + 1,
                                    previewLine = line.trim().take(120),
                                ),
                            )
                        }
                    }
                }
            }
        results.take(200)
    }

    suspend fun recordRecentFile(
        projectId: String,
        relativePath: String,
        cursorLine: Int,
        cursorColumn: Int,
    ) {
        projectDao.upsertRecentFile(
            RecentFileEntity(
                key = "$projectId::$relativePath",
                projectId = projectId,
                relativePath = relativePath,
                lastCursorLine = cursorLine,
                lastCursorColumn = cursorColumn,
                openedAt = System.currentTimeMillis(),
            ),
        )
    }

    // ==================== SAF IMPORT / EXPORT / ZIP / BACKUP ====================

    suspend fun importExternalFileIntoProject(
        projectDir: File,
        uri: Uri,
        targetFolderRel: String = "",
    ): FileNode = withContext(Dispatchers.IO) {
        val rootCanonical = projectDir.canonicalFile.apply { mkdirs() }
        val fileName = resolveDisplayName(uri) ?: "imported_file.txt"
        val cleanFolder = normalizeRelativePath(targetFolderRel)
        val relPath = if (cleanFolder.isBlank()) fileName else "$cleanFolder/$fileName"
        val dest = resolveSafeFile(rootCanonical, relPath)
        dest.parentFile?.mkdirs()
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(dest).use { output ->
                input.copyTo(output)
            }
        } ?: error("Unable to open selected file.")

        val rel = dest.canonicalFile.relativeTo(rootCanonical).path.replace('\\', '/')
        FileNode(
            name = dest.name,
            relativePath = rel,
            absolutePath = dest.absolutePath,
            isDirectory = false,
            sizeBytes = dest.length(),
            lastModified = dest.lastModified(),
            depth = rel.count { it == '/' },
        )
    }

    suspend fun importExternalFileAsNewProject(uri: Uri): ProjectEntity = withContext(Dispatchers.IO) {
        val fileName = resolveDisplayName(uri) ?: "main.py"
        val ext = fileName.substringAfterLast('.', "").lowercase()
        if (ext == "zip") {
            return@withContext importZipAsNewProject(uri, fileName.removeSuffix(".zip"))
        }

        val lang = ProjectLanguage.fromExtension(ext) ?: ProjectLanguage.PYTHON
        val projectName = fileName.substringBeforeLast('.', fileName)
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        val projectDir = File(projectsRootDir, id).apply { mkdirs() }
        val dest = resolveSafeFile(projectDir, fileName)
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(dest).use { output -> input.copyTo(output) }
        } ?: error("Unable to read selected file.")

        val entity = ProjectEntity(
            id = id,
            name = projectName,
            language = lang.name,
            rootPath = projectDir.absolutePath,
            entryFile = fileName,
            templateId = "imported",
            createdAt = now,
            updatedAt = now,
            lastOpenedAt = now,
        )
        projectDao.upsertProject(entity)
        entity
    }

    private suspend fun importZipAsNewProject(uri: Uri, fallbackName: String): ProjectEntity {
        val id = UUID.randomUUID().toString()
        val projectDir = File(projectsRootDir, id).apply { mkdirs() }
        context.contentResolver.openInputStream(uri)?.use { input ->
            ZipInputStream(BufferedInputStream(input)).use { zis ->
                var entry: ZipEntry? = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val safe = resolveSafeFile(projectDir, entry.name)
                        safe.parentFile?.mkdirs()
                        FileOutputStream(safe).use { out -> zis.copyTo(out) }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        } ?: error("Unable to read ZIP archive.")

        val allFiles = listAllProjectFiles(projectDir)
        val entryFile = allFiles.firstOrNull {
            it.name.equals("Main.java", true) ||
                it.name.equals("main.py", true) ||
                it.name.equals("index.html", true) ||
                it.name.equals("styles.css", true)
        }?.relativePath ?: allFiles.firstOrNull()?.relativePath ?: "main.py"

        val lang = ProjectLanguage.fromExtension(entryFile.substringAfterLast('.', ""))
            ?: ProjectLanguage.PYTHON
        val now = System.currentTimeMillis()
        val entity = ProjectEntity(
            id = id,
            name = fallbackName.ifBlank { "Imported Project" },
            language = lang.name,
            rootPath = projectDir.absolutePath,
            entryFile = entryFile,
            templateId = "imported_zip",
            createdAt = now,
            updatedAt = now,
            lastOpenedAt = now,
        )
        projectDao.upsertProject(entity)
        return entity
    }

    suspend fun exportSingleFileToUri(projectDir: File, relativePath: String, destUri: Uri) =
        withContext(Dispatchers.IO) {
            val source = resolveSafeFile(projectDir, relativePath)
            require(source.exists() && source.isFile) { "File not found." }
            context.contentResolver.openOutputStream(destUri)?.use { out ->
                FileInputStream(source).use { input -> input.copyTo(out) }
            } ?: error("Unable to write to destination.")
        }

    suspend fun exportProjectAsZip(projectDir: File, destUri: Uri) = withContext(Dispatchers.IO) {
        context.contentResolver.openOutputStream(destUri)?.use { outStream ->
            ZipOutputStream(BufferedOutputStream(outStream)).use { zos ->
                zipDirectory(projectDir, projectDir, zos)
            }
        } ?: error("Unable to create ZIP archive.")
    }

    suspend fun exportAllSourceZip(destUri: Uri): Int = withContext(Dispatchers.IO) {
        val projects = projectDao.getAllProjectsSnapshot()
        val usedFolderNames = mutableSetOf<String>()
        context.contentResolver.openOutputStream(destUri)?.use { outStream ->
            ZipOutputStream(BufferedOutputStream(outStream)).use { zos ->
                projects.forEach { proj ->
                    val dir = File(proj.rootPath)
                    if (dir.exists()) {
                        val sanitized = proj.name
                            .replace(Regex("[^A-Za-z0-9._-]"), "_")
                            .trim('_')
                            .ifEmpty { "project" }
                        var folderName = sanitized
                        var suffix = 2
                        while (!usedFolderNames.add(folderName)) {
                            folderName = "${sanitized}_$suffix"
                            suffix++
                        }
                        zipDirectory(dir, dir, zos, prefix = "$folderName/")
                    }
                }
            }
        } ?: error("Unable to create source ZIP archive.")
        projects.size
    }

    suspend fun exportFullBackup(destUri: Uri): Int = withContext(Dispatchers.IO) {
        val projects = projectDao.getAllProjectsSnapshot()
        val manifest = BackupManifest(
            exportedAt = System.currentTimeMillis(),
            projects = projects.map {
                BackupProjectMeta(
                    id = it.id,
                    name = it.name,
                    language = it.language,
                    entryFile = it.entryFile,
                    templateId = it.templateId,
                    createdAt = it.createdAt,
                    updatedAt = it.updatedAt,
                    isPinned = it.isPinned,
                )
            },
        )
        context.contentResolver.openOutputStream(destUri)?.use { outStream ->
            ZipOutputStream(BufferedOutputStream(outStream)).use { zos ->
                zos.putNextEntry(ZipEntry("codex_manifest.json"))
                zos.write(json.encodeToString(manifest).toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                projects.forEach { proj ->
                    val dir = File(proj.rootPath)
                    if (dir.exists()) {
                        zipDirectory(dir, dir, zos, prefix = "projects/${proj.id}/")
                    }
                }
            }
        } ?: error("Unable to write backup file.")
        projects.size
    }

    suspend fun restoreFullBackup(srcUri: Uri): Int = withContext(Dispatchers.IO) {
        val tempDir = File(context.cacheDir, "restore_${System.currentTimeMillis()}").apply { mkdirs() }
        try {
            context.contentResolver.openInputStream(srcUri)?.use { input ->
                ZipInputStream(BufferedInputStream(input)).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory) {
                            val outFile = resolveSafeFile(tempDir, entry.name)
                            outFile.parentFile?.mkdirs()
                            FileOutputStream(outFile).use { out -> zis.copyTo(out) }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            } ?: error("Unable to read backup archive.")

            val manifestFile = File(tempDir, "codex_manifest.json")
            require(manifestFile.exists()) { "Invalid CodeX backup archive (missing codex_manifest.json)." }
            val manifest = json.decodeFromString<BackupManifest>(manifestFile.readText(Charsets.UTF_8))

            var restored = 0
            manifest.projects.forEach { meta ->
                val extractedProj = File(tempDir, "projects/${meta.id}")
                val targetDir = File(projectsRootDir, meta.id).apply { mkdirs() }
                if (extractedProj.exists()) {
                    extractedProj.copyRecursively(targetDir, overwrite = true)
                }
                projectDao.upsertProject(
                    ProjectEntity(
                        id = meta.id,
                        name = meta.name,
                        language = meta.language,
                        rootPath = targetDir.absolutePath,
                        entryFile = meta.entryFile,
                        templateId = meta.templateId,
                        createdAt = meta.createdAt,
                        updatedAt = meta.updatedAt,
                        lastOpenedAt = System.currentTimeMillis(),
                        isPinned = meta.isPinned,
                    ),
                )
                restored++
            }
            restored
        } finally {
            tempDir.deleteRecursively()
        }
    }

    suspend fun computeStorageSummary(): StorageSummary = withContext(Dispatchers.IO) {
        val projects = projectDao.getAllProjectsSnapshot()
        var totalFiles = 0
        var usedBytes = 0L
        projectsRootDir.walkTopDown()
            .filter { it.isFile }
            .forEach {
                totalFiles++
                usedBytes += it.length()
            }
        val statFs = StatFs(context.filesDir.absolutePath)
        StorageSummary(
            totalProjects = projects.size,
            totalFiles = totalFiles,
            ideUsedBytes = usedBytes,
            deviceFreeBytes = statFs.availableBytes,
        )
    }

    private fun zipDirectory(
        rootDir: File,
        currentDir: File,
        zos: ZipOutputStream,
        prefix: String = "",
    ) {
        currentDir.listFiles()
            ?.filter { it.name != ".codex_build" && it.name != "__pycache__" }
            ?.forEach { file ->
                val rel = file.relativeTo(rootDir).path.replace('\\', '/')
                if (file.isDirectory) {
                    zipDirectory(rootDir, file, zos, prefix)
                } else {
                    zos.putNextEntry(ZipEntry("$prefix$rel"))
                    FileInputStream(file).use { input -> input.copyTo(zos) }
                    zos.closeEntry()
                }
            }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return cursor.getString(idx)
                }
            }
        return uri.lastPathSegment?.substringAfterLast('/')
    }
}
