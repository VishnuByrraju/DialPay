#!/usr/bin/env bash
set -euo pipefail

if ! command -v cargo-ndk >/dev/null 2>&1; then
  echo "cargo-ndk is required. Install with: cargo install cargo-ndk"
  exit 1
fi

cd "$(dirname "$0")/.."

mkdir -p android-shell/app/src/main/jniLibs

cd crates/dialpay-ffi
cargo ndk -t arm64-v8a -o ../../android-shell/app/src/main/jniLibs build --release
cargo ndk -t armeabi-v7a -o ../../android-shell/app/src/main/jniLibs build --release
cargo ndk -t x86_64 -o ../../android-shell/app/src/main/jniLibs build --release
cargo ndk -t x86 -o ../../android-shell/app/src/main/jniLibs build --release

echo "Rust Android libs generated in android-shell/app/src/main/jniLibs"

