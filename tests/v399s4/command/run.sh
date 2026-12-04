#!/usr/bin/env bash
set -euo pipefail

if [[ $# != 5 ]]; then
    echo 'Usage: run.sh BASELINE_JAR BASELINE_DEX CANDIDATE_DEX EARTH_ZIP ART_RUNTIME_DIRECTORY' >&2
    exit 2
fi

here=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
toolchain=${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}
jdk=${AOC2_JDK:-$toolchain/temurin-21.0.11+10}
runtime=$5
work=$(mktemp -d "$runtime/android-data/command-regression.XXXXXXXX")
trap 'rm -rf -- "$work"' EXIT
guest=/data/${work##*/}
mkdir "$work/classes" "$work/probe"
cp -- "$2" "$work/base.dex"
cp -- "$3" "$work/game.dex"
cp -- "$4" "$work/Earth.zip"

"$jdk/bin/javac" --release 11 -encoding UTF-8 -cp "$1" -d "$work/classes" \
    "$here/CommandRegression.java" "$here/HeadlessFlags.java"
mapfile -t classes < <(find "$work/classes" -type f -name '*.class' | sort)
"$jdk/bin/java" -cp "$toolchain/jars/r8-8.5.35.jar" com.android.tools.r8.D8 \
    --min-api 28 --release --output "$work/probe" "${classes[@]}"

main=age.of.civilizations2.jakowski.lukasz.CommandRegression
"$runtime/enter-art.sh" /system/bin/dalvikvm64 -Xverify:all -cp "$guest/probe/classes.dex:$guest/base.dex" \
    "$main" legacy "$guest/legacy.dat"
"$runtime/enter-art.sh" /system/bin/dalvikvm64 -Xverify:all -cp "$guest/probe/classes.dex:$guest/game.dex" \
    "$main" "$guest/Earth.zip" "$guest/legacy.dat"
