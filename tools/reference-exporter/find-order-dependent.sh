#!/usr/bin/env bash
# Finds recipes that depend on object hash order, which differs between launches of the original game.
# Loads the game with three other hash settings and compares each result with the last run.sh output.
# Writes reference/order-dependent.json. Run run.sh first.
set -euo pipefail

tool="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
base="$tool/run/output"
[ -f "$base/SUMMARY.md" ] || { echo "Run run.sh first." >&2; exit 1; }

jobs=()
for mode in 0 4 5; do
	"$tool/launch.sh" "$tool/run/hash-$mode" "$mode" &
	jobs+=($!)
done
for job in "${jobs[@]}"; do wait "$job"; done

python3 -I "$tool/src/compare/order_dependent.py" "$tool/../../reference/order-dependent.json" "$base" "$tool"/run/hash-{0,4,5}/output
