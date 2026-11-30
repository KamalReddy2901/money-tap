# Changelog

## 1.0.0 (2026-11-30)
First complete build. Phone app (`app.moneytap`) and watch app, versionCode 100.

### Added
- Ledger with integer paise, Asia/Kolkata day/month boundaries, confirmed vs needs-review vs rejected, payment status, refunds, income and own transfers handled separately, soft delete with undo.
- Phone: dashboard, history with search and filters, add/edit, review queue with duplicate resolution, insights (week, month-to-date comparison, 7-day and 6-month charts, categories, top merchants), budgets (monthly, daily target, per category, alerts), categories, presets, remembered merchants, settings, onboarding, app lock, dark and light themes.
- Axis Bank UPI debit SMS detection (live and 60-day import), optional Messages-notification detection, OTP filtering, dedup by UPI reference, possible-duplicate review, merchant memory and trusted auto-confirm.
- Review notifications with category buttons, mirrored to the watch.
- Watch: home with daily target ring, keypad, voice entry with confirmation, presets, recent list, offline outbox with acknowledgements and retries.
- Watch tiles: Daily spending, Quick expense, Monthly overview. Complications: today, budget left, month, to review.
- CSV export, JSON backup with optional AES-256 passphrase, duplicate-safe restore, delete all data.
- Separate demo database with labelled sample data.
- 67 unit tests; Robolectric screenshot tests.

### Known limitations
- Not yet run on real devices (no emulator in the build environment). See TESTING.md for the device checklist.
- Only one Axis Bank SMS format (UPI debit) is parsed.
