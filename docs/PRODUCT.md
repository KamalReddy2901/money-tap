# Product

## Vision
Money Tap makes tracking everyday spending nearly effortless for a student in India, while keeping every record on the owner's own phone. The phone is the ledger; the Galaxy Watch is the quick way in. It is an expense tracker, not a payment app, bank app or financial adviser.

## Who it is for
Kamal: college student, Android phone, Galaxy Watch 7 (Wear OS), pays mostly with BHIM and Supermoney (UPI) from an Axis Bank account, plus cash. Notifications from BHIM and Supermoney are off, so Axis Bank debit SMS are the reliable signal for UPI spending.

## Principles
1. Privacy first and local first. No internet permission, no cloud, no analytics, no ads.
2. Accuracy over automation. Detected payments wait for confirmation; nothing uncertain is counted as fact.
3. Minimal typing. Detection, remembered merchants, presets, voice on the watch.
4. Fast on the wrist. Every watch flow takes a few seconds and works offline.
5. No subscriptions, no bank logins, no UPI PIN, never moves money.

## Requirements and status (v1.0)

| Area | Requirement | Status |
|---|---|---|
| Ledger | Integer paise, INR, IST day/month boundaries | Done |
| Ledger | Confirmed vs needs-review vs rejected; payment status (success/pending/failed/reversed/requested) | Done |
| Ledger | Refunds reduce spending; income and own transfers never count as spending | Done |
| Ledger | Soft delete with undo | Done |
| Phone | Dashboard: today, month, budget left, review count, category breakdown, recent, quick add | Done |
| Phone | History: search, date, category, source and type filters; edit; delete with undo | Done |
| Phone | Insights: week, month-to-date vs last month, 7-day and 6-month charts, top merchants, average per day | Done |
| Phone | Optional monthly budget, daily target, category budgets, warning threshold, alerts | Done |
| Phone | Categories: add, rename, reorder, hide | Done |
| Phone | Settings: sources, auto-categorise, privacy, export, backup/restore, delete all | Done |
| Phone | App lock (biometric or screen lock), hidden from Recents when locked | Done |
| Detection | Axis Bank UPI debit SMS, sender allowlist, OTP filter, no raw text stored | Done |
| Detection | Alternative: Google/Samsung Messages notifications (no SMS permission) | Done |
| Detection | Import last 60 days of Axis SMS | Done |
| Detection | Dedup by UPI reference; time+amount+merchant flags possible duplicates for review | Done |
| Detection | Merchant memory, trusted merchants auto-confirm (opt-in) | Done |
| Watch | Home with today, daily target ring, waiting/review counts | Done |
| Watch | Keypad, voice ("80 for lunch") with confirmation, presets, category pick | Done |
| Watch | Offline outbox, UUIDs, acks, retries, survives restarts | Done |
| Watch | Tiles: Daily, Quick expense, Monthly | Done |
| Watch | Complications: today, budget left, month, to review; hide amounts option | Done |
| Watch | Review notifications with category actions (bridged from phone) | Done |
| Data | CSV export, JSON backup (optional AES-256 passphrase), restore without duplicates | Done |
| Data | Demo data in a separate database, clearly labelled | Done |

## Out of scope for v1
Other banks and payment apps (until real samples are seen), credit/card-spend SMS formats, Mac/iPad dashboard, cloud sync, receipts, shared expenses. See [ROADMAP.md](ROADMAP.md).
