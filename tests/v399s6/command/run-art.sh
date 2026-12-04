#!/usr/bin/env bash
set -euo pipefail

if [[ $# != 6 ]]; then
    echo 'Usage: run-art.sh GAME_COMPILE_JAR ANDROID_JAR BASELINE_DEX CANDIDATE_DEX EARTH_ZIP ART_RUNTIME_DIRECTORY' >&2
    exit 2
fi

here=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
root=$(cd -- "$here/../../.." && pwd)
toolchain=${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}
jdk=${AOC2_JDK:-$toolchain/temurin-21.0.11+10}
runtime=$6
work=$(mktemp -d "$runtime/android-data/command-s6.XXXXXXXX")
trap 'rm -rf -- "$work"' EXIT
guest=/data/${work##*/}
mkdir "$work/native-classes" "$work/native" "$work/clock-classes" "$work/clock"
cp -- "$3" "$work/baseline.dex"
cp -- "$4" "$work/candidate.dex"
cp -- "$5" "$work/Earth.zip"
sha256sum "$work/baseline.dex" "$work/candidate.dex"

"$jdk/bin/javac" --release 11 -encoding UTF-8 -cp "$1:$2" -d "$work/native-classes" \
    "$here/RaidReadinessProbe.java" "$here/HudCancelProbe.java" "$root/tests/v399s4/scenario/ArtBoundary.java"
"$jdk/bin/javac" --release 11 -encoding UTF-8 -cp "$1:$2" -d "$work/clock-classes" \
    "$here/ClockFixtureCFG.java" "$here/LegacyHistoryProbe.java" "$root/tests/v399s3-trade/influence/TradeFixture.java"
for group in native clock; do
    mapfile -t classes < <(find "$work/$group-classes" -type f -name '*.class' | sort)
    "$jdk/bin/java" -cp "$toolchain/jars/r8-8.5.35.jar" com.android.tools.r8.D8 \
        --min-api 28 --release --output "$work/$group" "${classes[@]}"
done

package=age.of.civilizations2.jakowski.lukasz
for version in baseline candidate; do
    for name in RaidReadinessProbe HudCancelProbe; do
        printf '%s %s\n' "$version" "$name"
        "$runtime/enter-art.sh" /system/bin/dalvikvm64 -Xverify:all -cp "$guest/native/classes.dex:$guest/$version.dex" \
            "$package.$name" "$version" "$guest/Earth.zip"
    done
    printf '%s LegacyHistoryProbe\n' "$version"
    "$runtime/enter-art.sh" /system/bin/dalvikvm64 -Xverify:all -cp "$guest/clock/classes.dex:$guest/$version.dex" \
        "$package.LegacyHistoryProbe" "$version"
done
