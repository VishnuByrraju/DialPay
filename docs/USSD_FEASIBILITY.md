# USSD feasibility and limits

DialPay uses public Android APIs and must respect both platform and Play policy limits.

## What is feasible today

- Start a USSD request with `TelephonyManager.sendUssdRequest`.
- Receive a success or failure callback for that request (with a local timeout so the UI never hangs).
- Read the network response inside the app, including the failure code when the carrier refuses the request.
- Select SIM/subscription context on supported dual-SIM devices.
- Send any USSD code from the in-app console and keep the response in the app.
- Offer the dialer as an optional, explicit user action only. DialPay never redirects to the dialer by itself.

## What is not guaranteed

- A fully automated multi-step `*99#` menu flow on all Android devices.
- Uniform behavior across carriers, OEM dialers, and SIM profiles.
- Deterministic parsing of every bank response format.

## Product strategy

1. Treat native USSD API as a best-effort accelerator.
2. Keep every result inside the app: response text, failure code and timeout are shown in-app.
3. Keep the dialer as an optional manual path behind a button, never as an automatic redirect.
4. Show clear states: request sent, failed in-app, pending verification.
5. Never mark payment success without reliable bank confirmation.

## Accessibility policy posture

Accessibility automation is not part of DialPay core behavior.
If ever added, it should remain optional, explicit-consent based, and policy-reviewed before release.

