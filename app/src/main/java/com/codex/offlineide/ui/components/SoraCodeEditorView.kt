package com.codex.offlineide.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.res.ResourcesCompat
import com.codex.offlineide.data.model.CodeLanguageScope
import com.codex.offlineide.data.model.DiagnosticMarker
import com.codex.offlineide.data.model.IdeSettings
import com.codex.offlineide.ui.theme.toFontResId
import io.github.rosemoe.sora.event.ContentChangeEvent
import io.github.rosemoe.sora.lang.EmptyLanguage
import io.github.rosemoe.sora.lang.diagnostic.DiagnosticRegion
import io.github.rosemoe.sora.lang.diagnostic.DiagnosticsContainer
import io.github.rosemoe.sora.widget.CodeEditor
import io.github.rosemoe.sora.widget.EditorSearcher
import io.github.rosemoe.sora.widget.component.EditorAutoCompletion

@Stable
class SoraEditorController {
    internal var editor: CodeEditor? = null
    internal var lastAppliedEditor: CodeEditor? = null
    internal var isSettingTextProgrammatically = false
    internal var lastAppliedFilePath: String? = null
    internal var lastAppliedLanguageScope: CodeLanguageScope? = null
    internal var lastAppliedThemeId: String? = null
    internal var lastAppliedAutoComplete: Boolean? = null
    internal var lastAppliedTabSize: Int? = null

    internal fun resetAppliedState() {
        lastAppliedEditor = null
        lastAppliedFilePath = null
        lastAppliedLanguageScope = null
        lastAppliedThemeId = null
        lastAppliedAutoComplete = null
        lastAppliedTabSize = null
    }

    var canUndo by mutableStateOf(false)
        internal set
    var canRedo by mutableStateOf(false)
        internal set

    fun undo() {
        editor?.undo()
        syncUndoRedo()
    }

    fun redo() {
        editor?.redo()
        syncUndoRedo()
    }

    fun copy() {
        editor?.copyText()
    }

    fun cut() {
        editor?.cutText()
    }

    fun paste() {
        editor?.pasteText()
    }

    fun selectAll() {
        editor?.selectAll()
    }

    fun insertSymbol(symbol: String) {
        val ed = editor ?: return
        val cursor = ed.cursor
        ed.text.insert(cursor.leftLine, cursor.leftColumn, symbol)
        ed.requestFocus()
    }

    fun jumpToLine(lineOneBased: Int) {
        val ed = editor ?: return
        val zeroBased = (lineOneBased - 1).coerceIn(0, (ed.lineCount - 1).coerceAtLeast(0))
        ed.jumpToLine(zeroBased)
    }

    fun setTextFromOutside(newText: String) {
        val ed = editor ?: return
        if (ed.text.toString() == newText) return
        isSettingTextProgrammatically = true
        try {
            ed.setText(newText)
        } finally {
            isSettingTextProgrammatically = false
        }
        syncUndoRedo()
    }

    fun search(query: String, matchCase: Boolean, useRegex: Boolean) {
        val ed = editor ?: return
        if (query.isEmpty()) {
            ed.searcher.stopSearch()
            return
        }
        val type = if (useRegex) {
            EditorSearcher.SearchOptions.TYPE_REGULAR_EXPRESSION
        } else {
            EditorSearcher.SearchOptions.TYPE_NORMAL
        }
        try {
            ed.searcher.search(query, EditorSearcher.SearchOptions(type, !matchCase))
        } catch (_: Throwable) {
            // Ignore malformed regex while typing
        }
    }

    fun findNext() {
        val ed = editor ?: return
        if (ed.searcher.hasQuery()) {
            ed.searcher.gotoNext()
        }
    }

    fun findPrev() {
        val ed = editor ?: return
        if (ed.searcher.hasQuery()) {
            ed.searcher.gotoPrevious()
        }
    }

    fun replaceCurrent(replacement: String) {
        val ed = editor ?: return
        if (ed.searcher.hasQuery()) {
            ed.searcher.replaceCurrentMatch(replacement)
        }
    }

    fun replaceAll(replacement: String) {
        val ed = editor ?: return
        if (ed.searcher.hasQuery()) {
            ed.searcher.replaceAll(replacement)
        }
    }

    fun stopSearch() {
        editor?.searcher?.stopSearch()
    }

    internal fun syncUndoRedo() {
        val ed = editor
        canUndo = ed?.canUndo() == true
        canRedo = ed?.canRedo() == true
    }
}

@Composable
fun SoraCodeEditorView(
    filePath: String,
    text: String,
    settings: IdeSettings,
    diagnostics: List<DiagnosticMarker>,
    controller: SoraEditorController,
    isTextMateReady: Boolean,
    onTextChanged: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestOnTextChanged by rememberUpdatedState(onTextChanged)

    AndroidView(
        modifier = modifier,
        factory = { context ->
            CodeEditor(context).apply {
                controller.editor = this
                isEditable = true
                isScalable = true
                props.autoIndent = settings.autoIndent
                props.symbolPairAutoCompletion = settings.autoCloseBrackets
                getComponent(EditorAutoCompletion::class.java).isEnabled = settings.codeCompletionEnabled

                subscribeEvent(ContentChangeEvent::class.java) { _, _ ->
                    controller.syncUndoRedo()
                    if (!controller.isSettingTextProgrammatically) {
                        latestOnTextChanged(this.text.toString())
                    }
                }
            }
        },
        update = { editor ->
            val editorChanged = controller.lastAppliedEditor !== editor
            controller.editor = editor
            controller.lastAppliedEditor = editor

            // 1. Theme backed by CodeXColors
            if (editorChanged || controller.lastAppliedThemeId != settings.editorTheme.id) {
                try {
                    editor.colorScheme = CodeXEditorColorScheme(settings.editorTheme)
                    controller.lastAppliedThemeId = settings.editorTheme.id
                } catch (_: Throwable) {
                }
            }

            // 2. Language syntax highlighter & completion
            val detectedScope = CodeLanguageScope.detect(filePath.substringAfterLast('/'))
            if (editorChanged ||
                controller.lastAppliedLanguageScope != detectedScope ||
                controller.lastAppliedAutoComplete != settings.codeCompletionEnabled ||
                controller.lastAppliedTabSize != settings.tabSize
            ) {
                try {
                    val lang = CodeXEditorLanguage(
                        scope = detectedScope,
                        autoCompleteEnabled = settings.codeCompletionEnabled,
                        tabSize = settings.tabSize,
                    )
                    editor.setEditorLanguage(lang)
                } catch (_: Throwable) {
                    editor.setEditorLanguage(EmptyLanguage())
                }
                controller.lastAppliedLanguageScope = detectedScope
                controller.lastAppliedAutoComplete = settings.codeCompletionEnabled
                controller.lastAppliedTabSize = settings.tabSize
            }

            // 3. Font & Editor props
            try {
                val typeface = ResourcesCompat.getFont(editor.context, settings.editorFont.toFontResId())
                if (typeface != null) {
                    editor.typefaceText = typeface
                    editor.typefaceLineNumber = typeface
                }
            } catch (_: Throwable) {
            }

            editor.setTextSize(settings.editorFontSizeSp)
            editor.isLineNumberEnabled = settings.showLineNumbers
            editor.isWordwrap = settings.wordWrap
            editor.tabWidth = settings.tabSize
            editor.props.autoIndent = settings.autoIndent
            editor.props.symbolPairAutoCompletion = settings.autoCloseBrackets
            editor.getComponent(EditorAutoCompletion::class.java).isEnabled = settings.codeCompletionEnabled

            // 4. File content sync (when switching tabs or external format)
            if (controller.lastAppliedFilePath != filePath || editor.text.toString() != text) {
                controller.lastAppliedFilePath = filePath
                controller.isSettingTextProgrammatically = true
                try {
                    editor.setText(text)
                } finally {
                    controller.isSettingTextProgrammatically = false
                }
                controller.syncUndoRedo()
            }

            // 5. Compiler / runtime diagnostics markers
            val fileDiagnostics = diagnostics.filter {
                it.relativePath == filePath || filePath.endsWith("/${it.relativePath}")
            }
            if (fileDiagnostics.isEmpty()) {
                editor.diagnostics = null
            } else {
                val container = DiagnosticsContainer()
                val doc = editor.text
                fileDiagnostics.forEach { marker ->
                    val lineIdx = (marker.line - 1).coerceIn(0, (doc.lineCount - 1).coerceAtLeast(0))
                    val startOffset = doc.getCharIndex(lineIdx, 0)
                    val lineLen = doc.getColumnCount(lineIdx)
                    val endOffset = (startOffset + lineLen.coerceAtLeast(1))
                        .coerceAtMost(doc.length)
                    if (endOffset > startOffset) {
                        container.addDiagnostic(
                            DiagnosticRegion(
                                startOffset,
                                endOffset,
                                if (marker.isError) DiagnosticRegion.SEVERITY_ERROR else DiagnosticRegion.SEVERITY_WARNING,
                            ),
                        )
                    }
                }
                editor.diagnostics = container
            }
        },
        onRelease = { editor ->
            if (controller.editor === editor) {
                controller.editor = null
                controller.resetAppliedState()
            }
            editor.release()
        },
    )
}
