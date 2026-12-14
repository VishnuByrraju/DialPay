# Architecture

## Product goal

DialPay provides an offline-first, user-friendly interface over `*99#` USSD payment rails.

## Design principles

1. Rust-first product logic
2. Minimal Android shell for platform APIs only
3. Local-first and encrypted storage
4. No mandatory backend

## Components

### `dialpay-core`

- USSD parser
- Payment flow state machine
- Input validation and request generation

### `dialpay-storage`

- Encrypted local journal
- Structured transaction records

### `dialpay-ui`

- Proprietary design tokens
- Rust-native screen models
- Deterministic UI node tree

### `dialpay-ffi`

- C ABI for Android integration
- Controlled boundary between Kotlin and Rust
- JNI export functions used by `NativeRustBridge`

### `dialpay-cli`

- Integration demo for local testing

### `android-shell`

- Permission checks
- USSD dispatch via `TelephonyManager.sendUssdRequest`
- JNI calls to Rust engine

## End-to-end flow

1. User taps Send Money.
2. Rust core starts flow and asks shell to dial `*99#`.
3. Shell returns USSD responses to Rust.
4. Rust state machine computes next action.
5. On completion, Rust persists encrypted journal entry.

