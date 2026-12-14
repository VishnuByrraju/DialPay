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

if (-not (Get-Command cargo-ndk -ErrorAction SilentlyContinue)) {
    throw "cargo-ndk is required. Install with: cargo install cargo-ndk"
}

$ndkRoot = $null
$ndkParent = Join-Path $AndroidSdk "ndk"
if (Test-Path $ndkParent) {
    $ndkRoot = Get-ChildItem $ndkParent -Directory | Sort-Object Name -Descending | Select-Object -First 1
}

if (-not $ndkRoot) {
    throw "Android NDK not found under $ndkParent"
}

$env:ANDROID_NDK_HOME = $ndkRoot.FullName
$env:ANDROID_NDK_ROOT = $ndkRoot.FullName

Write-Host "Building Rust Android native libraries..."
$ffiRoot = Join-Path $repoRoot "crates\dialpay-ffi"
$jniLibsRoot = Join-Path $repoRoot "android-shell\app\src\main\jniLibs"

if (Test-Path $jniLibsRoot) {
    Remove-Item -Recurse -Force $jniLibsRoot
}
New-Item -ItemType Directory -Force $jniLibsRoot | Out-Null

Push-Location $ffiRoot
try {
    cargo ndk -t arm64-v8a -o ../../android-shell/app/src/main/jniLibs build --release
    cargo ndk -t armeabi-v7a -o ../../android-shell/app/src/main/jniLibs build --release
    cargo ndk -t x86_64 -o ../../android-shell/app/src/main/jniLibs build --release
    cargo ndk -t x86 -o ../../android-shell/app/src/main/jniLibs build --release
}
finally {
    Pop-Location
}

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

function Test-NativeLibInZip {
    param(
        [string]$ZipPath,
        [string]$Prefix
    )

    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $zip = [IO.Compression.ZipFile]::OpenRead($ZipPath)
    try {
        $required = @(
            "$Prefix/arm64-v8a/libdialpay_ffi.so",
            "$Prefix/armeabi-v7a/libdialpay_ffi.so",
            "$Prefix/x86/libdialpay_ffi.so",
            "$Prefix/x86_64/libdialpay_ffi.so"
        )

        foreach ($entry in $required) {
            if (-not ($zip.Entries | Where-Object { $_.FullName -eq $entry })) {
                throw "Missing native library in package: $entry"
            }
        }
    }
    finally {
        $zip.Dispose()
    }
}

Test-NativeLibInZip -ZipPath $apk -Prefix "lib"
Test-NativeLibInZip -ZipPath $aab -Prefix "base/lib"

$checksumsFile = Join-Path $dist "SHA256SUMS.txt"
$hashLines = @()

Get-ChildItem -File $dist | ForEach-Object {
    $hash = (Get-FileHash $_.FullName -Algorithm SHA256).Hash.ToLower()
    $hashLines += "$hash  $($_.Name)"
}

$hashLines | Set-Content -Path $checksumsFile -Encoding ascii

Write-Host "Artifacts available in $dist"

