#!/usr/bin/env bash
set -euo pipefail

if [[ $# != 3 ]]; then
    printf '%s\n' 'Usage: run.sh BASELINE_SMALI CANDIDATE_SMALI DEX2JAR_LIB_DIR' >&2
    exit 2
fi
tests=$(cd "$(dirname "$0")" && pwd)
baseline=$(realpath "$1")
candidate=$(realpath "$2")
dex2jar="$(realpath "$3")/*"
toolchain=${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}
jdk=${JAVA_HOME:-$toolchain/temurin-21.0.11+10}
smali="$toolchain/jars/*"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT

for mode in baseline patched; do
    source=$baseline
    [[ "$mode" == patched ]] && source=$candidate
    python3 -B "$tests/project.py" "$source" "$work/$mode"
    "$jdk/bin/java" -cp "$smali" com.android.tools.smali.smali.Main assemble -o "$work/$mode.dex" "$work/$mode"
    "$jdk/bin/java" -cp "$dex2jar" com.googlecode.dex2jar.tools.Dex2jarCmd --force -o "$work/$mode.jar" "$work/$mode.dex"
    "$jdk/bin/javac" -encoding UTF-8 -cp "$work/$mode.jar" -d "$work/$mode-classes" "$tests/Probe.java" "$tests/gdx/"*.java
    "$jdk/bin/java" -Xverify:all -cp "$work/$mode-classes:$work/$mode.jar" age.of.civilizations2.jakowski.lukasz.Probe "$mode" "$work/legacy-11"
done
