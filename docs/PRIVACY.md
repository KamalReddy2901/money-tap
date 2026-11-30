# Privacy and security

Money Tap handles sensitive financial information. These are the rules the code follows. If a change would break one, it needs the owner's explicit approval first.

## What the app can access

| Permission / access | Why | When |
|---|---|---|
| RECEIVE_SMS | Read incoming Axis Bank debit alerts | Only after you switch on "Read Axis Bank SMS" |
| READ_SMS | One-time import of the last 60 days of Axis Bank alerts | Only when you tap "Import recent bank SMS" |
| Notification access (optional) | Read Axis alerts from Google/Samsung Messages notifications instead of SMS permission | Only if you grant it in Android settings |
| POST_NOTIFICATIONS | Review and budget alerts (also mirrored to the watch) | Asked with detection |
| USE_BIOMETRIC | Optional app lock | Only if you turn on App lock |

**Not requested:** INTERNET, contacts, location, accessibility services, account access. The phone and watch apps have no internet permission at all.

### Decision on SMS (2026-11-30)
The original brief said not to use SMS permissions as a workaround. Kamal's payment apps (BHIM, Supermoney) have notifications turned off, so Axis Bank SMS are the only reliable local signal. Kamal approved reading bank SMS on the device, with the limits below. The notification-listener path is offered as an alternative that needs no SMS permission.

## How bank messages are handled
1. **Sender allowlist first.** Only DLT sender ids matching `XX-AXISBK` / `XX-AXISBK-S` are looked at. Every other SMS is ignored before its text is assembled; for the inbox import, the query itself asks Android only for AXISBK senders. For notifications, only Google Messages and Samsung Messages are considered, and only conversations titled with a bank sender id.
2. **OTP filter.** Anything mentioning OTP, password, passcode, verification code, CVV or PIN is dropped, even from the bank.
3. **Only verified formats are parsed.** Unknown Axis formats are counted ("N messages in a format Money Tap doesn't know yet") and discarded, never guessed.
4. **Only fields are kept:** amount, time, masked account (XX1234), UPI reference, payee name, and a confidence score. The message text itself is never stored, logged, or sent anywhere.
5. Detected payments are stored as NEEDS_REVIEW and do not count until you confirm them.
6. You can turn detection off at any time (Settings › Automatic detection) and revoke permissions in Android settings.

No bank credentials, UPI PINs or card numbers are ever requested. Money Tap cannot start or approve payments.

## Storage
- Ledger: Room/SQLite databases in the app's private storage (`money_tap_ledger.db`, demo data separately in `money_tap_demo.db`). Protected by Android's sandbox and file-based encryption, which is tied to your screen lock. Set a screen lock.
- **Android backup is disabled** (`allowBackup=false`, data-extraction rules exclude every domain) so the ledger never goes to Google Drive backup or device-to-device transfer unintentionally.
- App lock (optional): biometric or device credential; re-locks after 60 s in the background; `FLAG_SECURE` hides the app from Recents and blocks screenshots while it is on.

## Watch and the Data Layer
- The watch stores its unsynced expenses and the latest summary in its private storage.
- Phone ↔ watch traffic uses the Wear OS Data Layer. It goes over Bluetooth, or over Wi-Fi/Google's servers when Bluetooth is not available. Google documents this channel as encrypted; Money Tap does not add its own end-to-end encryption.
- What crosses: today/month totals, budgets, review count, category names, presets, the last 5 transaction titles and amounts, and the ids of watch expenses already stored. Raw SMS and notifications never cross.
- "Hide amounts on watch" replaces amounts with ••• on tiles, complications and the watch home. "Hide amounts in notifications" removes amounts from review alerts (which also appear on the watch). Lock-screen versions of review notifications never show amounts.

## Export and backup
- CSV export is **not encrypted**; the app says so when exporting.
- Backups can be protected with a passphrase (PBKDF2-HMAC-SHA256, 210k iterations → AES-256-GCM). Without a passphrase the file is readable by anyone who gets it; the app warns before saving.
- Files are saved only where you choose, through Android's file picker.

## Deleting data
Settings › Delete all data (type DELETE to confirm) erases both ledgers, categories, presets, remembered merchants and settings. Uninstalling the app also deletes everything.

## Development rules
- Never commit real SMS, screenshots of real messages, exports, backups, keystores or `keystore.properties` (all git-ignored).
- Test fixtures are synthetic: names, references, account digits and phone numbers are replaced.
- Never send transaction data or message text to any external service, including AI services.
- Any future cloud sync must be discussed with the owner (privacy and cost) before implementation.
