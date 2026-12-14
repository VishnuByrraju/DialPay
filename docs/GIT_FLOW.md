# Git workflow

## Protected branches

- `main`
- `develop`

## Branch naming

- `feature/<topic>`
- `fix/<topic>`
- `release/vX.Y.Z`
- `hotfix/vX.Y.Z`

## Merge rules

- Use pull requests only
- Require at least one reviewer
- Require CI checks to pass
- Prefer squash merge for feature branches

## Example

```bash
git checkout develop
git pull
git checkout -b feature/ussd-balance-flow

# commit with conventional messages
git commit -m "feat(core): add balance inquiry state"

git push -u origin feature/ussd-balance-flow
```

PowerShell helper for first-time branch setup:

```powershell
./scripts/bootstrap-git.ps1
```

