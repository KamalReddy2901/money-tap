# Data model and calculations

## Transaction (`core/model/Transaction.kt`, table `transactions`)

| Field | Type | Notes |
|---|---|---|
| id | String | UUID; watch UUID for watch entries; `sms-axis-<UPI ref>` for detected payments; `demo-NNNN` for demo |
| amountPaise | Long | Always > 0. ₹80.50 = 8050. Never floating point |
| currency | String | "INR" only in v1 |
| occurredAt | Long | Epoch ms (UTC instant). From the SMS's printed time when trustworthy |
| direction | EXPENSE / INCOME / REFUND / OWN_TRANSFER | Sign lives here, not in the amount |
| paymentStatus | SUCCESS / PENDING / FAILED / REVERSED / REQUESTED | Only SUCCESS counts |
| reviewState | CONFIRMED / NEEDS_REVIEW / REJECTED | Only CONFIRMED counts |
| merchant, merchantKey | String? | merchantKey = normalised lowercase for matching |
| categoryId | String? | Stable ids (`food`, `transport`, …); renaming a category keeps history |
| paymentMethod | CASH / UPI / CARD / BANK_TRANSFER / WALLET / OTHER | |
| source | MANUAL_PHONE / MANUAL_WATCH / BANK_SMS / NOTIFICATION / IMPORT / DEMO | |
| sourceApp, externalRef, accountMask | String? | e.g. "Axis Bank", UPI RRN, "XX1234" |
| note | String? | |
| confidence | Int? | 0–100 for detections; null for manual |
| linkedTransactionId | String? | Refund → original expense, when known |
| possibleDuplicateOf | String? | Set by dedup; cleared when the owner decides |
| createdAt, updatedAt, deletedAt | Long | Soft delete enables undo and safe sync |
| syncState, originDevice | | LOCAL_ONLY/QUEUED/SYNCED; "phone"/"watch" |

Enums are stored as their names, never ordinals.

Other tables: `categories` (id, name, glyph, sortOrder, archived, monthlyBudgetPaise), `merchant_rules` (merchantKey, displayName, categoryId, confirmations, autoConfirm), `presets` (id, label, amountPaise, categoryId, sortOrder). Watch: `outbox` (id, amount, time, category, note, method, state).

## The counting rule (`core/ledger/LedgerMath.kt`)
A record is **settled** when `deletedAt == null && reviewState == CONFIRMED && paymentStatus == SUCCESS`.

- Spent = sum of settled EXPENSE.
- Refunded = sum of settled REFUND. **Net spent = spent − refunded**, in the period the refund arrives. Net can be negative in a quiet period; it is shown as such, not hidden.
- Income = settled INCOME, reported separately, never offsets spending.
- OWN_TRANSFER is ignored everywhere.
- NEEDS_REVIEW records are counted (shown as "N to review") but never summed.
- A **reversed** payment is marked REVERSED on the original record (it drops out). A **refund** is a separate REFUND record. This avoids double counting either way.
- All sums use `Math.addExact`: overflow is an error, never a wrong number.

## Time (`core/time/IndiaTime.kt`)
Every day and month boundary is computed in `Asia/Kolkata`, regardless of the phone's time zone. Ranges are half-open `[start, end)`. "Today" rolls over at 00:00 IST (the UI ticks every 30 s).

## Derived figures
- **Average per day** = month net ÷ days elapsed this month (including today), floored. Descriptive, labelled "Average / day".
- **Daily target** is a limit the owner sets. Shown as "₹x left of your ₹y daily target". Never confused with the average.
- **Pace / day** = (monthly budget − month net) ÷ days left including today, floored at 0.
- **Budget level**: OK below the warning %, WARNING from warning % up to 100 %, OVER above the limit. Alerts fire once per period per level.
- **Month-to-date comparison** compares the first N days of this month with the first N days of last month (fair comparison).
- **Week** is Monday–Sunday IST.

## Dedup (`core/detect/Dedup.kt`)
1. Same UPI reference + same amount → the same payment; ignored. Also checked against deleted records so a deleted detection is not resurrected by a replay.
2. Different references → different payments, even with identical amounts.
3. No reference on one side + same amount + same direction + within 3 minutes + compatible merchant (unknown, or one name contains the other) → **possible duplicate**: recorded as NEEDS_REVIEW with `possibleDuplicateOf`; the owner chooses "Same payment" (merge: keeps the existing record and copies the reference over) or "Two payments".

## Merchant memory (`core/merchant`)
Confirming a category for a merchant creates/strengthens a rule. Changing the category resets the count and drops trust. Auto-confirm requires: global setting on, merchant marked trusted, ≥ 2 confirmations, detection confidence ≥ 85, and no possible duplicate.

## Backup format (`money-tap-backup`, version 1)
JSON object: `format`, `version`, `exportedAt`, `currency`, `categories[]`, `merchantRules[]`, `presets[]`, `transactions[]` (non-deleted). Optional encryption envelope: `MTB1:<iterations>:<salt>:<iv>:<ciphertext>` using PBKDF2-HMAC-SHA256 (210,000 iterations) and AES-256-GCM. Restore inserts only ids that don't exist yet.

## CSV
Columns: id, date_ist, time_ist, direction, status, review, amount_inr (exact, 2 decimals), merchant, category, payment_method, source, reference, note. Cells starting with = + - @ are prefixed with ' to stop spreadsheet formula injection.

## Migrations
Room version 1. To change the schema: bump the version, add a `Migration` to `LedgerDatabase.MIGRATIONS`, commit the new schema JSON from `app/schemas`, and add a migration test. `fallbackToDestructiveMigration` is deliberately never used.
