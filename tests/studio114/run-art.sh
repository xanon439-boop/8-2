#!/usr/bin/env bash
set -euo pipefail

if [[ $# != 5 ]]; then
    echo 'Usage: run-art.sh GAME_DEX GAME_ABI_JAR ANDROID_SDK_JAR ART_DIRECTORY FIXTURE_WORLD' >&2
    exit 2
fi

here=$(cd -- "$(dirname -- "$0")" && pwd)
root=$(cd -- "$here/../.." && pwd)
toolchain=${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}
jdk=${AOC2_JDK:-$toolchain/temurin-21.0.11+10}
candidate=$(realpath "$1")
abi=$(realpath "$2")
android=$(realpath "$3")
runtime=$(realpath "$4")
fixtures=$(realpath "$5")
work=$(mktemp -d "$runtime/android-data/studio114-regression.XXXXXXXX")
trap 'rm -rf -- "$work"' EXIT
guest=/data/${work##*/}
mkdir -p "$work/classes" "$work/probe" "$work/world"
cp -- "$candidate" "$work/game.dex"
cp -R -- "$fixtures"/. "$work/world/"
"$jdk/bin/javac" --release 11 -encoding UTF-8 -cp "$abi:$android" -d "$work/classes" \
    "$root/tests/v399s3-file-authority/mapdata/ActualGameFailureProbe.java" \
    "$here/HeadlessBoundary.java" "$here/AuthorExchange114.java" "$here/Studio114RiverProbe.java" "$here/Studio114HandoffProbe.java"
mapfile -t compiled < <(find "$work/classes" -type f -name '*.class' | sort)
"$jdk/bin/java" -cp "$toolchain/jars/r8-8.5.35.jar" com.android.tools.r8.D8 \
    --min-api 28 --release --output "$work/probe" "${compiled[@]}"
run() {
    "$runtime/enter-art.sh" /system/bin/dalvikvm64 -Xverify:all -cp "$guest/probe/classes.dex:$guest/game.dex" \
        "age.of.civilizations2.jakowski.lukasz.$1" "$guest/world" "${@:2}"
}
if [[ -n ${STUDIO114_UPGRADED:-} ]]; then
    run AuthorExchange114 "$STUDIO114_UPGRADED" "${STUDIO114_SOURCE:-1440}"
elif [[ ${STUDIO114_HANDOFF:-} == 1 ]]; then
    run Studio114HandoffProbe
else
    run Studio114RiverProbe
fi
