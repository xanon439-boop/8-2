#!/usr/bin/env bash
set -euo pipefail
if (( $# < 2 || $# > 3 )); then
    printf 'Usage: %s TRANSLATED_GAME_JAR AUTHOR_SCENARIO_ZIP [CANDIDATE_DEX]\n' "$0" >&2
    exit 2
fi
here=$(cd -- "$(dirname -- "$0")" && pwd)
game=$(realpath "$1")
data=$(realpath "$2")
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
java="${JAVA_HOME:+$JAVA_HOME/bin/}java"
javac="${JAVA_HOME:+$JAVA_HOME/bin/}javac"
if (( $# == 3 )); then
    dex_tools="${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}/jars"
    "$java" -cp "$dex_tools/*" "$here/dex/CivilizationPathRegisters.java" "$3"
fi
"$javac" -encoding UTF-8 -cp "$game" -d "$scratch" "$here"/*.java
"$java" -Xverify:all -cp "$scratch:$game" age.of.civilizations2.jakowski.lukasz.ActualGameFailureProbe "$data" "$scratch"
"$java" -Xverify:all -cp "$scratch:$game" age.of.civilizations2.jakowski.lukasz.ColdStartupFailureProbe "$data" "$scratch"
