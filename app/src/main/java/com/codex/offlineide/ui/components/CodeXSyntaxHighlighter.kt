package com.codex.offlineide.ui.components

import android.os.Bundle
import androidx.compose.ui.graphics.toArgb
import com.codex.offlineide.data.model.CodeLanguageScope
import com.codex.offlineide.data.model.EditorThemeOption
import com.codex.offlineide.ui.theme.CodeXColors
import io.github.rosemoe.sora.lang.Language
import io.github.rosemoe.sora.lang.analysis.AnalyzeManager
import io.github.rosemoe.sora.lang.analysis.SimpleAnalyzeManager
import io.github.rosemoe.sora.lang.completion.CompletionHelper
import io.github.rosemoe.sora.lang.completion.CompletionItemKind
import io.github.rosemoe.sora.lang.completion.CompletionPublisher
import io.github.rosemoe.sora.lang.completion.SimpleCompletionItem
import io.github.rosemoe.sora.lang.format.Formatter
import io.github.rosemoe.sora.lang.smartEnter.NewlineHandler
import io.github.rosemoe.sora.lang.styling.MappedSpans
import io.github.rosemoe.sora.lang.styling.Styles
import io.github.rosemoe.sora.lang.styling.TextStyle
import io.github.rosemoe.sora.text.CharPosition
import io.github.rosemoe.sora.text.Content
import io.github.rosemoe.sora.text.ContentReference
import io.github.rosemoe.sora.text.TextRange
import io.github.rosemoe.sora.widget.SymbolPairMatch
import io.github.rosemoe.sora.widget.schemes.EditorColorScheme

enum class SyntaxTokenType {
    NORMAL,
    KEYWORD,
    STRING,
    COMMENT,
    NUMBER,
    TYPE,
    FUNCTION,
    TAG,
    ATTRIBUTE,
    OPERATOR,
}

data class SyntaxTokenSpan(
    val line: Int,
    val startColumn: Int,
    val endColumn: Int,
    val type: SyntaxTokenType,
)

/**
 * Color scheme for Sora CodeEditor powered strictly by [CodeXColors] tokens.
 */
class CodeXEditorColorScheme(
    private val themeOption: EditorThemeOption,
) : EditorColorScheme(themeOption.isDark) {

    init {
        applyThemeColors()
    }

    override fun applyDefault() {
        super.applyDefault()
        // super.<init>() invokes applyDefault() before subclass fields are assigned
        @Suppress("SENSELESS_COMPARISON")
        if (themeOption != null) {
            applyThemeColors()
        }
    }

    private fun applyThemeColors() {
        if (themeOption.isDark) {
            val accentPrimary = when (themeOption) {
                EditorThemeOption.DARCULA_VIOLET -> CodeXColors.NeonViolet
                EditorThemeOption.MONOKAI_PRO -> CodeXColors.CssCyan
                else -> CodeXColors.PrimaryPurple
            }
            setColor(WHOLE_BACKGROUND, CodeXColors.EditorBg.toArgb())
            setColor(LINE_NUMBER_BACKGROUND, CodeXColors.ObsidianBg.toArgb())
            setColor(LINE_DIVIDER, CodeXColors.BorderSubtle.toArgb())
            setColor(LINE_NUMBER, CodeXColors.TextMuted.toArgb())
            setColor(LINE_NUMBER_CURRENT, accentPrimary.toArgb())
            setColor(CURRENT_LINE, CodeXColors.SurfaceElevated.toArgb())
            setColor(TEXT_NORMAL, CodeXColors.TextPrimary.toArgb())
            setColor(SELECTED_TEXT_BACKGROUND, CodeXColors.SurfaceHigher.toArgb())
            setColor(SELECTION_INSERT, accentPrimary.toArgb())
            setColor(SELECTION_HANDLE, accentPrimary.toArgb())
            setColor(MATCHED_TEXT_BACKGROUND, CodeXColors.SurfaceHigher.toArgb())
            setColor(MATCHED_TEXT_BORDER, accentPrimary.toArgb())
            setColor(HIGHLIGHTED_DELIMITERS_FOREGROUND, CodeXColors.AccentBlue.toArgb())
            setColor(HIGHLIGHTED_DELIMITERS_BACKGROUND, CodeXColors.SurfaceHigher.toArgb())

            setColor(KEYWORD, accentPrimary.toArgb())
            setColor(LITERAL, CodeXColors.SuccessGreen.toArgb())
            setColor(COMMENT, CodeXColors.TextMuted.toArgb())
            setColor(ANNOTATION, CodeXColors.WarningAmber.toArgb())
            setColor(FUNCTION_NAME, CodeXColors.AccentBlue.toArgb())
            setColor(IDENTIFIER_NAME, CodeXColors.TextPrimary.toArgb())
            setColor(IDENTIFIER_VAR, CodeXColors.JavaOrange.toArgb())
            setColor(HTML_TAG, CodeXColors.HtmlCoral.toArgb())
            setColor(ATTRIBUTE_NAME, CodeXColors.CssCyan.toArgb())
            setColor(ATTRIBUTE_VALUE, CodeXColors.SuccessGreen.toArgb())
            setColor(OPERATOR, CodeXColors.TextSecondary.toArgb())

            setColor(PROBLEM_ERROR, CodeXColors.ErrorRose.toArgb())
            setColor(PROBLEM_WARNING, CodeXColors.WarningAmber.toArgb())
            setColor(PROBLEM_TYPO, CodeXColors.AccentBlue.toArgb())
            setColor(COMPLETION_WND_BACKGROUND, CodeXColors.SurfaceElevated.toArgb())
            setColor(COMPLETION_WND_CORNER, CodeXColors.BorderSubtle.toArgb())
            setColor(COMPLETION_WND_TEXT_PRIMARY, CodeXColors.TextPrimary.toArgb())
            setColor(COMPLETION_WND_TEXT_SECONDARY, CodeXColors.TextSecondary.toArgb())
            setColor(COMPLETION_WND_TEXT_MATCHED, accentPrimary.toArgb())
            setColor(COMPLETION_WND_ITEM_CURRENT, CodeXColors.SurfaceHigher.toArgb())
            setColor(TEXT_ACTION_WINDOW_BACKGROUND, CodeXColors.SurfaceElevated.toArgb())
            setColor(TEXT_ACTION_WINDOW_ICON_COLOR, CodeXColors.TextPrimary.toArgb())
        } else {
            val accentPrimary = if (themeOption == EditorThemeOption.SOLARIZED_LIGHT) {
                CodeXColors.CssCyan
            } else {
                CodeXColors.NeonViolet
            }
            setColor(WHOLE_BACKGROUND, CodeXColors.LightSurface.toArgb())
            setColor(LINE_NUMBER_BACKGROUND, CodeXColors.LightBg.toArgb())
            setColor(LINE_DIVIDER, CodeXColors.LightBorder.toArgb())
            setColor(LINE_NUMBER, CodeXColors.LightTextSecondary.toArgb())
            setColor(LINE_NUMBER_CURRENT, accentPrimary.toArgb())
            setColor(CURRENT_LINE, CodeXColors.LightSurfaceVariant.toArgb())
            setColor(TEXT_NORMAL, CodeXColors.LightTextPrimary.toArgb())
            setColor(SELECTED_TEXT_BACKGROUND, CodeXColors.LightSurfaceVariant.toArgb())
            setColor(SELECTION_INSERT, accentPrimary.toArgb())
            setColor(SELECTION_HANDLE, accentPrimary.toArgb())
            setColor(MATCHED_TEXT_BACKGROUND, CodeXColors.LightSurfaceVariant.toArgb())
            setColor(MATCHED_TEXT_BORDER, accentPrimary.toArgb())
            setColor(HIGHLIGHTED_DELIMITERS_FOREGROUND, CodeXColors.NeonViolet.toArgb())
            setColor(HIGHLIGHTED_DELIMITERS_BACKGROUND, CodeXColors.LightSurfaceVariant.toArgb())

            setColor(KEYWORD, accentPrimary.toArgb())
            setColor(LITERAL, CodeXColors.SuccessGreen.toArgb())
            setColor(COMMENT, CodeXColors.TextMuted.toArgb())
            setColor(ANNOTATION, CodeXColors.JavaOrange.toArgb())
            setColor(FUNCTION_NAME, CodeXColors.AccentBlue.toArgb())
            setColor(IDENTIFIER_NAME, CodeXColors.LightTextPrimary.toArgb())
            setColor(IDENTIFIER_VAR, CodeXColors.JavaOrange.toArgb())
            setColor(HTML_TAG, CodeXColors.HtmlCoral.toArgb())
            setColor(ATTRIBUTE_NAME, CodeXColors.CssCyan.toArgb())
            setColor(ATTRIBUTE_VALUE, CodeXColors.SuccessGreen.toArgb())
            setColor(OPERATOR, CodeXColors.LightTextSecondary.toArgb())

            setColor(PROBLEM_ERROR, CodeXColors.ErrorRose.toArgb())
            setColor(PROBLEM_WARNING, CodeXColors.WarningAmber.toArgb())
            setColor(PROBLEM_TYPO, CodeXColors.AccentBlue.toArgb())
            setColor(COMPLETION_WND_BACKGROUND, CodeXColors.LightSurface.toArgb())
            setColor(COMPLETION_WND_CORNER, CodeXColors.LightBorder.toArgb())
            setColor(COMPLETION_WND_TEXT_PRIMARY, CodeXColors.LightTextPrimary.toArgb())
            setColor(COMPLETION_WND_TEXT_SECONDARY, CodeXColors.LightTextSecondary.toArgb())
            setColor(COMPLETION_WND_TEXT_MATCHED, accentPrimary.toArgb())
            setColor(COMPLETION_WND_ITEM_CURRENT, CodeXColors.LightSurfaceVariant.toArgb())
            setColor(TEXT_ACTION_WINDOW_BACKGROUND, CodeXColors.LightSurface.toArgb())
            setColor(TEXT_ACTION_WINDOW_ICON_COLOR, CodeXColors.LightTextPrimary.toArgb())
        }
    }
}

object CodeXSyntaxHighlighter {

    private val pythonKeywords = setOf(
        "and", "as", "assert", "async", "await", "break", "class", "continue", "def",
        "del", "elif", "else", "except", "False", "finally", "for", "from", "global",
        "if", "import", "in", "is", "lambda", "None", "nonlocal", "not", "or", "pass",
        "raise", "return", "True", "try", "while", "with", "yield", "match", "case",
    )

    private val pythonBuiltins = setOf(
        "print", "input", "len", "range", "int", "str", "float", "bool", "list",
        "dict", "set", "tuple", "open", "enumerate", "zip", "map", "filter", "sum",
        "min", "max", "abs", "round", "sorted", "type", "isinstance", "super", "self", "cls",
    )

    private val javaKeywords = setOf(
        "abstract", "assert", "boolean", "break", "byte", "case", "catch", "char",
        "class", "const", "continue", "default", "do", "double", "else", "enum",
        "extends", "false", "final", "finally", "float", "for", "goto", "if",
        "implements", "import", "instanceof", "int", "interface", "long", "native",
        "new", "null", "package", "private", "protected", "public", "return",
        "short", "static", "strictfp", "super", "switch", "synchronized", "this",
        "throw", "throws", "transient", "true", "try", "var", "void", "volatile", "while",
    )

    private val jsKeywords = setOf(
        "async", "await", "break", "case", "catch", "class", "const", "continue",
        "debugger", "default", "delete", "do", "else", "export", "extends", "false",
        "finally", "for", "function", "if", "import", "in", "instanceof", "let",
        "new", "null", "of", "return", "static", "super", "switch", "this", "throw",
        "true", "try", "typeof", "undefined", "var", "void", "while", "with", "yield",
    )

    private val cssKeywords = setOf(
        "important", "auto", "none", "inherit", "initial", "unset", "block", "inline",
        "inline-block", "flex", "grid", "relative", "absolute", "fixed", "sticky",
        "solid", "dashed", "dotted", "center", "left", "right", "bold", "normal",
        "transparent", "hidden", "visible", "pointer", "nowrap", "wrap", "from", "to",
    )

    fun styleForType(type: SyntaxTokenType): Long = when (type) {
        SyntaxTokenType.KEYWORD -> TextStyle.makeStyle(EditorColorScheme.KEYWORD, true)
        SyntaxTokenType.STRING -> TextStyle.makeStyle(EditorColorScheme.LITERAL, false)
        SyntaxTokenType.COMMENT -> TextStyle.makeStyle(EditorColorScheme.COMMENT, 0, false, true, false)
        SyntaxTokenType.NUMBER -> TextStyle.makeStyle(EditorColorScheme.ANNOTATION, false)
        SyntaxTokenType.TYPE -> TextStyle.makeStyle(EditorColorScheme.IDENTIFIER_VAR, false)
        SyntaxTokenType.FUNCTION -> TextStyle.makeStyle(EditorColorScheme.FUNCTION_NAME, false)
        SyntaxTokenType.TAG -> TextStyle.makeStyle(EditorColorScheme.HTML_TAG, true)
        SyntaxTokenType.ATTRIBUTE -> TextStyle.makeStyle(EditorColorScheme.ATTRIBUTE_NAME, false)
        SyntaxTokenType.OPERATOR -> TextStyle.makeStyle(EditorColorScheme.OPERATOR, false)
        SyntaxTokenType.NORMAL -> TextStyle.makeStyle(EditorColorScheme.TEXT_NORMAL, false)
    }

    fun tokenize(source: String, scope: CodeLanguageScope): List<SyntaxTokenSpan> {
        if (source.isEmpty()) return emptyList()
        val lineStarts = computeLineStarts(source)
        val raw = when (scope) {
            CodeLanguageScope.PYTHON -> scanPython(source)
            CodeLanguageScope.JAVA -> scanCLike(source, javaKeywords, allowAnnotations = true, allowTemplateStrings = false)
            CodeLanguageScope.JAVASCRIPT -> scanCLike(source, jsKeywords, allowAnnotations = false, allowTemplateStrings = true)
            CodeLanguageScope.JSON -> scanJson(source)
            CodeLanguageScope.HTML -> scanHtml(source)
            CodeLanguageScope.CSS -> scanCss(source)
            CodeLanguageScope.MARKDOWN -> scanMarkdown(source)
            CodeLanguageScope.PLAIN -> emptyList()
        }

        val out = mutableListOf<SyntaxTokenSpan>()
        raw.forEach { range ->
            splitRangeAcrossLines(source, lineStarts, range.start, range.end, range.type, out)
        }
        return out
    }

    private data class OffsetToken(val start: Int, val end: Int, val type: SyntaxTokenType)

    private fun computeLineStarts(source: String): IntArray {
        val starts = ArrayList<Int>(64)
        starts.add(0)
        for (i in source.indices) {
            if (source[i] == '\n') {
                starts.add(i + 1)
            }
        }
        return starts.toIntArray()
    }

    private fun findLineIndex(lineStarts: IntArray, offset: Int): Int {
        var lo = 0
        var hi = lineStarts.size - 1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            val s = lineStarts[mid]
            if (s == offset) return mid
            if (s < offset) lo = mid + 1 else hi = mid - 1
        }
        return hi.coerceAtLeast(0)
    }

    private fun splitRangeAcrossLines(
        source: String,
        lineStarts: IntArray,
        startOffset: Int,
        endOffset: Int,
        type: SyntaxTokenType,
        out: MutableList<SyntaxTokenSpan>,
    ) {
        if (endOffset <= startOffset || startOffset >= source.length) return
        val clampedEnd = endOffset.coerceAtMost(source.length)
        var cursor = startOffset
        var lineIdx = findLineIndex(lineStarts, cursor)

        while (cursor < clampedEnd && lineIdx < lineStarts.size) {
            val lineStart = lineStarts[lineIdx]
            val nextLineStart = if (lineIdx + 1 < lineStarts.size) lineStarts[lineIdx + 1] else source.length
            val lineTextEnd = if (nextLineStart > 0 && nextLineStart <= source.length && source[nextLineStart - 1] == '\n') {
                nextLineStart - 1
            } else {
                nextLineStart
            }
            val segEnd = clampedEnd.coerceAtMost(lineTextEnd)
            val startCol = (cursor - lineStart).coerceAtLeast(0)
            val endCol = (segEnd - lineStart).coerceAtLeast(startCol)
            if (endCol > startCol) {
                out.add(SyntaxTokenSpan(lineIdx, startCol, endCol, type))
            }
            cursor = nextLineStart
            lineIdx++
        }
    }

    private fun scanPython(src: String): List<OffsetToken> {
        val tokens = mutableListOf<OffsetToken>()
        val n = src.length
        var i = 0
        while (i < n) {
            val c = src[i]
            if (c.isWhitespace()) {
                i++
                continue
            }
            if (c == '#') {
                val start = i
                while (i < n && src[i] != '\n') i++
                tokens.add(OffsetToken(start, i, SyntaxTokenType.COMMENT))
                continue
            }
            // Triple-quoted strings & normal strings with optional prefix (f, r, b, u)
            val prefixMatch = (c == 'f' || c == 'F' || c == 'r' || c == 'R' || c == 'b' || c == 'B' || c == 'u' || c == 'U') &&
                i + 1 < n && (src[i + 1] == '"' || src[i + 1] == '\'')
            if (c == '"' || c == '\'' || prefixMatch) {
                val start = i
                if (prefixMatch) i++
                val q = src[i]
                if (i + 2 < n && src[i + 1] == q && src[i + 2] == q) {
                    i += 3
                    while (i < n) {
                        if (src[i] == '\\' && i + 1 < n) {
                            i += 2
                        } else if (i + 2 < n && src[i] == q && src[i + 1] == q && src[i + 2] == q) {
                            i += 3
                            break
                        } else {
                            i++
                        }
                    }
                } else {
                    i++
                    while (i < n && src[i] != '\n') {
                        if (src[i] == '\\' && i + 1 < n) {
                            i += 2
                        } else if (src[i] == q) {
                            i++
                            break
                        } else {
                            i++
                        }
                    }
                }
                tokens.add(OffsetToken(start, i, SyntaxTokenType.STRING))
                continue
            }
            if (c == '@') {
                val start = i
                i++
                while (i < n && (src[i].isLetterOrDigit() || src[i] == '_' || src[i] == '.')) i++
                tokens.add(OffsetToken(start, i, SyntaxTokenType.NUMBER))
                continue
            }
            if (c.isDigit() || (c == '.' && i + 1 < n && src[i + 1].isDigit())) {
                val start = i
                i = advanceNumber(src, i)
                tokens.add(OffsetToken(start, i, SyntaxTokenType.NUMBER))
                continue
            }
            if (c.isLetter() || c == '_') {
                val start = i
                while (i < n && (src[i].isLetterOrDigit() || src[i] == '_')) i++
                val word = src.substring(start, i)
                val nextNonWs = nextNonWhitespaceChar(src, i)
                val type = when {
                    word in pythonKeywords -> SyntaxTokenType.KEYWORD
                    word in pythonBuiltins -> if (nextNonWs == '(') SyntaxTokenType.FUNCTION else SyntaxTokenType.TYPE
                    nextNonWs == '(' -> SyntaxTokenType.FUNCTION
                    word.first().isUpperCase() -> SyntaxTokenType.TYPE
                    else -> SyntaxTokenType.NORMAL
                }
                if (type != SyntaxTokenType.NORMAL) {
                    tokens.add(OffsetToken(start, i, type))
                }
                continue
            }
            if (isOperatorChar(c)) {
                val start = i
                i++
                tokens.add(OffsetToken(start, i, SyntaxTokenType.OPERATOR))
                continue
            }
            i++
        }
        return tokens
    }

    private fun scanCLike(
        src: String,
        keywords: Set<String>,
        allowAnnotations: Boolean,
        allowTemplateStrings: Boolean,
    ): List<OffsetToken> {
        val tokens = mutableListOf<OffsetToken>()
        val n = src.length
        var i = 0
        while (i < n) {
            val c = src[i]
            if (c.isWhitespace()) {
                i++
                continue
            }
            if (c == '/' && i + 1 < n && src[i + 1] == '/') {
                val start = i
                while (i < n && src[i] != '\n') i++
                tokens.add(OffsetToken(start, i, SyntaxTokenType.COMMENT))
                continue
            }
            if (c == '/' && i + 1 < n && src[i + 1] == '*') {
                val start = i
                i += 2
                while (i + 1 < n && !(src[i] == '*' && src[i + 1] == '/')) i++
                i = (i + 2).coerceAtMost(n)
                tokens.add(OffsetToken(start, i, SyntaxTokenType.COMMENT))
                continue
            }
            if (c == '"' && i + 2 < n && src[i + 1] == '"' && src[i + 2] == '"') {
                val start = i
                i += 3
                while (i < n) {
                    if (src[i] == '\\' && i + 1 < n) {
                        i += 2
                    } else if (i + 2 < n && src[i] == '"' && src[i + 1] == '"' && src[i + 2] == '"') {
                        i += 3
                        break
                    } else {
                        i++
                    }
                }
                tokens.add(OffsetToken(start, i, SyntaxTokenType.STRING))
                continue
            }
            if (c == '"' || c == '\'' || (allowTemplateStrings && c == '`')) {
                val start = i
                val q = c
                val multiLine = allowTemplateStrings && q == '`'
                i++
                while (i < n && (multiLine || src[i] != '\n')) {
                    if (src[i] == '\\' && i + 1 < n) {
                        i += 2
                    } else if (src[i] == q) {
                        i++
                        break
                    } else {
                        i++
                    }
                }
                tokens.add(OffsetToken(start, i, SyntaxTokenType.STRING))
                continue
            }
            if (allowAnnotations && c == '@') {
                val start = i
                i++
                while (i < n && (src[i].isLetterOrDigit() || src[i] == '_')) i++
                tokens.add(OffsetToken(start, i, SyntaxTokenType.NUMBER))
                continue
            }
            if (c.isDigit() || (c == '.' && i + 1 < n && src[i + 1].isDigit())) {
                val start = i
                i = advanceNumber(src, i)
                tokens.add(OffsetToken(start, i, SyntaxTokenType.NUMBER))
                continue
            }
            if (c.isLetter() || c == '_' || c == '$') {
                val start = i
                while (i < n && (src[i].isLetterOrDigit() || src[i] == '_' || src[i] == '$')) i++
                val word = src.substring(start, i)
                val nextNonWs = nextNonWhitespaceChar(src, i)
                val type = when {
                    word in keywords -> SyntaxTokenType.KEYWORD
                    nextNonWs == '(' -> SyntaxTokenType.FUNCTION
                    word.first().isUpperCase() -> SyntaxTokenType.TYPE
                    else -> SyntaxTokenType.NORMAL
                }
                if (type != SyntaxTokenType.NORMAL) {
                    tokens.add(OffsetToken(start, i, type))
                }
                continue
            }
            if (isOperatorChar(c)) {
                val start = i
                i++
                tokens.add(OffsetToken(start, i, SyntaxTokenType.OPERATOR))
                continue
            }
            i++
        }
        return tokens
    }

    private fun scanJson(src: String): List<OffsetToken> {
        val tokens = mutableListOf<OffsetToken>()
        val n = src.length
        var i = 0
        while (i < n) {
            val c = src[i]
            if (c.isWhitespace()) {
                i++
                continue
            }
            if (c == '"') {
                val start = i
                i++
                while (i < n && src[i] != '\n') {
                    if (src[i] == '\\' && i + 1 < n) {
                        i += 2
                    } else if (src[i] == '"') {
                        i++
                        break
                    } else {
                        i++
                    }
                }
                val isKey = nextNonWhitespaceChar(src, i) == ':'
                tokens.add(OffsetToken(start, i, if (isKey) SyntaxTokenType.ATTRIBUTE else SyntaxTokenType.STRING))
                continue
            }
            if (c.isDigit() || (c == '-' && i + 1 < n && src[i + 1].isDigit())) {
                val start = i
                if (c == '-') i++
                i = advanceNumber(src, i)
                tokens.add(OffsetToken(start, i, SyntaxTokenType.NUMBER))
                continue
            }
            if (c.isLetter()) {
                val start = i
                while (i < n && src[i].isLetter()) i++
                val word = src.substring(start, i)
                if (word == "true" || word == "false" || word == "null") {
                    tokens.add(OffsetToken(start, i, SyntaxTokenType.KEYWORD))
                }
                continue
            }
            if (c in charArrayOf('{', '}', '[', ']', ':', ',')) {
                tokens.add(OffsetToken(i, i + 1, SyntaxTokenType.OPERATOR))
                i++
                continue
            }
            i++
        }
        return tokens
    }

    private fun scanHtml(src: String): List<OffsetToken> {
        val tokens = mutableListOf<OffsetToken>()
        val n = src.length
        var i = 0
        while (i < n) {
            if (src.startsWith("<!--", i)) {
                val start = i
                val close = src.indexOf("-->", i + 4)
                i = if (close >= 0) close + 3 else n
                tokens.add(OffsetToken(start, i, SyntaxTokenType.COMMENT))
                continue
            }
            if (src[i] == '<') {
                val tagOpenStart = i
                if (i + 1 < n && src[i + 1] == '!') {
                    val close = src.indexOf('>', i + 2)
                    i = if (close >= 0) close + 1 else n
                    tokens.add(OffsetToken(tagOpenStart, i, SyntaxTokenType.KEYWORD))
                    continue
                }
                var isClosing = false
                if (i + 1 < n && src[i + 1] == '/') {
                    isClosing = true
                    i += 2
                } else {
                    i++
                }
                tokens.add(OffsetToken(tagOpenStart, i, SyntaxTokenType.OPERATOR))

                val nameStart = i
                while (i < n && (src[i].isLetterOrDigit() || src[i] == '-' || src[i] == ':' || src[i] == '_')) i++
                val tagName = if (i > nameStart) src.substring(nameStart, i).lowercase() else ""
                if (i > nameStart) {
                    tokens.add(OffsetToken(nameStart, i, SyntaxTokenType.TAG))
                }

                // Scan attributes until '>'
                while (i < n && src[i] != '>') {
                    val ch = src[i]
                    if (ch.isWhitespace()) {
                        i++
                    } else if (ch == '/' && i + 1 < n && src[i + 1] == '>') {
                        tokens.add(OffsetToken(i, i + 2, SyntaxTokenType.OPERATOR))
                        i += 2
                        break
                    } else if (ch == '"' || ch == '\'') {
                        val sStart = i
                        val q = ch
                        i++
                        while (i < n && src[i] != q) i++
                        if (i < n) i++
                        tokens.add(OffsetToken(sStart, i, SyntaxTokenType.STRING))
                    } else if (ch == '=') {
                        tokens.add(OffsetToken(i, i + 1, SyntaxTokenType.OPERATOR))
                        i++
                    } else if (ch.isLetter() || ch == '_' || ch == '-' || ch == ':' || ch == '@') {
                        val aStart = i
                        while (i < n && (src[i].isLetterOrDigit() || src[i] in charArrayOf('-', '_', ':', '.'))) i++
                        tokens.add(OffsetToken(aStart, i, SyntaxTokenType.ATTRIBUTE))
                    } else {
                        i++
                    }
                }
                if (i < n && src[i] == '>') {
                    tokens.add(OffsetToken(i, i + 1, SyntaxTokenType.OPERATOR))
                    i++
                }

                // Inline <style> or <script> highlighting
                if (!isClosing && (tagName == "style" || tagName == "script")) {
                    val closeTag = if (tagName == "style") "</style>" else "</script>"
                    val closeIdx = indexOfIgnoreCase(src, closeTag, i)
                    val innerEnd = if (closeIdx >= 0) closeIdx else n
                    if (innerEnd > i) {
                        val inner = src.substring(i, innerEnd)
                        val innerTokens = if (tagName == "style") scanCss(inner) else scanCLike(inner, jsKeywords, false, true)
                        val offset = i
                        innerTokens.forEach { t ->
                            tokens.add(OffsetToken(offset + t.start, offset + t.end, t.type))
                        }
                        i = innerEnd
                    }
                }
                continue
            }
            i++
        }
        return tokens
    }

    private fun scanCss(src: String): List<OffsetToken> {
        val tokens = mutableListOf<OffsetToken>()
        val n = src.length
        var i = 0
        var braceDepth = 0
        while (i < n) {
            val c = src[i]
            if (c.isWhitespace()) {
                i++
                continue
            }
            if (c == '/' && i + 1 < n && src[i + 1] == '*') {
                val start = i
                i += 2
                while (i + 1 < n && !(src[i] == '*' && src[i + 1] == '/')) i++
                i = (i + 2).coerceAtMost(n)
                tokens.add(OffsetToken(start, i, SyntaxTokenType.COMMENT))
                continue
            }
            if (c == '"' || c == '\'') {
                val start = i
                val q = c
                i++
                while (i < n && src[i] != '\n') {
                    if (src[i] == '\\' && i + 1 < n) i += 2
                    else if (src[i] == q) { i++; break }
                    else i++
                }
                tokens.add(OffsetToken(start, i, SyntaxTokenType.STRING))
                continue
            }
            if (c == '{') {
                braceDepth++
                tokens.add(OffsetToken(i, i + 1, SyntaxTokenType.OPERATOR))
                i++
                continue
            }
            if (c == '}') {
                braceDepth = (braceDepth - 1).coerceAtLeast(0)
                tokens.add(OffsetToken(i, i + 1, SyntaxTokenType.OPERATOR))
                i++
                continue
            }
            if (c == '@') {
                val start = i
                i++
                while (i < n && (src[i].isLetterOrDigit() || src[i] == '-')) i++
                tokens.add(OffsetToken(start, i, SyntaxTokenType.KEYWORD))
                continue
            }
            if (c == '#') {
                val start = i
                i++
                while (i < n && (src[i].isLetterOrDigit() || src[i] == '-' || src[i] == '_')) i++
                tokens.add(
                    OffsetToken(
                        start,
                        i,
                        if (braceDepth > 0) SyntaxTokenType.NUMBER else SyntaxTokenType.TAG,
                    ),
                )
                continue
            }
            if (braceDepth == 0 && c == '.') {
                val start = i
                i++
                while (i < n && (src[i].isLetterOrDigit() || src[i] == '-' || src[i] == '_')) i++
                tokens.add(OffsetToken(start, i, SyntaxTokenType.TYPE))
                continue
            }
            if (c.isDigit() || (c == '.' && i + 1 < n && src[i + 1].isDigit())) {
                val start = i
                i = advanceNumber(src, i)
                while (i < n && (src[i].isLetter() || src[i] == '%')) i++
                tokens.add(OffsetToken(start, i, SyntaxTokenType.NUMBER))
                continue
            }
            if (c.isLetter() || c == '-' || c == '_') {
                val start = i
                while (i < n && (src[i].isLetterOrDigit() || src[i] == '-' || src[i] == '_')) i++
                val word = src.substring(start, i)
                val nextNonWs = nextNonWhitespaceChar(src, i)
                val type = when {
                    nextNonWs == '(' -> SyntaxTokenType.FUNCTION
                    braceDepth > 0 && nextNonWs == ':' -> SyntaxTokenType.ATTRIBUTE
                    braceDepth == 0 -> SyntaxTokenType.TAG
                    word.lowercase() in cssKeywords -> SyntaxTokenType.KEYWORD
                    else -> SyntaxTokenType.NORMAL
                }
                if (type != SyntaxTokenType.NORMAL) {
                    tokens.add(OffsetToken(start, i, type))
                }
                continue
            }
            if (c == ':' || c == ';' || c == ',' || c == '!' || c == '(' || c == ')') {
                tokens.add(OffsetToken(i, i + 1, SyntaxTokenType.OPERATOR))
                i++
                continue
            }
            i++
        }
        return tokens
    }

    private fun scanMarkdown(src: String): List<OffsetToken> {
        val tokens = mutableListOf<OffsetToken>()
        val n = src.length
        var i = 0
        while (i < n) {
            val atLineStart = i == 0 || src[i - 1] == '\n'
            if (atLineStart && src[i] == '#') {
                val start = i
                while (i < n && src[i] != '\n') i++
                tokens.add(OffsetToken(start, i, SyntaxTokenType.KEYWORD))
                continue
            }
            if (src[i] == '`') {
                val start = i
                i++
                while (i < n && src[i] != '`' && src[i] != '\n') i++
                if (i < n && src[i] == '`') i++
                tokens.add(OffsetToken(start, i, SyntaxTokenType.STRING))
                continue
            }
            i++
        }
        return tokens
    }

    private fun advanceNumber(src: String, startIndex: Int): Int {
        var i = startIndex
        val n = src.length
        if (i + 1 < n && src[i] == '0' && (src[i + 1] == 'x' || src[i + 1] == 'X' || src[i + 1] == 'b' || src[i + 1] == 'B' || src[i + 1] == 'o' || src[i + 1] == 'O')) {
            i += 2
            while (i < n && (src[i].isLetterOrDigit() || src[i] == '_')) i++
            return i
        }
        while (i < n && (src[i].isDigit() || src[i] == '_' || src[i] == '.')) i++
        if (i < n && (src[i] == 'e' || src[i] == 'E')) {
            i++
            if (i < n && (src[i] == '+' || src[i] == '-')) i++
            while (i < n && (src[i].isDigit() || src[i] == '_')) i++
        }
        while (i < n && src[i] in charArrayOf('L', 'l', 'f', 'F', 'd', 'D', 'n', 'j', 'J')) i++
        return i
    }

    private fun nextNonWhitespaceChar(src: String, index: Int): Char? {
        var j = index
        while (j < src.length && src[j] != '\n' && src[j].isWhitespace()) j++
        return src.getOrNull(j)
    }

    private fun isOperatorChar(c: Char): Boolean =
        c in charArrayOf('+', '-', '*', '/', '%', '=', '<', '>', '!', '&', '|', '^', '~', '?', ':', ';', ',')

    private fun indexOfIgnoreCase(haystack: String, needle: String, startIndex: Int): Int {
        val limit = haystack.length - needle.length
        for (i in startIndex..limit) {
            if (haystack.regionMatches(i, needle, 0, needle.length, ignoreCase = true)) {
                return i
            }
        }
        return -1
    }
}

private class CodeXAnalyzeManager(
    private val scope: CodeLanguageScope,
) : SimpleAnalyzeManager<Unit>() {

    override fun analyze(text: StringBuilder, delegate: Delegate<Unit>): Styles {
        val source = text.toString()
        val lineCount = source.count { it == '\n' } + 1
        val spans = MappedSpans.Builder(lineCount)
        val tokens = CodeXSyntaxHighlighter.tokenize(source, scope)
        val normalStyle = CodeXSyntaxHighlighter.styleForType(SyntaxTokenType.NORMAL)

        val tokensByLine = Array(lineCount) { mutableListOf<SyntaxTokenSpan>() }
        tokens.forEach { tok ->
            if (tok.line in 0 until lineCount) {
                tokensByLine[tok.line].add(tok)
            }
        }

        val lineRanges = ArrayList<Int>(lineCount + 1)
        lineRanges.add(0)
        for (idx in source.indices) {
            if (source[idx] == '\n') lineRanges.add(idx + 1)
        }

        for (lineIdx in 0 until lineCount) {
            if (delegate.isCancelled) break
            val lineStart = lineRanges[lineIdx]
            val nextStart = if (lineIdx + 1 < lineRanges.size) lineRanges[lineIdx + 1] else source.length
            val lineEnd = if (nextStart > 0 && source.getOrNull(nextStart - 1) == '\n') nextStart - 1 else nextStart
            val lineLen = (lineEnd - lineStart).coerceAtLeast(0)

            val lineTokens = tokensByLine[lineIdx]
            if (lineTokens.isEmpty()) {
                spans.addIfNeeded(lineIdx, 0, normalStyle)
                continue
            }

            var cursorCol = 0
            lineTokens.forEach { tok ->
                val col = tok.startColumn.coerceIn(cursorCol, lineLen)
                val endCol = tok.endColumn.coerceIn(col, lineLen)
                if (col > cursorCol) {
                    spans.addIfNeeded(lineIdx, cursorCol, normalStyle)
                }
                if (endCol > col) {
                    spans.addIfNeeded(lineIdx, col, CodeXSyntaxHighlighter.styleForType(tok.type))
                    cursorCol = endCol
                }
            }
            if (cursorCol < lineLen) {
                spans.addIfNeeded(lineIdx, cursorCol, normalStyle)
            }
        }

        spans.determine((lineCount - 1).coerceAtLeast(0))
        spans.addNormalIfNull()
        val styles = Styles(spans.build())
        styles.finishBuilding()
        return styles
    }
}

class CodeXEditorLanguage(
    private val scope: CodeLanguageScope,
    private val autoCompleteEnabled: Boolean,
    private val tabSize: Int,
) : Language {

    private val manager = CodeXAnalyzeManager(scope)
    private val symbolPairs = SymbolPairMatch.DefaultSymbolPairs()
    private val noOpFormatter = object : Formatter {
        override fun format(text: Content, cursorRange: TextRange) {}
        override fun formatRegion(text: Content, rangeToFormat: TextRange, cursorRange: TextRange) {}
        override fun setReceiver(receiver: Formatter.FormatResultReceiver?) {}
        override fun isRunning(): Boolean = false
        override fun destroy() {}
    }

    private val completions: List<String> = when (scope) {
        CodeLanguageScope.PYTHON -> listOf(
            "def", "class", "import", "from", "return", "print(", "input(", "range(",
            "if", "elif", "else", "for", "while", "try", "except", "finally", "with",
            "lambda", "True", "False", "None", "len(", "enumerate(",
        )
        CodeLanguageScope.JAVA -> listOf(
            "public", "private", "protected", "class", "static", "void", "int",
            "double", "boolean", "String", "System.out.println(", "Scanner", "return",
            "if", "else", "for", "while", "try", "catch", "new", "import",
        )
        CodeLanguageScope.HTML -> listOf(
            "<!DOCTYPE html>", "<html>", "<head>", "<body>", "<div>", "<span>",
            "<h1>", "<p>", "<a href=\"\">", "<script>", "<style>", "<link>", "<meta>",
        )
        CodeLanguageScope.CSS -> listOf(
            "display", "flex", "grid", "background", "color", "padding", "margin",
            "border-radius", "font-size", "font-weight", "justify-content", "align-items",
        )
        CodeLanguageScope.JAVASCRIPT -> listOf(
            "const", "let", "function", "return", "console.log(", "document",
            "async", "await", "if", "else", "for", "try", "catch", "JSON.stringify(",
        )
        CodeLanguageScope.JSON -> listOf("true", "false", "null")
        else -> emptyList()
    }

    override fun getAnalyzeManager(): AnalyzeManager = manager

    override fun getInterruptionLevel(): Int = Language.INTERRUPTION_LEVEL_SLIGHT

    override fun requireAutoComplete(
        content: ContentReference,
        position: CharPosition,
        publisher: CompletionPublisher,
        extraArguments: Bundle,
    ) {
        if (!autoCompleteEnabled || completions.isEmpty()) return
        val prefix = CompletionHelper.computePrefix(content, position) { ch ->
            ch.isLetterOrDigit() || ch == '_' || ch == '<' || ch == '-'
        }
        if (prefix.isEmpty()) return
        completions
            .filter { it.startsWith(prefix, ignoreCase = true) && it != prefix }
            .forEach { word ->
                publisher.addItem(
                    SimpleCompletionItem(word, scope.label, prefix.length, word)
                        .kind(CompletionItemKind.Keyword),
                )
            }
    }

    override fun getIndentAdvance(content: ContentReference, line: Int, column: Int): Int {
        val lineStr = content.getLine(line).substring(0, column.coerceAtMost(content.getLine(line).length)).trimEnd()
        return when (scope) {
            CodeLanguageScope.PYTHON -> if (lineStr.endsWith(":")) tabSize else 0
            CodeLanguageScope.JAVA, CodeLanguageScope.CSS, CodeLanguageScope.JAVASCRIPT, CodeLanguageScope.JSON ->
                if (lineStr.endsWith("{") || lineStr.endsWith("[")) tabSize else 0
            else -> 0
        }
    }

    override fun useTab(): Boolean = false

    override fun getFormatter(): Formatter = noOpFormatter

    override fun getSymbolPairs(): SymbolPairMatch = symbolPairs

    override fun getNewlineHandlers(): Array<NewlineHandler> = emptyArray()

    override fun destroy() {
        manager.destroy()
    }
}
