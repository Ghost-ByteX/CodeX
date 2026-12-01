package com.codex.offlineide.engine.common

import java.io.InputStream
import java.io.InterruptedIOException
import java.io.OutputStream
import java.io.PrintStream
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

object ScopedStdIo {
    private val installed = AtomicBoolean(false)
    private val activeBridges = ConcurrentHashMap<ThreadGroup, ConsoleStreamBridge>()

    private lateinit var originalOut: PrintStream
    private lateinit var originalErr: PrintStream
    private lateinit var originalIn: InputStream

    fun ensureInstalled() {
        if (installed.compareAndSet(false, true)) {
            originalOut = System.out
            originalErr = System.err
            originalIn = System.`in`

            System.setOut(PrintStream(ScopedOutputStream(isError = false), true, "UTF-8"))
            System.setErr(PrintStream(ScopedOutputStream(isError = true), true, "UTF-8"))
            System.setIn(ScopedInputStream())
        }
    }

    fun register(group: ThreadGroup, bridge: ConsoleStreamBridge) {
        ensureInstalled()
        activeBridges[group] = bridge
    }

    fun unregister(group: ThreadGroup) {
        activeBridges.remove(group)
    }

    private fun currentBridge(): ConsoleStreamBridge? {
        var group: ThreadGroup? = Thread.currentThread().threadGroup
        while (group != null) {
            activeBridges[group]?.let { return it }
            group = group.parent
        }
        return null
    }

    private class ScopedOutputStream(private val isError: Boolean) : OutputStream() {
        private val buffer = ByteArray(1)

        override fun write(b: Int) {
            buffer[0] = b.toByte()
            write(buffer, 0, 1)
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            val bridge = currentBridge()
            if (bridge != null) {
                val text = String(b, off, len, StandardCharsets.UTF_8)
                if (isError) bridge.onStderr(text) else bridge.onStdout(text)
            } else {
                val fallback = if (isError) originalErr else originalOut
                fallback.write(b, off, len)
            }
        }

        override fun flush() {
            if (currentBridge() == null) {
                (if (isError) originalErr else originalOut).flush()
            }
        }
    }

    private class ScopedInputStream : InputStream() {
        private val lock = Any()
        private var pendingBytes: ByteArray = ByteArray(0)
        private var position: Int = 0

        override fun read(): Int {
            val one = ByteArray(1)
            val count = read(one, 0, 1)
            return if (count <= 0) -1 else (one[0].toInt() and 0xFF)
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val bridge = currentBridge() ?: return originalIn.read(b, off, len)
            if (len == 0) return 0

            synchronized(lock) {
                while (position >= pendingBytes.size) {
                    if (bridge.isStopRequested()) {
                        throw InterruptedIOException("Execution stopped by user.")
                    }
                    val line = bridge.readInput("") ?: return -1
                    pendingBytes = (line + "\n").toByteArray(StandardCharsets.UTF_8)
                    position = 0
                }
                val available = pendingBytes.size - position
                val toCopy = minOf(len, available)
                System.arraycopy(pendingBytes, position, b, off, toCopy)
                position += toCopy
                return toCopy
            }
        }
    }
}
