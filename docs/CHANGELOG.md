# Changelog

## 1.1.0 (2026-11-30)
Nothing-style visual pass on phone and watch, shared with Kamal's other wrist apps. versionCode 110. No data, permission or behaviour changes; installs over 1.0 and keeps the ledger.

### Changed
- New `:brand` module shared by both apps: Doto (dot-matrix) for amounts and short titles, Space Mono for small uppercase labels, Space Grotesk for body text. Fonts are bundled (SIL OFL, see `brand/licenses/`); nothing is downloaded.
- Black with a faint dot grid; white, greys and one Nothing red that only marks things needing attention (review, warning or over budget, failed payments, delete).
- Budget rings are Glyph-style dot rings: lit dots white, the leading dot red at the warning level, all lit dots red past the budget. Category bars and insight charts are drawn in dots.
- White pill primary buttons, dark pill secondary buttons, pill chips, and a pill switch with a sliding dot. Custom tab bar with mono labels.
- Category emoji replaced by dot-matrix initials in the app (emoji are still used in notification buttons).
- Subtle haptics on taps, toggles, keypad keys, save and confirm.
- Watch tiles use dot rings around the bezel and white pill chips; the watch has a new full-ring "Saved" screen.
- The phone app is now always dark (the light theme is gone).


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
