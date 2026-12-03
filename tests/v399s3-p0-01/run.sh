#!/usr/bin/env bash
set -euo pipefail

fixture_source=$(cd "$(dirname "$0")" && pwd)
fixture_mode=${1:?usage: bash run.sh baseline-or-candidate /path/to/translated.jar}
fixture_jar=$(realpath "${2:?expected translated jar}")
fixture_work=$(mktemp -d /tmp/aoc2-p001-run.XXXXXXXX)
printf 'Fixture workspace %s\n' "$fixture_work"
mkdir "$fixture_work/classes"
"${JAVA_HOME:+$JAVA_HOME/bin/}javac" -encoding UTF-8 -cp "$fixture_jar" -d "$fixture_work/classes" "$fixture_source"/*.java
"${JAVA_HOME:+$JAVA_HOME/bin/}java" -Xverify:all -cp "$fixture_work/classes:$fixture_jar" \
    age.of.civilizations2.jakowski.lukasz.ScenarioIndexRegression "$fixture_mode" "$fixture_work"
