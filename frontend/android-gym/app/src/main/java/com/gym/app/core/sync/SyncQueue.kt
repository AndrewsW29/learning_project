package com.gym.app.core.sync

import com.gym.app.core.api.ApiError
import kotlinx.coroutines.sync.Mutex

data class QueuedRequest(
    val id: String,
    val method: String,
    val path: String,
    val body: ByteArray?,
    val createdAt: Long,
) {
    override fun equals(other: Any?): Boolean = other is QueuedRequest && id == other.id

    override fun hashCode(): Int = id.hashCode()
}

data class OutboxSnapshot(val pending: List<QueuedRequest>, val failed: List<QueuedRequest>)

interface OutboxStore {
    suspend fun load(): OutboxSnapshot

    suspend fun save(snapshot: OutboxSnapshot)
}

class InMemoryOutbox : OutboxStore {
    private var snapshot = OutboxSnapshot(emptyList(), emptyList())

    override suspend fun load() = snapshot

    override suspend fun save(snapshot: OutboxSnapshot) {
        this.snapshot = snapshot
    }
}

/**
 * Offline outbox: requests are kept in order and sent when the network is back.
 * They are idempotent PUTs with client-made ids, so a repeat is always safe.
 */
class SyncQueue(private val store: OutboxStore, private val send: suspend (QueuedRequest) -> Unit) {
    private val flushing = Mutex()

    suspend fun enqueue(request: QueuedRequest) {
        val current = store.load()
        store.save(current.copy(pending = current.pending + request))
    }

    suspend fun pending(): List<QueuedRequest> = store.load().pending

    suspend fun failed(): List<QueuedRequest> = store.load().failed

    /** Sends everything in order. Stops on problems a retry can fix; sets aside what the server rejects. */
    suspend fun flush() {
        if (!flushing.tryLock()) return
        try {
            var snapshot = store.load()
            while (snapshot.pending.isNotEmpty()) {
                val next = snapshot.pending.first()
                val outcome = runCatching { send(next) }.exceptionOrNull()
                snapshot =
                    when {
                        outcome == null -> snapshot.copy(pending = snapshot.pending.drop(1))
                        outcome.isPermanent() ->
                            snapshot.copy(pending = snapshot.pending.drop(1), failed = snapshot.failed + next)
                        else -> break
                    }
                store.save(snapshot)
            }
        } finally {
            flushing.unlock()
        }
    }

    private fun Throwable.isPermanent() =
        this is ApiError.Validation ||
            this is ApiError.NotFound ||
            this is ApiError.Forbidden ||
            this is ApiError.Conflict
}
