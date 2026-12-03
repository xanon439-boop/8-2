#!/usr/bin/env bash
set -euo pipefail

if [[ $# != 3 && $# != 4 ]]; then
    printf '%s\n' 'Usage: run.sh BASELINE_DEX CANDIDATE_DEX DEX2JAR_LIB_DIR [SCENARIO_ZIP]' >&2
    exit 2
fi
baseline=$(realpath "$1")
candidate=$(realpath "$2")
dex2jar=$(realpath "$3")
tests=$(cd "$(dirname "$0")" && pwd)
root=$(cd "$tests/../../.." && pwd)
toolchain=${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}
jdk=${JAVA_HOME:-$toolchain/temurin-21.0.11+10}
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT

scenario=${4:-"$root/release/kaissreich-6596/kaissreich_6596_完整剧本.zip"}
unzip -q "$scenario" -d "$work/source"
python3 -B "$root/scripts/kr_file_authority/event_archive.py" --baseline-dex "$baseline" \
    --scenario "$scenario" --output "$work/archive"
python3 -B "$root/scripts/kr_file_authority/event_import.py" --baseline-dex "$baseline" \
    --scenario "$work/source/kaissreich" --archives "$work/archive/kaissreich/events" \
    --output "$work/result/kaissreich" --include-complete-recovery --dex2jar "$dex2jar" --jdk "$jdk"
original="$work/source/kaissreich/events/kaissreich_E"
imported="$work/result/kaissreich/events/kaissreich_E"

for mode in baseline candidate; do
    dex=$baseline
    [[ "$mode" == candidate ]] && dex=$candidate
    "$jdk/bin/java" -cp "$dex2jar/*" com.googlecode.dex2jar.tools.Dex2jarCmd --force -o "$work/$mode.jar" "$dex"
    "$jdk/bin/javac" -encoding UTF-8 -cp "$work/$mode.jar" -d "$work/$mode-classes" "$tests/Probe.java"
    hooks=false
    [[ "$mode" == candidate ]] && hooks=true
    "$jdk/bin/java" -cp "$work/$mode-classes:$work/$mode.jar" age.of.civilizations2.jakowski.lukasz.Probe \
        "$original" "$imported" "$work/$mode-files" "$hooks"
done
