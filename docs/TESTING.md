# Testing

## Automated (run `./gradlew test`)
Last run 2026-11-30: **67 passed, 0 failed** (core 48, phone 13, watch 6). Screenshot tests are skipped unless `-Pscreenshots` is passed.

| Area | Tests |
|---|---|
| Indian formatting, amount input (commas, ₹/Rs/INR, decimals, zero, negative, too large, garbage) | `core/RupeeFormatTest` |
| IST day/month boundaries, half-open ranges, leap year, independence from device time zone | `core/IndiaTimeTest` |
| Totals: failed/pending/requested/reversed excluded, needs-review counted not summed, two identical ₹80 kept, refunds, income, own transfers, overflow | `core/LedgerMathTest` |
| Axis SMS: merchant and person payees, multi-line, grouped amounts, sender variants, other senders, OTPs, unknown formats, promos, zero amount, delayed SMS | `core/BankSmsParserTest` |
| Dedup: same ref, different refs same amount, no ref nearby, watch cash then SMS, far apart, deleted | `core/DedupTest` |
| Voice phrases ("80 rupees for lunch", "Coffee 120"), ambiguity, category guesses | `core/QuickEntryParserTest` |
| Budgets, merchant learning, insights, CSV escaping, backup encryption (wrong passphrase, tampering) | `core/BudgetInsightsExportTest` |
| Demo data labelling and determinism | `core/DemoLedgerTest` |
| Phone: seeding, demo refused in real ledger, soft delete/undo, detection → review, same SMS twice, deleted not resurrected, watch+SMS possible duplicate and merge, disabled/unrelated ignored, merchant learning and trusted auto-confirm, watch ingest idempotent, payload round-trips, backup/restore without duplicates | `app/PhoneLedgerTest` (Robolectric, in-memory Room) |
| Watch: offline queue counts toward today, retry and ack, duplicate summaries, stale summary, restart, compact complication text | `wear/WatchSyncTest` |

Screenshots: `./gradlew :app:testDebugUnitTest :wear:testDebugUnitTest --tests '*ScreenshotTest*' -Pscreenshots` → `docs/screenshots/`.

Never initiate real payments for testing. Use synthetic fixtures only.

## Physical-device checklist (not yet run)
Record date, result and notes for each.

### Install and pairing
- [ ] Phone and watch APKs installed, both signed with the Money Tap key (`apksigner verify --print-certs` shows the same SHA-256 for both)
- [ ] Watch home shows "Open Money Tap on your phone to connect" before first sync, then today's total after opening the phone app

### Manual entry
- [ ] Add ₹80 Food on phone → dashboard and watch update within a few seconds
- [ ] Delete → Undo restores it
- [ ] Add with the date set to yesterday → not in today, in this month

### Watch offline
- [ ] Turn Bluetooth and Wi-Fi off on the phone. Log ₹40 Transport on the watch → "1 waiting for phone", today includes ₹40
- [ ] Force-stop the watch app and reopen → still waiting, still ₹40
- [ ] Reconnect → phone shows the ₹40 once; watch shows no waiting; total not doubled
- [ ] Reboot watch with a queued item → syncs after reboot

### Voice
- [ ] "80 for lunch" → ₹80, Lunch, Food suggested, confirm screen shown
- [ ] "2 coffees 120" → asks which amount
- [ ] With no network, voice either works offline or falls back to keypad

### Detection (needs a real UPI payment you were going to make anyway)
- [ ] Allow restricted settings, turn on Read Axis Bank SMS
- [ ] Pay ₹10+ via BHIM → review notification on phone and watch within a minute; amount, payee and time correct
- [ ] Tap a category on the watch notification → confirmed, totals update
- [ ] Import recent bank SMS → past payments appear in Review once; running it again adds nothing
- [ ] Log the same payment manually first, then pay → flagged as possible duplicate
- [ ] Revoke SMS permission in Android settings → app keeps working, detection toggle shows it needs permission

### Glanceables
- [ ] Add all 3 tiles; values match the app; tapping opens the right screen
- [ ] Add complications in short-text and ranged slots; "Hide amounts on watch" shows •••

### Backup
- [ ] Encrypted backup → restore on the same phone adds 0; after Delete all data restore brings everything back; wrong passphrase is rejected

### Time
- [ ] Entry at 23:55 IST counts today; at 00:05 IST counts the new day (and new month on the 1st)
