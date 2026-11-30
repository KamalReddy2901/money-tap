package app.moneytap.wear.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/**
 * Expenses logged on the watch. Rows survive restarts and reboots and are only marked
 * SYNCED once the phone's summary lists their id; they are pruned a week after that.
 */
@Entity(tableName = "outbox")
data class OutboxEntity(
    @PrimaryKey val id: String,
    val amountPaise: Long,
    val occurredAt: Long,
    val categoryId: String?,
    val note: String?,
    val method: String,
    val createdAt: Long,
    /** QUEUED: saved on the watch. SENT: handed to the Data Layer. SYNCED: the phone confirmed it. */
    val state: String,
    val updatedAt: Long,
)

@Dao
interface OutboxDao {
    @Query("SELECT * FROM outbox ORDER BY createdAt DESC LIMIT 30")
    fun observeRecent(): Flow<List<OutboxEntity>>

    @Query("SELECT * FROM outbox WHERE state != 'SYNCED'")
    suspend fun unsynced(): List<OutboxEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(e: OutboxEntity): Long

    @Query("UPDATE outbox SET state = :state, updatedAt = :now WHERE id = :id AND state != 'SYNCED'")
    suspend fun setState(id: String, state: String, now: Long)

    @Query("UPDATE outbox SET state = 'SYNCED', updatedAt = :now WHERE id IN (:ids) AND state != 'SYNCED'")
    suspend fun markSynced(ids: List<String>, now: Long): Int

    @Query("DELETE FROM outbox WHERE state = 'SYNCED' AND updatedAt < :before")
    suspend fun prune(before: Long)
}

@Database(entities = [OutboxEntity::class], version = 1, exportSchema = true)
abstract class WatchDatabase : RoomDatabase() {
    abstract fun outbox(): OutboxDao

    companion object {
        fun open(context: Context) = Room.databaseBuilder(context.applicationContext, WatchDatabase::class.java, "money_tap_watch.db").build()
        fun inMemory(context: Context) = Room.inMemoryDatabaseBuilder(context.applicationContext, WatchDatabase::class.java).allowMainThreadQueries().build()
    }
}
