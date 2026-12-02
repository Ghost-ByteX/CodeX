package com.codex.offlineide.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import com.codex.offlineide.ui.theme.CodeXColors

data class AnsiStyleState(
    val foreground: Color? = null,
    val background: Color? = null,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
) {
    fun toSpanStyle(defaultColor: Color): SpanStyle = SpanStyle(
        color = foreground ?: defaultColor,
        background = background ?: Color.Unspecified,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
        textDecoration = if (underline) TextDecoration.Underline else TextDecoration.None,
    )

    val isDefault: Boolean
        get() = foreground == null && background == null && !bold && !italic && !underline
}

object AnsiOutputParser {

    // Matches CSI sequences: ESC [ <params> <final byte>, OSC sequences, or stray ESC
    private val ansiEscapeRegex = Regex(
        """\u001B\[([0-9;?]*)([@A-Za-z~])|\u009B([0-9;?]*)([@A-Za-z~])|\u001B\][^\u0007\u001B]*(?:\u0007|\u001B\\)|\u001B""",
    )

    fun stripAnsi(text: String): String {
        if (!text.contains('\u001B') && !text.contains('\u009B')) return text
        return ansiEscapeRegex.replace(text, "")
    }

    fun parseLine(
        text: String,
        defaultColor: Color = CodeXColors.TextPrimary,
        initialState: AnsiStyleState = AnsiStyleState(),
    ): Pair<AnnotatedString, AnsiStyleState> {
        if (!text.contains('\u001B') && !text.contains('\u009B')) {
            val rendered = if (initialState.isDefault) {
                AnnotatedString(text)
            } else {
                buildAnnotatedString {
                    pushStyle(initialState.toSpanStyle(defaultColor))
                    append(text)
                    pop()
                }
            }
            return rendered to initialState
        }

        var state = initialState
        val annotated = buildAnnotatedString {
            var cursor = 0
            for (match in ansiEscapeRegex.findAll(text)) {
                if (match.range.first > cursor) {
                    val segment = text.substring(cursor, match.range.first)
                    appendStyledSegment(segment, state, defaultColor)
                }

                val csiParams = match.groupValues.getOrNull(1)?.takeIf { match.groupValues[2].isNotEmpty() }
                    ?: match.groupValues.getOrNull(3)?.takeIf { match.groupValues[4].isNotEmpty() }
                val csiCmd = match.groupValues.getOrNull(2)?.ifEmpty { match.groupValues.getOrNull(4).orEmpty() }.orEmpty()

                if (csiParams != null && csiCmd == "m") {
                    state = applySgrParams(state, csiParams)
                }
                cursor = match.range.last + 1
            }

            if (cursor < text.length) {
                appendStyledSegment(text.substring(cursor), state, defaultColor)
            }
        }
        return annotated to state
    }

    fun parseToAnnotatedString(
        text: String,
        defaultColor: Color = CodeXColors.TextPrimary,
    ): AnnotatedString = parseLine(text, defaultColor).first

    private fun AnnotatedString.Builder.appendStyledSegment(
        segment: String,
        state: AnsiStyleState,
        defaultColor: Color,
    ) {
        if (segment.isEmpty()) return
        if (state.isDefault) {
            append(segment)
        } else {
            pushStyle(state.toSpanStyle(defaultColor))
            append(segment)
            pop()
        }
    }

    private fun applySgrParams(current: AnsiStyleState, rawParams: String): AnsiStyleState {
        if (rawParams.isBlank()) return AnsiStyleState()
        val codes = rawParams.split(';').map { it.toIntOrNull() ?: 0 }
        var state = current
        var idx = 0
        while (idx < codes.size) {
            val code = codes[idx]
            when (code) {
                0 -> state = AnsiStyleState()
                1 -> state = state.copy(bold = true)
                3 -> state = state.copy(italic = true)
                4 -> state = state.copy(underline = true)
                22 -> state = state.copy(bold = false)
                23 -> state = state.copy(italic = false)
                24 -> state = state.copy(underline = false)
                39 -> state = state.copy(foreground = null)
                49 -> state = state.copy(background = null)
                in 30..37 -> state = state.copy(foreground = standardColor(code - 30, bright = false))
                in 90..97 -> state = state.copy(foreground = standardColor(code - 90, bright = true))
                in 40..47 -> state = state.copy(background = standardColor(code - 40, bright = false))
                in 100..107 -> state = state.copy(background = standardColor(code - 100, bright = true))
                38 -> {
                    val parsed = parseExtendedColor(codes, idx)
                    if (parsed != null) {
                        state = state.copy(foreground = parsed.first)
                        idx += parsed.second
                    }
                }
                48 -> {
                    val parsed = parseExtendedColor(codes, idx)
                    if (parsed != null) {
                        state = state.copy(background = parsed.first)
                        idx += parsed.second
                    }
                }
            }
            idx++
        }
        return state
    }

    private fun parseExtendedColor(codes: List<Int>, startIdx: Int): Pair<Color, Int>? {
        val mode = codes.getOrNull(startIdx + 1) ?: return null
        return when (mode) {
            5 -> {
                val colorIndex = codes.getOrNull(startIdx + 2) ?: return null
                color256(colorIndex) to 2
            }
            2 -> {
                val r = (codes.getOrNull(startIdx + 2) ?: return null).coerceIn(0, 255)
                val g = (codes.getOrNull(startIdx + 3) ?: return null).coerceIn(0, 255)
                val b = (codes.getOrNull(startIdx + 4) ?: return null).coerceIn(0, 255)
                Color(red = r / 255f, green = g / 255f, blue = b / 255f) to 4
            }
            else -> null
        }
    }

    private fun standardColor(index: Int, bright: Boolean): Color = when (index) {
        0 -> if (bright) CodeXColors.TextMuted else CodeXColors.ObsidianBg
        1 -> CodeXColors.ErrorRose
        2 -> CodeXColors.SuccessGreen
        3 -> if (bright) CodeXColors.PythonYellow else CodeXColors.WarningAmber
        4 -> CodeXColors.AccentBlue
        5 -> if (bright) CodeXColors.HtmlCoral else CodeXColors.PrimaryPurple
        6 -> CodeXColors.CssCyan
        7 -> if (bright) CodeXColors.TextPrimary else CodeXColors.TextSecondary
        else -> CodeXColors.TextPrimary
    }

    private fun color256(n: Int): Color {
        val clamped = n.coerceIn(0, 255)
        return when {
            clamped < 8 -> standardColor(clamped, bright = false)
            clamped < 16 -> standardColor(clamped - 8, bright = true)
            clamped < 232 -> {
                val c = clamped - 16
                val r = (c / 36) * 51
                val g = ((c / 6) % 6) * 51
                val b = (c % 6) * 51
                Color(red = r / 255f, green = g / 255f, blue = b / 255f)
            }
            else -> {
                val gray = (clamped - 232) * 10 + 8
                Color(red = gray / 255f, green = gray / 255f, blue = gray / 255f)
            }
        }
    }
}
