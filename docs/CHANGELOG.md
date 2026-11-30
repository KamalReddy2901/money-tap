# Changelog

## 1.2.0 (2026-11-30)
Brought in line with Nothing OS 5.0 (from Kamal's two OS 5.0 research reports). versionCode 120. No data, permission or behaviour changes; installs over 1.0 and 1.1 and keeps the ledger.

### Changed
- Type: Geist for all text and Geist Mono for numbers, replacing Space Grotesk and Space Mono. Doto is used for one hero numeral per screen only. Uppercase only for small +0.10em kickers at 50% white; titles, buttons and tabs are sentence case.
- Colour: #000000 background, #1B1B1B surfaces, white at 100% and 50%, 12% white hairline, no shadows or gradients. Red is #D71921 and appears at most a couple of times per screen (review, over budget, destructive); it marks with a dot or ring and the text next to it stays white.
- Active states invert: primary buttons, selected chips, the active tab and switches that are on are white with black content. Primary buttons are never red.
- Dots encode data only: the decorative background grid is gone. Rings are 48 same-size dots (lit 100%, unlit 14%); a breathing dot shows items waiting for the phone; saving flashes the full ring.
- Motion uses 100/200/300ms with one non-bouncy curve. Haptics only at meaningful moments: click on save and confirm, tick on selection and toggles, heavy click on destructive actions. Navigation taps no longer buzz.
- Watch: lists use TransformingLazyColumn, so items morph at the round edge. Primary actions (Add expense, Save, Next) stay visible on open rather than in an edge button that only appears after scrolling. Layouts are checked at Google's 192dp minimum as well as 225dp. Settings rows and toggles have 48dp touch targets on the phone.
- The watch app doesn't run in ambient mode, so the system watch face takes over when the screen dims.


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
