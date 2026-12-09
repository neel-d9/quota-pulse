# QuotaPulse

**QuotaPulse** is a dark-first, strictly on-device Android mobile data tracker built for Indian prepaid and postpaid plans (**Jio, Airtel, Vi, BSNL**, plus fully custom plans). It separates **4G metered daily caps** from **unlimited 5G NR traffic**, tracks stacked rollovers, bonuses, and top-up boosters, and gives you a live OLED home screen widget — without ever connecting to the internet.

---

## For Users

### Download & Install (APK)

1. Open the **[Releases](../../releases)** page of this repository.
2. Download the latest `QuotaPulse-v*.apk` file from the release assets (optionally verify it against `SHA256SUMS.txt`).
3. Tap the downloaded APK on your Android phone (Android 7.0 / API 24 or higher) and allow installation from your browser or file manager.

### Key Features

- **Real 4G vs 5G NR Split**: Most Indian plans give unlimited 5G while still enforcing a strict daily 4G cap (e.g., 2 GB/day). QuotaPulse verifies an active **5G NR cell signal** (`CellSignalStrengthNr` + `TelephonyDisplayInfo`) instead of blindly trusting the status-bar 5G icon, preventing false-5G drift on LTE anchors.
- **Built-In Indian Carrier Catalog & Custom Plans**: Pre-loaded plans and data boosters for **Jio, Airtel, Vi, and BSNL** with authentic carrier logos, plus a Custom Plan Builder supporting daily resets, bulk/lump-sum packs, monthly billing cycles, weekend/monthly rollovers, off-peak free windows (e.g., Vi Binge All Night 12 AM – 6 AM), and dual-SIM switching.
- **Stacked Quota Engine**: Automatically drains your active quotas in real carrier order: **Base 4G Cap → Unlocked Rollover → Bonus Data → Earliest-Expiring Top-Up Booster**.
- **Smart Pre-Install & Historical Handling**:
  - Past cycle days imported from Android Usage Access stay in a clean **unified cellular usage** bucket (never dumped into today's 4G cap).
  - Pre-install cellular data on the day you activate a plan defaults to **0 GB 4G** so your daily cap isn't falsely depleted, with a one-tap **Set 4G** sync option to match your carrier app (MyJio, Airtel Thanks, Vi). Today's 5G usage is calculated cleanly as `Total Today − 4G Today`.
- **OLED Home Screen Widget & Alerts**: Monitor remaining 4G quota, active 4G/5G radio state, and pace estimates right from your home screen, with optional alerts at 50% / 80% / 90% / 100%, fast-burn warnings, expiry reminders, and 4G fallback alerts.

### Privacy & Permissions

QuotaPulse is designed to be **zero-surveillance**:

- **No Internet Permission**: The app does not declare `android.permission.INTERNET`. The Android OS physically prevents it from sending any data off your device.
- **No Cloud Backups**: Android Auto Backup and cloud extraction are explicitly disabled (`allowBackup="false"`). Your plans and usage ledger stay strictly in private on-device storage.
- **Opt-In Permissions Only**:
  - *Usage Access (`PACKAGE_USAGE_STATS`)* — Optional; enables OS-accurate daily cellular totals, past-cycle history import, and per-app cellular breakdown.
  - *Phone State (`READ_PHONE_STATE`)* — Optional; enables live 4G LTE vs 5G SA/NSA and active NR cell signal verification.
  - *Notifications (`POST_NOTIFICATIONS`)* — Optional (Android 13+); enables quota threshold and 4G fallback alerts.

---

## For Developers

### Tech Stack

- **Language & UI**: Kotlin, Jetpack Compose, Material 3, Edge-to-Edge OLED theme (`Instrument Sans` + `DM Sans` bundled locally in `res/font/`).
- **Navigation & Motion**: Pre-composed `HorizontalPager` with GPU `graphicsLayer` depth scaling, 1:1 synced floating pill dock, and `BackHandler` return-to-Home support.
- **Persistence**: Room (SQLite, schema v3) for plans, add-on buckets, daily usage ledgers, ISP presets, and alert config; Jetpack DataStore for fallback counter baselines.
- **Background & Telemetry**: `NetworkStatsManager`, `TrafficStats`, `TelephonyCallback` (`DisplayInfoListener` + `SignalStrengthsListener`), opt-in `dataSync` Foreground Service (`RadioSplitMonitorService`), `WorkManager` (`QuotaMonitorWorker`), and `AppWidgetProvider` (`QuotaWidgetProvider`).

### Project Structure

```text
app/src/main/java/com/example/
├── MainActivity.kt                      # HorizontalPager shell, BackHandler, modal sheets
├── data/
│   ├── local/                           # Room entities, DAO, database, Indian ISP catalog seed
│   ├── model/                           # Carrier, QuotaCadence, RolloverMode, FiveGVerificationMode
│   └── repository/QuotaRepository.kt    # Plan activation anchoring, backfill, calibration, deltas
├── domain/
│   ├── StackedQuotaCalculator.kt        # Pure deterministic quota drain & 4G/5G snapshot math
│   └── DataFormatters.kt                # Compact MB/GB, currency, and reset-window formatters
├── telemetry/
│   ├── RadioGenerationTracker.kt        # Thread-safe dual-factor 5G SA/NSA & NR cell verifier
│   ├── RadioSplitMonitorService.kt      # Opt-in foreground service for live byte-delta splitting
│   └── UsageTelemetryProvider.kt        # NetworkStatsManager + TrafficStats fallback provider
├── ui/
│   ├── theme/                           # OLED Void palette, Instrument Sans + DM Sans typography
│   ├── components/                      # Dial gauge, 7-day chart, CarrierLogo, dock, modal sheets
│   ├── screens/                         # Dashboard, Plans Catalog, Insights, Guard/Alerts
│   └── viewmodel/QuotaPulseViewModel.kt # Unidirectional StateFlow combining Room + live radio
├── widget/QuotaWidgetProvider.kt        # OLED home screen widget with refresh & quick Top-Up
└── worker/                              # WorkManager periodic checks & notification channels
```

### Local Build & Testing

**Prerequisites**: JDK 17, Android SDK (API 36 compileSdk / API 24 minSdk).

1. Restore the local debug keystore (only needed once after a fresh clone):
   ```bash
   base64 -d debug.keystore.base64 > debug.keystore
   ```
2. Build the debug APK:
   ```bash
   ./gradlew :app:assembleDebug
   ```
3. Run the pure JVM domain & radio unit tests:
   ```bash
   ./gradlew :app:testDebugUnitTest --tests com.example.ExampleUnitTest
   ```

### Publishing APK Releases via GitHub Actions

This repository includes `.github/workflows/release-apk.yml`, which automatically runs unit tests, compiles the APK, computes `SHA256SUMS.txt`, and publishes a GitHub Release with downloadable assets.

- **Option A — Tag Push**:
  ```bash
  git tag v1.0.0
  git push origin v1.0.0
  ```
- **Option B — One-Click in GitHub UI**:
  Go to **Actions → Release Android APK → Run workflow**, enter a version tag (e.g., `v1.0.0`), and click **Run workflow**.

#### Optional Production Release Signing

Out of the box, the workflow builds a ready-to-install signed APK with zero extra configuration. To sign releases with your own upload keystore, add these three secrets under **Settings → Secrets and variables → Actions**:

| Secret Name | Description |
|---|---|
| `RELEASE_KEYSTORE_BASE64` | Base64-encoded `.jks` keystore (`base64 -w 0 my-upload-key.jks`) with alias `upload` |
| `STORE_PASSWORD` | Keystore password |
| `KEY_PASSWORD` | Key password for alias `upload` |
