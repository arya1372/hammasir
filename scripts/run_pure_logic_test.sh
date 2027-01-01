#!/usr/bin/env sh
set -eu
ROOT="$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)"
OUT="${TMPDIR:-/tmp}/hammasir-pure-logic-test.jar"
kotlinc "$ROOT/scripts/pure_logic_test.kt" -include-runtime -d "$OUT"
java -jar "$OUT"
