package com.codex.offlineide.engine.common

import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

interface ExecutionOutputListener {
    fun onStdout(text: String)
    fun onStderr(text: String)
    fun onWaitingForInput(waiting: Boolean, prompt: String)
}

class ConsoleStreamBridge(
    private val listener: ExecutionOutputListener,
) {
    private val inputQueue = LinkedBlockingQueue<String>()
    private val stopRequested = AtomicBoolean(false)

    @Volatile
    var workerThreadId: Long = -1L

    fun onThreadStarted(pidOrTid: Long) {
        // Called from Python bridge if needed
    }

    fun onStdout(text: String) {
        if (text.isNotEmpty()) {
            listener.onStdout(text)
        }
    }

    fun onStderr(text: String) {
        if (text.isNotEmpty()) {
            listener.onStderr(text)
        }
    }

    fun submitInput(line: String) {
        inputQueue.offer(line)
    }

    fun requestStop() {
        stopRequested.set(true)
        // Unblock any thread waiting on readInput
        inputQueue.offer(STOP_SENTINEL)
    }

    fun isStopRequested(): Boolean = stopRequested.get()

    /**
     * Blocks until a line of input is provided by the console UI or execution is stopped.
     * Returns null when stopped.
     */
    fun readInput(prompt: String = ""): String? {
        if (stopRequested.get()) return null
        listener.onWaitingForInput(true, prompt)
        return try {
            while (!stopRequested.get()) {
                val item = inputQueue.poll(150, TimeUnit.MILLISECONDS)
                if (item != null) {
                    if (item === STOP_SENTINEL || stopRequested.get()) {
                        return null
                    }
                    return item
                }
            }
            null
        } catch (_: InterruptedException) {
            null
        } finally {
            listener.onWaitingForInput(false, "")
        }
    }

    companion object {
        private val STOP_SENTINEL = String(charArrayOf('\u0000', 'S', 'T', 'O', 'P'))
    }
}
