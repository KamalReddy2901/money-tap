# Roadmap

## Done in 1.0.0 (2026-11-30)
- [x] v0.1 Working ledger: multi-module project, Room, paise, IST boundaries, manual entry, dashboard, demo data
- [x] v0.2 Watch logging: watch app, keypad + voice, offline outbox, Data Layer sync with acks
- [x] v0.3 Automatic detection: Axis Bank SMS (and Messages notifications), confidence, review queue, dedup
- [x] v0.4 Categorisation and glanceables: merchant memory, trusted merchants, review notifications with actions, presets, 3 tiles, 4 complications, hide-amount controls
- [x] v0.5 Budgets and insights: monthly/daily/category budgets, alerts, charts, comparisons, search and filters
- [x] v1.0 Backup/restore, CSV, app lock, release signing, docs

## Needs real-device verification (next)
- [ ] Install on Kamal's phone and Galaxy Watch 7; confirm Data Layer pairing with the shared signing key
- [ ] Confirm Axis SMS detection on a real payment; collect redacted samples of other Axis formats (credits, refunds, failed/reversed UPI, card spends, ATM)
- [ ] Check voice input on the watch (Samsung/Google recogniser), tile and complication rendering on the real watch face
- [ ] Battery check over a few days

## Next ideas (not started)
- More Axis formats from redacted samples: credits → INCOME, reversals → REVERSED, refunds → REFUND
- Own-account transfer detection (by masked account numbers the owner marks as "mine")
- Detect BHIM/Supermoney notifications if Kamal turns them on (needs real samples)
- Room migration test harness (instrumented) before the first schema change
- Recurring payments and subscriptions
- Monthly recap notification
- Money owed to/by friends
- Mac/iPad dashboard: options are (a) open the encrypted backup in a local web app, (b) Kotlin Multiplatform reuse of `core`, (c) a small self-hosted sync service. Any cloud option needs Kamal's approval first.
- Optional Craft summary export
