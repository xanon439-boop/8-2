#!/usr/bin/env bash
set -euo pipefail

if [[ $# != 2 || ($1 != baseline && $1 != candidate) ]]; then
    printf 'Usage: %s baseline|candidate /path/to/dex2jar-game.jar\n' "$0" >&2
    exit 2
fi

jdk=${JAVA_HOME:?Set JAVA_HOME to JDK 21}
source_dir=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
repo=$(cd -- "$source_dir/../../.." && pwd)
jar=$(realpath -- "$2")
work=$(mktemp -d "${TMPDIR:-/tmp}/aoc2-economy-test.XXXXXXXX")
trap 'rm -rf -- "$work"' EXIT
mkdir "$work/classes"
"$jdk/bin/javac" -encoding UTF-8 -cp "$jar" -d "$work/classes" "$source_dir"/*.java
"$jdk/bin/java" -Xverify:all -cp "$work/classes:$jar" \
    age.of.civilizations2.jakowski.lukasz.EconomyRegression "$1" "$repo/assets/frontline/advisors.json"
