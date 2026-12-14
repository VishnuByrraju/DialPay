# Changelog

All notable changes to this project will be documented here.

The format is based on Keep a Changelog and this project follows Semantic Versioning.

## [0.1.10] - 2026-12-14

### Added

- Live CameraX + ML Kit UPI QR scanner with payment prefill
- Dual-SIM routing preference for USSD execution
- Room-backed history and recipient persistence with legacy migration
- DataStore-backed settings and biometric app lock
- Transaction outcome states (`Attempted`, `Pending`, `Confirmed`, `Failed`, `Unknown`)
- History reconciliation detail screen with manual confirm/fail/pending/unknown actions
- Payment orchestration modularization (`PaymentViewModel`, `PaymentFlowRunner`, repository seam)

## [0.1.0] - 2026-12-14

### Added

- Rust workspace scaffold (`core`, `storage`, `ui`, `ffi`, `cli`)
- USSD session engine with tests
- Encrypted local journal with tests
- Proprietary Rust UI model
- Android shell bridge stubs
- CI and release workflows

