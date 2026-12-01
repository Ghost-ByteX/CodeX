package com.codex.offlineide.data.model

import kotlinx.serialization.Serializable

enum class ProjectLanguage(
    val displayName: String,
    val shortBadge: String,
    val defaultExtension: String,
    val runtimeLabel: String,
) {
    PYTHON(
        displayName = "Python",
        shortBadge = "PY",
        defaultExtension = "py",
        runtimeLabel = "Python 3.11 (Chaquopy)",
    ),
    JAVA(
        displayName = "Java",
        shortBadge = "JAVA",
        defaultExtension = "java",
        runtimeLabel = "Java 8 (Janino + Dalvik DEX)",
    ),
    HTML(
        displayName = "HTML",
        shortBadge = "HTML",
        defaultExtension = "html",
        runtimeLabel = "Offline WebView Engine",
    ),
    CSS(
        displayName = "CSS",
        shortBadge = "CSS",
        defaultExtension = "css",
        runtimeLabel = "CSS3 + WebView Preview",
    );

    companion object {
        fun fromExtension(ext: String): ProjectLanguage? =
            when (ext.lowercase()) {
                "py", "pyw" -> PYTHON
                "java" -> JAVA
                "html", "htm" -> HTML
                "css" -> CSS
                else -> null
            }
    }
}

enum class CodeLanguageScope(
    val scopeName: String?,
    val label: String,
    val extensions: Set<String>,
) {
    PYTHON("source.python", "Python 3", setOf("py", "pyw")),
    JAVA("source.java", "Java", setOf("java")),
    HTML("text.html.basic", "HTML5", setOf("html", "htm", "svg")),
    CSS("source.css", "CSS3", setOf("css")),
    JAVASCRIPT("source.js", "JavaScript", setOf("js", "mjs")),
    JSON("source.json", "JSON", setOf("json")),
    MARKDOWN("text.html.markdown", "Markdown", setOf("md")),
    PLAIN(null, "Plain Text", setOf("txt", "log", "csv", "xml", "properties"));

    companion object {
        fun detect(fileName: String): CodeLanguageScope {
            val ext = fileName.substringAfterLast('.', "").lowercase()
            return entries.firstOrNull { ext in it.extensions } ?: PLAIN
        }
    }
}

data class ProjectTemplate(
    val id: String,
    val language: ProjectLanguage,
    val title: String,
    val subtitle: String,
    val entryFile: String,
    val files: Map<String, String>,
)

data class FileNode(
    val name: String,
    val relativePath: String,
    val absolutePath: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModified: Long,
    val depth: Int = 0,
    val children: List<FileNode> = emptyList(),
)

data class ProjectSearchResult(
    val relativePath: String,
    val fileName: String,
    val lineNumber: Int,
    val previewLine: String,
)

data class EditorTab(
    val relativePath: String,
    val fileName: String,
    val content: String,
    val savedContent: String,
    val cursorLine: Int = 0,
    val cursorColumn: Int = 0,
) {
    val isDirty: Boolean get() = content != savedContent
}

enum class ConsoleLineType {
    STDOUT,
    STDERR,
    SYSTEM,
    INPUT,
    SUCCESS,
}

data class ConsoleLine(
    val id: Long,
    val text: String,
    val type: ConsoleLineType,
    val timestampMs: Long = System.currentTimeMillis(),
)

enum class CompilationStatus(val label: String) {
    IDLE("Ready"),
    COMPILING("Compiling"),
    RUNNING("Running"),
    WAITING_INPUT("Input Required"),
    SUCCESS("Completed"),
    ERROR("Failed"),
    STOPPED("Stopped"),
}

data class DiagnosticMarker(
    val relativePath: String,
    val line: Int, // 1-indexed
    val column: Int,
    val message: String,
    val isError: Boolean = true,
)

data class ExecutionSummary(
    val status: CompilationStatus = CompilationStatus.IDLE,
    val executionTimeMs: Long? = null,
    val exitCode: Int? = null,
)

data class StorageSummary(
    val totalProjects: Int = 0,
    val totalFiles: Int = 0,
    val ideUsedBytes: Long = 0L,
    val deviceFreeBytes: Long = 0L,
)

@Serializable
data class BackupManifest(
    val version: Int = 1,
    val exportedAt: Long,
    val projects: List<BackupProjectMeta>,
)

@Serializable
data class BackupProjectMeta(
    val id: String,
    val name: String,
    val language: String,
    val entryFile: String,
    val templateId: String,
    val createdAt: Long,
    val updatedAt: Long,
    val isPinned: Boolean,
)
