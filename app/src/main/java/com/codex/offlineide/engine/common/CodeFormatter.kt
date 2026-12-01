package com.codex.offlineide.engine.common

import com.codex.offlineide.data.model.CodeLanguageScope
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

object CodeFormatter {

    private val prettyJson = Json { prettyPrint = true }

    fun format(source: String, fileName: String, tabSize: Int = 4): String {
        val scope = CodeLanguageScope.detect(fileName)
        return when (scope) {
            CodeLanguageScope.JAVA,
            CodeLanguageScope.JAVASCRIPT,
            CodeLanguageScope.CSS -> formatBraceLanguage(source, tabSize)
            CodeLanguageScope.HTML -> formatHtml(source, tabSize)
            CodeLanguageScope.JSON -> formatJson(source)
            CodeLanguageScope.PYTHON -> formatPython(source, tabSize)
            else -> source.lines().joinToString("\n") { it.trimEnd() }
        }
    }

    private fun formatJson(source: String): String {
        return try {
            val parsed: JsonElement = prettyJson.parseToJsonElement(source)
            prettyJson.encodeToString(JsonElement.serializer(), parsed) + "\n"
        } catch (_: Exception) {
            source
        }
    }

    private fun formatPython(source: String, tabSize: Int): String {
        val spaces = " ".repeat(tabSize)
        return source.replace("\r\n", "\n")
            .lines()
            .joinToString("\n") { line ->
                line.replace("\t", spaces).trimEnd()
            }
            .trimEnd() + "\n"
    }

    private fun formatBraceLanguage(source: String, tabSize: Int): String {
        val indentUnit = " ".repeat(tabSize)
        val normalized = source.replace("\r\n", "\n")
        val expanded = if (normalized.lines().count { it.isNotBlank() } <= 1 && normalized.contains('{')) {
            normalized
                .replace(Regex("([A-Za-z0-9_)\\]])\\{"), "$1 {")
                .replace("{", "{\n")
                .replace("}", "\n}\n")
                .replace(Regex("\n+"), "\n")
        } else {
            normalized
        }
        val lines = expanded.lines()
        val out = StringBuilder()
        var indent = 0
        var inBlockComment = false

        for (rawLine in lines) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) {
                out.append('\n')
                continue
            }

            if (trimmed.startsWith("}") || trimmed.startsWith("]")) {
                indent = (indent - 1).coerceAtLeast(0)
            }

            out.append(indentUnit.repeat(indent)).append(trimmed).append('\n')

            if (trimmed.startsWith("/*")) {
                inBlockComment = !trimmed.contains("*/")
            } else if (inBlockComment) {
                if (trimmed.contains("*/")) inBlockComment = false
                continue
            }

            if (!trimmed.startsWith("//")) {
                val opens = countCharOutsideStrings(trimmed, '{')
                val closes = countCharOutsideStrings(trimmed, '}')
                val adjusted = if (trimmed.startsWith("}")) closes - 1 else closes
                indent = (indent + opens - adjusted).coerceAtLeast(0)
            }
        }
        return out.toString().trimEnd() + "\n"
    }

    private fun formatHtml(source: String, tabSize: Int): String {
        val indentUnit = " ".repeat(tabSize)
        val voidTags = setOf(
            "area", "base", "br", "col", "embed", "hr", "img", "input",
            "link", "meta", "param", "source", "track", "wbr", "!doctype",
        )
        val lines = source.replace("\r\n", "\n").lines()
        val out = StringBuilder()
        var indent = 0

        for (rawLine in lines) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) continue

            val isClosing = trimmed.startsWith("</")
            if (isClosing) indent = (indent - 1).coerceAtLeast(0)

            out.append(indentUnit.repeat(indent)).append(trimmed).append('\n')

            val tagMatch = Regex("^<([a-zA-Z!][a-zA-Z0-9-]*)").find(trimmed)
            val tagName = tagMatch?.groupValues?.getOrNull(1)?.lowercase()
            val selfClosing = trimmed.endsWith("/>") || (tagName != null && tagName in voidTags)
            val closesOnSameLine = tagName != null && trimmed.contains("</$tagName>")
            if (!isClosing && tagMatch != null && !selfClosing && !closesOnSameLine) {
                indent++
            }
        }
        return out.toString().trimEnd() + "\n"
    }

    private fun countCharOutsideStrings(line: String, target: Char): Int {
        var count = 0
        var inSingle = false
        var inDouble = false
        var escaped = false
        for (ch in line) {
            if (escaped) {
                escaped = false
                continue
            }
            if (ch == '\\') {
                escaped = true
                continue
            }
            if (ch == '\'' && !inDouble) inSingle = !inSingle
            else if (ch == '"' && !inSingle) inDouble = !inDouble
            else if (!inSingle && !inDouble && ch == target) count++
        }
        return count
    }
}
