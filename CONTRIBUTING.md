# Contributing to DialPay

## Branching model

- `main`: production-ready code only
- `develop`: integration branch
- `feature/<topic>`: features from `develop`
- `fix/<topic>`: bug fixes from `develop`
- `release/vX.Y.Z`: release hardening
- `hotfix/vX.Y.Z`: urgent fixes from `main`

## Commit style

Use Conventional Commits:

- `feat:` new functionality
- `fix:` bug fix
- `docs:` documentation only
- `test:` tests
- `refactor:` code structure improvements
- `ci:` workflow or automation changes

## Pull requests

1. Link issue
2. Keep scope small and focused
3. Add or update tests
4. Update docs if behavior changes
5. Ensure CI passes

## Commenting standards

- Use rustdoc or KDoc on public APIs
- Explain why for non-obvious decisions
- For deferred work, use `TODO(#issue-id): note`

## Security rules

- Never commit UPI PIN or real credentials
- Never commit signing keys
- Avoid logging sensitive transaction fields

