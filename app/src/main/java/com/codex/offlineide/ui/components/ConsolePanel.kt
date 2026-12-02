package com.codex.offlineide.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codex.offlineide.data.model.CompilationStatus
import com.codex.offlineide.data.model.ConsoleLine
import com.codex.offlineide.data.model.ConsoleLineType
import com.codex.offlineide.data.model.DiagnosticMarker
import com.codex.offlineide.data.model.ExecutionSummary
import com.codex.offlineide.engine.common.ErrorLineParser
import com.codex.offlineide.ui.theme.CodeXColors
import com.codex.offlineide.ui.theme.JetBrainsMonoFamily
import com.codex.offlineide.ui.theme.LocalCodeXColors

@Composable
fun ConsolePanel(
    lines: List<ConsoleLine>,
    summary: ExecutionSummary,
    isWaitingForInput: Boolean,
    inputPrompt: String,
    onRun: () -> Unit,
    onStop: () -> Unit,
    onClear: () -> Unit,
    onSubmitInput: (String) -> Unit,
    modifier: Modifier = Modifier,
    diagnostics: List<DiagnosticMarker> = emptyList(),
    onJumpToLine: (Int) -> Unit = {},
) {
    val extended = LocalCodeXColors.current
    val listState = rememberLazyListState()
    var stdinDraft by remember { mutableStateOf("") }

    val isBusy = summary.status == CompilationStatus.COMPILING ||
        summary.status == CompilationStatus.RUNNING ||
        summary.status == CompilationStatus.WAITING_INPUT

    LaunchedEffect(lines.size) {
        if (lines.isNotEmpty()) {
            listState.animateScrollToItem(lines.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .background(extended.editorBackground)
            .testTag("console_panel"),
    ) {
        // Console status & action bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f))
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val statusColor = when (summary.status) {
                    CompilationStatus.SUCCESS -> extended.success
                    CompilationStatus.ERROR -> MaterialTheme.colorScheme.error
                    CompilationStatus.COMPILING, CompilationStatus.RUNNING -> MaterialTheme.colorScheme.secondary
                    CompilationStatus.WAITING_INPUT -> extended.warning
                    CompilationStatus.STOPPED -> extended.warning
                    CompilationStatus.IDLE -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(statusColor.copy(alpha = 0.16f))
                        .border(1.dp, statusColor.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = summary.status.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor,
                    )
                }

                summary.executionTimeMs?.let { ms ->
                    Text(
                        text = "${ms}ms",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                summary.exitCode?.let { code ->
                    Text(
                        text = "exit $code",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (code == 0) extended.success else MaterialTheme.colorScheme.error,
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isBusy) {
                    IconButton(
                        onClick = onStop,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("console_stop_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = "Stop execution",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                } else {
                    IconButton(
                        onClick = onRun,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("console_run_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Run project",
                            tint = extended.success,
                        )
                    }
                }

                IconButton(
                    onClick = onClear,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("console_clear_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = "Clear console",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        val primaryErrorBanner = remember(diagnostics, lines, summary.status) {
            val diag = diagnostics.firstOrNull { it.isError }
            if (diag != null) {
                diag.line to (if (diag.line > 0) "Error on Line ${diag.line}: ${diag.message}" else diag.message)
            } else {
                val stderrText = lines.filter { it.type == ConsoleLineType.STDERR }.joinToString("\n") { it.text }
                val parsed = ErrorLineParser.parseError(stderrText)
                if (parsed != null && (parsed.line > 0 || summary.status == CompilationStatus.ERROR)) {
                    parsed.line to parsed.toDisplayLine()
                } else {
                    null
                }
            }
        }

        if (primaryErrorBanner != null) {
            val (errorLineNum, errorBannerText) = primaryErrorBanner
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(CodeXColors.ErrorRose.copy(alpha = 0.14f))
                    .border(1.dp, CodeXColors.ErrorRose.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                    .let { base ->
                        if (errorLineNum > 0) base.clickable { onJumpToLine(errorLineNum) } else base
                    }
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .testTag("console_error_banner"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = "Execution error",
                    tint = CodeXColors.ErrorRose,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = errorBannerText,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CodeXColors.ErrorRose,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        val stdoutColor = MaterialTheme.colorScheme.onSurface
        val systemColor = MaterialTheme.colorScheme.onSurfaceVariant

        val renderedLines = remember(lines, stdoutColor, systemColor) {
            var stdoutState = AnsiStyleState()
            var stderrState = AnsiStyleState()
            lines.map { line ->
                val rawText = line.text.trimEnd('\n')
                when (line.type) {
                    ConsoleLineType.STDOUT -> {
                        val (annotated, nextState) = AnsiOutputParser.parseLine(
                            text = rawText,
                            defaultColor = stdoutColor,
                            initialState = stdoutState,
                        )
                        stdoutState = nextState
                        annotated
                    }
                    ConsoleLineType.STDERR -> {
                        val (annotated, nextState) = AnsiOutputParser.parseLine(
                            text = rawText,
                            defaultColor = CodeXColors.ErrorRose,
                            initialState = stderrState,
                        )
                        stderrState = nextState
                        annotated
                    }
                    ConsoleLineType.SYSTEM -> {
                        stdoutState = AnsiStyleState()
                        stderrState = AnsiStyleState()
                        AnsiOutputParser.parseToAnnotatedString(rawText, systemColor)
                    }
                    ConsoleLineType.INPUT -> {
                        AnsiOutputParser.parseToAnnotatedString(rawText, CodeXColors.AccentBlue)
                    }
                    ConsoleLineType.SUCCESS -> {
                        stdoutState = AnsiStyleState()
                        stderrState = AnsiStyleState()
                        AnsiOutputParser.parseToAnnotatedString(rawText, CodeXColors.SuccessGreen)
                    }
                }
            }
        }

        // Scrollable console output
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            if (lines.isEmpty()) {
                item {
                    Text(
                        text = "Console output cleared. Tap Run to execute.",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                itemsIndexed(lines, key = { _, item -> item.id }) { index, line ->
                    val renderedText = renderedLines[index]
                    val plainText = renderedText.text
                    val isErrorLineHighlight = line.type == ConsoleLineType.STDERR &&
                        plainText.startsWith("Error on Line ")
                    val lineNumberHint = if (isErrorLineHighlight) {
                        Regex("""^Error on Line (\d+):""").find(plainText)?.groupValues?.getOrNull(1)?.toIntOrNull()
                    } else {
                        null
                    }
                    val textColor = when (line.type) {
                        ConsoleLineType.STDOUT -> stdoutColor
                        ConsoleLineType.STDERR -> CodeXColors.ErrorRose
                        ConsoleLineType.SYSTEM -> systemColor
                        ConsoleLineType.INPUT -> CodeXColors.AccentBlue
                        ConsoleLineType.SUCCESS -> CodeXColors.SuccessGreen
                    }
                    Text(
                        text = renderedText,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        fontWeight = if (isErrorLineHighlight) FontWeight.SemiBold else FontWeight.Normal,
                        color = textColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .let { base ->
                                if (lineNumberHint != null && lineNumberHint > 0) {
                                    base.clickable { onJumpToLine(lineNumberHint) }
                                } else {
                                    base
                                }
                            },
                    )
                }
            }
        }

        // Interactive stdin input bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (isWaitingForInput) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    },
                )
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = stdinDraft,
                onValueChange = { stdinDraft = it },
                modifier = Modifier
                    .weight(1f)
                    .testTag("console_stdin_input"),
                singleLine = true,
                enabled = isBusy,
                placeholder = {
                    Text(
                        text = when {
                            isWaitingForInput && inputPrompt.isNotBlank() -> "Input ($inputPrompt)..."
                            isWaitingForInput -> "Program waiting for input — type & send..."
                            isBusy -> "Send stdin input..."
                            else -> "Run a program to send stdin input"
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(
                    onSend = {
                        if (isBusy) {
                            onSubmitInput(stdinDraft)
                            stdinDraft = ""
                        }
                    },
                ),
            )
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = {
                    if (isBusy) {
                        onSubmitInput(stdinDraft)
                        stdinDraft = ""
                    }
                },
                enabled = isBusy,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (isBusy) MaterialTheme.colorScheme.primary else Color.Transparent,
                    )
                    .testTag("console_send_input_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Send input",
                    tint = if (isBusy) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(2.dp))
    }
}
