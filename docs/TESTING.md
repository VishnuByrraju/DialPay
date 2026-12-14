# Testing strategy

## Unit tests

- `dialpay-core`: parser and flow transitions
- `dialpay-storage`: encryption round-trip and corruption detection
- `dialpay-ui`: screen model generation
- `dialpay-ffi`: safe wrapper behavior

## Integration tests

- CLI end-to-end demo path
- JNI bridge test (Android instrumentation, future step)

## Manual device testing

1. Disable mobile data
2. Keep SIM and cellular network active
3. Open app and trigger Send Money
4. Validate `*99#` menu and round-trip behavior

