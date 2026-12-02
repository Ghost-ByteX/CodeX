package com.codex.offlineide

import android.content.Context
import android.net.Uri
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.codex.offlineide.data.local.db.CodeXDatabase
import com.codex.offlineide.data.model.CompilationStatus
import com.codex.offlineide.data.model.ConsoleLine
import com.codex.offlineide.data.model.ConsoleLineType
import com.codex.offlineide.data.model.DiagnosticMarker
import com.codex.offlineide.data.model.EditorThemeOption
import com.codex.offlineide.data.model.ExecutionSummary
import com.codex.offlineide.data.model.IdeSettings
import com.codex.offlineide.data.model.ProjectLanguage
import com.codex.offlineide.data.repository.ProjectRepository
import com.codex.offlineide.data.templates.ProjectTemplates
import com.codex.offlineide.engine.common.CodeFormatter
import com.codex.offlineide.engine.common.ConsoleStreamBridge
import com.codex.offlineide.engine.common.ExecutionOutputListener
import com.codex.offlineide.engine.java.JavaExecutionEngine
import com.codex.offlineide.ui.components.CodeXEditorColorScheme
import com.codex.offlineide.ui.components.ConsolePanel
import com.codex.offlineide.ui.components.ProjectTreeDrawer
import com.codex.offlineide.ui.components.fileAccentColor
import com.codex.offlineide.ui.screens.HomeDashboardScreen
import com.codex.offlineide.ui.screens.SettingsAndAboutScreen
import com.codex.offlineide.ui.theme.CodeXColors
import com.codex.offlineide.ui.theme.CodeXTheme
import com.codex.offlineide.ui.viewmodel.HomeUiState
import com.codex.offlineide.ui.viewmodel.IdeViewModel
import com.codex.offlineide.ui.viewmodel.SettingsViewModel
import io.github.rosemoe.sora.widget.schemes.EditorColorScheme
import java.io.File
import java.io.FileInputStream
import java.util.zip.ZipInputStream
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CodeXIdeRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun appMetadataAndDeveloperCreditStringsArePresent() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("CodeX Offline IDE", context.getString(R.string.app_name))
        assertEquals("Developed by Emon", context.getString(R.string.developer_credit_short))
        assertEquals("Developed By Emon", context.getString(R.string.developer_credit_full))
        assertEquals("© 2026 CodeX Offline IDE. All Rights Reserved.", context.getString(R.string.copyright_notice))
    }

    @Test
    fun homeDashboardRendersLanguageCardsAndDeveloperCredit() {
        composeRule.setContent {
            CodeXTheme(settings = IdeSettings()) {
                HomeDashboardScreen(
                    state = HomeUiState(),
                    onSearchChange = {},
                    onNewProjectClick = {},
                    onOpenSafProjectClick = {},
                    onOpenAllFiles = {},
                    onOpenSettings = {},
                    onOpenProject = {},
                    onTogglePin = {},
                    onDuplicateProject = {},
                    onExportProjectZip = {},
                    onDeleteProject = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("CodeX").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_export_full_zip").assertIsDisplayed()
        composeRule.onNodeWithTag("create_java_card").assertIsDisplayed()
        composeRule.onNodeWithTag("create_python_card").assertIsDisplayed()
        composeRule.onNodeWithTag("create_html_card").assertIsDisplayed()
        composeRule.onNodeWithTag("create_css_card").assertIsDisplayed()
        composeRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("home_developer_credit"))
        composeRule.onNodeWithTag("home_developer_credit").assertIsDisplayed()
    }

    @Test
    fun settingsAndAboutRendersDeveloperProfileCard() {
        val app = ApplicationProvider.getApplicationContext<CodeXApplication>()
        val vm = SettingsViewModel(app)
        composeRule.setContent {
            CodeXTheme(settings = IdeSettings()) {
                SettingsAndAboutScreen(
                    settings = IdeSettings(),
                    viewModel = vm,
                    onExportBackup = {},
                    onRestoreBackup = {},
                    onOpenOfflineDocs = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_about_list")
            .performScrollToNode(hasTestTag("export_full_source_zip_button"))
        composeRule.onNodeWithTag("export_full_source_zip_button").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_about_list")
            .performScrollToNode(hasTestTag("about_developer_card"))
        composeRule.onNodeWithTag("about_developer_card").assertIsDisplayed()
        composeRule.onNodeWithText("Developed By Emon").assertIsDisplayed()
        composeRule.onNodeWithText("Emon • Android App Developer").assertIsDisplayed()
        composeRule.onNodeWithText("© 2026 CodeX Offline IDE. All Rights Reserved.").assertIsDisplayed()
    }

    @Test
    fun javaOfflineCompilerCompilesAndExecutesHelloWorldAndMultiClass() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val engine = JavaExecutionEngine(context)

            val tempProject = File(context.cacheDir, "java_test_${System.currentTimeMillis()}").apply {
                deleteRecursively()
                mkdirs()
            }
            File(tempProject, "Main.java").writeText(
                """
                public class Main {
                    public static void main(String[] args) {
                        System.out.println("Hello from CodeX");
                        System.out.println("Sum=" + Helper.add(19, 23));
                    }
                }
                """.trimIndent(),
            )
            File(tempProject, "Helper.java").writeText(
                """
                public class Helper {
                    public static int add(int a, int b) {
                        return a + b;
                    }
                }
                """.trimIndent(),
            )

            val stdoutBuffer = StringBuilder()
            val stderrBuffer = StringBuilder()
            val bridge = ConsoleStreamBridge(
                object : ExecutionOutputListener {
                    override fun onStdout(text: String) { stdoutBuffer.append(text) }
                    override fun onStderr(text: String) { stderrBuffer.append(text) }
                    override fun onWaitingForInput(waiting: Boolean, prompt: String) {}
                },
            )

            val result = engine.compileAndRun(tempProject, "Main.java", bridge)
            assertTrue("Java compile failed: $stderrBuffer", result.compileSuccess)
            assertEquals(0, result.exitCode)
            assertTrue(File(tempProject, ".codex_build/classes.dex").exists())
            assertTrue(stdoutBuffer.toString().contains("Hello from CodeX"))
            assertTrue(stdoutBuffer.toString().contains("Sum=42"))

            tempProject.deleteRecursively()
        }
    }

    @Test
    fun javaCompilerReportsLineDiagnosticsOnSyntaxError() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val engine = JavaExecutionEngine(context)

            val tempProject = File(context.cacheDir, "java_err_test_${System.currentTimeMillis()}").apply {
                deleteRecursively()
                mkdirs()
            }
            File(tempProject, "Main.java").writeText(
                """
                public class Main {
                    public static void main(String[] args) {
                        System.out.println(missingVar);
                    }
                }
                """.trimIndent(),
            )

            val stderrBuffer = StringBuilder()
            val bridge = ConsoleStreamBridge(
                object : ExecutionOutputListener {
                    override fun onStdout(text: String) {}
                    override fun onStderr(text: String) { stderrBuffer.append(text) }
                    override fun onWaitingForInput(waiting: Boolean, prompt: String) {}
                },
            )

            val result = engine.compileAndRun(tempProject, "Main.java", bridge)
            assertFalse(result.compileSuccess)
            assertEquals(1, result.exitCode)
            assertTrue(result.diagnostics.isNotEmpty())
            assertEquals(3, result.diagnostics.first().line)

            tempProject.deleteRecursively()
        }
    }

    @Test
    fun projectPersistenceSaveReopenAndFileTreeCrudWorkOffline() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val db = CodeXDatabase.getInstance(context)
            val repo = ProjectRepository(context, db.projectDao())

            val htmlTemplate = ProjectTemplates.templatesFor(ProjectLanguage.HTML).first()
            val created = repo.createProject("OfflinePortfolio", ProjectLanguage.HTML, htmlTemplate)
            val reopened = repo.getProjectById(created.id)
            assertNotNull(reopened)
            assertEquals("OfflinePortfolio", reopened?.name)

            val projDir = File(created.rootPath)
            repo.writeTextFile(created.id, projDir, "styles.css", "body { background: #10131D; color: #A78BFA; }")
            val cssRead = repo.readTextFile(projDir, "styles.css")
            assertTrue(cssRead.contains("#A78BFA"))

            val searchHits = repo.searchInProject(projDir, "#A78BFA")
            assertTrue(searchHits.any { it.relativePath == "styles.css" })

            val formatted = CodeFormatter.format("public class A{void f(){int x=1;}}", "A.java", 4)
            assertTrue(formatted.contains("    void f() {"))

            repo.deleteProject(created.id)
        }
    }

    @Test
    fun javaMultiPackageClassProjectTemplateCompilesAndRunsOffline() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val engine = JavaExecutionEngine(context)
            val template = ProjectTemplates.findById("java_class_project")!!

            val tempProject = File(context.cacheDir, "java_pkg_test_${System.currentTimeMillis()}").apply {
                deleteRecursively()
                mkdirs()
            }
            template.files.forEach { (rel, content) ->
                val f = File(tempProject, rel)
                f.parentFile?.mkdirs()
                f.writeText(content)
            }

            val stdoutBuffer = StringBuilder()
            val stderrBuffer = StringBuilder()
            val bridge = ConsoleStreamBridge(
                object : ExecutionOutputListener {
                    override fun onStdout(text: String) { stdoutBuffer.append(text) }
                    override fun onStderr(text: String) { stderrBuffer.append(text) }
                    override fun onWaitingForInput(waiting: Boolean, prompt: String) {}
                },
            )

            val result = engine.compileAndRun(tempProject, template.entryFile, bridge)
            assertTrue("Multi-package Java compile failed: $stderrBuffer", result.compileSuccess)
            assertEquals(0, result.exitCode)
            assertTrue(stdoutBuffer.toString().contains("Amina -> 94"))
            assertTrue(stdoutBuffer.toString().contains("Average Score: 91.0"))

            tempProject.deleteRecursively()
        }
    }

    @Test
    fun exportAllSourceZipPackagesAllProjectsWithoutBuildArtifacts() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val db = CodeXDatabase.getInstance(context)
            val repo = ProjectRepository(context, db.projectDao())

            val javaTemplate = ProjectTemplates.templatesFor(ProjectLanguage.JAVA).first()
            val pyTemplate = ProjectTemplates.templatesFor(ProjectLanguage.PYTHON).first()
            val javaProj = repo.createProject("ZipJavaApp", ProjectLanguage.JAVA, javaTemplate)
            val pyProj = repo.createProject("ZipPythonApp", ProjectLanguage.PYTHON, pyTemplate)

            val buildArtifactDir = File(javaProj.rootPath, ".codex_build").apply { mkdirs() }
            File(buildArtifactDir, "temp.dex").writeText("ignored-dex-bytes")

            val outZip = File(context.cacheDir, "codex_all_source_test_${System.currentTimeMillis()}.zip")
            try {
                val count = repo.exportAllSourceZip(Uri.fromFile(outZip))
                assertTrue(count >= 2)
                assertTrue(outZip.exists() && outZip.length() > 0L)

                val entries = mutableListOf<String>()
                ZipInputStream(FileInputStream(outZip)).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        entries.add(entry.name)
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }

                assertTrue("Expected Java source in ZIP: $entries", entries.any { it.startsWith("ZipJavaApp/") && it.endsWith(".java") })
                assertTrue("Expected Python source in ZIP: $entries", entries.any { it.startsWith("ZipPythonApp/") && it.endsWith(".py") })
                assertFalse("Build artifacts must be excluded: $entries", entries.any { it.contains(".codex_build") })
            } finally {
                outZip.delete()
                repo.deleteProject(javaProj.id)
                repo.deleteProject(pyProj.id)
            }
        }
    }

    @Test
    fun createFileAndCreateFolderDoNotCrashEvenWithSpacesNoExtOrSubfolders() {
        runBlocking {
            val app = ApplicationProvider.getApplicationContext<CodeXApplication>()
            val repo = app.projectRepository
            val javaTemplate = ProjectTemplates.templatesFor(ProjectLanguage.JAVA).first()
            val proj = repo.createProject("CreateSafetyApp", ProjectLanguage.JAVA, javaTemplate)

            val vm = IdeViewModel(app)
            vm.loadProject(proj.id)
            repeat(20) {
                ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
                if (vm.state.value.project != null) return@repeat
                delay(25L)
            }
            assertNotNull(vm.state.value.project)

            val paths = listOf("Helper.java", "my notes.txt", "README", "utils/Sub Helper.java")
            paths.forEach { rel ->
                vm.createFile(rel)
                repeat(40) {
                    ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
                    val s = vm.state.value
                    if (s.allFiles.any { it.relativePath == rel } && s.activeTabPath == rel) return@repeat
                    delay(25L)
                }
                assertTrue("Tree missing $rel", vm.state.value.allFiles.any { it.relativePath == rel })
                assertEquals(rel, vm.state.value.activeTabPath)
            }

            vm.createFolder("models/v2 folder")
            repeat(20) {
                ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
                if (vm.state.value.fileTree.any { it.relativePath == "models" }) return@repeat
                delay(25L)
            }
            assertTrue(File(proj.rootPath, "models/v2 folder").isDirectory)
            assertTrue(vm.state.value.fileTree.any { it.relativePath == "models" })

            repo.deleteProject(proj.id)
        }
    }

    @Test
    fun projectTreeDrawerNewFileDialogConfirmsSafely() {
        var createdPath: String? = null
        composeRule.setContent {
            CodeXTheme(settings = IdeSettings()) {
                ProjectTreeDrawer(
                    projectName = "Demo",
                    tree = emptyList(),
                    activeFilePath = null,
                    onOpenFile = {},
                    onCreateFile = { createdPath = it },
                    onCreateFolder = {},
                    onRenameEntry = { _, _ -> },
                    onDuplicateEntry = {},
                    onCopyOrMoveEntry = { _, _, _ -> },
                    onDeleteEntry = {},
                    onImportFile = {},
                    onExportFile = {},
                )
            }
        }
        composeRule.onNodeWithTag("tree_new_file_button").performClick()
        composeRule.onNode(hasSetTextAction()).performTextInput("Helper.java")
        composeRule.onNodeWithText("Confirm").performClick()
        composeRule.waitForIdle()
        assertEquals("Helper.java", createdPath)
    }

    @Test
    fun syntaxHighlightColorSchemeAndFileAccentColorsUseCodeXColors() {
        val darkScheme = CodeXEditorColorScheme(EditorThemeOption.CODEX_OBSIDIAN)
        assertEquals(CodeXColors.PrimaryPurple.toArgb(), darkScheme.getColor(EditorColorScheme.KEYWORD))
        assertEquals(CodeXColors.SuccessGreen.toArgb(), darkScheme.getColor(EditorColorScheme.LITERAL))
        assertEquals(CodeXColors.TextMuted.toArgb(), darkScheme.getColor(EditorColorScheme.COMMENT))
        assertEquals(CodeXColors.WarningAmber.toArgb(), darkScheme.getColor(EditorColorScheme.ANNOTATION))
        assertNotEquals(
            darkScheme.getColor(EditorColorScheme.TEXT_NORMAL),
            darkScheme.getColor(EditorColorScheme.KEYWORD),
        )

        assertEquals(CodeXColors.PythonYellow, fileAccentColor("main.py"))
        assertEquals(CodeXColors.JavaOrange, fileAccentColor("Helper.java"))
        assertEquals(CodeXColors.HtmlCoral, fileAccentColor("index.html"))
        assertEquals(CodeXColors.CssCyan, fileAccentColor("styles.css"))
        assertEquals(CodeXColors.WarningAmber, fileAccentColor("app.js"))
        assertEquals(CodeXColors.SuccessGreen, fileAccentColor("data.json"))
    }

    @Test
    fun javaRuntimeExceptionAndConsoleBannerReportExactErrorLine() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val engine = JavaExecutionEngine(context)
            val tempProject = File(context.cacheDir, "java_rt_err_${System.currentTimeMillis()}").apply {
                deleteRecursively()
                mkdirs()
            }
            File(tempProject, "Main.java").writeText(
                """
                public class Main {
                    public static void main(String[] args) {
                        int a = 5;
                        int b = a / 0;
                        System.out.println(b);
                    }
                }
                """.trimIndent(),
            )
            val stderrBuffer = StringBuilder()
            val bridge = ConsoleStreamBridge(
                object : ExecutionOutputListener {
                    override fun onStdout(text: String) {}
                    override fun onStderr(text: String) { stderrBuffer.append(text) }
                    override fun onWaitingForInput(waiting: Boolean, prompt: String) {}
                },
            )
            val result = engine.compileAndRun(tempProject, "Main.java", bridge)
            assertTrue(result.compileSuccess)
            assertEquals(1, result.exitCode)
            assertTrue("Expected runtime diagnostic line 4, got ${result.diagnostics}", result.diagnostics.any { it.line == 4 })
            assertTrue("Expected 'Error on Line 4:' in stderr: $stderrBuffer", stderrBuffer.toString().contains("Error on Line 4:"))
            tempProject.deleteRecursively()
        }

        var jumpedLine = -1
        composeRule.setContent {
            CodeXTheme(settings = IdeSettings()) {
                ConsolePanel(
                    lines = listOf(
                        ConsoleLine(1L, "Error on Line 4: ArithmeticException: / by zero\n", ConsoleLineType.STDERR),
                    ),
                    summary = ExecutionSummary(status = CompilationStatus.ERROR, exitCode = 1),
                    isWaitingForInput = false,
                    inputPrompt = "",
                    onRun = {},
                    onStop = {},
                    onClear = {},
                    onSubmitInput = {},
                    diagnostics = listOf(DiagnosticMarker("Main.java", 4, 1, "ArithmeticException: / by zero", true)),
                    onJumpToLine = { jumpedLine = it },
                )
            }
        }
        composeRule.onNodeWithTag("console_error_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("console_error_banner").performClick()
        composeRule.waitForIdle()
        assertEquals(4, jumpedLine)
    }

    @Test
    fun consolePanelRendersAnsiWithoutRawEscapeTextAndPreservesCompletedStatus() {
        composeRule.setContent {
            CodeXTheme(settings = IdeSettings()) {
                ConsolePanel(
                    lines = listOf(
                        ConsoleLine(1L, "\u001B[92m Hello\u001B[0m\n", ConsoleLineType.STDOUT),
                        ConsoleLine(2L, "\u001B[91m Alert\u001B[0m\n", ConsoleLineType.STDOUT),
                        ConsoleLine(3L, "Execution completed with exit code 0\n", ConsoleLineType.SUCCESS),
                    ),
                    summary = ExecutionSummary(
                        status = CompilationStatus.SUCCESS,
                        executionTimeMs = 18L,
                        exitCode = 0,
                    ),
                    isWaitingForInput = false,
                    inputPrompt = "",
                    onRun = {},
                    onStop = {},
                    onClear = {},
                    onSubmitInput = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText(" Hello").assertIsDisplayed()
        composeRule.onNodeWithText(" Alert").assertIsDisplayed()
        composeRule.onNodeWithText("[92m", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("[91m", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("[0m", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("Completed").assertIsDisplayed()
        composeRule.onNodeWithText("exit 0").assertIsDisplayed()
        composeRule.onNodeWithText("Execution completed with exit code 0").assertIsDisplayed()
    }
}
