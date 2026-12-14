# Android build and signing

## Prerequisites

- Android SDK + NDK installed
- JDK 17+
- `cargo-ndk` installed
- Android signing keystore

## Gradle wrapper

The repository includes:

- `android-shell/gradlew`
- `android-shell/gradlew.bat`
- `android-shell/gradle/wrapper/*`

Use the wrapper for all builds instead of a system Gradle install.

## Build native libraries

```bash
./scripts/build-rust-android.sh
```

## Build debug app

From `android-shell/`:

```bash
./gradlew assembleDebug
```

Optional bundle output:

```bash
./gradlew bundleDebug
```

## Build release package

1. Configure signing in `android-shell/app/build.gradle.kts` or via CI secrets
2. Run:

```bash
./gradlew assembleRelease bundleRelease
```

Outputs:

- APK: `android-shell/app/build/outputs/apk/release/`
- AAB: `android-shell/app/build/outputs/bundle/release/`

