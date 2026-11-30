# Architecture

```
core  (pure Kotlin, JVM)   money, IST time, model, totals, budgets, insights, SMS parser, dedup,
                           merchant memory, quick-entry parser, CSV, backup crypto, demo data
sync  (Android library)    Data Layer contract: paths, WatchExpense, PhoneSummary (versioned DataMaps)
app   (phone)              Room ledger, detection, notifications, Data Layer listener, backup, Compose UI
wear  (watch)              Room outbox, cached summary, Compose for Wear OS UI, tiles, complications
```

Both apps use applicationId `app.moneytap` and must be signed with the same key (Data Layer requirement).

## Why this shape
- **All money logic is in `core`**, plain Kotlin with no Android dependency. It is fast to test (`./gradlew :core:test`) and is the piece a future Mac/iPad/web dashboard can reuse unchanged (Kotlin Multiplatform later, or port the rules, which are documented in DATA_MODEL.md).
- **No DI framework.** `AppContainer` wires a handful of objects by hand.
- **One ViewModel** on the phone (`AppViewModel`) exposing `StateFlow`s; screens are stateless-ish composables. Navigation is a simple back stack of `Dest` values.

## Phone
- `data/` Room database `LedgerDatabase` (version 1, schema exported to `app/schemas`). Two files: `money_tap_ledger.db` (real) and `money_tap_demo.db` (demo). `LedgerRepository` refuses demo records in the real ledger.
- `detect/` `SmsReceiver` (RECEIVE_SMS), `SmsBackfill` (READ_SMS, owner-initiated), `MessagesNotificationListener` (optional), `DetectionProcessor` (parse → dedup → merchant memory → insert), `Notifier` (review and budget notifications), `ReviewActionReceiver` (notification buttons).
- `sync/` `PhoneDataLayerService` ingests watch expenses; `SummaryPublisher` publishes the watch summary (debounced on every ledger or settings change).
- `backup/` JSON backup/restore.
- `ui/` Compose screens.

Detection and watch sync always write to the **real** ledger, even when demo mode is showing.

## Watch
- `WatchRepository`: outbox in Room (`money_tap_watch.db`), last phone summary cached in private SharedPreferences, `WatchSnapshot` derived for every surface.
- `WearDataLayerService` receives summaries in the background, marks acked outbox rows SYNCED, deletes their DataItems, refreshes tiles and complications.
- Tiles use ProtoLayout and read only the cached snapshot (no database work on the tile path).
- Complications use `SuspendingComplicationDataSourceService`, SHORT_TEXT everywhere and RANGED_VALUE where a budget makes sense.

## Phone ↔ watch sync (Wear OS Data Layer, DataClient only)
1. Watch saves an expense to its outbox (state QUEUED) with a random UUID, then puts a DataItem at `/moneytap/v1/expense/<uuid>` (state SENT). Works offline: the Data Layer delivers it when the phone is reachable, over Bluetooth or Google's encrypted relay.
2. Phone `onDataChanged` → `insertIfAbsent` with the UUID as transaction id. Replays and retries are no-ops.
3. Phone republishes `/moneytap/v1/summary` including the last 300 watch ids it holds (`ackedIds`).
4. Watch sees its id acked → SYNCED → deletes the DataItem. Pruned after 7 days.

Payloads carry `schema` (currently 1); receivers ignore newer schemas. Messages (MessageClient) are never used for money. The summary carries only totals, budget, review count, categories, presets and the 5 latest titles/amounts; never raw SMS.

Conflict policy: the phone is authoritative. The watch never edits or deletes phone records; it only creates new expenses.

## Watch "today" total
`today = phone's today total (if the summary was generated today, IST) + watch expenses not yet acked`. Acked expenses are already inside the phone total, so nothing is counted twice.

## Build
AGP 9.5 (built-in Kotlin), Kotlin 2.3, KSP 2.3, Room 2.8, Compose BOM 2026.09, Wear Compose Material3 1.7, Tiles 1.6, ProtoLayout 1.4. compileSdk 37, targetSdk 36, minSdk 28 (phone) / 30 (watch).
