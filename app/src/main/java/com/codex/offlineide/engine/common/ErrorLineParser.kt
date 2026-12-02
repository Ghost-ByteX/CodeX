package com.codex.offlineide.engine.common

import com.codex.offlineide.data.model.DiagnosticMarker

data class ParsedErrorInfo(
    val relativePath: String,
    val line: Int,
    val column: Int,
    val message: String,
) {
    fun toDisplayLine(): String =
        if (line > 0) "Error on Line $line: $message" else message
}

object ErrorLineParser {

    private val javaCompilerRegex = Regex(
        """^([^\s:][^:]*\.(?:java|py|pyw|js|mjs|html|htm|css|json)):(\d+)(?::(\d+))?:\s*(?:Error|Warning|error|warning)?\s*:?\s*(.+)$""",
    )
    private val javaStackFrameRegex = Regex(
        """^\s*at\s+[\w.$<>]+\(([^():]+\.java):(\d+)\)\s*$""",
    )
    private val pythonTraceFrameRegex = Regex(
        """^\s*File\s+"([^"]+)",\s+line\s+(\d+)(?:,.*)?$""",
    )
    private val janinoLineRegex = Regex(
        """\bLine\s+(\d+)(?:,\s*Column\s+(\d+))?\s*[:\-]?\s*(.*)$""",
    )
    private val genericLineWordRegex = Regex(
        """\bline\s+(\d+)\b(?:\s*[:\-]\s*(.*))?$""",
        RegexOption.IGNORE_CASE,
    )
    private val formattedBannerRegex = Regex(
        """^Error on Line (\d+):\s*(.+)$""",
    )

    private val ansiStripRegex = Regex(
        """\u001B\[[0-9;?]*[@A-Za-z~]|\u009B[0-9;?]*[@A-Za-z~]|\u001B\][^\u0007\u001B]*(?:\u0007|\u001B\\)|\u001B""",
    )

    fun parseError(errorText: String?, fallbackFile: String = ""): ParsedErrorInfo? {
        val raw = errorText?.let { ansiStripRegex.replace(it, "") }?.trim().orEmpty()
        if (raw.isEmpty()) return null

        val lines = raw.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
        if (lines.isEmpty()) return null

        // Already formatted banner line ("Error on Line X: message")
        lines.forEach { lineText ->
            formattedBannerRegex.find(lineText.trim())?.let { match ->
                val lineNum = match.groupValues[1].toIntOrNull() ?: 0
                val msg = match.groupValues[2].trim().ifEmpty { "Execution error" }
                if (lineNum > 0) {
                    return ParsedErrorInfo(fallbackFile, lineNum, 1, msg)
                }
            }
        }

        // Java / compiler file:line:col: message
        lines.forEach { lineText ->
            javaCompilerRegex.find(lineText.trim())?.let { match ->
                val file = match.groupValues[1].trim().ifEmpty { fallbackFile }
                val lineNum = match.groupValues[2].toIntOrNull() ?: 0
                val colNum = match.groupValues[3].toIntOrNull() ?: 1
                val msg = match.groupValues[4].trim().ifEmpty { lineText.trim() }
                if (lineNum > 0) {
                    return ParsedErrorInfo(file, lineNum, colNum, msg)
                }
            }
        }

        // Python traceback ("File "...", line N" + exception trailer)
        var lastPyFile: String? = null
        var lastPyLine = -1
        lines.forEach { lineText ->
            pythonTraceFrameRegex.find(lineText)?.let { match ->
                val file = match.groupValues[1]
                val lineNum = match.groupValues[2].toIntOrNull() ?: -1
                if (lineNum > 0 && !file.contains("codex_runner.py")) {
                    lastPyFile = file.substringAfterLast('/')
                    lastPyLine = lineNum
                }
            }
        }
        if (lastPyLine > 0) {
            val trailer = lines.lastOrNull { line ->
                !line.trimStart().startsWith("Traceback") &&
                    !line.trimStart().startsWith("File ") &&
                    !line.trim().all { it == '^' || it == '~' }
            }?.trim().orEmpty().ifEmpty { "Python error" }
            val resolvedFile = lastPyFile?.takeIf { it.isNotBlank() } ?: fallbackFile
            return ParsedErrorInfo(resolvedFile, lastPyLine, 1, trailer)
        }

        // Java runtime stacktrace ("at Class.method(File.java:Line)")
        val headerMessage = lines.firstOrNull { line ->
            val trimmed = line.trimStart()
            !trimmed.startsWith("at ") && !trimmed.startsWith("...") && !trimmed.startsWith("Caused by:")
        }?.trim()
            ?: lines.firstOrNull { it.trimStart().startsWith("Caused by:") }?.removePrefix("Caused by:")?.trim()

        val fallbackName = fallbackFile.substringAfterLast('/')
        var bestJavaMatch: Pair<String, Int>? = null
        var firstJavaMatch: Pair<String, Int>? = null
        lines.forEach { lineText ->
            javaStackFrameRegex.find(lineText)?.let { match ->
                val file = match.groupValues[1]
                val lineNum = match.groupValues[2].toIntOrNull() ?: -1
                if (lineNum > 0) {
                    if (firstJavaMatch == null) {
                        firstJavaMatch = file to lineNum
                    }
                    if (bestJavaMatch == null &&
                        (file == fallbackName || !lineText.contains("com.codex.offlineide"))
                    ) {
                        bestJavaMatch = file to lineNum
                    }
                }
            }
        }
        val chosenJava = bestJavaMatch ?: firstJavaMatch
        if (chosenJava != null) {
            return ParsedErrorInfo(
                relativePath = if (chosenJava.first == fallbackName && fallbackFile.isNotBlank()) {
                    fallbackFile
                } else {
                    chosenJava.first
                },
                line = chosenJava.second,
                column = 1,
                message = headerMessage?.ifBlank { null } ?: "Runtime exception",
            )
        }

        // Janino or generic "Line X" mentions
        lines.forEach { lineText ->
            janinoLineRegex.find(lineText)?.let { match ->
                val lineNum = match.groupValues[1].toIntOrNull() ?: 0
                val colNum = match.groupValues[2].toIntOrNull() ?: 1
                val tail = match.groupValues[3].trim().ifEmpty { lineText.trim() }
                if (lineNum > 0) {
                    return ParsedErrorInfo(fallbackFile, lineNum, colNum, tail)
                }
            }
            genericLineWordRegex.find(lineText)?.let { match ->
                val lineNum = match.groupValues[1].toIntOrNull() ?: 0
                val tail = match.groupValues[2].trim().ifEmpty { lineText.trim() }
                if (lineNum > 0) {
                    return ParsedErrorInfo(fallbackFile, lineNum, 1, tail)
                }
            }
        }

        // No line number found -> return full error message safely
        return ParsedErrorInfo(
            relativePath = fallbackFile,
            line = 0,
            column = 1,
            message = lines.joinToString("\n"),
        )
    }

    fun extractDiagnostics(errorText: String?, fallbackFile: String = ""): List<DiagnosticMarker> {
        val parsed = parseError(errorText, fallbackFile) ?: return emptyList()
        if (parsed.line <= 0) return emptyList()
        return listOf(
            DiagnosticMarker(
                relativePath = parsed.relativePath.ifBlank { fallbackFile },
                line = parsed.line,
                column = parsed.column.coerceAtLeast(1),
                message = parsed.message,
                isError = true,
            ),
        )
    }

    fun formatThrowableBanner(throwable: Throwable, fallbackFile: String = ""): ParsedErrorInfo {
        val preferredName = fallbackFile.substringAfterLast('/')
        val traceFrame = throwable.stackTrace.firstOrNull { frame ->
            val file = frame.fileName
            frame.lineNumber > 0 &&
                !file.isNullOrBlank() &&
                (file == preferredName || (file.endsWith(".java") && !frame.className.startsWith("com.codex.offlineide")))
        } ?: throwable.stackTrace.firstOrNull { it.lineNumber > 0 && !it.fileName.isNullOrBlank() }

        val typeName = throwable::class.java.simpleName.ifBlank { "Exception" }
        val detail = throwable.message?.trim()
        val fullMsg = if (!detail.isNullOrEmpty()) "$typeName: $detail" else typeName

        if (traceFrame != null) {
            val file = traceFrame.fileName.orEmpty()
            val rel = if (file == preferredName && fallbackFile.isNotBlank()) fallbackFile else file
            return ParsedErrorInfo(
                relativePath = rel,
                line = traceFrame.lineNumber,
                column = 1,
                message = fullMsg,
            )
        }

        return parseError(throwable.stackTraceToString(), fallbackFile)
            ?: ParsedErrorInfo(fallbackFile, 0, 1, fullMsg)
    }
}
