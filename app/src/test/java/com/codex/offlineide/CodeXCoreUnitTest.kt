package com.codex.offlineide

import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import com.codex.offlineide.data.model.CodeLanguageScope
import com.codex.offlineide.data.model.ProjectLanguage
import com.codex.offlineide.data.templates.ProjectTemplates
import com.codex.offlineide.engine.common.CodeFormatter
import com.codex.offlineide.engine.common.ConsoleStreamBridge
import com.codex.offlineide.engine.common.ErrorLineParser
import com.codex.offlineide.engine.common.ExecutionOutputListener
import com.codex.offlineide.engine.java.JavaFallbackInterpreter
import com.codex.offlineide.ui.components.AnsiOutputParser
import com.codex.offlineide.ui.components.AnsiStyleState
import com.codex.offlineide.ui.components.CodeXSyntaxHighlighter
import com.codex.offlineide.ui.components.SyntaxTokenType
import com.codex.offlineide.ui.theme.CodeXColors
import java.io.File
import java.net.URLClassLoader
import java.nio.charset.StandardCharsets
import org.codehaus.janino.Compiler as JaninoCompiler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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

    @Test
    fun syntaxHighlighterTokenizesAllRequiredLanguages() {
        val pyTokens = CodeXSyntaxHighlighter.tokenize(
            "# comment\ndef solve(x):\n    return \"ok\", 42\n",
            CodeLanguageScope.PYTHON,
        )
        assertTrue(pyTokens.any { it.type == SyntaxTokenType.COMMENT })
        assertTrue(pyTokens.any { it.type == SyntaxTokenType.KEYWORD })
        assertTrue(pyTokens.any { it.type == SyntaxTokenType.STRING })
        assertTrue(pyTokens.any { it.type == SyntaxTokenType.NUMBER })
        assertTrue(pyTokens.any { it.type == SyntaxTokenType.FUNCTION })

        val javaTokens = CodeXSyntaxHighlighter.tokenize(
            "// note\npublic class Main { int n = 7; String s = \"hi\"; }",
            CodeLanguageScope.JAVA,
        )
        assertTrue(javaTokens.any { it.type == SyntaxTokenType.COMMENT })
        assertTrue(javaTokens.any { it.type == SyntaxTokenType.KEYWORD })
        assertTrue(javaTokens.any { it.type == SyntaxTokenType.NUMBER })
        assertTrue(javaTokens.any { it.type == SyntaxTokenType.STRING })
        assertTrue(javaTokens.any { it.type == SyntaxTokenType.TYPE })

        val htmlTokens = CodeXSyntaxHighlighter.tokenize(
            "<!-- header -->\n<div class=\"card\">Hello</div>",
            CodeLanguageScope.HTML,
        )
        assertTrue(htmlTokens.any { it.type == SyntaxTokenType.COMMENT })
        assertTrue(htmlTokens.any { it.type == SyntaxTokenType.TAG })
        assertTrue(htmlTokens.any { it.type == SyntaxTokenType.ATTRIBUTE })
        assertTrue(htmlTokens.any { it.type == SyntaxTokenType.STRING })

        val cssTokens = CodeXSyntaxHighlighter.tokenize(
            "/* theme */\n.card { color: #A78BFA; padding: 16px; }",
            CodeLanguageScope.CSS,
        )
        assertTrue(cssTokens.any { it.type == SyntaxTokenType.COMMENT })
        assertTrue(cssTokens.any { it.type == SyntaxTokenType.ATTRIBUTE })
        assertTrue(cssTokens.any { it.type == SyntaxTokenType.NUMBER })

        val jsTokens = CodeXSyntaxHighlighter.tokenize(
            "// js\nconst total = 99;\nconsole.log(\"done\");",
            CodeLanguageScope.JAVASCRIPT,
        )
        assertTrue(jsTokens.any { it.type == SyntaxTokenType.COMMENT })
        assertTrue(jsTokens.any { it.type == SyntaxTokenType.KEYWORD })
        assertTrue(jsTokens.any { it.type == SyntaxTokenType.NUMBER })
        assertTrue(jsTokens.any { it.type == SyntaxTokenType.STRING })

        val jsonTokens = CodeXSyntaxHighlighter.tokenize(
            "{\n  \"name\": \"CodeX\",\n  \"count\": 3,\n  \"ok\": true\n}",
            CodeLanguageScope.JSON,
        )
        assertTrue(jsonTokens.any { it.type == SyntaxTokenType.ATTRIBUTE })
        assertTrue(jsonTokens.any { it.type == SyntaxTokenType.STRING })
        assertTrue(jsonTokens.any { it.type == SyntaxTokenType.NUMBER })
        assertTrue(jsonTokens.any { it.type == SyntaxTokenType.KEYWORD })
    }

    @Test
    fun errorLineParserExtractsJavaPythonAndFallbackMessagesSafely() {
        val pyTrace = """
            Traceback (most recent call last):
              File "/data/user/0/proj/main.py", line 7, in <module>
                print(1 / 0)
            ZeroDivisionError: division by zero
        """.trimIndent()
        val parsedPy = ErrorLineParser.parseError(pyTrace, "main.py")
        assertNotNull(parsedPy)
        assertEquals(7, parsedPy?.line)
        assertEquals("Error on Line 7: ZeroDivisionError: division by zero", parsedPy?.toDisplayLine())

        val javaStack = """
            java.lang.ArithmeticException: / by zero
                at Main.main(Main.java:5)
        """.trimIndent()
        val parsedJava = ErrorLineParser.parseError(javaStack, "Main.java")
        assertNotNull(parsedJava)
        assertEquals(5, parsedJava?.line)
        assertEquals("Error on Line 5: java.lang.ArithmeticException: / by zero", parsedJava?.toDisplayLine())

        val noLine = ErrorLineParser.parseError("Fatal runtime failure without trace", "Main.java")
        assertNotNull(noLine)
        assertEquals(0, noLine?.line)
        assertEquals("Fatal runtime failure without trace", noLine?.toDisplayLine())
    }

    @Test
    fun javaFallbackInterpreterReportsErrorLineOnRuntimeException() {
        val tempDir = File(System.getProperty("java.io.tmpdir"), "codex_interp_err_${System.currentTimeMillis()}").apply {
            deleteRecursively()
            mkdirs()
        }
        val mainJava = File(tempDir, "Main.java")
        mainJava.writeText(
            """
            public class Main {
                public static void main(String[] args) {
                    int x = 10;
                    int y = x / 0;
                    System.out.println(y);
                }
            }
            """.trimIndent(),
        )

        val stderr = StringBuilder()
        val bridge = ConsoleStreamBridge(
            object : ExecutionOutputListener {
                override fun onStdout(text: String) {}
                override fun onStderr(text: String) { stderr.append(text) }
                override fun onWaitingForInput(waiting: Boolean, prompt: String) {}
            },
        )
        val res = JavaFallbackInterpreter().execute(tempDir, listOf(mainJava), "Main.java", bridge)
        assertFalse(res.success)
        assertEquals(1, res.exitCode)
        assertTrue(res.diagnostics.isNotEmpty())
        assertEquals(4, res.diagnostics.first().line)
        assertTrue(stderr.toString().contains("Error on Line 4:"))

        tempDir.deleteRecursively()
    }

    @Test
    fun ansiOutputParserRendersColorsStripsEscapeSequencesAndTracksMultiLineState() {
        val greenHello = AnsiOutputParser.parseToAnnotatedString("\u001B[92m Hello\u001B[0m")
        assertEquals(" Hello", greenHello.text)
        assertFalse(greenHello.text.contains("[92m"))
        assertFalse(greenHello.text.contains('\u001B'))
        assertTrue(greenHello.spanStyles.any { it.item.color == CodeXColors.SuccessGreen })

        val styled = AnsiOutputParser.parseToAnnotatedString(
            "\u001B[1;3;4;91mError\u001B[0m normal \u001B[2J\u001B[K\u001B[94mBlue",
        )
        assertEquals("Error normal Blue", styled.text)
        assertTrue(
            styled.spanStyles.any {
                it.start == 0 &&
                    it.end == 5 &&
                    it.item.color == CodeXColors.ErrorRose &&
                    it.item.fontWeight == FontWeight.Bold &&
                    it.item.fontStyle == FontStyle.Italic &&
                    it.item.textDecoration == TextDecoration.Underline
            },
        )
        assertTrue(
            styled.spanStyles.any {
                it.start == 13 &&
                    it.end == 17 &&
                    it.item.color == CodeXColors.AccentBlue
            },
        )

        val (line1, midState) = AnsiOutputParser.parseLine("\u001B[92m Hello", initialState = AnsiStyleState())
        assertEquals(" Hello", line1.text)
        assertEquals(CodeXColors.SuccessGreen, midState.foreground)
        val (line2, endState) = AnsiOutputParser.parseLine("World\u001B[0m plain", initialState = midState)
        assertEquals("World plain", line2.text)
        assertTrue(line2.spanStyles.any { it.start == 0 && it.end == 5 && it.item.color == CodeXColors.SuccessGreen })
        assertTrue(endState.isDefault)

        val parsedError = ErrorLineParser.parseError(
            "\u001B[91mTraceback:\n  File \"main.py\", line 3, in <module>\nZeroDivisionError: division by zero\u001B[0m",
            "main.py",
        )
        assertNotNull(parsedError)
        assertEquals(3, parsedError?.line)
        assertEquals("Error on Line 3: ZeroDivisionError: division by zero", parsedError?.toDisplayLine())
    }
}
