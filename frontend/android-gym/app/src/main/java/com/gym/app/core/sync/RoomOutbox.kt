package com.gym.app.core.sync

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction

@Entity(tableName = "outbox")
data class OutboxRow(
    @PrimaryKey(autoGenerate = true) val position: Long = 0,
    val id: String,
    val method: String,
    val path: String,
    val body: ByteArray?,
    val createdAt: Long,
    val failed: Boolean,
)

@Dao
interface OutboxDao {
    @Query("SELECT * FROM outbox ORDER BY position")
    suspend fun all(): List<OutboxRow>

    @Query("DELETE FROM outbox")
    suspend fun clear()

    @androidx.room.Insert
    suspend fun insert(rows: List<OutboxRow>)

    @Transaction
    suspend fun replaceAll(rows: List<OutboxRow>) {
        clear()
        insert(rows)
    }
}

@Database(entities = [OutboxRow::class], version = 1, exportSchema = false)
abstract class GymDatabase : RoomDatabase() {
    abstract fun outbox(): OutboxDao
}

/** Keeps the queue in the app database so nothing logged offline is lost if the app is closed. */
class RoomOutboxStore(private val dao: OutboxDao) : OutboxStore {
    override suspend fun load(): OutboxSnapshot {
        val rows = dao.all()

        fun OutboxRow.toRequest() = QueuedRequest(id, method, path, body, createdAt)
        return OutboxSnapshot(
            pending = rows.filter { !it.failed }.map { it.toRequest() },
            failed = rows.filter { it.failed }.map { it.toRequest() },
        )
    }

    override suspend fun save(snapshot: OutboxSnapshot) {
        fun QueuedRequest.toRow(failed: Boolean) = OutboxRow(0, id, method, path, body, createdAt, failed)
        dao.replaceAll(snapshot.pending.map { it.toRow(false) } + snapshot.failed.map { it.toRow(true) })
    }
}
