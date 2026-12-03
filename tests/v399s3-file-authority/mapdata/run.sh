#!/usr/bin/env bash
set -euo pipefail
if (( $# != 2 )); then
    printf 'Usage: %s TRANSLATED_GAME_JAR AUTHOR_SCENARIO_ZIP\n' "$0" >&2
    exit 2
fi
here=$(cd -- "$(dirname -- "$0")" && pwd)
game=$(realpath "$1")
data=$(realpath "$2")
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
java="${JAVA_HOME:+$JAVA_HOME/bin/}java"
javac="${JAVA_HOME:+$JAVA_HOME/bin/}javac"
"$javac" -encoding UTF-8 -cp "$game" -d "$scratch" "$here"/*.java
"$java" -Xverify:all -cp "$scratch:$game" age.of.civilizations2.jakowski.lukasz.ActualGameFailureProbe "$data" "$scratch"
