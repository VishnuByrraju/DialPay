#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")/.."

cargo fmt --all -- --check
cargo clippy --workspace --all-targets --all-features -- -D warnings
cargo test --workspace --all-features
cargo build --workspace --release

mkdir -p dist
cp target/release/dialpay-cli dist/

cd dist
sha256sum dialpay-cli > SHA256SUMS.txt

echo "Release artifacts ready in dist/"

