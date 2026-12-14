# Android Shell

This module is a thin platform bridge around Rust logic.

Responsibilities:

- Request runtime permission for `CALL_PHONE`
- Trigger USSD via `TelephonyManager.sendUssdRequest`
- Forward user input and network responses to Rust through JNI + FFI

Non-goals:

- No business logic
- No transaction persistence
- No payment decisions

Those responsibilities stay in Rust crates.

## Native bridge

- Kotlin static bridge: `NativeRustBridge.kt`
- JNI symbols are implemented in `crates/dialpay-ffi/src/lib.rs`
- Native library name: `dialpay_ffi`

