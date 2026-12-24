#!/usr/bin/env bash
set -euo pipefail

if [[ $# != 3 ]]; then
    printf 'Usage: %s CANDIDATE_DEX DEX2JAR_LIB ENJARIFY_ROOT\n' "$0" >&2
    exit 2
fi
candidate=$(realpath -- "$1")
d2j=$(realpath -- "$2")
enjarify=$(realpath -- "$3")
suite=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
repo=$(cd -- "$suite/../.." && pwd)
export AOC2_TOOLCHAIN=${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}
export JAVA_HOME=${JAVA_HOME:-$AOC2_TOOLCHAIN/temurin-21.0.11+10}
export AOC2_JDK=$JAVA_HOME
work=$(mktemp -d "${TMPDIR:-/tmp}/aoc2-v399s3-critical-tests.XXXXXXXX")
trap 'rm -rf -- "$work"' EXIT

unzip -p "$repo/release/v399s3-lowrisk/AoC2_v399s3_规则与触控八项修复.zip" classes.dex > "$work/baseline.dex"
for mode in baseline candidate; do
    path="$candidate"
    if [[ $mode == baseline ]]; then path="$work/baseline.dex"; fi
    echo "Testing $mode $(sha256sum "$path" | cut -d' ' -f1)"
    "$JAVA_HOME/bin/java" -cp "$AOC2_TOOLCHAIN/jars/*" com.android.tools.smali.baksmali.Main disassemble -j 4 "$path" -o "$work/$mode-smali"
    "$JAVA_HOME/bin/java" -cp "$d2j/*" com.googlecode.dex2jar.tools.Dex2jarCmd -f -o "$work/$mode.jar" "$path"
    bash "$suite/scenario/run.sh" "$mode" "$work/$mode.jar" "$d2j"
    bash "$suite/transport/run.sh" "$mode" "$work/$mode.jar" "$d2j"
    if [[ $mode == baseline ]]; then
        bash "$suite/tension/run.sh" "$work/$mode.jar" baseline
        mkdir "$work/legacy-probe"
        "$JAVA_HOME/bin/javac" -encoding UTF-8 -cp "$work/$mode.jar" -d "$work/legacy-probe" "$suite/campaign/legacy/DiskAuditHarness.java"
        "$JAVA_HOME/bin/java" -Xverify:all -cp "$work/legacy-probe:$work/$mode.jar" age.of.civilizations2.jakowski.lukasz.DiskAuditHarness "$work/legacy-files"
    else
        bash "$suite/tension/run.sh" "$work/$mode.jar"
        bash "$suite/campaign/run.sh" "$work/$mode.jar"
    fi
done
bash "$suite/events/run.sh" "$work/baseline-smali" "$work/candidate-smali" "$d2j"
bash "$suite/identity/run.sh" "$work/baseline.jar" "$work/candidate.jar" "$d2j"
bash "$suite/peace/run.sh" "$work/baseline-smali" "$work/candidate-smali" "$enjarify"
bash "$repo/tests/v399s3-lowrisk/run.sh" "$candidate" "$d2j"
printf 'PASS critical, previous eight fixes, province ownership and scenario index\n'
