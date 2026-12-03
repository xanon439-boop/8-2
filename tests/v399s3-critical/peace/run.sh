#!/usr/bin/env bash
set -euo pipefail

HERE=$(cd "$(dirname "$0")" && pwd)
ROOT=${AOC2_ROOT:-$(cd "$HERE/../../.." && pwd)}
TOOLS=${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}
JDK=${AOC2_JDK:-$TOOLS/temurin-21.0.11+10}
BASE=$(realpath "${1:?BASE_SMALI required}")
CANDIDATE=$(realpath "${2:?CANDIDATE_SMALI required}")
ENJARIFY=$(realpath "${3:?Enjarify module parent directory required}")
export PYTHONPATH="$ENJARIFY${PYTHONPATH:+:$PYTHONPATH}"
WORK=$(mktemp -d "${TMPDIR:-/tmp}/aoc2-peace-test.XXXXXXXX")
trap 'rm -rf "$WORK"' EXIT
PKG=age/of/civilizations2/jakowski/lukasz

mkdir -p "$WORK/api-source/$PKG" "$WORK/classes" "$WORK/dex"
cp -- "$CANDIDATE/$PKG"/PeaceIdentity399*.smali "$WORK/api-source/$PKG/"
python3 -B "$ROOT/scripts/gpt378a/gen_stubs.py" "$WORK/api-source" "$WORK/api.jar"
"$JDK/bin/javac" -cp "$WORK/api.jar" -d "$WORK/classes" "$HERE/"*.java
mapfile -d '' classes < <(find "$WORK/classes" -name '*.class' -print0)
"$JDK/bin/java" -cp "$TOOLS/jars/r8-8.5.35.jar" com.android.tools.r8.D8 \
  --min-api 19 --release --lib "$JDK" --classpath "$WORK/api.jar" --output "$WORK/dex" "${classes[@]}"

for mode in baseline candidate; do
  source_tree=$BASE
  if [[ "$mode" == candidate ]]; then source_tree=$CANDIDATE; fi
  "$JDK/bin/java" -cp "$TOOLS/jars/*" com.android.tools.smali.baksmali.Main \
    disassemble "$WORK/dex/classes.dex" -o "$WORK/$mode"
  python3 -B "$HERE/project.py" "$WORK/$mode" "$source_tree" "$CANDIDATE" "$mode" > "$WORK/helper-classes"
  mapfile -t helper_classes < "$WORK/helper-classes"
  "$JDK/bin/java" -cp "$TOOLS/jars/*" com.android.tools.smali.smali.Main \
    assemble "$WORK/$mode" -o "$WORK/$mode.dex"
  python3 -B -O -m enjarify.main "$WORK/$mode.dex" -o "$WORK/$mode.jar"
  "$JDK/bin/java" -Xverify:all -cp "$WORK/$mode.jar" \
    age.of.civilizations2.jakowski.lukasz.Regression "$mode" "${helper_classes[@]}"
done
