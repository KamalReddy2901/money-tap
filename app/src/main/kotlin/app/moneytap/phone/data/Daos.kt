package app.moneytap.phone.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions WHERE deletedAt IS NULL AND occurredAt >= :start AND occurredAt < :end ORDER BY occurredAt DESC")
    fun observeBetween(start: Long, end: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE deletedAt IS NULL AND occurredAt >= :start AND occurredAt < :end ORDER BY occurredAt DESC")
    suspend fun between(start: Long, end: Long): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE deletedAt IS NULL ORDER BY occurredAt DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE deletedAt IS NULL ORDER BY occurredAt DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE deletedAt IS NULL AND reviewState = 'NEEDS_REVIEW' ORDER BY occurredAt DESC")
    fun observeNeedsReview(): Flow<List<TransactionEntity>>

    @Query("SELECT COUNT(*) FROM transactions WHERE deletedAt IS NULL AND reviewState = 'NEEDS_REVIEW'")
    suspend fun needsReviewCount(): Int

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun byId(id: String): TransactionEntity?

    @Query("SELECT id FROM transactions WHERE originDevice = 'watch' ORDER BY createdAt DESC LIMIT :limit")
    suspend fun recentWatchIds(limit: Int): List<String>

    @Query("SELECT * FROM transactions WHERE deletedAt IS NULL AND amountPaise = :amount AND occurredAt BETWEEN :from AND :to")
    suspend fun sameAmountNear(amount: Long, from: Long, to: Long): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE externalRef = :ref")
    suspend fun byExternalRef(ref: String): List<TransactionEntity>

    @Query("SELECT * FROM transactions")
    suspend fun everything(): List<TransactionEntity>

    @Upsert
    suspend fun upsert(tx: TransactionEntity)

    /** Restore path: an existing id is never overwritten. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(tx: TransactionEntity): Long

    @Query("UPDATE transactions SET deletedAt = :now, updatedAt = :now WHERE id = :id")
    suspend fun softDelete(id: String, now: Long)

    @Query("UPDATE transactions SET deletedAt = NULL, updatedAt = :now WHERE id = :id")
    suspend fun restore(id: String, now: Long)

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY sortOrder, name")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY sortOrder, name")
    suspend fun all(): List<CategoryEntity>

    @Upsert
    suspend fun upsert(c: CategoryEntity)

    @Upsert
    suspend fun upsertAll(c: List<CategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(c: CategoryEntity): Long

    @Query("DELETE FROM categories")
    suspend fun deleteAll()
}

@Dao
interface MerchantRuleDao {
    @Query("SELECT * FROM merchant_rules WHERE merchantKey = :key")
    suspend fun byKey(key: String): MerchantRuleEntity?

    @Query("SELECT * FROM merchant_rules ORDER BY confirmations DESC")
    fun observeAll(): Flow<List<MerchantRuleEntity>>

    @Query("SELECT * FROM merchant_rules")
    suspend fun all(): List<MerchantRuleEntity>

    @Upsert
    suspend fun upsert(r: MerchantRuleEntity)

    @Query("DELETE FROM merchant_rules WHERE merchantKey = :key")
    suspend fun delete(key: String)

    @Query("DELETE FROM merchant_rules")
    suspend fun deleteAll()
}

@Dao
interface PresetDao {
    @Query("SELECT * FROM presets ORDER BY sortOrder")
    fun observeAll(): Flow<List<PresetEntity>>

    @Query("SELECT * FROM presets ORDER BY sortOrder")
    suspend fun all(): List<PresetEntity>

    @Upsert
    suspend fun upsert(p: PresetEntity)

    @Query("DELETE FROM presets WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM presets")
    suspend fun deleteAll()
}
