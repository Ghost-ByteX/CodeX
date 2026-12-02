package com.codex.offlineide.engine.java

import android.content.Context
import android.os.Build
import com.android.dx.command.dexer.Main as DxMain
import com.codex.offlineide.data.model.DiagnosticMarker
import com.codex.offlineide.engine.common.ConsoleStreamBridge
import com.codex.offlineide.engine.common.ErrorLineParser
import com.codex.offlineide.engine.common.ScopedStdIo
import dalvik.system.InMemoryDexClassLoader
import java.io.File
import java.io.FileOutputStream
import java.io.PrintWriter
import java.io.StringWriter
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.net.URLClassLoader
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.codehaus.commons.compiler.CompileException
import org.codehaus.commons.compiler.ErrorHandler
import org.codehaus.commons.compiler.Location
import org.codehaus.commons.compiler.WarningHandler
import org.codehaus.janino.Compiler as JaninoCompiler

data class JavaRunResult(
    val compileSuccess: Boolean,
    val exitCode: Int,
    val compileTimeMs: Long,
    val executionTimeMs: Long,
    val diagnostics: List<DiagnosticMarker>,
)

class JavaExecutionEngine(private val context: Context) {

    @Volatile
    private var activeBridge: ConsoleStreamBridge? = null

    @Volatile
    private var activeWorkerThread: Thread? = null

    private val fallbackInterpreter = JavaFallbackInterpreter()

    private fun ensureStubsJar(): File {
        val cached = File(context.codeCacheDir, "codex_java_stubs.jar")
        val assetSize = try {
            context.assets.openFd("java_stubs.jar").use { it.length }
        } catch (_: Throwable) {
            -1L
        }
        if (!cached.exists() || (assetSize > 0 && cached.length() != assetSize) || cached.length() == 0L) {
            cached.parentFile?.mkdirs()
            context.assets.open("java_stubs.jar").use { input ->
                FileOutputStream(cached).use { out -> input.copyTo(out) }
            }
        }
        return cached
    }

    suspend fun compileAndRun(
        projectDir: File,
        preferredEntryRelativePath: String,
        bridge: ConsoleStreamBridge,
    ): JavaRunResult = withContext(Dispatchers.IO) {
        activeBridge = bridge
        val buildRoot = File(projectDir, ".codex_build").apply {
            deleteRecursively()
            mkdirs()
        }
        val classesDir = File(buildRoot, "classes").apply { mkdirs() }
        val dexFile = File(buildRoot, "classes.dex")

        val javaFiles = projectDir.walkTopDown()
            .filter {
                it.isFile &&
                    it.extension.equals("java", ignoreCase = true) &&
                    !it.path.contains("${File.separator}.codex_build")
            }
            .sortedBy { it.absolutePath }
            .toList()

        if (javaFiles.isEmpty()) {
            bridge.onStderr("No .java source files found in project.\n")
            activeBridge = null
            return@withContext JavaRunResult(
                compileSuccess = false,
                exitCode = 1,
                compileTimeMs = 0L,
                executionTimeMs = 0L,
                diagnostics = emptyList(),
            )
        }

        // ==================== STEP 1: JANINO COMPILE (.java -> .class, Java 8) ====================
        val compileStart = System.currentTimeMillis()
        bridge.onStdout("[janino] Compiling ${javaFiles.size} Java 8 source file(s)...\n")

        val stubsJar = ensureStubsJar()
        val sourceRoots = collectSourceRoots(projectDir, javaFiles)
        val errorMarkers = linkedSetOf<DiagnosticMarker>()
        val warningMarkers = linkedSetOf<DiagnosticMarker>()
        val errorMessages = mutableListOf<String>()
        var unsupportedByJanino = false
        var compilerInternalFailure: Throwable? = null

        val compiler = JaninoCompiler().apply {
            setSourceVersion(8)
            setTargetVersion(8)
            setSourceCharset(StandardCharsets.UTF_8)
            setDebugLines(true)
            setDebugVars(true)
            setDebugSource(true)
            setBootClassPath(arrayOf(stubsJar))
            setClassPath(arrayOf(stubsJar))
            setSourcePath(sourceRoots.toTypedArray())
            setDestinationDirectory(classesDir, false)
            setCompileErrorHandler(
                ErrorHandler { message, location ->
                    if (isUnsupportedJaninoMessage(message)) {
                        unsupportedByJanino = true
                    }
                    val marker = toDiagnostic(projectDir, preferredEntryRelativePath, location, message, isError = true)
                    if (errorMarkers.add(marker)) {
                        errorMessages.add(formatDiagnosticLine(marker))
                    }
                },
            )
            setWarningHandler(
                WarningHandler { handle, message, location ->
                    // Ignore Janino doc-comment style warnings (CDCM, MDCM, PDCM, FDCM)
                    if (handle == "CDCM" || handle == "MDCM" || handle == "PDCM" || handle == "FDCM") {
                        return@WarningHandler
                    }
                    val marker = toDiagnostic(projectDir, preferredEntryRelativePath, location, message, isError = false)
                    warningMarkers.add(marker)
                },
            )
        }

        val compiledOk = try {
            compiler.compile(javaFiles.toTypedArray())
        } catch (ce: CompileException) {
            val msg = ce.message ?: "Compilation error"
            if (isUnsupportedJaninoMessage(msg)) {
                unsupportedByJanino = true
            }
            if (errorMarkers.isEmpty()) {
                val marker = toDiagnostic(projectDir, preferredEntryRelativePath, ce.location, msg, isError = true)
                errorMarkers.add(marker)
                errorMessages.add(formatDiagnosticLine(marker))
            }
            false
        } catch (t: Throwable) {
            compilerInternalFailure = t
            false
        }

        val diagnostics = errorMarkers.toList() + warningMarkers.toList()

        if (!compiledOk) {
            // Only engage in-app Java interpreter fallback on compiler-internal or unsupported-construct issues,
            // never swallow clear user syntax/type compilation errors.
            if (unsupportedByJanino || compilerInternalFailure != null) {
                val reason = compilerInternalFailure?.message ?: "Unsupported Java construct in Janino"
                bridge.onStdout("[interpreter] Switching to in-app Java interpreter fallback ($reason)...\n\n")
                val interp = runFallbackInterpreter(projectDir, javaFiles, preferredEntryRelativePath, bridge)
                activeBridge = null
                return@withContext JavaRunResult(
                    compileSuccess = interp.success,
                    exitCode = interp.exitCode,
                    compileTimeMs = System.currentTimeMillis() - compileStart,
                    executionTimeMs = interp.executionTimeMs,
                    diagnostics = if (interp.success) emptyList() else interp.diagnostics,
                )
            }

            errorMessages.forEach { line -> bridge.onStderr("$line\n") }
            activeBridge = null
            return@withContext JavaRunResult(
                compileSuccess = false,
                exitCode = 1,
                compileTimeMs = System.currentTimeMillis() - compileStart,
                executionTimeMs = 0L,
                diagnostics = diagnostics,
            )
        }

        diagnostics.filter { !it.isError }.forEach { warn ->
            bridge.onStdout("[warning] ${formatDiagnosticLine(warn)}\n")
        }

        // ==================== STEP 2: DALVIK DX (.class -> .dex) ====================
        val dexReady = try {
            val dxArgs = DxMain.Arguments().apply {
                outName = dexFile.absolutePath
                strictNameCheck = false
                fileNames = arrayOf(classesDir.absolutePath)
            }
            val dxCode = DxMain.run(dxArgs)
            dxCode == 0 && dexFile.exists()
        } catch (_: Throwable) {
            false
        }

        val compileDuration = System.currentTimeMillis() - compileStart
        if (!dexReady) {
            bridge.onStdout("[interpreter] DEX packaging unavailable; running via in-app Java interpreter...\n\n")
            val interp = runFallbackInterpreter(projectDir, javaFiles, preferredEntryRelativePath, bridge)
            activeBridge = null
            return@withContext JavaRunResult(
                compileSuccess = interp.success,
                exitCode = interp.exitCode,
                compileTimeMs = compileDuration,
                executionTimeMs = interp.executionTimeMs,
                diagnostics = diagnostics + interp.diagnostics,
            )
        }

        bridge.onStdout("[dex] Build succeeded in ${compileDuration}ms. Launching Main...\n\n")

        // ==================== STEP 3: LOAD & EXECUTE VIA InMemoryDexClassLoader ====================
        val execStart = System.currentTimeMillis()
        val classLoader: ClassLoader = try {
            val dexBytes = dexFile.readBytes()
            createRuntimeClassLoader(dexBytes, classesDir)
        } catch (_: Throwable) {
            bridge.onStdout("[interpreter] ClassLoader fallback engaged...\n")
            val interp = runFallbackInterpreter(projectDir, javaFiles, preferredEntryRelativePath, bridge)
            activeBridge = null
            return@withContext JavaRunResult(
                compileSuccess = interp.success,
                exitCode = interp.exitCode,
                compileTimeMs = compileDuration,
                executionTimeMs = interp.executionTimeMs,
                diagnostics = diagnostics + interp.diagnostics,
            )
        }

        val candidateClassNames = resolveCandidateMainClasses(
            projectDir = projectDir,
            classesDir = classesDir,
            preferredEntryRelativePath = preferredEntryRelativePath,
        )

        val mainMethod = findMainMethod(classLoader, candidateClassNames)
        if (mainMethod == null) {
            bridge.onStderr("RuntimeError: Could not find 'public static void main(String[] args)' in any compiled class.\n")
            activeBridge = null
            return@withContext JavaRunResult(
                compileSuccess = true,
                exitCode = 1,
                compileTimeMs = compileDuration,
                executionTimeMs = System.currentTimeMillis() - execStart,
                diagnostics = diagnostics,
            )
        }

        var runExitCode = 0
        val group = ThreadGroup("CodeX-Java-${System.nanoTime()}")
        ScopedStdIo.register(group, bridge)
        var capturedError: Throwable? = null

        val worker = Thread(
            group,
            {
                try {
                    mainMethod.invoke(null, arrayOf<String>())
                } catch (ite: InvocationTargetException) {
                    capturedError = ite.targetException ?: ite
                } catch (t: Throwable) {
                    capturedError = t
                }
            },
            "CodeX-Java-Main",
        )
        activeWorkerThread = worker
        worker.start()

        try {
            worker.join()
        } catch (_: InterruptedException) {
            bridge.requestStop()
            worker.interrupt()
            runExitCode = 130
        } finally {
            activeWorkerThread = null
            ScopedStdIo.unregister(group)
            activeBridge = null
        }

        val runtimeDiagnostics = mutableListOf<DiagnosticMarker>()
        if (bridge.isStopRequested()) {
            runExitCode = 130
            bridge.onStderr("\nExecution stopped by user.\n")
        } else {
            val err = capturedError
            if (err != null) {
                runExitCode = 1
                val parsedBanner = ErrorLineParser.formatThrowableBanner(err, preferredEntryRelativePath)
                if (parsedBanner.line > 0) {
                    runtimeDiagnostics.add(
                        DiagnosticMarker(
                            relativePath = parsedBanner.relativePath.ifBlank { preferredEntryRelativePath },
                            line = parsedBanner.line,
                            column = 1,
                            message = parsedBanner.message,
                            isError = true,
                        ),
                    )
                }
                val sw = StringWriter()
                err.printStackTrace(PrintWriter(sw))
                bridge.onStderr("\n${parsedBanner.toDisplayLine()}\n$sw")
            }
        }

        JavaRunResult(
            compileSuccess = true,
            exitCode = runExitCode,
            compileTimeMs = compileDuration,
            executionTimeMs = System.currentTimeMillis() - execStart,
            diagnostics = diagnostics + runtimeDiagnostics,
        )
    }

    fun stop() {
        activeBridge?.requestStop()
        activeWorkerThread?.interrupt()
    }

    private fun runFallbackInterpreter(
        projectDir: File,
        javaFiles: List<File>,
        preferredEntryRelativePath: String,
        bridge: ConsoleStreamBridge,
    ): JavaFallbackInterpreter.InterpResult {
        var result: JavaFallbackInterpreter.InterpResult? = null
        val group = ThreadGroup("CodeX-Java-Interp-${System.nanoTime()}")
        val worker = Thread(
            group,
            {
                result = fallbackInterpreter.execute(projectDir, javaFiles, preferredEntryRelativePath, bridge)
            },
            "CodeX-Java-Interp",
        )
        activeWorkerThread = worker
        worker.start()
        try {
            worker.join()
        } catch (_: InterruptedException) {
            bridge.requestStop()
            worker.interrupt()
        } finally {
            activeWorkerThread = null
        }
        return result ?: JavaFallbackInterpreter.InterpResult(false, 130, 0L, emptyList())
    }

    private fun isUnsupportedJaninoMessage(message: String?): Boolean {
        val lower = message?.lowercase().orEmpty()
        return lower.contains("not yet implemented") ||
            lower.contains("lambda") ||
            lower.contains("method reference") ||
            lower.contains("nyiy") ||
            lower.contains("not supported by janino")
    }

    private fun toDiagnostic(
        projectDir: File,
        fallbackRelativePath: String,
        location: Location?,
        message: String,
        isError: Boolean,
    ): DiagnosticMarker {
        val parsedFallback = if (location == null || location.lineNumber <= 0) {
            ErrorLineParser.parseError(message, fallbackRelativePath)
        } else {
            null
        }
        val rawPath = location?.fileName
        val rel = if (!rawPath.isNullOrBlank()) {
            try {
                File(rawPath).relativeTo(projectDir).path.replace('\\', '/')
            } catch (_: Throwable) {
                rawPath.substringAfterLast('/')
            }
        } else {
            parsedFallback?.relativePath?.ifBlank { fallbackRelativePath } ?: fallbackRelativePath
        }
        val line = (location?.lineNumber ?: parsedFallback?.line ?: 1).coerceAtLeast(1)
        val col = (location?.columnNumber ?: parsedFallback?.column ?: 1).coerceAtLeast(1)
        return DiagnosticMarker(
            relativePath = rel,
            line = line,
            column = col,
            message = message.trim(),
            isError = isError,
        )
    }

    private fun formatDiagnosticLine(marker: DiagnosticMarker): String {
        return if (marker.isError) {
            "Error on Line ${marker.line}: ${marker.message} (${marker.relativePath}:${marker.column})"
        } else {
            "${marker.relativePath}:${marker.line}:${marker.column}: Warning: ${marker.message}"
        }
    }

    private fun createRuntimeClassLoader(dexBytes: ByteArray, classesDir: File): ClassLoader {
        // In Robolectric JVM unit tests, Android ART's InMemoryDexClassLoader is unavailable,
        // so fall back to URLClassLoader ONLY inside Robolectric test environment.
        val isRobolectric = Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
        return if (isRobolectric) {
            URLClassLoader(arrayOf(classesDir.toURI().toURL()), javaClass.classLoader)
        } else {
            InMemoryDexClassLoader(ByteBuffer.wrap(dexBytes), javaClass.classLoader)
        }
    }

    private fun collectSourceRoots(projectDir: File, javaFiles: List<File>): List<File> {
        val roots = linkedSetOf(projectDir)
        val srcFolder = File(projectDir, "src")
        if (srcFolder.isDirectory) roots.add(srcFolder)
        javaFiles.forEach { file ->
            file.parentFile?.let { roots.add(it) }
        }
        return roots.toList()
    }

    private fun resolveCandidateMainClasses(
        projectDir: File,
        classesDir: File,
        preferredEntryRelativePath: String,
    ): List<String> {
        val result = linkedSetOf<String>()
        val preferredFile = File(projectDir, preferredEntryRelativePath)
        if (preferredFile.exists() && preferredFile.extension.equals("java", ignoreCase = true)) {
            extractPackageName(preferredFile)?.let { pkg ->
                val cls = preferredFile.nameWithoutExtension
                result.add(if (pkg.isEmpty()) cls else "$pkg.$cls")
            }
        }

        classesDir.walkTopDown()
            .filter { it.isFile && it.extension == "class" && !it.name.contains('$') }
            .forEach { classFile ->
                val rel = classFile.relativeTo(classesDir).path
                    .removeSuffix(".class")
                    .replace(File.separatorChar, '.')
                result.add(rel)
            }
        return result.toList()
    }

    private fun extractPackageName(javaFile: File): String? {
        return try {
            val text = javaFile.readText(Charsets.UTF_8)
            val match = Regex("""^\s*package\s+([a-zA-Z_][\w.]*)\s*;""", RegexOption.MULTILINE).find(text)
            match?.groupValues?.getOrNull(1).orEmpty()
        } catch (_: Throwable) {
            null
        }
    }

    private fun findMainMethod(classLoader: ClassLoader, candidates: List<String>): Method? {
        for (fqcn in candidates) {
            try {
                val clazz = classLoader.loadClass(fqcn)
                val m = clazz.getMethod("main", Array<String>::class.java)
                if (Modifier.isStatic(m.modifiers) && Modifier.isPublic(m.modifiers)) {
                    m.isAccessible = true
                    return m
                }
            } catch (_: Throwable) {
            }
        }
        return null
    }
}
