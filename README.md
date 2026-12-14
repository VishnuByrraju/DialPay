# DialPay

DialPay is an offline-first Android payment client that acts as a modern UI over India’s existing `*99#` USSD UPI rails.

This repository is Rust-first:

- Rust for domain logic, UI model, storage, and FFI contract
- Minimal Android Kotlin shell only for platform APIs (USSD, permissions, lifecycle)
- No server required for MVP

## Status

MVP scaffold complete:

- USSD session engine with tests
- Encrypted local journal with tests
- Proprietary Rust UI model
- FFI bridge crate for Android integration
- CLI demo for end-to-end local flow
- CI + release workflows
- Compose Android app with multi-screen payment flow
- Gradle wrapper included for reproducible Android builds
- Native USSD quick actions for balance, mini statement and UPI PIN menu, answered inside the app (dialer is opt-in only)
- Payment execution stores local attempt status as pending/manual fallback unless explicitly confirmed
- Theme modes (system/light/dark), local settings persistence and default method selection
- Local UPI QR payload parsing, saved recipients and CSV export preview for history
- Room-backed local history and recipient persistence with one-time migration from legacy SharedPreferences
- DataStore-backed settings (theme, default method, app lock and migration flags)
- Biometric app lock flow and encrypted local history snapshot (Android Keystore via EncryptedSharedPreferences)
- CameraX + ML Kit QR scanning screen wired into UPI URI payment prefill flow
- Dual-SIM preference selection in Settings with subscription-aware USSD requests
- Transaction-state model (`Attempted`, `Pending`, `Confirmed`, `Failed`, `Unknown`) with response classification heuristics
- History reconciliation details UI with manual state correction and SIM/response context
- Initial ViewModel/repository seams for payment orchestration and history workflows (DI-ready path)
- Room-backed transaction audit timeline (created, reconciled, retry prefill, note) in history detail
- Dedicated `HistoryDetailViewModel` for detail/reconciliation/audit note orchestration
- Local scheduled payment reminders (Room + AlarmManager + notifications) with recipient-level quick scheduling
- Recipient flow extraction into `RecipientViewModel` + repository seam (recipients/reminders)
- Rule-based recurring reminders (weekly/monthly repeat scheduling handled locally on-device)
- Send draft, settings and permission orchestration moved into dedicated ViewModels (`SendDraftViewModel`, `SettingsViewModel`, `PermissionViewModel`)
- Local bill tracker with recurring bills, due buckets (overdue/today/week/upcoming), and AlarmManager-driven due notifications
- Navigation state extraction into a dedicated `NavigationViewModel`
- Bill edit lifecycle (update existing local bill rules/details without cloud sync)
- Local insights dashboard for transaction/bill analytics (state mix, monthly spend, due-week exposure)
- Bill tracker calendar-style month grouping (toggle between urgency buckets and month sections)
- Feature screen modularization into dedicated Compose files (`screens/HomeScreen`, `screens/RecipientsScreen`, `screens/BillsScreen`, `screens/AnalyticsScreen`)
- Bill payment history ledger + analytics (on-time/late counts, paid-by-month totals, recent payment timeline), stored fully local
- Additional screen decomposition for maintainability (`screens/QrScanScreen`, `screens/SettingsScreen`, `screens/PaymentScreens`, `screens/HistoryScreens`)
- Advanced local history filters (state, amount range, recency window) for faster offline reconciliation
- Local receipt/export UX upgrades: receipt preview from transaction detail and bill-payment CSV preview export
- In-app USSD console: send any code through the SIM, read the raw network response, no dialer redirect
- USSD failure transparency: carrier failure codes (-1, -2) and request timeouts explained in the result screen
- Recipient categories and free-form tags with local filtering, stored in the local Room database (schema v8)

## Repository layout

```text
DialPay/
  android-shell/              # Minimal Android bridge shell (Kotlin)
  crates/
    dialpay-core/             # USSD flow engine, parser, validation
    dialpay-storage/          # Encrypted local transaction journal
    dialpay-ui/               # Proprietary Rust UI model + design tokens
    dialpay-ffi/              # C ABI/JNI-friendly bridge
    dialpay-cli/              # Local demo binary
  .github/workflows/          # CI and release pipelines
  docs/                       # Architecture and release docs
```

## Build and test

Prerequisites:

- Rust stable toolchain
- Android SDK/NDK only for mobile package builds

Commands:

```bash
cargo fmt --all
cargo clippy --workspace --all-targets --all-features -- -D warnings
cargo test --workspace
cargo run -p dialpay-cli -- demo

# Android (after Java + SDK setup)
cd android-shell
./gradlew assembleDebug bundleDebug testDebugUnitTest

# Full local package output (Rust + Android + checksums)
pwsh ./scripts/package-all.ps1
```

`package-all.ps1` also builds Rust Android `.so` files and verifies they are present inside the generated APK and AAB.
The resulting JNI libraries are versioned in `android-shell/app/src/main/jniLibs/` for deterministic CI packaging.

## Android integration

The app uses Android public telephony API to trigger USSD:

- `TelephonyManager.sendUssdRequest()` for supported flows, responses rendered in the app
- A local 45 s timeout so a silent carrier cannot leave the UI stuck on "Processing"
- Explicit failure codes shown in-app (`-1` network rejection, `-2` service unavailable)
- The dialer intent is only fired from a button the user taps; a failed USSD request never opens it

The Kotlin shell is intentionally small and keeps product logic in Rust.

## Security notes

- Local transaction journal is encrypted at rest
- UPI PIN is never persisted
- No internet permission needed for core USSD mode

## OSS process

- Branching: `main`, `develop`, `feature/*`, `release/*`, `hotfix/*`
- Conventional commits
- Pull request review + required CI checks
- SemVer release tags: `vX.Y.Z`

See `CONTRIBUTING.md` and `docs/RELEASE.md`.

For Android packaging details, see `docs/ANDROID_BUILD.md`.
For branch and PR workflow, see `docs/GIT_FLOW.md`.
For mandatory real SIM/device verification, see `docs/DEVICE_VALIDATION.md`.
For USSD technical constraints and strategy, see `docs/USSD_FEASIBILITY.md`.

Latest downloadable build artifacts are mirrored under `artifacts/v0.1.10/`.

