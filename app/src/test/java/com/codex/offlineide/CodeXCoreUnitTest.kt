package com.codex.offlineide

import com.codex.offlineide.data.model.ProjectLanguage
import com.codex.offlineide.data.templates.ProjectTemplates
import com.codex.offlineide.engine.common.CodeFormatter
import com.codex.offlineide.engine.common.ConsoleStreamBridge
import com.codex.offlineide.engine.common.ExecutionOutputListener
import com.codex.offlineide.engine.java.JavaFallbackInterpreter
import java.io.File
import java.net.URLClassLoader
import java.nio.charset.StandardCharsets
import org.codehaus.janino.Compiler as JaninoCompiler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CodeXCoreUnitTest {

    @Test
    fun janinoAndDalvikDxCompileAndExecuteHelloFromCodeX() {
        val tempDir = File(System.getProperty("java.tmpdir") ?: System.getProperty("java.io.tmpdir"), "codex_jvm_test_${System.currentTimeMillis()}").apply {
            deleteRecursively()
            mkdirs()
        }
        val classesDir = File(tempDir, "classes").apply { mkdirs() }
        val dexFile = File(tempDir, "classes.dex")

        val mainJava = File(tempDir, "Main.java")
        mainJava.writeText(
            """
            public class Main {
                public static String greeting() {
                    return "Hello from CodeX";
                }
                public static void main(String[] args) {
                    System.out.println(greeting());
                }
            }
            """.trimIndent(),
        )

        val stubsJar = File("src/main/assets/java_stubs.jar")
            .takeIf { it.exists() } ?: File("app/src/main/assets/java_stubs.jar")
        assertTrue("java_stubs.jar must exist in assets", stubsJar.exists())

        val compiler = JaninoCompiler().apply {
            setSourceVersion(8)
            setTargetVersion(8)
            setSourceCharset(StandardCharsets.UTF_8)
            setBootClassPath(arrayOf(stubsJar))
            setClassPath(arrayOf(stubsJar))
            setSourcePath(arrayOf(tempDir))
            setDestinationDirectory(classesDir, false)
        }
        val ok = compiler.compile(arrayOf(mainJava))
        assertTrue("Janino compile failed", ok)

        val dxArgs = com.android.dx.command.dexer.Main.Arguments().apply {
            outName = dexFile.absolutePath
            strictNameCheck = false
            fileNames = arrayOf(classesDir.absolutePath)
        }
        val dxCode = com.android.dx.command.dexer.Main.run(dxArgs)
        assertEquals(0, dxCode)
        assertTrue("DEX output should be generated", dexFile.exists() && dexFile.length() > 0L)

        val loader = URLClassLoader(arrayOf(classesDir.toURI().toURL()), javaClass.classLoader)
        val mainClass = loader.loadClass("Main")
        val greeting = mainClass.getMethod("greeting").invoke(null) as String
        assertEquals("Hello from CodeX", greeting)

        tempDir.deleteRecursively()
    }

    @Test
    fun javaFallbackInterpreterExecutesHelloAndInteractiveScanner() {
        val tempDir = File(System.getProperty("java.io.tmpdir"), "codex_interp_${System.currentTimeMillis()}").apply {
            deleteRecursively()
            mkdirs()
        }
        val mainJava = File(tempDir, "Main.java")
        mainJava.writeText(
            """
            import java.util.Scanner;
            public class Main {
                public static void main(String[] args) {
                    System.out.println("Hello from CodeX");
                    Scanner sc = new Scanner(System.in);
                    int a = sc.nextInt();
                    int b = sc.nextInt();
                    System.out.println("Sum=" + Calculator.add(a, b));
                }
            }
            """.trimIndent(),
        )
        val helperJava = File(tempDir, "Calculator.java")
        helperJava.writeText(
            """
            public class Calculator {
                public static int add(int x, int y) {
                    return x + y;
                }
            }
            """.trimIndent(),
        )

        val stdout = StringBuilder()
        val stderr = StringBuilder()
        val bridge = ConsoleStreamBridge(
            object : ExecutionOutputListener {
                override fun onStdout(text: String) { stdout.append(text) }
                override fun onStderr(text: String) { stderr.append(text) }
                override fun onWaitingForInput(waiting: Boolean, prompt: String) {}
            },
        )
        bridge.submitInput("19 23")

        val res = JavaFallbackInterpreter().execute(tempDir, listOf(mainJava, helperJava), "Main.java", bridge)
        assertTrue("Interpreter failed: $stderr", res.success)
        assertEquals(0, res.exitCode)
        assertTrue(stdout.toString().contains("Hello from CodeX"))
        assertTrue(stdout.toString().contains("Sum=42"))

        tempDir.deleteRecursively()
    }

    @Test
    fun allFourLanguageTemplatesAndFormatterAreValid() {
        ProjectLanguage.entries.forEach { lang ->
            val templates = ProjectTemplates.templatesFor(lang)
            assertTrue("Missing templates for $lang", templates.isNotEmpty())
        }
        val pyHello = ProjectTemplates.findById("py_hello")!!
        assertTrue(pyHello.files["main.py"]!!.contains("Hello from CodeX"))

        val javaHello = ProjectTemplates.findById("java_hello")!!
        assertTrue(javaHello.files["Main.java"]!!.contains("Hello from CodeX"))

        val htmlBlank = ProjectTemplates.findById("html_blank")!!
        assertTrue(htmlBlank.files["index.html"]!!.contains("Hello from CodeX"))
        assertTrue(htmlBlank.files["styles.css"]!!.contains("#10131D"))

        val cssLab = ProjectTemplates.findById("css_lab")!!
        assertTrue(cssLab.files["styles.css"]!!.contains("#A78BFA"))

        val formatted = CodeFormatter.format("body{color:#A78BFA;}", "styles.css", 2)
        assertTrue(formatted.contains("  color:#A78BFA;"))
    }

    @Test
    fun consoleStreamBridgeDeliversInteractiveInputAndStopsCleanly() {
        val out = StringBuilder()
        val bridge = ConsoleStreamBridge(
            object : ExecutionOutputListener {
                override fun onStdout(text: String) { out.append(text) }
                override fun onStderr(text: String) {}
                override fun onWaitingForInput(waiting: Boolean, prompt: String) {}
            },
        )
        bridge.submitInput("42")
        assertEquals("42", bridge.readInput("Number: "))
        bridge.requestStop()
        assertEquals(null, bridge.readInput("After stop: "))
    }
}
