#!/usr/bin/env bash
set -euo pipefail

if [[ $# != 2 ]]; then
    printf 'Usage: %s /path/to/candidate.dex /path/to/dex2jar-libdir\n' "$0" >&2
    exit 2
fi

root=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/../../.." && pwd)
source_dir="$root/tests/v399s3-file-authority/opening"
toolchain=${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}
jdk=${JAVA_HOME:-"$toolchain/temurin-21.0.11+10"}
dex=$(realpath -- "$1")
tools=$(realpath -- "$2")
work=$(mktemp -d "${TMPDIR:-/tmp}/aoc2-kr-opening-test.XXXXXXXX")
trap 'rm -rf -- "$work"' EXIT
mkdir "$work/fixtures"

(
    cd -- "$work"
    "$jdk/bin/java" -cp "$tools/*" com.googlecode.dex2jar.tools.Dex2jarCmd -f -o "$work/game.jar" "$dex"
)
"$jdk/bin/javac" -encoding UTF-8 -cp "$work/game.jar:$tools/*" -d "$work/fixtures" "$source_dir"/*.java
"$jdk/bin/java" -Xverify:all -cp "$work/fixtures:$work/game.jar:$tools/*" Weave "$work/game.jar" "$work/fixtures"
"$jdk/bin/java" -Xverify:all -cp "$work/fixtures:$work/game.jar" \
    age.of.civilizations2.jakowski.lukasz.OpeningProbe "$work" "$root/assets/frontline/parties.json"
