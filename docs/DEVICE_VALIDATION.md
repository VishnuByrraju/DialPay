# Real device validation (required for release)

This project can be built and packaged in CI, but final USSD behavior must be validated on a real SIM-enabled phone.

## Preconditions

- Android phone with active SIM and cellular signal
- App installed from `app-debug.apk` (or release build)
- Mobile data can be ON or OFF (USSD does not require data)

## Validation checklist

1. Launch DialPay.
2. Open **Send Money**.
3. Enter recipient, amount, and PIN.
4. Tap **Pay via *99#**.
5. Confirm app moves through processing and receives USSD responses.
6. If automatic flow fails, verify **Open Dialer** fallback opens `*99#`.
7. Complete transaction manually if needed.
8. Return to app and verify local history entry exists.

## Pass criteria

- JNI-backed Rust flow starts and no native-load crash occurs.
- At least one successful end-to-end bank/network response is observed.
- Fallback dialer path works.
- History entry is stored locally.

## Capture evidence for release notes

- Device model + Android version
- Carrier name
- Screenshots of success state and history
- Timestamp and masked recipient

