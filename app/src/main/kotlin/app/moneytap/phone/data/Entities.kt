package app.moneytap.phone.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Enum-like columns are stored as their stable names (e.g. "EXPENSE"), never ordinals,
 * so reordering an enum can never corrupt the ledger. Money is INTEGER paise.
 */
@Entity(
    tableName = "transactions",
    indices = [Index("occurredAt"), Index("externalRef"), Index("merchantKey"), Index("reviewState")],
)
data class TransactionEntity(
    @PrimaryKey val id: String,
    val amountPaise: Long,
    val currency: String,
    val occurredAt: Long,
    val direction: String,
    val paymentStatus: String,
    val reviewState: String,
    val merchant: String?,
    val merchantKey: String?,
    val categoryId: String?,
    val paymentMethod: String,
    val source: String,
    val sourceApp: String?,
    val externalRef: String?,
    val accountMask: String?,
    val note: String?,
    val confidence: Int?,
    val linkedTransactionId: String?,
    val possibleDuplicateOf: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?,
    val syncState: String,
    val originDevice: String,
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val glyph: String,
    val sortOrder: Int,
    val archived: Boolean,
    /** Optional monthly budget for this category, in paise. */
    val monthlyBudgetPaise: Long?,
)

@Entity(tableName = "merchant_rules")
data class MerchantRuleEntity(
    @PrimaryKey val merchantKey: String,
    val displayName: String,
    val categoryId: String,
    val confirmations: Int,
    val autoConfirm: Boolean,
    val updatedAt: Long,
)

@Entity(tableName = "presets")
data class PresetEntity(
    @PrimaryKey val id: String,
    val label: String,
    val amountPaise: Long,
    val categoryId: String?,
    val sortOrder: Int,
)
