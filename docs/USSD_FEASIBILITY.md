# USSD feasibility and limits

DialPay uses public Android APIs and must respect both platform and Play policy limits.

## What is feasible today

- Start a USSD request with `TelephonyManager.sendUssdRequest`.
- Receive a success or failure callback for that request.
- Select SIM/subscription context on supported dual-SIM devices.
- Fall back to the phone dialer for manual completion when automation is not possible.

## What is not guaranteed

- A fully automated multi-step `*99#` menu flow on all Android devices.
- Uniform behavior across carriers, OEM dialers, and SIM profiles.
- Deterministic parsing of every bank response format.

## Product strategy

1. Treat native USSD API as a best-effort accelerator.
2. Keep dialer fallback as a first-class path.
3. Show clear states: request sent, failed, manual fallback, pending verification.
4. Never mark payment success without reliable bank confirmation.

## Accessibility policy posture

Accessibility automation is not part of DialPay core behavior.
If ever added, it should remain optional, explicit-consent based, and policy-reviewed before release.

