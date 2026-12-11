# QuotaPulse

QuotaPulse is an offline Android mobile data tracker built for Indian prepaid and postpaid mobile plans (Jio, Airtel, Vi, BSNL, and custom configurations). It separates metered 4G daily caps from unmetered 5G usage, accounts for stacked rollovers, bonuses, and data boosters, and stores all data strictly on-device.

## Download

Pre-built APKs are published on the [Releases](../../releases) page.

1. Open [Releases](../../releases) and download the latest `QuotaPulse-v*.apk`.
2. Optionally verify the file against the attached `SHA256SUMS.txt`.
3. Install the APK on a device running Android 7.0 (API 24) or higher.

On Android 13+, sideloaded APKs require unlocking **Restricted settings** before granting Usage Access: attempt to enable Usage Access once, then open **Settings → Apps → QuotaPulse → Allow restricted settings** (in the top-right `⋮` menu on Android 13–14, or near the bottom of App Info on Android 15+).

## What It Solves

Most Indian mobile plans pair an unlimited 5G allowance with a hard daily 4G cap (for example, 2 GB/day). Standard Android data counters combine all cellular bytes into a single total, making them inaccurate whenever a phone switches between 5G and 4G.

QuotaPulse addresses this directly:

- **4G / 5G NR Split**: Uses `TelephonyDisplayInfo` together with `SignalStrength` (`CellSignalStrengthNr`) to verify an active 5G NR radio carrier rather than relying solely on the status-bar 5G icon. On NSA networks where the device falls back to an LTE anchor, traffic is counted against the 4G cap. Users can choose between *NR Signal* (default for Airtel/Vi), *5G SA Only* (default for Jio), or *OS Icon*.
- **Stacked Quota Accounting**: Tracks depletion in carrier priority order: **Base 4G Quota → Unlocked Rollover → Bonus Data → Earliest-Expiring Top-Up Booster**.
- **Carrier Presets & Custom Plans**: Includes presets and data boosters for Jio, Airtel, Vi, and BSNL, plus a custom plan builder supporting daily resets, lump-sum packs, monthly billing cycles, weekend/cycle rollover rules, off-peak unmetered windows (e.g., 12 AM – 6 AM), and dual-SIM profiles.
- **Pre-Install & Historical Handling**: Past cycle days imported from Android Usage Access are recorded in a unified total cellular bucket rather than being misattributed to 4G. On the day a plan is activated, prior cellular usage defaults to 0 GB on 4G (with an option to enter the exact 4G counter from MyJio, Airtel Thanks, or the Vi app), and 5G usage for the day is derived as `Total Today − 4G Today`.
- **Widget & Alerts**: Includes a home screen widget for remaining 4G balance and active radio state, plus configurable local notifications for usage thresholds (50% / 80% / 90% / 100%), burn-rate projections, pack expiry, and 4G fallback events.

## Privacy & Permissions

QuotaPulse operates completely offline.

- **No network access**: `android.permission.INTERNET` is not declared in the manifest. The app cannot send or receive data over the network.
- **No cloud backup**: `android:allowBackup="false"` and explicit data extraction exclusions prevent Android Auto Backup or device transfer from copying the local database off the device.
- **Optional permissions**:
  - `PACKAGE_USAGE_STATS` — Optional; reads OS cellular byte totals, past-cycle daily history, and per-app mobile usage via `NetworkStatsManager`.
  - `READ_PHONE_STATE` — Optional; enables live 4G LTE / 5G SA / 5G NSA radio detection and NR signal verification.
  - `POST_NOTIFICATIONS` — Optional (Android 13+); required only for threshold and 4G fallback alerts.

---

## Development

### Stack

- **Language & UI**: Kotlin, Jetpack Compose, Material 3, local bundled fonts (`Instrument Sans`, `DM Sans`).
- **Storage**: Room (SQLite, schema v3) for plans, add-on buckets, daily ledgers, ISP presets, and alert configuration; Jetpack DataStore for `TrafficStats` fallback baselines.
- **Telemetry & Background Work**: `NetworkStatsManager`, `TrafficStats`, `TelephonyCallback` (`DisplayInfoListener` + `SignalStrengthsListener`), opt-in `dataSync` foreground service (`RadioSplitMonitorService`), `WorkManager` (`QuotaMonitorWorker`), and `AppWidgetProvider` (`QuotaWidgetProvider`).

### Repository Layout

```text
app/src/main/java/com/example/
├── MainActivity.kt                      # HorizontalPager navigation, BackHandler, modal sheets
├── data/
│   ├── local/                           # Room entities, DAO, database, ISP catalog seed
│   ├── model/                           # Carrier, QuotaCadence, RolloverMode, FiveGVerificationMode
│   └── repository/QuotaRepository.kt    # Plan activation anchoring, backfill, calibration, delta writes
├── domain/
│   ├── StackedQuotaCalculator.kt        # Pure quota depletion & 4G/5G snapshot calculation
│   └── DataFormatters.kt                # Data size, currency, and reset-window formatting
├── telemetry/
│   ├── RadioGenerationTracker.kt        # Synchronized 5G SA/NSA & NR cell signal tracker
│   ├── RadioSplitMonitorService.kt      # Opt-in foreground service for live byte-delta attribution
│   └── UsageTelemetryProvider.kt        # NetworkStatsManager + TrafficStats fallback
├── ui/
│   ├── theme/                           # Color palette and typography
│   ├── components/                      # Dial gauge, 7-day chart, carrier logos, dock, sheets
│   ├── screens/                         # Dashboard, Plans, Insights, Guard/Alerts
│   └── viewmodel/QuotaPulseViewModel.kt # StateFlow combining Room and live radio state
├── widget/QuotaWidgetProvider.kt        # Home screen widget provider
└── worker/                              # WorkManager periodic checks and notification builder
```

### Building Locally

Requirements: **JDK 21**, **Android SDK** (`compileSdk 36.1`, `minSdk 24`).

1. Create a local `debug.keystore` once after cloning (if not already present):
   ```bash
   keytool -genkeypair -keystore debug.keystore -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
   ```
2. Build the debug APK:
   ```bash
   ./gradlew :app:assembleDebug
   ```
3. Run unit tests:
   ```bash
   ./gradlew :app:testDebugUnitTest --tests com.example.ExampleUnitTest
   ```

### Releases (GitHub Actions)

`.github/workflows/release-apk.yml` runs automatically on every push to `main`: it runs the unit tests, increments the patch version from the latest `vX.Y.Z` tag to `vX.Y.(Z+1)` (starting at `v1.0.0`), injects the matching Android `versionCode` and `versionName`, builds the APK with `SHA256SUMS.txt`, and publishes a GitHub Release.

- **Automatic patch release**: Push or commit to `main` (queues cleanly without duplicate runs).
- **Manual minor/major bump**: Push a tag such as `v1.1.0` or `v2.0.0`, or run **Actions → Release Android APK → Run workflow** with an override tag; subsequent commits to `main` will continue incrementing from that new version.

By default, the workflow builds a debug-signed APK so releases work with no extra setup. To build a release-signed APK, configure these repository secrets under **Settings → Secrets and variables → Actions**:

| Secret | Value |
|---|---|
| `RELEASE_KEYSTORE_BASE64` | Base64-encoded `.jks` keystore (`base64 -w 0 my-upload-key.jks`) containing alias `upload` |
| `STORE_PASSWORD` | Keystore password |
| `KEY_PASSWORD` | Key password for alias `upload` |

## License

Released under the [MIT License](LICENSE). Carrier names and logos (Jio, Airtel, Vi, BSNL) are trademarks of their respective owners and are used solely for carrier identification.

