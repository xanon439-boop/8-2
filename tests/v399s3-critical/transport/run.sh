#!/usr/bin/env bash
set -euo pipefail

if [[ $# != 3 || ($1 != baseline && $1 != candidate) ]]; then
    printf 'Usage: %s baseline|candidate /path/to/translated-game.jar /path/to/dex2jar-libdir\n' "$0" >&2
    exit 2
fi

source_dir=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
game=$(realpath -- "$2")
tools=$(realpath -- "$3")
work=$(mktemp -d "${TMPDIR:-/tmp}/aoc2-critical-transport-test.XXXXXXXX")
trap 'rm -rf -- "$work"' EXIT

"${JAVA_HOME:+$JAVA_HOME/bin/}javac" -encoding UTF-8 -cp "$game:$tools/*" -d "$work" "$source_dir"/*.java
"${JAVA_HOME:+$JAVA_HOME/bin/}java" -Xverify:all -cp "$work:$game:$tools/*" Weave "$game" "$work"
"${JAVA_HOME:+$JAVA_HOME/bin/}java" -Xverify:all -cp "$work:$game" \
    age.of.civilizations2.jakowski.lukasz.TransportRegression "$1"
