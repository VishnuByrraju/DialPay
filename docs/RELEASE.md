# Release process

## Versioning

- Semantic Versioning (`vMAJOR.MINOR.PATCH`)

## Branch flow

1. Cut `release/vX.Y.Z` from `develop`
2. Stabilize and test
3. Merge into `main` and tag `vX.Y.Z`
4. Merge back to `develop`

## Release checklist

- [ ] CI is green
- [ ] Changelog updated
- [ ] Security scan reviewed
- [ ] Tag created and pushed
- [ ] Release artifacts uploaded
- [ ] Checksums published

## Package outputs

- CLI binary (`dialpay-cli`)
- Android artifacts (APK/AAB) when Android signing pipeline is configured

