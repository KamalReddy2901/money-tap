# Instructions for coding agents

You are continuing Money Tap, a private expense tracker for Android + Galaxy Watch. Read README.md and everything in docs/ first. The owner is Kamal, a college student in India who is vibe coding: make sensible implementation decisions yourself and document them; ask only about things that change the product or are irreversible.

## Non-negotiables
- Money is `Long` paise. No Float/Double for money anywhere.
- All totals go through `core/ledger/LedgerMath`. Day/month boundaries through `core/time/IndiaTime` (Asia/Kolkata).
- Uncertain detections are NEEDS_REVIEW and never counted. Do not guess amounts or formats.
- Never add the INTERNET permission, analytics, ads, or any cloud service without Kamal's explicit approval.
- Never store, log or transmit raw SMS/notification text. Never commit real messages, exports, backups or signing files.
- Demo data lives only in `money_tap_demo.db`; `LedgerRepository` must keep refusing demo records in the real ledger.
- Never reset or delete the real database during an update. Room schema changes need a version bump, a Migration, the exported schema JSON, and a test. No destructive fallback.
- Phone and watch keep applicationId `app.moneytap` and the same signing key.
- Sync payload changes: keep `SyncContract.SCHEMA` compatible or bump it and handle both versions.

## Workflow for each change
1. `git pull`; read docs; run `./gradlew test` to see the baseline.
2. Make a checkpoint commit before large changes.
3. Put logic in `core` with unit tests whenever it doesn't need Android.
4. Run `./gradlew test lintDebug assembleRelease`.
5. Refresh screenshots if UI changed (see TESTING.md).
6. Update CHANGELOG.md, ROADMAP.md, TESTING.md (results with date) and any affected doc.
7. Report what changed, what was verified, and what is still unverified on devices.

## Adding a bank SMS format
Ask Kamal for a redacted sample (replace names, refs, account digits, phone numbers). Add a regex to `core/detect/BankSmsParser.kt`, a synthetic fixture test in `BankSmsParserTest`, and update the "Verified formats" comment and PRIVACY.md.

## Build environment notes
- JDK 17+, Android SDK platform 37 + build-tools 36. `local.properties` holds `sdk.dir`.
- Release signing reads `keystore.properties` + `money-tap-release.jks` from the repo root (git-ignored). Kamal holds the originals.
- In sandboxed CI-like environments where Maven Central is flaky, add a Gradle init script with a mirror rather than editing settings.gradle.kts.

## Visual system (since 1.1)
Both apps use the shared `:brand` module (`app.moneytap.brand.Nd`): black, a faint dot grid (`Modifier.dotGrid()`), Doto for amounts and short titles (Doto has no ₹, so wrap amounts in `dotAmount()`), Space Mono uppercase labels, Space Grotesk body. Red (`Nd.Red`) is only for attention. Progress is `DotRing`/`DotBar`; toggles are `DotSwitch`; primary actions are white pills. Route haptics through `HapticFeedback.tick()`. Keep this consistent with the other Nothing-style wrist apps.
