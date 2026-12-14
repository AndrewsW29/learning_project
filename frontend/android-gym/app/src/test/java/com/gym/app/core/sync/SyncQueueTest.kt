package com.gym.app.core.sync

import com.gym.app.core.api.ApiError
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncQueueTest {
    private fun request(name: String) = QueuedRequest("id-$name", "PUT", "/sets/$name", name.toByteArray(), 0L)

    private class Recorder {
        val sent = mutableListOf<String>()
        val failures = mutableMapOf<String, Throwable>()

        suspend fun send(item: QueuedRequest) {
            failures[item.path]?.let { throw it }
            sent += item.path
        }
    }

    @Test
    fun sendsInTheOrderTheyWereQueued() =
        runTest {
            val recorder = Recorder()
            val queue = SyncQueue(InMemoryOutbox(), recorder::send)
            listOf("a", "b", "c").forEach { queue.enqueue(request(it)) }

            queue.flush()

            assertEquals(listOf("/sets/a", "/sets/b", "/sets/c"), recorder.sent)
            assertTrue(queue.pending().isEmpty())
        }

    @Test
    fun stopsAtTheFirstNetworkFailureAndKeepsTheRestInOrder() =
        runTest {
            val recorder = Recorder().apply { failures["/sets/b"] = ApiError.Network }
            val queue = SyncQueue(InMemoryOutbox(), recorder::send)
            listOf("a", "b", "c").forEach { queue.enqueue(request(it)) }

            queue.flush()
            assertEquals(listOf("/sets/a"), recorder.sent)
            assertEquals(listOf("/sets/b", "/sets/c"), queue.pending().map { it.path })

            recorder.failures.clear()
            queue.flush()
            assertEquals(listOf("/sets/a", "/sets/b", "/sets/c"), recorder.sent)
        }

    @Test
    fun aRejectedRequestMovesAsideAndTheRestContinue() =
        runTest {
            val rejection = ApiError.Validation("RPE must be 1 to 10", emptyList())
            val recorder = Recorder().apply { failures["/sets/b"] = rejection }
            val queue = SyncQueue(InMemoryOutbox(), recorder::send)
            listOf("a", "b", "c").forEach { queue.enqueue(request(it)) }

            queue.flush()

            assertEquals(listOf("/sets/a", "/sets/c"), recorder.sent)
            assertEquals(listOf("/sets/b"), queue.failed().map { it.path })
            assertTrue(queue.pending().isEmpty())
        }

    @Test
    fun anExpiredSignInPausesTheQueueWithoutLosingAnything() =
        runTest {
            val recorder = Recorder().apply { failures["/sets/a"] = ApiError.Unauthorized }
            val queue = SyncQueue(InMemoryOutbox(), recorder::send)
            listOf("a", "b").forEach { queue.enqueue(request(it)) }

            queue.flush()

            assertEquals(2, queue.pending().size)
            assertTrue(queue.failed().isEmpty())
        }

    @Test
    fun survivesARestartBecauseItIsStored() =
        runTest {
            val store = InMemoryOutbox()
            SyncQueue(store) {}.enqueue(request("a"))

            assertEquals(listOf("/sets/a"), SyncQueue(store) {}.pending().map { it.path })
        }

    @Test
    fun twoFlushesAtOnceDoNotSendTwice() =
        runTest {
            val recorder = Recorder()
            val queue = SyncQueue(InMemoryOutbox(), recorder::send)
            queue.enqueue(request("a"))

            listOf(async { queue.flush() }, async { queue.flush() }).awaitAll()

            assertEquals(listOf("/sets/a"), recorder.sent)
        }
}
