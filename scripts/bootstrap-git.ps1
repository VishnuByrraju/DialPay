param(
    [string]$Remote = "origin"
)

Write-Host "Creating develop branch..."
git checkout -b develop
git push -u $Remote develop

Write-Host "Done. Configure branch protection for main and develop in GitHub settings."

