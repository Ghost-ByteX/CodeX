package com.codex.offlineide.engine.java

import com.codex.offlineide.data.model.DiagnosticMarker
import com.codex.offlineide.engine.common.ConsoleStreamBridge
import java.io.File
import java.util.IdentityHashMap
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-Kotlin in-app Java 8 subset AST interpreter.
 * Acts as a zero-dependency Android fallback if bytecode compilation or DEX loading is unavailable
 * or encounters an unsupported construct.
 */
class JavaFallbackInterpreter {

    data class InterpResult(
        val success: Boolean,
        val exitCode: Int,
        val executionTimeMs: Long,
        val diagnostics: List<DiagnosticMarker>,
    )

    private class ReturnSignal(val value: Any?) : RuntimeException(null, null, false, false)
    private class BreakSignal : RuntimeException(null, null, false, false)
    private class ContinueSignal : RuntimeException(null, null, false, false)
    private class ParseException(val relPath: String, val line: Int, val col: Int, message: String) :
        RuntimeException(message)

    private enum class TokType {
        IDENT, INT_LIT, DOUBLE_LIT, STRING_LIT, CHAR_LIT,
        OP, SEP, EOF
    }

    private data class Tok(val type: TokType, val text: String, val line: Int, val col: Int)

    private data class Param(val type: String, val name: String)
    private data class MethodDecl(
        val name: String,
        val isStatic: Boolean,
        val params: List<Param>,
        val body: BlockStmt,
    )

    private data class FieldDecl(
        val name: String,
        val isStatic: Boolean,
        val initExpr: Expr?,
    )

    private data class ClassDecl(
        val name: String,
        val relPath: String,
        val fields: List<FieldDecl>,
        val constructors: List<MethodDecl>,
        val methods: List<MethodDecl>,
    )

    private class JavaObject(val classDecl: ClassDecl, val fields: MutableMap<String, Any?>)

    private class ScannerWrapper(private val bridge: ConsoleStreamBridge) {
        private val tokens = ArrayDeque<String>()

        private fun ensureTokens(): Boolean {
            while (tokens.isEmpty()) {
                val line = bridge.readInput("") ?: return false
                line.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.forEach { tokens.addLast(it) }
                if (tokens.isEmpty() && line.isEmpty()) continue
            }
            return tokens.isNotEmpty()
        }

        fun next(): String {
            if (!ensureTokens()) throw InterruptedException("Input stopped")
            return tokens.removeFirst()
        }

        fun nextLine(): String {
            if (tokens.isNotEmpty()) {
                val rest = tokens.joinToString(" ")
                tokens.clear()
                return rest
            }
            return bridge.readInput("") ?: throw InterruptedException("Input stopped")
        }

        fun nextInt(): Int = next().toInt()
        fun nextLong(): Long = next().toLong()
        fun nextDouble(): Double = next().toDouble()
        fun nextFloat(): Float = next().toFloat()
        fun hasNext(): Boolean = !bridge.isStopRequested()
        fun close() {}
    }

    private sealed interface Stmt
    private data class BlockStmt(val stmts: List<Stmt>) : Stmt
    private data class VarDeclStmt(val typeName: String, val name: String, val init: Expr?) : Stmt
    private data class ExprStmt(val expr: Expr) : Stmt
    private data class IfStmt(val cond: Expr, val thenBranch: Stmt, val elseBranch: Stmt?) : Stmt
    private data class WhileStmt(val cond: Expr, val body: Stmt) : Stmt
    private data class ForStmt(val init: Stmt?, val cond: Expr?, val update: Expr?, val body: Stmt) : Stmt
    private data class ForEachStmt(val varName: String, val iterable: Expr, val body: Stmt) : Stmt
    private data class ReturnStmt(val value: Expr?) : Stmt
    private object BreakStmt : Stmt
    private object ContinueStmt : Stmt
    private data class ThrowStmt(val expr: Expr) : Stmt
    private data class TryCatchStmt(val tryBlock: BlockStmt, val catchVar: String?, val catchBlock: BlockStmt?) : Stmt

    private sealed interface Expr
    private data class LitExpr(val value: Any?) : Expr
    private data class IdentExpr(val name: String) : Expr
    private data class BinaryExpr(val left: Expr, val op: String, val right: Expr) : Expr
    private data class UnaryExpr(val op: String, val expr: Expr, val postfix: Boolean = false) : Expr
    private data class AssignExpr(val target: Expr, val op: String, val value: Expr) : Expr
    private data class CallExpr(val receiver: Expr?, val name: String, val args: List<Expr>) : Expr
    private data class FieldAccessExpr(val receiver: Expr, val name: String) : Expr
    private data class NewObjExpr(val className: String, val args: List<Expr>) : Expr
    private data class NewArrayExpr(val sizeExpr: Expr?, val elements: List<Expr>?) : Expr
    private data class IndexExpr(val target: Expr, val index: Expr) : Expr
    private data class TernaryExpr(val cond: Expr, val thenExpr: Expr, val elseExpr: Expr) : Expr
    private data class CastExpr(val targetType: String, val expr: Expr) : Expr

    private class ExecLocation(var relPath: String = "", var line: Int = 0)

    fun execute(
        projectDir: File,
        javaFiles: List<File>,
        preferredEntryRelPath: String,
        bridge: ConsoleStreamBridge,
    ): InterpResult {
        val startMs = System.currentTimeMillis()
        val classes = linkedMapOf<String, ClassDecl>()
        val stmtLocations = IdentityHashMap<Stmt, Pair<String, Int>>()

        try {
            for (file in javaFiles) {
                val rel = file.relativeTo(projectDir).path.replace('\\', '/')
                val tokens = tokenize(file.readText(Charsets.UTF_8), rel)
                val parser = Parser(tokens, rel, stmtLocations)
                val parsed = parser.parseFile()
                for (cls in parsed) {
                    classes[cls.name] = cls
                }
            }
        } catch (pe: ParseException) {
            val msg = pe.message ?: "Syntax error"
            bridge.onStderr("Error on Line ${pe.line}: $msg (${pe.relPath}:${pe.col})\n")
            return InterpResult(
                success = false,
                exitCode = 1,
                executionTimeMs = System.currentTimeMillis() - startMs,
                diagnostics = listOf(DiagnosticMarker(pe.relPath, pe.line, pe.col, msg, true)),
            )
        } catch (t: Throwable) {
            bridge.onStderr("Java interpreter parse error: ${t.message ?: t::class.simpleName}\n")
            return InterpResult(false, 1, System.currentTimeMillis() - startMs, emptyList())
        }

        val preferredClassName = File(preferredEntryRelPath).nameWithoutExtension
        val mainPair = findMainMethod(classes, preferredClassName)
        if (mainPair == null) {
            bridge.onStderr("RuntimeError: Could not find 'public static void main(String[] args)'.\n")
            return InterpResult(false, 1, System.currentTimeMillis() - startMs, emptyList())
        }

        val (entryClass, mainMethod) = mainPair
        val staticFields = mutableMapOf<String, MutableMap<String, Any?>>()
        val rootEnv = Env(parent = null)
        classes.values.forEach { cls ->
            val map = mutableMapOf<String, Any?>()
            cls.fields.filter { it.isStatic }.forEach { f ->
                map[f.name] = f.initExpr?.let { evalExpr(it, rootEnv, classes, staticFields, bridge, null) }
            }
            staticFields[cls.name] = map
        }

        val execLoc = ExecLocation(entryClass.relPath, 0)
        return try {
            val methodEnv = Env(parent = rootEnv)
            if (mainMethod.params.isNotEmpty()) {
                methodEnv.define(mainMethod.params[0].name, emptyList<String>())
            }
            execBlock(mainMethod.body, methodEnv, classes, staticFields, bridge, null, entryClass, stmtLocations, execLoc)
            InterpResult(
                success = true,
                exitCode = if (bridge.isStopRequested()) 130 else 0,
                executionTimeMs = System.currentTimeMillis() - startMs,
                diagnostics = emptyList(),
            )
        } catch (_: ReturnSignal) {
            InterpResult(true, 0, System.currentTimeMillis() - startMs, emptyList())
        } catch (_: InterruptedException) {
            bridge.onStderr("\nExecution stopped by user.\n")
            InterpResult(true, 130, System.currentTimeMillis() - startMs, emptyList())
        } catch (t: Throwable) {
            val msg = "${t::class.simpleName ?: "RuntimeException"}: ${t.message ?: "Execution failed"}"
            val diagnostics = if (execLoc.line > 0) {
                bridge.onStderr("\nError on Line ${execLoc.line}: $msg\n")
                listOf(
                    DiagnosticMarker(
                        relativePath = execLoc.relPath.ifBlank { preferredEntryRelPath },
                        line = execLoc.line,
                        column = 1,
                        message = msg,
                        isError = true,
                    ),
                )
            } else {
                bridge.onStderr("\n$msg\n")
                emptyList()
            }
            InterpResult(false, 1, System.currentTimeMillis() - startMs, diagnostics)
        }
    }

    private fun findMainMethod(
        classes: Map<String, ClassDecl>,
        preferredClassName: String,
    ): Pair<ClassDecl, MethodDecl>? {
        classes[preferredClassName]?.methods?.firstOrNull { it.name == "main" && it.isStatic }?.let {
            return classes[preferredClassName]!! to it
        }
        for (cls in classes.values) {
            cls.methods.firstOrNull { it.name == "main" && it.isStatic }?.let {
                return cls to it
            }
        }
        return null
    }

    private class Env(val parent: Env?) {
        val vars = mutableMapOf<String, Any?>()
        fun define(name: String, value: Any?) {
            vars[name] = value
        }
        fun contains(name: String): Boolean = vars.containsKey(name) || (parent?.contains(name) == true)
        fun get(name: String): Any? = when {
            vars.containsKey(name) -> vars[name]
            parent != null -> parent.get(name)
            else -> throw IllegalStateException("Undefined variable '$name'")
        }
        fun set(name: String, value: Any?) {
            when {
                vars.containsKey(name) -> vars[name] = value
                parent != null -> parent.set(name, value)
                else -> throw IllegalStateException("Undefined variable '$name'")
            }
        }
    }

    // ==================== EXECUTOR ====================

    private fun execStmt(
        stmt: Stmt,
        env: Env,
        classes: Map<String, ClassDecl>,
        staticFields: MutableMap<String, MutableMap<String, Any?>>,
        bridge: ConsoleStreamBridge,
        thisObj: JavaObject?,
        currentClass: ClassDecl,
        stmtLocations: IdentityHashMap<Stmt, Pair<String, Int>>? = null,
        execLoc: ExecLocation? = null,
    ) {
        if (bridge.isStopRequested() || Thread.currentThread().isInterrupted) {
            throw InterruptedException("Stopped")
        }
        stmtLocations?.get(stmt)?.let { (rel, ln) ->
            execLoc?.relPath = rel
            execLoc?.line = ln
        }
        when (stmt) {
            is BlockStmt -> execBlock(stmt, Env(env), classes, staticFields, bridge, thisObj, currentClass, stmtLocations, execLoc)
            is VarDeclStmt -> {
                val value = stmt.init?.let { evalExpr(it, env, classes, staticFields, bridge, thisObj, currentClass) }
                    ?: defaultForType(stmt.typeName)
                env.define(stmt.name, value)
            }
            is ExprStmt -> evalExpr(stmt.expr, env, classes, staticFields, bridge, thisObj, currentClass)
            is IfStmt -> {
                val cond = asBoolean(evalExpr(stmt.cond, env, classes, staticFields, bridge, thisObj, currentClass))
                if (cond) {
                    execStmt(stmt.thenBranch, env, classes, staticFields, bridge, thisObj, currentClass, stmtLocations, execLoc)
                } else if (stmt.elseBranch != null) {
                    execStmt(stmt.elseBranch, env, classes, staticFields, bridge, thisObj, currentClass, stmtLocations, execLoc)
                }
            }
            is WhileStmt -> {
                while (!bridge.isStopRequested() &&
                    asBoolean(evalExpr(stmt.cond, env, classes, staticFields, bridge, thisObj, currentClass))
                ) {
                    try {
                        execStmt(stmt.body, Env(env), classes, staticFields, bridge, thisObj, currentClass, stmtLocations, execLoc)
                    } catch (_: ContinueSignal) {
                        continue
                    } catch (_: BreakSignal) {
                        break
                    }
                }
            }
            is ForStmt -> {
                val loopEnv = Env(env)
                stmt.init?.let { execStmt(it, loopEnv, classes, staticFields, bridge, thisObj, currentClass, stmtLocations, execLoc) }
                while (!bridge.isStopRequested()) {
                    val condOk = stmt.cond == null ||
                        asBoolean(evalExpr(stmt.cond, loopEnv, classes, staticFields, bridge, thisObj, currentClass))
                    if (!condOk) break
                    try {
                        execStmt(stmt.body, Env(loopEnv), classes, staticFields, bridge, thisObj, currentClass, stmtLocations, execLoc)
                    } catch (_: ContinueSignal) {
                        // run update
                    } catch (_: BreakSignal) {
                        break
                    }
                    stmt.update?.let { evalExpr(it, loopEnv, classes, staticFields, bridge, thisObj, currentClass) }
                }
            }
            is ForEachStmt -> {
                val items = evalExpr(stmt.iterable, env, classes, staticFields, bridge, thisObj, currentClass) as? Iterable<*>
                    ?: emptyList<Any?>()
                for (item in items) {
                    if (bridge.isStopRequested()) break
                    val loopEnv = Env(env)
                    loopEnv.define(stmt.varName, item)
                    try {
                        execStmt(stmt.body, loopEnv, classes, staticFields, bridge, thisObj, currentClass, stmtLocations, execLoc)
                    } catch (_: ContinueSignal) {
                        continue
                    } catch (_: BreakSignal) {
                        break
                    }
                }
            }
            is ReturnStmt -> {
                val value = stmt.value?.let { evalExpr(it, env, classes, staticFields, bridge, thisObj, currentClass) }
                throw ReturnSignal(value)
            }
            BreakStmt -> throw BreakSignal()
            ContinueStmt -> throw ContinueSignal()
            is ThrowStmt -> {
                val errVal = evalExpr(stmt.expr, env, classes, staticFields, bridge, thisObj, currentClass)
                throw RuntimeException(errVal?.toString() ?: "Java exception thrown")
            }
            is TryCatchStmt -> {
                try {
                    execBlock(stmt.tryBlock, Env(env), classes, staticFields, bridge, thisObj, currentClass, stmtLocations, execLoc)
                } catch (e: ReturnSignal) {
                    throw e
                } catch (e: BreakSignal) {
                    throw e
                } catch (e: ContinueSignal) {
                    throw e
                } catch (e: InterruptedException) {
                    throw e
                } catch (t: Throwable) {
                    if (stmt.catchBlock != null) {
                        val cEnv = Env(env)
                        stmt.catchVar?.let { cEnv.define(it, t.message ?: t::class.simpleName) }
                        execBlock(stmt.catchBlock, cEnv, classes, staticFields, bridge, thisObj, currentClass, stmtLocations, execLoc)
                    }
                }
            }
        }
    }

    private fun execBlock(
        block: BlockStmt,
        env: Env,
        classes: Map<String, ClassDecl>,
        staticFields: MutableMap<String, MutableMap<String, Any?>>,
        bridge: ConsoleStreamBridge,
        thisObj: JavaObject?,
        currentClass: ClassDecl,
        stmtLocations: IdentityHashMap<Stmt, Pair<String, Int>>? = null,
        execLoc: ExecLocation? = null,
    ) {
        for (s in block.stmts) {
            execStmt(s, env, classes, staticFields, bridge, thisObj, currentClass, stmtLocations, execLoc)
        }
    }

    private fun evalExpr(
        expr: Expr,
        env: Env,
        classes: Map<String, ClassDecl>,
        staticFields: MutableMap<String, MutableMap<String, Any?>>,
        bridge: ConsoleStreamBridge,
        thisObj: JavaObject?,
        currentClass: ClassDecl = thisObj?.classDecl ?: classes.values.first(),
    ): Any? {
        return when (expr) {
            is LitExpr -> expr.value
            is IdentExpr -> {
                when {
                    expr.name == "this" -> thisObj
                    env.contains(expr.name) -> env.get(expr.name)
                    thisObj != null && thisObj.fields.containsKey(expr.name) -> thisObj.fields[expr.name]
                    staticFields[currentClass.name]?.containsKey(expr.name) == true ->
                        staticFields[currentClass.name]?.get(expr.name)
                    classes.containsKey(expr.name) -> classes[expr.name]
                    expr.name == "System" || expr.name == "Math" || expr.name == "Integer" ||
                        expr.name == "Double" || expr.name == "String" -> BuiltinClassRef(expr.name)
                    else -> throw IllegalStateException("Cannot resolve symbol '${expr.name}'")
                }
            }
            is FieldAccessExpr -> {
                val recv = evalExpr(expr.receiver, env, classes, staticFields, bridge, thisObj, currentClass)
                when {
                    recv is BuiltinClassRef && recv.name == "System" && expr.name == "out" -> SystemOutRef(false)
                    recv is BuiltinClassRef && recv.name == "System" && expr.name == "err" -> SystemOutRef(true)
                    recv is BuiltinClassRef && recv.name == "System" && expr.name == "in" -> BuiltinClassRef("System.in")
                    recv is BuiltinClassRef && recv.name == "Math" && expr.name == "PI" -> Math.PI
                    recv is BuiltinClassRef && recv.name == "Math" && expr.name == "E" -> Math.E
                    recv is JavaObject -> recv.fields[expr.name]
                    recv is ClassDecl -> staticFields[recv.name]?.get(expr.name)
                    recv is List<*> && expr.name == "length" -> recv.size
                    recv is String && expr.name == "length" -> recv.length
                    else -> throw IllegalStateException("Unknown field '${expr.name}'")
                }
            }
            is IndexExpr -> {
                val target = evalExpr(expr.target, env, classes, staticFields, bridge, thisObj, currentClass)
                val idx = asInt(evalExpr(expr.index, env, classes, staticFields, bridge, thisObj, currentClass))
                @Suppress("UNCHECKED_CAST")
                when (target) {
                    is MutableList<*> -> target[idx]
                    is List<*> -> target[idx]
                    else -> throw IllegalStateException("Target is not indexable")
                }
            }
            is CastExpr -> {
                val v = evalExpr(expr.expr, env, classes, staticFields, bridge, thisObj, currentClass)
                when (expr.targetType) {
                    "int" -> asInt(v)
                    "long" -> asLong(v)
                    "double" -> asDouble(v)
                    "float" -> asDouble(v).toFloat()
                    "String" -> v?.toString()
                    else -> v
                }
            }
            is UnaryExpr -> evalUnary(expr, env, classes, staticFields, bridge, thisObj, currentClass)
            is BinaryExpr -> evalBinary(expr, env, classes, staticFields, bridge, thisObj, currentClass)
            is TernaryExpr -> {
                val c = asBoolean(evalExpr(expr.cond, env, classes, staticFields, bridge, thisObj, currentClass))
                evalExpr(if (c) expr.thenExpr else expr.elseExpr, env, classes, staticFields, bridge, thisObj, currentClass)
            }
            is AssignExpr -> evalAssign(expr, env, classes, staticFields, bridge, thisObj, currentClass)
            is NewArrayExpr -> {
                if (expr.elements != null) {
                    expr.elements.map { evalExpr(it, env, classes, staticFields, bridge, thisObj, currentClass) }.toMutableList()
                } else {
                    val sz = asInt(evalExpr(expr.sizeExpr!!, env, classes, staticFields, bridge, thisObj, currentClass))
                    MutableList<Any?>(sz) { 0 }
                }
            }
            is NewObjExpr -> {
                val args = expr.args.map { evalExpr(it, env, classes, staticFields, bridge, thisObj, currentClass) }
                when (expr.className) {
                    "Scanner" -> ScannerWrapper(bridge)
                    "ArrayList", "LinkedList" -> mutableListOf<Any?>()
                    "StringBuilder" -> StringBuilder(args.firstOrNull()?.toString().orEmpty())
                    "IllegalArgumentException", "RuntimeException", "Exception" ->
                        RuntimeException(args.firstOrNull()?.toString().orEmpty())
                    else -> {
                        val decl = classes[expr.className]
                            ?: throw IllegalStateException("Unknown class '${expr.className}'")
                        val fields = mutableMapOf<String, Any?>()
                        decl.fields.filter { !it.isStatic }.forEach { f ->
                            fields[f.name] = f.initExpr?.let {
                                evalExpr(it, Env(null), classes, staticFields, bridge, null, decl)
                            }
                        }
                        val obj = JavaObject(decl, fields)
                        val ctor = decl.constructors.firstOrNull { it.params.size == args.size }
                            ?: decl.constructors.firstOrNull()
                        if (ctor != null) {
                            val cEnv = Env(null)
                            ctor.params.forEachIndexed { idx, p ->
                                cEnv.define(p.name, args.getOrNull(idx))
                            }
                            try {
                                execBlock(ctor.body, cEnv, classes, staticFields, bridge, obj, decl)
                            } catch (_: ReturnSignal) {
                            }
                        }
                        obj
                    }
                }
            }
            is CallExpr -> evalCall(expr, env, classes, staticFields, bridge, thisObj, currentClass)
        }
    }

    private data class BuiltinClassRef(val name: String)
    private data class SystemOutRef(val isErr: Boolean)

    private fun evalCall(
        expr: CallExpr,
        env: Env,
        classes: Map<String, ClassDecl>,
        staticFields: MutableMap<String, MutableMap<String, Any?>>,
        bridge: ConsoleStreamBridge,
        thisObj: JavaObject?,
        currentClass: ClassDecl,
    ): Any? {
        val args = expr.args.map { evalExpr(it, env, classes, staticFields, bridge, thisObj, currentClass) }
        val recv = expr.receiver?.let { evalExpr(it, env, classes, staticFields, bridge, thisObj, currentClass) }

        if (recv == null) {
            if (thisObj != null) {
                thisObj.classDecl.methods.firstOrNull { it.name == expr.name && it.params.size == args.size }?.let { m ->
                    return invokeMethod(m, thisObj, thisObj.classDecl, args, classes, staticFields, bridge)
                }
            }
            currentClass.methods.firstOrNull { it.name == expr.name && it.params.size == args.size }?.let { m ->
                return invokeMethod(m, thisObj, currentClass, args, classes, staticFields, bridge)
            }
            throw IllegalStateException("Unknown method '${expr.name}'")
        }

        return when (recv) {
            is SystemOutRef -> {
                val emit: (String) -> Unit = if (recv.isErr) bridge::onStderr else bridge::onStdout
                when (expr.name) {
                    "println" -> emit((args.firstOrNull()?.toString() ?: "") + "\n")
                    "print" -> emit(args.firstOrNull()?.toString() ?: "")
                    "printf" -> {
                        val fmt = args.firstOrNull()?.toString().orEmpty()
                        val fmtArgs = args.drop(1).toTypedArray()
                        emit(String.format(Locale.US, fmt, *fmtArgs))
                    }
                }
                null
            }
            is ScannerWrapper -> when (expr.name) {
                "nextInt" -> recv.nextInt()
                "nextLong" -> recv.nextLong()
                "nextDouble" -> recv.nextDouble()
                "nextFloat" -> recv.nextFloat()
                "nextLine" -> recv.nextLine()
                "next" -> recv.next()
                "hasNext" -> recv.hasNext()
                "close" -> null
                else -> throw IllegalStateException("Unknown Scanner method '${expr.name}'")
            }
            is ClassDecl -> {
                val m = recv.methods.firstOrNull { it.name == expr.name && it.params.size == args.size }
                    ?: throw IllegalStateException("Unknown static method '${recv.name}.${expr.name}'")
                invokeMethod(m, null, recv, args, classes, staticFields, bridge)
            }
            is JavaObject -> {
                val m = recv.classDecl.methods.firstOrNull { it.name == expr.name && it.params.size == args.size }
                    ?: throw IllegalStateException("Unknown method '${recv.classDecl.name}.${expr.name}'")
                invokeMethod(m, recv, recv.classDecl, args, classes, staticFields, bridge)
            }
            is BuiltinClassRef -> when (recv.name) {
                "Math" -> when (expr.name) {
                    "sqrt" -> sqrt(asDouble(args[0]))
                    "pow" -> asDouble(args[0]).pow(asDouble(args[1]))
                    "abs" -> if (args[0] is Double || args[0] is Float) abs(asDouble(args[0])) else abs(asInt(args[0]))
                    "max" -> if (args[0] is Double || args[1] is Double) max(asDouble(args[0]), asDouble(args[1])) else max(asInt(args[0]), asInt(args[1]))
                    "min" -> if (args[0] is Double || args[1] is Double) min(asDouble(args[0]), asDouble(args[1])) else min(asInt(args[0]), asInt(args[1]))
                    "round" -> round(asDouble(args[0])).toLong()
                    "floor" -> floor(asDouble(args[0]))
                    "ceil" -> ceil(asDouble(args[0]))
                    "sin" -> sin(asDouble(args[0]))
                    "cos" -> cos(asDouble(args[0]))
                    "random" -> Math.random()
                    else -> null
                }
                "Integer" -> when (expr.name) {
                    "parseInt" -> args[0].toString().trim().toInt()
                    "toString" -> args[0].toString()
                    else -> null
                }
                "Double" -> when (expr.name) {
                    "parseDouble" -> args[0].toString().trim().toDouble()
                    "toString" -> args[0].toString()
                    else -> null
                }
                "String" -> when (expr.name) {
                    "valueOf" -> args.firstOrNull().toString()
                    "format" -> String.format(Locale.US, args[0].toString(), *args.drop(1).toTypedArray())
                    else -> null
                }
                else -> null
            }
            is String -> when (expr.name) {
                "length" -> recv.length
                "equals" -> recv == args[0]?.toString()
                "equalsIgnoreCase" -> recv.equals(args[0]?.toString(), ignoreCase = true)
                "trim" -> recv.trim()
                "toUpperCase" -> recv.uppercase(Locale.US)
                "toLowerCase" -> recv.lowercase(Locale.US)
                "charAt" -> recv[asInt(args[0])]
                "substring" -> if (args.size == 1) recv.substring(asInt(args[0])) else recv.substring(asInt(args[0]), asInt(args[1]))
                "contains" -> recv.contains(args[0].toString())
                "isEmpty" -> recv.isEmpty()
                else -> throw IllegalStateException("Unknown String method '${expr.name}'")
            }
            is MutableList<*> -> {
                @Suppress("UNCHECKED_CAST")
                val list = recv as MutableList<Any?>
                when (expr.name) {
                    "add" -> { list.add(args[0]); true }
                    "get" -> list[asInt(args[0])]
                    "size" -> list.size
                    "isEmpty" -> list.isEmpty()
                    "clear" -> { list.clear(); null }
                    else -> null
                }
            }
            is StringBuilder -> when (expr.name) {
                "append" -> { recv.append(args[0]); recv }
                "toString" -> recv.toString()
                "length" -> recv.length
                else -> recv
            }
            else -> throw IllegalStateException("Cannot invoke '${expr.name}' on $recv")
        }
    }

    private fun invokeMethod(
        method: MethodDecl,
        thisObj: JavaObject?,
        ownerClass: ClassDecl,
        args: List<Any?>,
        classes: Map<String, ClassDecl>,
        staticFields: MutableMap<String, MutableMap<String, Any?>>,
        bridge: ConsoleStreamBridge,
    ): Any? {
        val mEnv = Env(null)
        method.params.forEachIndexed { idx, p ->
            mEnv.define(p.name, args.getOrNull(idx))
        }
        return try {
            execBlock(method.body, mEnv, classes, staticFields, bridge, thisObj, ownerClass)
            null
        } catch (ret: ReturnSignal) {
            ret.value
        }
    }

    private fun evalUnary(
        expr: UnaryExpr,
        env: Env,
        classes: Map<String, ClassDecl>,
        staticFields: MutableMap<String, MutableMap<String, Any?>>,
        bridge: ConsoleStreamBridge,
        thisObj: JavaObject?,
        currentClass: ClassDecl,
    ): Any? {
        if (expr.op == "++" || expr.op == "--") {
            val ident = expr.expr as? IdentExpr ?: throw IllegalStateException("Invalid ++/-- target")
            val oldVal = evalExpr(ident, env, classes, staticFields, bridge, thisObj, currentClass)
            val delta = if (expr.op == "++") 1 else -1
            val newVal = if (oldVal is Double) oldVal + delta else asInt(oldVal) + delta
            assignVariable(ident.name, newVal, env, thisObj, staticFields, currentClass)
            return if (expr.postfix) oldVal else newVal
        }
        val v = evalExpr(expr.expr, env, classes, staticFields, bridge, thisObj, currentClass)
        return when (expr.op) {
            "!" -> !asBoolean(v)
            "-" -> if (v is Double) -v else -asInt(v)
            "+" -> v
            else -> v
        }
    }

    private fun evalAssign(
        expr: AssignExpr,
        env: Env,
        classes: Map<String, ClassDecl>,
        staticFields: MutableMap<String, MutableMap<String, Any?>>,
        bridge: ConsoleStreamBridge,
        thisObj: JavaObject?,
        currentClass: ClassDecl,
    ): Any? {
        val rhs = evalExpr(expr.value, env, classes, staticFields, bridge, thisObj, currentClass)
        if (expr.target is IndexExpr) {
            @Suppress("UNCHECKED_CAST")
            val list = evalExpr(expr.target.target, env, classes, staticFields, bridge, thisObj, currentClass) as MutableList<Any?>
            val idx = asInt(evalExpr(expr.target.index, env, classes, staticFields, bridge, thisObj, currentClass))
            val computed = if (expr.op == "=") rhs else applyCompoundOp(list[idx], expr.op, rhs)
            list[idx] = computed
            return computed
        }
        if (expr.target is FieldAccessExpr) {
            val recv = evalExpr(expr.target.receiver, env, classes, staticFields, bridge, thisObj, currentClass)
            if (recv is JavaObject) {
                val computed = if (expr.op == "=") rhs else applyCompoundOp(recv.fields[expr.target.name], expr.op, rhs)
                recv.fields[expr.target.name] = computed
                return computed
            }
        }
        val name = (expr.target as IdentExpr).name
        val computed = if (expr.op == "=") rhs else {
            val old = evalExpr(expr.target, env, classes, staticFields, bridge, thisObj, currentClass)
            applyCompoundOp(old, expr.op, rhs)
        }
        assignVariable(name, computed, env, thisObj, staticFields, currentClass)
        return computed
    }

    private fun applyCompoundOp(old: Any?, op: String, rhs: Any?): Any? {
        return when (op) {
            "+=" -> addValues(old, rhs)
            "-=" -> numericBinary(old, "-", rhs)
            "*=" -> numericBinary(old, "*", rhs)
            "/=" -> numericBinary(old, "/", rhs)
            "%=" -> numericBinary(old, "%", rhs)
            else -> rhs
        }
    }

    private fun assignVariable(
        name: String,
        value: Any?,
        env: Env,
        thisObj: JavaObject?,
        staticFields: MutableMap<String, MutableMap<String, Any?>>,
        currentClass: ClassDecl,
    ) {
        when {
            env.contains(name) -> env.set(name, value)
            thisObj != null && thisObj.fields.containsKey(name) -> thisObj.fields[name] = value
            staticFields[currentClass.name]?.containsKey(name) == true -> staticFields[currentClass.name]!![name] = value
            else -> env.define(name, value)
        }
    }

    private fun evalBinary(
        expr: BinaryExpr,
        env: Env,
        classes: Map<String, ClassDecl>,
        staticFields: MutableMap<String, MutableMap<String, Any?>>,
        bridge: ConsoleStreamBridge,
        thisObj: JavaObject?,
        currentClass: ClassDecl,
    ): Any? {
        if (expr.op == "&&") {
            return asBoolean(evalExpr(expr.left, env, classes, staticFields, bridge, thisObj, currentClass)) &&
                asBoolean(evalExpr(expr.right, env, classes, staticFields, bridge, thisObj, currentClass))
        }
        if (expr.op == "||") {
            return asBoolean(evalExpr(expr.left, env, classes, staticFields, bridge, thisObj, currentClass)) ||
                asBoolean(evalExpr(expr.right, env, classes, staticFields, bridge, thisObj, currentClass))
        }
        val l = evalExpr(expr.left, env, classes, staticFields, bridge, thisObj, currentClass)
        val r = evalExpr(expr.right, env, classes, staticFields, bridge, thisObj, currentClass)
        return when (expr.op) {
            "+" -> addValues(l, r)
            "-", "*", "/", "%" -> numericBinary(l, expr.op, r)
            "==" -> l == r || (l is Number && r is Number && l.toDouble() == r.toDouble())
            "!=" -> !(l == r || (l is Number && r is Number && l.toDouble() == r.toDouble()))
            "<" -> asDouble(l) < asDouble(r)
            "<=" -> asDouble(l) <= asDouble(r)
            ">" -> asDouble(l) > asDouble(r)
            ">=" -> asDouble(l) >= asDouble(r)
            else -> throw IllegalStateException("Unsupported operator '${expr.op}'")
        }
    }

    private fun addValues(l: Any?, r: Any?): Any? {
        if (l is String || r is String) return "${l ?: "null"}${r ?: "null"}"
        return if (l is Double || r is Double || l is Float || r is Float) {
            asDouble(l) + asDouble(r)
        } else if (l is Long || r is Long) {
            asLong(l) + asLong(r)
        } else {
            asInt(l) + asInt(r)
        }
    }

    private fun numericBinary(l: Any?, op: String, r: Any?): Any {
        val isFloat = l is Double || r is Double || l is Float || r is Float
        if (isFloat) {
            val a = asDouble(l)
            val b = asDouble(r)
            return when (op) {
                "-" -> a - b
                "*" -> a * b
                "/" -> a / b
                "%" -> a % b
                else -> 0.0
            }
        }
        val a = asInt(l)
        val b = asInt(r)
        return when (op) {
            "-" -> a - b
            "*" -> a * b
            "/" -> a / b
            "%" -> a % b
            else -> 0
        }
    }

    private fun asBoolean(v: Any?): Boolean = when (v) {
        is Boolean -> v
        is Number -> v.toInt() != 0
        else -> v != null
    }

    private fun asInt(v: Any?): Int = (v as? Number)?.toInt() ?: (v as? Char)?.code ?: 0
    private fun asLong(v: Any?): Long = (v as? Number)?.toLong() ?: 0L
    private fun asDouble(v: Any?): Double = (v as? Number)?.toDouble() ?: (v as? Char)?.code?.toDouble() ?: 0.0
    private fun defaultForType(typeName: String): Any? = when (typeName) {
        "int", "short", "byte" -> 0
        "long" -> 0L
        "double" -> 0.0
        "float" -> 0.0f
        "boolean" -> false
        "char" -> '\u0000'
        else -> null
    }

    // ==================== TOKENIZER & PARSER ====================

    private fun tokenize(source: String, relPath: String): List<Tok> {
        val out = mutableListOf<Tok>()
        var i = 0
        var line = 1
        var col = 1
        val n = source.length

        while (i < n) {
            val c = source[i]
            if (c == '\n') { line++; col = 1; i++; continue }
            if (c.isWhitespace()) { col++; i++; continue }
            if (c == '/' && i + 1 < n && source[i + 1] == '/') {
                while (i < n && source[i] != '\n') { i++ }
                continue
            }
            if (c == '/' && i + 1 < n && source[i + 1] == '*') {
                i += 2; col += 2
                while (i + 1 < n && !(source[i] == '*' && source[i + 1] == '/')) {
                    if (source[i] == '\n') { line++; col = 1 } else col++
                    i++
                }
                i = (i + 2).coerceAtMost(n)
                continue
            }
            if (c == '"') {
                val startCol = col
                i++; col++
                val sb = StringBuilder()
                while (i < n && source[i] != '"') {
                    if (source[i] == '\\' && i + 1 < n) {
                        i++; col++
                        sb.append(unescape(source[i]))
                    } else {
                        sb.append(source[i])
                    }
                    i++; col++
                }
                if (i >= n) throw ParseException(relPath, line, startCol, "Unterminated string literal")
                i++; col++
                out.add(Tok(TokType.STRING_LIT, sb.toString(), line, startCol))
                continue
            }
            if (c == '\'') {
                val startCol = col
                i++; col++
                val ch = if (i < n && source[i] == '\\' && i + 1 < n) {
                    i++; col++
                    unescape(source[i])
                } else if (i < n) source[i] else '\u0000'
                i++; col++
                if (i < n && source[i] == '\'') { i++; col++ }
                out.add(Tok(TokType.CHAR_LIT, ch.toString(), line, startCol))
                continue
            }
            if (c.isDigit()) {
                val start = i
                val startCol = col
                var isDouble = false
                while (i < n && (source[i].isDigit() || source[i] == '.' || source[i] == '_')) {
                    if (source[i] == '.') isDouble = true
                    i++; col++
                }
                if (i < n && (source[i] == 'L' || source[i] == 'l' || source[i] == 'f' || source[i] == 'F')) {
                    if (source[i] == 'f' || source[i] == 'F') isDouble = true
                    i++; col++
                }
                val raw = source.substring(start, i).replace("_", "").trimEnd('L', 'l', 'f', 'F')
                out.add(Tok(if (isDouble) TokType.DOUBLE_LIT else TokType.INT_LIT, raw, line, startCol))
                continue
            }
            if (c.isLetter() || c == '_') {
                val start = i
                val startCol = col
                while (i < n && (source[i].isLetterOrDigit() || source[i] == '_')) { i++; col++ }
                out.add(Tok(TokType.IDENT, source.substring(start, i), line, startCol))
                continue
            }
            val two = if (i + 1 < n) source.substring(i, i + 2) else ""
            if (two in setOf("==", "!=", "<=", ">=", "&&", "||", "++", "--", "+=", "-=", "*=", "/=", "%=")) {
                out.add(Tok(TokType.OP, two, line, col))
                i += 2; col += 2
                continue
            }
            if (c in charArrayOf('(', ')', '{', '}', '[', ']', ';', ',', '.', ':', '?')) {
                out.add(Tok(TokType.SEP, c.toString(), line, col))
                i++; col++
                continue
            }
            if (c in charArrayOf('+', '-', '*', '/', '%', '=', '<', '>', '!', '@')) {
                out.add(Tok(TokType.OP, c.toString(), line, col))
                i++; col++
                continue
            }
            throw ParseException(relPath, line, col, "Unexpected character '$c'")
        }
        out.add(Tok(TokType.EOF, "", line, col))
        return out
    }

    private fun unescape(c: Char): Char = when (c) {
        'n' -> '\n'
        't' -> '\t'
        'r' -> '\r'
        '\\' -> '\\'
        '"' -> '"'
        '\'' -> '\''
        else -> c
    }

    private class Parser(
        private val toks: List<Tok>,
        private val relPath: String,
        private val stmtLocations: IdentityHashMap<Stmt, Pair<String, Int>> = IdentityHashMap(),
    ) {
        private var pos = 0
        private fun peek(offset: Int = 0): Tok = toks.getOrElse(pos + offset) { toks.last() }
        private fun advance(): Tok = toks[pos++].also { if (pos > toks.size) pos = toks.size }
        private fun match(text: String): Boolean {
            if (peek().text == text) { advance(); return true }
            return false
        }
        private fun expect(text: String): Tok {
            val t = peek()
            if (t.text != text) throw ParseException(relPath, t.line, t.col, "Expected '$text' but found '${t.text}'")
            return advance()
        }

        private val modifiers = setOf("public", "private", "protected", "static", "final", "abstract", "synchronized")
        private val primitiveTypes = setOf("void", "int", "long", "double", "float", "boolean", "char", "byte", "short")

        fun parseFile(): List<ClassDecl> {
            while (peek().text == "package" || peek().text == "import" || peek().text == "@") {
                if (peek().text == "@") {
                    advance(); if (peek().type == TokType.IDENT) advance()
                    if (peek().text == "(") skipParens()
                } else {
                    while (peek().type != TokType.EOF && !match(";")) advance()
                }
            }
            val result = mutableListOf<ClassDecl>()
            while (peek().type != TokType.EOF) {
                if (peek().text == ";") { advance(); continue }
                result.add(parseClassDecl())
            }
            return result
        }

        private fun skipParens() {
            var depth = 0
            do {
                if (peek().text == "(") depth++
                else if (peek().text == ")") depth--
                advance()
            } while (depth > 0 && peek().type != TokType.EOF)
        }

        private fun parseClassDecl(): ClassDecl {
            while (peek().text in modifiers) advance()
            expect("class")
            val name = advance().text
            if (match("<")) skipGenerics()
            if (match("extends")) advance()
            if (match("implements")) {
                while (peek().text != "{") advance()
            }
            expect("{")
            val fields = mutableListOf<FieldDecl>()
            val constructors = mutableListOf<MethodDecl>()
            val methods = mutableListOf<MethodDecl>()

            while (peek().text != "}" && peek().type != TokType.EOF) {
                while (peek().text == "@") {
                    advance(); if (peek().type == TokType.IDENT) advance()
                    if (peek().text == "(") skipParens()
                }
                if (peek().text == "}") break
                var isStatic = false
                while (peek().text in modifiers) {
                    if (advance().text == "static") isStatic = true
                }
                if (peek().type == TokType.IDENT && peek().text == name && peek(1).text == "(") {
                    val params = parseParams()
                    val body = parseBlock()
                    constructors.add(MethodDecl(name, isStatic = false, params, body))
                    continue
                }
                parseType()
                val memberName = advance().text
                if (peek().text == "(") {
                    val params = parseParams()
                    if (match("throws")) {
                        while (peek().text != "{") advance()
                    }
                    val body = parseBlock()
                    methods.add(MethodDecl(memberName, isStatic, params, body))
                } else {
                    val initExpr = if (match("=")) parseExpr() else null
                    expect(";")
                    fields.add(FieldDecl(memberName, isStatic, initExpr))
                }
            }
            expect("}")
            return ClassDecl(name, relPath, fields, constructors, methods)
        }

        private fun skipGenerics() {
            var depth = 1
            while (depth > 0 && peek().type != TokType.EOF) {
                val t = advance().text
                if (t == "<") depth++ else if (t == ">") depth--
            }
        }

        private fun parseType(): String {
            val sb = StringBuilder(advance().text)
            while (peek().text == ".") {
                advance(); sb.append('.').append(advance().text)
            }
            if (peek().text == "<") skipGenerics()
            while (peek().text == "[") { advance(); expect("]"); sb.append("[]") }
            return sb.toString()
        }

        private fun parseParams(): List<Param> {
            expect("(")
            val list = mutableListOf<Param>()
            while (peek().text != ")" && peek().type != TokType.EOF) {
                while (peek().text == "final") advance()
                val t = parseType()
                val n = advance().text
                if (peek().text == "[") { advance(); expect("]") }
                list.add(Param(t, n))
                if (!match(",")) break
            }
            expect(")")
            return list
        }

        private fun parseBlock(): BlockStmt {
            expect("{")
            val list = mutableListOf<Stmt>()
            while (peek().text != "}" && peek().type != TokType.EOF) {
                list.add(parseStmt())
            }
            expect("}")
            return BlockStmt(list)
        }

        private fun parseStmt(): Stmt {
            val startLine = peek().line
            val stmt = when (peek().text) {
                "{" -> parseBlock()
                ";" -> { advance(); BlockStmt(emptyList()) }
                "if" -> {
                    advance(); expect("(")
                    val cond = parseExpr()
                    expect(")")
                    val thenS = parseStmt()
                    val elseS = if (match("else")) parseStmt() else null
                    IfStmt(cond, thenS, elseS)
                }
                "while" -> {
                    advance(); expect("(")
                    val cond = parseExpr()
                    expect(")")
                    WhileStmt(cond, parseStmt())
                }
                "for" -> parseForStmt()
                "return" -> {
                    advance()
                    val v = if (peek().text != ";") parseExpr() else null
                    expect(";")
                    ReturnStmt(v)
                }
                "break" -> { advance(); expect(";"); BreakStmt }
                "continue" -> { advance(); expect(";"); ContinueStmt }
                "throw" -> { advance(); val e = parseExpr(); expect(";"); ThrowStmt(e) }
                "try" -> {
                    advance()
                    val tryB = parseBlock()
                    var catchVar: String? = null
                    var catchB: BlockStmt? = null
                    if (match("catch")) {
                        expect("(")
                        parseType()
                        catchVar = advance().text
                        expect(")")
                        catchB = parseBlock()
                    }
                    TryCatchStmt(tryB, catchVar, catchB)
                }
                else -> {
                    if (looksLikeVarDecl()) {
                        if (peek().text == "final") advance()
                        val typeName = parseType()
                        val varName = advance().text
                        val init = if (match("=")) parseExpr() else null
                        expect(";")
                        VarDeclStmt(typeName, varName, init)
                    } else {
                        val e = parseExpr()
                        expect(";")
                        ExprStmt(e)
                    }
                }
            }
            stmtLocations[stmt] = relPath to startLine
            return stmt
        }

        private fun parseForStmt(): Stmt {
            advance(); expect("(")
            val savePos = pos
            if (looksLikeVarDecl()) {
                val typeName = parseType()
                val varName = advance().text
                if (match(":")) {
                    val iter = parseExpr()
                    expect(")")
                    return ForEachStmt(varName, iter, parseStmt())
                }
                pos = savePos
            }
            val init = when {
                match(";") -> null
                looksLikeVarDecl() -> {
                    val t = parseType(); val n = advance().text
                    val e = if (match("=")) parseExpr() else null
                    expect(";")
                    VarDeclStmt(t, n, e)
                }
                else -> { val e = parseExpr(); expect(";"); ExprStmt(e) }
            }
            val cond = if (peek().text != ";") parseExpr() else null
            expect(";")
            val update = if (peek().text != ")") parseExpr() else null
            expect(")")
            return ForStmt(init, cond, update, parseStmt())
        }

        private fun looksLikeVarDecl(): Boolean {
            var idx = pos
            if (toks.getOrNull(idx)?.text == "final") idx++
            val t0 = toks.getOrNull(idx) ?: return false
            if (t0.type != TokType.IDENT) return false
            if (t0.text in primitiveTypes || t0.text == "var" || t0.text == "String") {
                val next = toks.getOrNull(idx + 1)
                return next?.type == TokType.IDENT || next?.text == "["
            }
            var j = idx + 1
            if (toks.getOrNull(j)?.text == "<") {
                var d = 1; j++
                while (d > 0 && j < toks.size) {
                    if (toks[j].text == "<") d++ else if (toks[j].text == ">") d--
                    j++
                }
            }
            while (toks.getOrNull(j)?.text == "[") { j += 2 }
            val afterType = toks.getOrNull(j)
            return afterType?.type == TokType.IDENT && t0.text != "return"
        }

        private fun parseExpr(): Expr = parseAssign()

        private fun parseAssign(): Expr {
            val left = parseTernary()
            val t = peek()
            if (t.text in setOf("=", "+=", "-=", "*=", "/=", "%=")) {
                advance()
                return AssignExpr(left, t.text, parseAssign())
            }
            return left
        }

        private fun parseTernary(): Expr {
            val cond = parseOr()
            if (match("?")) {
                val thenE = parseExpr()
                expect(":")
                val elseE = parseTernary()
                return TernaryExpr(cond, thenE, elseE)
            }
            return cond
        }

        private fun parseOr(): Expr {
            var e = parseAnd()
            while (match("||")) e = BinaryExpr(e, "||", parseAnd())
            return e
        }

        private fun parseAnd(): Expr {
            var e = parseEq()
            while (match("&&")) e = BinaryExpr(e, "&&", parseEq())
            return e
        }

        private fun parseEq(): Expr {
            var e = parseRel()
            while (peek().text == "==" || peek().text == "!=") {
                e = BinaryExpr(e, advance().text, parseRel())
            }
            return e
        }

        private fun parseRel(): Expr {
            var e = parseAdd()
            while (peek().text in setOf("<", "<=", ">", ">=")) {
                e = BinaryExpr(e, advance().text, parseAdd())
            }
            return e
        }

        private fun parseAdd(): Expr {
            var e = parseMul()
            while (peek().text == "+" || peek().text == "-") {
                e = BinaryExpr(e, advance().text, parseMul())
            }
            return e
        }

        private fun parseMul(): Expr {
            var e = parseUnary()
            while (peek().text in setOf("*", "/", "%")) {
                e = BinaryExpr(e, advance().text, parseUnary())
            }
            return e
        }

        private fun parseUnary(): Expr {
            if (peek().text in setOf("!", "-", "+", "++", "--")) {
                return UnaryExpr(advance().text, parseUnary())
            }
            if (peek().text == "(" && peek(1).type == TokType.IDENT && peek(2).text == ")") {
                val typeTok = peek(1).text
                val afterParen = peek(3)
                val isPrimitiveCast = typeTok in setOf("int", "long", "double", "float", "String")
                val isClassCast = typeTok.firstOrNull()?.isUpperCase() == true &&
                    (afterParen.type in setOf(TokType.IDENT, TokType.INT_LIT, TokType.DOUBLE_LIT, TokType.STRING_LIT, TokType.CHAR_LIT) ||
                        afterParen.text == "(" || afterParen.text == "new")
                if (isPrimitiveCast || isClassCast) {
                    advance()
                    val castType = advance().text
                    expect(")")
                    return CastExpr(castType, parseUnary())
                }
            }
            return parsePostfix()
        }

        private fun parsePostfix(): Expr {
            var e = parsePrimary()
            while (true) {
                when {
                    match(".") -> {
                        val name = advance().text
                        e = if (match("(")) {
                            val args = parseArgList()
                            CallExpr(e, name, args)
                        } else {
                            FieldAccessExpr(e, name)
                        }
                    }
                    match("[") -> {
                        val idx = parseExpr()
                        expect("]")
                        e = IndexExpr(e, idx)
                    }
                    peek().text == "++" || peek().text == "--" -> {
                        e = UnaryExpr(advance().text, e, postfix = true)
                    }
                    else -> break
                }
            }
            return e
        }

        private fun parsePrimary(): Expr {
            val t = peek()
            return when {
                t.type == TokType.INT_LIT -> { advance(); LitExpr(t.text.toIntOrNull() ?: t.text.toLong()) }
                t.type == TokType.DOUBLE_LIT -> { advance(); LitExpr(t.text.toDouble()) }
                t.type == TokType.STRING_LIT -> { advance(); LitExpr(t.text) }
                t.type == TokType.CHAR_LIT -> { advance(); LitExpr(t.text.firstOrNull() ?: '\u0000') }
                t.text == "true" -> { advance(); LitExpr(true) }
                t.text == "false" -> { advance(); LitExpr(false) }
                t.text == "null" -> { advance(); LitExpr(null) }
                match("(") -> { val inner = parseExpr(); expect(")"); inner }
                match("new") -> {
                    val cls = parseType().substringBefore("<").substringBefore("[]")
                    if (match("[")) {
                        val sz = if (peek().text != "]") parseExpr() else null
                        expect("]")
                        val elements = if (match("{")) {
                            val list = mutableListOf<Expr>()
                            while (peek().text != "}") {
                                list.add(parseExpr())
                                if (!match(",")) break
                            }
                            expect("}")
                            list
                        } else null
                        NewArrayExpr(sz, elements)
                    } else {
                        expect("(")
                        NewObjExpr(cls, parseArgList())
                    }
                }
                t.type == TokType.IDENT -> {
                    advance()
                    if (match("(")) CallExpr(null, t.text, parseArgList()) else IdentExpr(t.text)
                }
                else -> throw ParseException(relPath, t.line, t.col, "Unexpected token '${t.text}'")
            }
        }

        private fun parseArgList(): List<Expr> {
            val args = mutableListOf<Expr>()
            while (peek().text != ")" && peek().type != TokType.EOF) {
                args.add(parseExpr())
                if (!match(",")) break
            }
            expect(")")
            return args
        }
    }
}
