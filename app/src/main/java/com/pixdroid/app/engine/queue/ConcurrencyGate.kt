package com.pixdroid.app.engine.queue

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * A concurrency gate whose ceiling can change at runtime without losing track of
 * in-flight work. Used for provider tasks, uploads, downloads and local image work.
 */
class ConcurrencyGate(private val limitProvider: () -> Int) {
    private val mutex = Mutex()
    private var running = 0
    private val waiters = ArrayDeque<CompletableDeferred<Unit>>()

    private fun limit(): Int = limitProvider().coerceIn(1, 32)

    suspend fun <T> withPermit(block: suspend () -> T): T {
        acquire()
        try {
            return block()
        } finally {
            release()
        }
    }

    private suspend fun acquire() {
        val ticket = CompletableDeferred<Unit>()
        mutex.withLock {
            if (running < limit()) {
                running++
                ticket.complete(Unit)
            } else {
                waiters.addLast(ticket)
            }
        }
        ticket.await()
    }

    private suspend fun release() {
        mutex.withLock {
            running = (running - 1).coerceAtLeast(0)
            while (waiters.isNotEmpty() && running < limit()) {
                val next = waiters.removeFirst()
                running++
                next.complete(Unit)
            }
        }
    }
}
