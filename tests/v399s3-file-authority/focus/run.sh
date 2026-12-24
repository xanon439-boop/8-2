#!/usr/bin/env bash
set -euo pipefail

if [[ $# -ne 1 ]]; then
    printf 'Usage: %s /path/to/candidate.jar\n' "$0" >&2
    exit 2
fi

source_dir=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
repo=$(cd -- "$source_dir/../../.." && pwd)
candidate=$(realpath -- "$1")
jdk=${JAVA_HOME:?Set JAVA_HOME to JDK 21}
work=$(mktemp -d "${TMPDIR:-/tmp}/aoc2-scenario-focus-test.XXXXXXXX")
trap 'rm -rf -- "$work"' EXIT

mapfile -t stubs < <(find "$source_dir/gdx" -name '*.java' -print | sort)
"$jdk/bin/javac" -encoding UTF-8 -cp "$candidate" -d "$work/classes" "$source_dir"/*.java "${stubs[@]}"
"$jdk/bin/java" -Xverify:all -cp "$work/classes:$candidate" age.of.civilizations2.jakowski.lukasz.FocusProbe \
    "$work/files" "$repo/assets/map/Earth/scenarios/kaissreich/kaissreich_FOCUSES.json" "$repo/assets/frontline/focuses.json"
