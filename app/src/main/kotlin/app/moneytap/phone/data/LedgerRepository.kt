package app.moneytap.phone.data

import androidx.room.withTransaction
import app.moneytap.core.demo.DemoLedger
import app.moneytap.core.merchant.MerchantKey
import app.moneytap.core.merchant.MerchantMemory
import app.moneytap.core.model.Category
import app.moneytap.core.model.DefaultCategories
import app.moneytap.core.model.EntrySource
import app.moneytap.core.model.ReviewState
import app.moneytap.core.model.Transaction
import app.moneytap.core.time.IndiaTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * All reads and writes for one ledger file. The UI never touches DAOs directly.
 * [kind] decides which file; a REAL repository refuses demo records outright.
 */
class LedgerRepository(
    private val db: LedgerDatabase,
    val kind: LedgerDatabase.Kind,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val tx = db.transactions()
    private val cats = db.categories()
    private val rules = db.merchantRules()
    private val presetDao = db.presets()

    /** Creates default categories once, and fills the demo ledger with demo data once. */
    suspend fun ensureSeeded() {
        if (cats.all().isEmpty()) {
            cats.upsertAll(DefaultCategories.all.map { CategoryEntity(it.id, it.name, it.glyph, it.sortOrder, false, null) })
        }
        if (kind == LedgerDatabase.Kind.DEMO && tx.everything().isEmpty()) {
            db.withTransaction { DemoLedger.generate(clock()).forEach { tx.upsert(it.toEntity()) } }
        }
    }

    // ---- reads ----
    fun observeRange(range: IndiaTime.Range): Flow<List<Transaction>> =
        tx.observeBetween(range.startMs, range.endMs).map { l -> l.map { it.toDomain() } }

    fun observeAll(): Flow<List<Transaction>> = tx.observeAll().map { l -> l.map { it.toDomain() } }
    fun observeRecent(limit: Int): Flow<List<Transaction>> = tx.observeRecent(limit).map { l -> l.map { it.toDomain() } }
    fun observeNeedsReview(): Flow<List<Transaction>> = tx.observeNeedsReview().map { l -> l.map { it.toDomain() } }
    fun observeCategories(): Flow<List<CategoryEntity>> = cats.observeAll()
    fun observePresets(): Flow<List<PresetEntity>> = presetDao.observeAll()
    fun observeRules(): Flow<List<MerchantRuleEntity>> = rules.observeAll()

    suspend fun between(range: IndiaTime.Range): List<Transaction> = tx.between(range.startMs, range.endMs).map { it.toDomain() }
    suspend fun byId(id: String): Transaction? = tx.byId(id)?.toDomain()
    suspend fun categories(): List<Category> = cats.all().map { it.toDomain() }
    suspend fun categoryEntities(): List<CategoryEntity> = cats.all()
    suspend fun presets(): List<PresetEntity> = presetDao.all()
    suspend fun rules(): List<MerchantRuleEntity> = rules.all()
    suspend fun everything(): List<Transaction> = tx.everything().map { it.toDomain() }
    suspend fun needsReviewCount(): Int = tx.needsReviewCount()
    suspend fun recentWatchIds(limit: Int): List<String> = tx.recentWatchIds(limit)
    suspend fun ruleFor(merchant: String?): MerchantRuleEntity? = MerchantKey.of(merchant)?.let { rules.byKey(it) }

    /** Candidates for dedup: same amount within ±[windowMs], plus anything with the same reference. */
    suspend fun dedupCandidates(amountPaise: Long, at: Long, ref: String?, windowMs: Long): List<Transaction> {
        val near = tx.sameAmountNear(amountPaise, at - windowMs, at + windowMs)
        val byRef = ref?.let { tx.byExternalRef(it) }.orEmpty()
        return (near + byRef).distinctBy { it.id }.map { it.toDomain() }
    }

    // ---- writes ----
    suspend fun save(t: Transaction) {
        guard(t)
        tx.upsert(t.toEntity())
    }

    /** Idempotent insert used by sync and restore: an existing id is left untouched. Returns true if inserted. */
    suspend fun insertIfAbsent(t: Transaction): Boolean {
        guard(t)
        return tx.insertIfAbsent(t.toEntity()) != -1L
    }

    suspend fun delete(id: String) = tx.softDelete(id, clock())
    suspend fun undoDelete(id: String) = tx.restore(id, clock())

    /** Confirm a reviewed record, set its category, and learn the merchant association. */
    suspend fun confirm(id: String, categoryId: String?) {
        db.withTransaction {
            val t = tx.byId(id)?.toDomain() ?: return@withTransaction
            save(t.copy(reviewState = ReviewState.CONFIRMED, categoryId = categoryId ?: t.categoryId, possibleDuplicateOf = null, updatedAt = clock()))
            if (categoryId != null) learn(t.merchant, categoryId)
        }
    }

    suspend fun reject(id: String) {
        val t = tx.byId(id)?.toDomain() ?: return
        save(t.copy(reviewState = ReviewState.REJECTED, updatedAt = clock()))
    }

    /** The owner says the detection is the same payment as [keepId]: keep that record, enrich it, drop this one. */
    suspend fun mergeInto(duplicateId: String, keepId: String) {
        db.withTransaction {
            val dup = tx.byId(duplicateId)?.toDomain() ?: return@withTransaction
            val keep = tx.byId(keepId)?.toDomain() ?: return@withTransaction
            save(keep.copy(
                externalRef = keep.externalRef ?: dup.externalRef,
                accountMask = keep.accountMask ?: dup.accountMask,
                merchant = keep.merchant ?: dup.merchant,
                updatedAt = clock(),
            ))
            save(dup.copy(reviewState = ReviewState.REJECTED, deletedAt = clock(), note = "Merged into another record", updatedAt = clock()))
        }
    }

    suspend fun learn(merchant: String?, categoryId: String) {
        val key = MerchantKey.of(merchant) ?: return
        val existing = rules.byKey(key)
        val learned = MerchantMemory.learn(existing?.toDomain(), key, categoryId)
        rules.upsert(MerchantRuleEntity(key, existing?.displayName ?: merchant!!, learned.categoryId, learned.confirmations,
            learned.autoConfirm, clock()))
    }

    suspend fun setAutoConfirm(merchantKey: String, enabled: Boolean) {
        val r = rules.byKey(merchantKey) ?: return
        rules.upsert(r.copy(autoConfirm = enabled, updatedAt = clock()))
    }

    suspend fun forgetMerchant(merchantKey: String) = rules.delete(merchantKey)

    suspend fun saveCategory(c: CategoryEntity) = cats.upsert(c)
    suspend fun saveCategories(list: List<CategoryEntity>) = cats.upsertAll(list)
    suspend fun savePreset(p: PresetEntity) = presetDao.upsert(p)
    suspend fun deletePreset(id: String) = presetDao.delete(id)

    suspend fun insertCategoryIfAbsent(c: CategoryEntity) = cats.insertIfAbsent(c) != -1L
    suspend fun upsertRule(r: MerchantRuleEntity) = rules.upsert(r)

    /** Deletes every record in this ledger file. Only called after explicit confirmation in Settings. */
    suspend fun wipe() {
        db.withTransaction {
            tx.deleteAll(); rules.deleteAll(); presetDao.deleteAll(); cats.deleteAll()
        }
    }

    private fun guard(t: Transaction) {
        if (kind == LedgerDatabase.Kind.REAL) {
            require(!DemoLedger.isDemo(t)) { "Demo data must never enter the real ledger" }
        }
    }
}
