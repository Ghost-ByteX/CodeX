package com.codex.offlineide.engine.python

import android.content.Context
import com.chaquo.python.PyObject
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import com.codex.offlineide.data.model.DiagnosticMarker
import com.codex.offlineide.engine.common.ConsoleStreamBridge
import com.codex.offlineide.engine.common.ErrorLineParser
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class PythonRunResult(
    val exitCode: Int,
    val executionTimeMs: Long,
    val diagnostics: List<DiagnosticMarker>,
)

class PythonExecutionEngine(private val context: Context) {

    @Volatile
    private var activeBridge: ConsoleStreamBridge? = null

    @Volatile
    private var activeRunnerModule: PyObject? = null

    @Volatile
    private var activePythonThreadId: Long? = null

    private fun ensurePythonStarted() {
        if (!Python.isStarted()) {
            Python.start(AndroidPlatform(context.applicationContext))
        }
    }

    suspend fun execute(
        projectDir: File,
        entryFileRelativePath: String,
        bridge: ConsoleStreamBridge,
    ): PythonRunResult = withContext(Dispatchers.IO) {
        val startMs = System.currentTimeMillis()
        activeBridge = bridge
        val entryFile = File(projectDir, entryFileRelativePath)
        if (!entryFile.exists()) {
            bridge.onStderr("FileNotFoundError: Entry file '$entryFileRelativePath' does not exist.\n")
            return@withContext PythonRunResult(
                exitCode = 1,
                executionTimeMs = System.currentTimeMillis() - startMs,
                diagnostics = emptyList(),
            )
        }

        try {
            ensurePythonStarted()
            val py = Python.getInstance()
            val runner = py.getModule("codex_runner")
            activeRunnerModule = runner

            val threading = py.getModule("threading")
            val pyBridge = PyBridgeAdapter(bridge) {
                try {
                    activePythonThreadId = threading.callAttr("get_ident").toLong()
                } catch (_: Throwable) {
                }
            }

            val resultList = runner.callAttr(
                "run_script",
                entryFile.absolutePath,
                projectDir.absolutePath,
                pyBridge,
            ).asList()

            val exitCode = resultList.getOrNull(0)?.toInt() ?: 0
            val errorLine = resultList.getOrNull(1)?.toInt() ?: -1
            val errorMsg = resultList.getOrNull(2)?.toString().orEmpty()
            val errorFile = resultList.getOrNull(3)?.toString()?.takeIf { it.isNotBlank() } ?: entryFileRelativePath

            val diagnostics = if (errorLine > 0 && errorMsg.isNotBlank()) {
                listOf(
                    DiagnosticMarker(
                        relativePath = errorFile,
                        line = errorLine,
                        column = 1,
                        message = errorMsg,
                        isError = true,
                    ),
                )
            } else if (exitCode != 0 && errorMsg.isNotBlank()) {
                ErrorLineParser.extractDiagnostics(errorMsg, errorFile)
            } else {
                emptyList()
            }

            PythonRunResult(
                exitCode = exitCode,
                executionTimeMs = System.currentTimeMillis() - startMs,
                diagnostics = diagnostics,
            )
        } catch (t: Throwable) {
            val parsed = ErrorLineParser.parseError(t.message, entryFileRelativePath)
                ?: ErrorLineParser.formatThrowableBanner(t, entryFileRelativePath)
            bridge.onStderr("${parsed.toDisplayLine()}\n")
            val diagnostics = if (parsed.line > 0) {
                listOf(
                    DiagnosticMarker(
                        relativePath = parsed.relativePath.ifBlank { entryFileRelativePath },
                        line = parsed.line,
                        column = 1,
                        message = parsed.message,
                        isError = true,
                    ),
                )
            } else {
                emptyList()
            }
            PythonRunResult(
                exitCode = 1,
                executionTimeMs = System.currentTimeMillis() - startMs,
                diagnostics = diagnostics,
            )
        } finally {
            activePythonThreadId = null
            activeBridge = null
        }
    }

    fun stop() {
        activeBridge?.requestStop()
        val tid = activePythonThreadId
        val runner = activeRunnerModule
        if (tid != null && runner != null) {
            try {
                runner.callAttr("interrupt_python_thread", tid)
            } catch (_: Throwable) {
            }
        }
    }

    @Suppress("unused")
    private class PyBridgeAdapter(
        private val bridge: ConsoleStreamBridge,
        private val onStartCallback: () -> Unit,
    ) {
        fun onThreadStarted(pid: Long) {
            onStartCallback()
            bridge.onThreadStarted(pid)
        }

        fun onStdout(text: String) = bridge.onStdout(text)

        fun onStderr(text: String) = bridge.onStderr(text)

        fun readInput(prompt: String): String? = bridge.readInput(prompt)

        fun isStopRequested(): Boolean = bridge.isStopRequested()
    }
}
