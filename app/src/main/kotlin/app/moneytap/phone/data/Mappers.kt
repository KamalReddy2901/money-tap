package app.moneytap.phone.data

import app.moneytap.core.merchant.MerchantKey
import app.moneytap.core.merchant.MerchantRule
import app.moneytap.core.model.Category
import app.moneytap.core.model.Direction
import app.moneytap.core.model.EntrySource
import app.moneytap.core.model.PaymentMethod
import app.moneytap.core.model.PaymentStatus
import app.moneytap.core.model.ReviewState
import app.moneytap.core.model.SyncState
import app.moneytap.core.model.Transaction

fun TransactionEntity.toDomain() = Transaction(
    id = id, amountPaise = amountPaise, currency = currency, occurredAt = occurredAt,
    direction = Direction.valueOf(direction), paymentStatus = PaymentStatus.valueOf(paymentStatus),
    reviewState = ReviewState.valueOf(reviewState), merchant = merchant, categoryId = categoryId,
    paymentMethod = enumOr(paymentMethod, PaymentMethod.OTHER), source = enumOr(source, EntrySource.IMPORT),
    sourceApp = sourceApp, externalRef = externalRef, accountMask = accountMask, note = note, confidence = confidence,
    linkedTransactionId = linkedTransactionId, possibleDuplicateOf = possibleDuplicateOf,
    createdAt = createdAt, updatedAt = updatedAt, deletedAt = deletedAt,
    syncState = enumOr(syncState, SyncState.LOCAL_ONLY), originDevice = originDevice,
)

fun Transaction.toEntity() = TransactionEntity(
    id = id, amountPaise = amountPaise, currency = currency, occurredAt = occurredAt,
    direction = direction.name, paymentStatus = paymentStatus.name, reviewState = reviewState.name,
    merchant = merchant, merchantKey = MerchantKey.of(merchant), categoryId = categoryId,
    paymentMethod = paymentMethod.name, source = source.name, sourceApp = sourceApp, externalRef = externalRef,
    accountMask = accountMask, note = note, confidence = confidence, linkedTransactionId = linkedTransactionId,
    possibleDuplicateOf = possibleDuplicateOf, createdAt = createdAt, updatedAt = updatedAt, deletedAt = deletedAt,
    syncState = syncState.name, originDevice = originDevice,
)

fun CategoryEntity.toDomain() = Category(id, name, glyph, sortOrder, archived)

fun MerchantRuleEntity.toDomain() = MerchantRule(merchantKey, categoryId, confirmations, autoConfirm)

private inline fun <reified E : Enum<E>> enumOr(name: String, fallback: E): E =
    runCatching { enumValueOf<E>(name) }.getOrDefault(fallback)
