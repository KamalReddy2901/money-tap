# Money Tap

A private, local-first expense tracker for Android and Galaxy Watch (Wear OS), in Indian Rupees.

- **Phone** is the ledger: dashboard, history with search and filters, insights, optional budgets, categories, presets, backup and CSV export.
- **Watch** logs cash in seconds (keypad, voice or presets), works offline, and syncs to the phone. Three tiles and four complications.
- **Automatic detection** reads Axis Bank debit SMS (opt-in) and puts each payment in a Review queue. Nothing counts until you confirm it.
- **No internet permission, no ads, no analytics.** Data stays on your phone. See [PRIVACY.md](docs/PRIVACY.md).

| Phone | Watch |
|---|---|
| ![Home](docs/screenshots/phone-home.png) | ![Watch home](docs/screenshots/watch-home.png) |

More in [docs/screenshots](docs/screenshots). Screens shown use demo data.

## Install (sideload)

You need the two release APKs (`app-release.apk` for the phone, `wear-release.apk` for the watch), signed with the same Money Tap key. Both must be signed with the same key or the phone and watch will not see each other.

### Phone
1. Copy `app-release.apk` to the phone and open it. Allow "Install unknown apps" for your file manager when asked.
2. Open Money Tap and tap **Get started** (or try demo data first).
3. To use bank SMS detection on Android 13+: Android blocks SMS and notification-access permissions for sideloaded apps until you allow them. Open **Settings › Apps › Money Tap › ⋮ (top right) › Allow restricted settings**, then go back to Money Tap › Settings › Automatic detection and switch on **Read Axis Bank SMS**.
4. Optional: tap **Import recent bank SMS** to pull the last 60 days of Axis Bank alerts into Review.

### Galaxy Watch 7 (from a Mac)
1. On the watch: Settings › About watch › Software info › tap **Software version** 5 times to enable Developer options.
2. Settings › Developer options: turn on **ADB debugging** and **Wireless debugging**. Tap Wireless debugging › **Pair new device** and note the IP:port and code.
3. On the Mac (`brew install android-platform-tools` if you don't have `adb`):
   ```sh
   adb pair <ip>:<pair-port>        # enter the 6-digit code
   adb connect <ip>:<debug-port>    # the port shown on the Wireless debugging screen
   adb -s <ip>:<debug-port> install -r wear-release.apk
   ```
4. Open Money Tap on the watch. Add tiles by swiping left on the watch face and tapping **+**. Add complications by long-pressing the watch face › Customise.

You can install the phone APK the same way: `adb install -r app-release.apk` with USB debugging on.

### Updating
Install the new APKs over the old ones (`adb install -r`). Your data is kept. Never uninstall to update: uninstalling deletes the ledger. Make a backup first (Settings › Back up).

## Build from source

Requirements: JDK 17+ and the Android SDK (platform 37, build-tools 36). Android Studio Narwhal or newer works.

```sh
./gradlew test                 # 67 unit tests (core, phone, watch)
./gradlew assembleDebug        # debug APKs
./gradlew assembleRelease      # release APKs (signed with keystore.properties if present, else the debug key)
./gradlew :app:testDebugUnitTest :wear:testDebugUnitTest --tests '*ScreenshotTest*' -Pscreenshots   # refresh docs/screenshots
```

Release signing: put `keystore.properties` and `money-tap-release.jks` in the project root (both are git-ignored). Format:

```
storeFile=money-tap-release.jks
storePassword=...
keyAlias=moneytap
keyPassword=...
```

APKs land in `app/build/outputs/apk/release/` and `wear/build/outputs/apk/release/`.

## Using it

- **Add expense** (phone button or watch). Amount, category, optional merchant and note. Refund, Income and Own transfer are separate types and are never counted as spending.
- **Review** shows detected payments. Tap a category to confirm, "Not a payment" to discard, or resolve a possible duplicate ("Same payment" merges, "Two payments" keeps both).
- **Watch**: Add expense › keypad › category › Save. Or "Say it": "80 for lunch". Presets come from the phone (Settings › Quick-add presets).
- **Review from the watch**: review notifications carry category buttons and are mirrored to the watch by Android.

## Tech stack

Kotlin 2.3, Jetpack Compose (phone) and Compose for Wear OS Material 3 1.7.2 (watch), Room 2.8, Wearable Data Layer for phone/watch sync, Wear Tiles and complications, Robolectric screenshot tests. Modules: `core` (pure Kotlin rules and SMS parser), `sync` (Data Layer contract), `app` (phone), `wear` (watch). AGP 9.5, applicationId `app.moneytap` on both devices.

## Docs

[PRODUCT](docs/PRODUCT.md) · [ARCHITECTURE](docs/ARCHITECTURE.md) · [DATA_MODEL](docs/DATA_MODEL.md) · [PRIVACY](docs/PRIVACY.md) · [ROADMAP](docs/ROADMAP.md) · [CHANGELOG](docs/CHANGELOG.md) · [TESTING](docs/TESTING.md) · [AGENTS](AGENTS.md)
