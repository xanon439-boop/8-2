#!/usr/bin/env bash
set -euo pipefail

if [[ $# != 4 ]]; then
    printf '%s\n' 'Usage: run.sh GAME_JAR DEX2JAR_LIB_DIR ORIGINAL_E WORKBENCH_EVENT_DELTA_ZIP' >&2
    exit 2
fi
tests=$(cd "$(dirname "$0")" && pwd)
root=$(cd "$tests/../../.." && pwd)
game=$(realpath "$1")
dex2jar=$(realpath "$2")
original=$(realpath "$3")
delta=$(realpath "$4")
toolchain=${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}
jdk=${JAVA_HOME:-$toolchain/temurin-21.0.11+10}
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
mkdir "$work/media" "$work/editor"
index="$root/tests/v399s3-p0-01"
critical="$root/tests/v399s3-critical/scenario"
export AOC2_FIXTURE_ASSETS=${AOC2_FIXTURE_ASSETS:-$root/assets}

"$jdk/bin/javac" -encoding UTF-8 -cp "$game" -d "$work/media" "$tests/MediaProbe.java"
"$jdk/bin/java" -Xverify:all -cp "$work/media:$game" age.of.civilizations2.jakowski.lukasz.MediaProbe \
    "$work/files" "$original" "$delta"
"$jdk/bin/javac" -encoding UTF-8 -cp "$game:$dex2jar/*" -d "$work/editor" \
    "$index/"*.java "$critical/"*.java "$tests/EditorRoundTrip.java"
"$jdk/bin/java" -Xverify:all -cp "$work/editor:$game:$dex2jar/*" Weave "$game" "$work/editor" candidate
"$jdk/bin/java" -Xverify:all -cp "$work/editor:$game" age.of.civilizations2.jakowski.lukasz.EditorRoundTrip \
    "$work/save" "$delta"
