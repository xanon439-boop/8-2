#!/usr/bin/env bash
set -euo pipefail
mode=${1:?Usage: run.sh baseline-or-candidate /path/to/game.jar /path/to/android.jar}
game=$(realpath -- "${2:?Missing game JAR}")
platform=$(realpath -- "${3:?Missing Android platform JAR}")
case "$mode" in candidate) probe_mode=full ;; baseline) probe_mode=baseline ;; *) exit 2 ;; esac
source_dir=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
work=$(mktemp -d "${TMPDIR:-/tmp}/aoc2-android-input.XXXXXXXX")
trap 'rm -rf -- "$work"' EXIT
"${JAVA_HOME:+$JAVA_HOME/bin/}javac" -encoding UTF-8 -cp "$game:$platform" -d "$work" \
    "$source_dir/android/view/MotionEvent.java" "$source_dir/com/badlogic/gdx/backends/android/BackendFixture.java" \
    "$source_dir/age/of/civilizations2/jakowski/lukasz/AndroidCancelProbe.java"
"${JAVA_HOME:+$JAVA_HOME/bin/}java" -Xverify:all -cp "$work:$game:$platform" \
    age.of.civilizations2.jakowski.lukasz.AndroidCancelProbe "$probe_mode"
