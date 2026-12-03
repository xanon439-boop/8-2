#!/usr/bin/env bash
set -euo pipefail
if (( $# != 2 )) || [[ $1 != baseline && $1 != candidate ]]; then
    echo "Usage: $0 baseline|candidate GAME_DEX2JAR_JAR" >&2
    exit 2
fi
here=$(cd -- "$(dirname -- "$0")" && pwd)
repo=$(cd -- "$here/../../.." && pwd)
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
export AOC2_FIXTURE_ASSETS=${AOC2_FIXTURE_ASSETS:-$repo/assets}
java="${JAVA_HOME:+$JAVA_HOME/bin/}java"
javac="${JAVA_HOME:+$JAVA_HOME/bin/}javac"
"$javac" -encoding UTF-8 -cp "$2" -d "$work" \
    "$repo/tests/v399s3-p0-01"/*.java \
    "$repo/tests/v399s3-critical/scenario/ScenarioSaveRegression.java" "$here/EditorRoundTrip.java"
"$java" -Xverify:all -cp "$work:$2" age.of.civilizations2.jakowski.lukasz.EditorRoundTrip "$1" "$work"
