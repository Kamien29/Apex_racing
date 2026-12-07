#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
OUT="$ROOT/.tmp-physics-classes"
rm -rf "$OUT"
mkdir -p "$OUT"
trap 'rm -rf "$OUT"' EXIT
find "$ROOT/android/core/src/main/java/com/apex/racing/physics" -name '*.java' -print0 \
  | xargs -0 javac -encoding UTF-8 -d "$OUT"
java -cp "$OUT" com.apex.racing.physics.PhysicsSmokeTest
