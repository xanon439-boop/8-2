#!/usr/bin/env bash
set -euo pipefail

if [[ $# -lt 3 ]]; then
    printf 'Usage: %s /path/to/game.jar /path/to/dex2jar-libdir /path/to/scenario.zip [scenario.zip ...]\n' "$0" >&2
    exit 2
fi

source_dir=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
toolchain=${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}
jdk=${JAVA_HOME:-"$toolchain/temurin-21.0.11+10"}
game=$(realpath -- "$1")
tools=$(realpath -- "$2")
shift 2
work=$(mktemp -d "${TMPDIR:-/tmp}/aoc2-kr-formations-test.XXXXXXXX")
trap 'rm -rf -- "$work"' EXIT
mkdir "$work/classes"

"$jdk/bin/javac" -encoding UTF-8 -cp "$game:$tools/*" -d "$work/classes" "$source_dir"/*.java
"$jdk/bin/java" -Xverify:all -cp "$work/classes:$game:$tools/*" Weave "$game" "$work/classes"
"$jdk/bin/java" -Xverify:all -cp "$work/classes:$game" \
    age.of.civilizations2.jakowski.lukasz.FormationNames "$@"
