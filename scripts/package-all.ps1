param(
    [string]$AndroidSdk = $env:ANDROID_HOME,
    [string]$JavaHome = $env:JAVA_HOME
)

$ErrorActionPreference = 'Stop'

if ([string]::IsNullOrWhiteSpace($JavaHome) -or -not (Test-Path $JavaHome)) {
    throw "JAVA_HOME is not set or invalid."
}

if ([string]::IsNullOrWhiteSpace($AndroidSdk) -or -not (Test-Path $AndroidSdk)) {
    throw "ANDROID_HOME is not set or invalid."
}

$env:JAVA_HOME = $JavaHome
$env:ANDROID_HOME = $AndroidSdk
$env:Path = "$JavaHome\bin;" + $env:Path

$repoRoot = Split-Path -Parent $PSScriptRoot
$androidRoot = Join-Path $repoRoot "android-shell"
$dist = Join-Path $repoRoot "dist"

Write-Host "Running Rust checks..."
cargo test --workspace --manifest-path (Join-Path $repoRoot "Cargo.toml")
cargo build --workspace --release --manifest-path (Join-Path $repoRoot "Cargo.toml")

Write-Host "Running Android checks..."
Push-Location $androidRoot
try {
    .\gradlew.bat testDebugUnitTest assembleDebug bundleDebug lintDebug
}
finally {
    Pop-Location
}

if (Test-Path $dist) {
    Remove-Item -Recurse -Force $dist
}
New-Item -ItemType Directory -Force $dist | Out-Null

$cli = Join-Path $repoRoot "target\release\dialpay-cli.exe"
if (Test-Path $cli) {
    Copy-Item $cli $dist
}

$apk = Join-Path $androidRoot "app\build\outputs\apk\debug\app-debug.apk"
$aab = Join-Path $androidRoot "app\build\outputs\bundle\debug\app-debug.aab"

Copy-Item $apk $dist
Copy-Item $aab $dist

$checksumsFile = Join-Path $dist "SHA256SUMS.txt"
$hashLines = @()

Get-ChildItem -File $dist | ForEach-Object {
    $hash = (Get-FileHash $_.FullName -Algorithm SHA256).Hash.ToLower()
    $hashLines += "$hash  $($_.Name)"
}

$hashLines | Set-Content -Path $checksumsFile -Encoding ascii

Write-Host "Artifacts available in $dist"

