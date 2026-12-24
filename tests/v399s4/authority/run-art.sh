#!/usr/bin/env bash
set -euo pipefail

if [[ $# != 3 ]]; then
    echo 'Usage: run-art.sh CANDIDATE_DEX CANDIDATE_SMALI_DIRECTORY ART_RUNTIME_DIRECTORY' >&2
    exit 2
fi

here=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
root=$(cd "$here/../../.." && pwd)
toolchain=${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}
jdk=${AOC2_JDK:-$toolchain/temurin-21.0.11+10}
runtime=$3
work=$(mktemp -d "$runtime/android-data/rules-regression.XXXXXXXX")
trap 'rm -rf -- "$work"' EXIT
guest=/data/${work##*/}
mkdir -p "$work/classes" "$work/probe" "$work/files/internal/frontline"
cp -- "$root"/assets/frontline/{generals,advisors,admirals,parties,political_rules}.json "$work/files/internal/frontline/"
cp -- "$1" "$work/game.dex"
cp -- "$root/assets/map/Earth/scenarios/kaissreich/kaissreich_RULES.json" "$work/stock.json"

python3 -B "$root/scripts/gpt378a/gen_stubs.py" "$2" "$work/api.jar"
"$jdk/bin/javac" --release 11 -encoding UTF-8 -cp "$work/api.jar" -d "$work/classes" \
    "$here/RulesRegression.java" "$here/HeadlessFlags.java"
mapfile -t classes < <(find "$work/classes" -type f -name '*.class' | sort)
"$jdk/bin/java" -cp "$toolchain/jars/r8-8.5.35.jar" com.android.tools.r8.D8 \
    --min-api 28 --release --output "$work/probe" "${classes[@]}"
"$runtime/enter-art.sh" /system/bin/dalvikvm64 -Xverify:all -cp "$guest/probe/classes.dex:$guest/game.dex" \
    age.of.civilizations2.jakowski.lukasz.RulesRegression "$guest/files" "$guest/stock.json"
