#!/usr/bin/env bash
set -euo pipefail

candidate_dex=$(realpath -- "${1:?Usage: run.sh /path/to/candidate.dex /path/to/dex2jar/lib}")
dex2jar=$(realpath -- "${2:?Missing dex2jar library directory}")
source_dir=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
repo=$(cd -- "$source_dir/../.." && pwd)
export AOC2_TOOLCHAIN=${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}
export JAVA_HOME=${JAVA_HOME:-$AOC2_TOOLCHAIN/temurin-21.0.11+10}
java="$JAVA_HOME/bin/java"
work=$(mktemp -d "${TMPDIR:-/tmp}/aoc2-v399s3-lowrisk-tests.XXXXXXXX")
trap 'rm -rf -- "$work"' EXIT

unzip -p "$repo/release/v399s3-kr-owners/AoC2_v399s3_Earth6596_开局归属修复.zip" classes.dex > "$work/baseline.dex"
for mode in baseline candidate; do
    dex="$candidate_dex"
    if [[ "$mode" == baseline ]]; then dex="$work/baseline.dex"; fi
    smali="$work/$mode-smali"
    game="$work/$mode.jar"
    "$java" -cp "$AOC2_TOOLCHAIN/jars/*" com.android.tools.smali.baksmali.Main disassemble --jobs 4 "$dex" -o "$smali"
    "$java" -cp "$dex2jar/*" com.googlecode.dex2jar.tools.Dex2jarCmd -f -o "$game" "$dex"
    bash "$source_dir/ai/run.sh" "$smali" "$dex2jar" "$game" "$mode"
    bash "$source_dir/economy/run.sh" "$mode" "$game"
    bash "$source_dir/military/run.sh" "$mode" "$game" "$dex2jar"
    bash "$source_dir/front/run.sh" "$mode" "$game" "$dex2jar"
    bash "$source_dir/touch/run.sh" "$mode" "$game"
    if [[ -n ${ANDROID_JAR:-} ]]; then
        bash "$source_dir/touch/android/run.sh" "$mode" "$game" "$ANDROID_JAR"
    fi
done
bash "$source_dir/war/run.sh" "$work/baseline-smali" "$work/candidate-smali" "$dex2jar"
bash "$repo/tests/v399s3-kr-owners/run.sh" candidate "$work/candidate.jar" "$dex2jar"
bash "$repo/tests/v399s3-p0-01/run.sh" candidate "$work/candidate.jar"
