#!/usr/bin/env bash
set -euo pipefail

if [[ $# != 3 ]]; then
    echo 'Usage: run-art.sh CANDIDATE_DEX COMPILE_API_JAR ART_RUNTIME' >&2
    exit 2
fi

here=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
root=$(cd -- "$here/../../.." && pwd)
toolchain=${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}
jdk=${AOC2_JDK:-$toolchain/temurin-21.0.11+10}
runtime=$3
work=$(mktemp -d "$runtime/android-data/party-regression.XXXXXXXX")
trap 'rm -rf -- "$work"' EXIT
guest=/data/${work##*/}
mkdir -p "$work/java" "$work/probe"
cp -- "$1" "$work/game.dex"
sha256sum -- "$1"
python3 -B "$here/fixtures.py" "$root/release/v399s5/kaissreich.zip" \
    "$root/release/v399s5-party/AoC2-v399s5-Party-Game.zip" "$work/files"
"$jdk/bin/javac" --release 11 -encoding UTF-8 -cp "$2" -d "$work/java" \
    "$here/PartyProbe.java" "$root/tests/v399s4/scenario/ArtBoundary.java"
mapfile -t classes < <(find "$work/java" -name '*.class' | sort)
"$jdk/bin/java" -cp "$toolchain/jars/r8-8.5.35.jar" com.android.tools.r8.D8 \
    --min-api 28 --release --output "$work/probe" "${classes[@]}"
"$runtime/enter-art.sh" /system/bin/dalvikvm64 -Xverify:all -cp "$guest/probe/classes.dex:$guest/game.dex" \
    age.of.civilizations2.jakowski.lukasz.PartyProbe "$guest/files" stored bookmark texture blank
