#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
BUILD_DIR="$ROOT/build/java"
mkdir -p "$BUILD_DIR"
javac -encoding UTF-8 -d "$BUILD_DIR" "$ROOT/src/java/DirectorioCM.java"
java -cp "$BUILD_DIR" DirectorioCM "$@"
