#!/usr/bin/env bash
set -euo pipefail

if [[ $# != 5 ]]; then
    echo 'Usage: run-art.sh GAME_COMPILE_JAR BASELINE_DEX CANDIDATE_DEX EARTH_ZIP ART_RUNTIME_DIRECTORY' >&2
    exit 2
fi

here=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
toolchain=${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}
jdk=${AOC2_JDK:-$toolchain/temurin-21.0.11+10}
runtime=$5
work=$(mktemp -d "$runtime/android-data/command-s5.XXXXXXXX")
trap 'rm -rf -- "$work"' EXIT
guest=/data/${work##*/}
mkdir "$work/classes" "$work/probe"
cp -- "$2" "$work/baseline.dex"
cp -- "$3" "$work/candidate.dex"
cp -- "$4" "$work/Earth.zip"

"$jdk/bin/javac" --release 11 -encoding UTF-8 -cp "$1" -d "$work/classes" \
    "$here/CommandProbe.java" "$here/../../v399s4/command/HeadlessFlags.java"
mapfile -t classes < <(find "$work/classes" -type f -name '*.class' | sort)
"$jdk/bin/java" -cp "$toolchain/jars/r8-8.5.35.jar" com.android.tools.r8.D8 \
    --min-api 28 --release --output "$work/probe" "${classes[@]}"

package=age/of/civilizations2/jakowski/lukasz
"$jdk/bin/java" -cp "$toolchain/jars/*" com.android.tools.smali.baksmali.Main disassemble \
    --classes "L$package/Game;" "$work/candidate.dex" -o "$work/native"
awk '
    /^\.method / { name = $NF }
    /VolunteerRoster399s5;->restore\(/ { restored[name]++ }
    END {
        if (restored["loadSavedGame(I)V"] != 1 || restored["loadSavedGame_NEW(I)V"] != 1) {
            print "Both native save loaders must restore volunteer command rights" > "/dev/stderr"
            exit 1
        }
    }
' "$work/native/$package/Game.smali"

for version in baseline candidate; do
    for mode in army restored-army sea rail; do
        printf '%s %s\n' "$version" "$mode"
        "$runtime/enter-art.sh" /system/bin/dalvikvm64 -Xverify:all -cp "$guest/probe/classes.dex:$guest/$version.dex" \
            age.of.civilizations2.jakowski.lukasz.CommandProbe "$mode" "$version" "$guest/Earth.zip"
    done
done
