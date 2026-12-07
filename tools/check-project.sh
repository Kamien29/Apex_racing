#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
echo '[1/3] Physics smoke tests'
"$ROOT/tools/run-physics-tests.sh"
echo '[2/3] Backend JavaScript syntax'
find "$ROOT/backend/api" "$ROOT/backend/lib" "$ROOT/backend/test" -type f -name '*.js' -print0 \
  | xargs -0 -r -n1 node --check
echo '[3/3] Backend validation tests'
node --test "$ROOT/backend/test/http.test.js"
echo 'PROJECT_CHECKS_OK'
