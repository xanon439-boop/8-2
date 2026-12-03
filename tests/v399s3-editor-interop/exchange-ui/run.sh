#!/usr/bin/env bash
set -euo pipefail

if (( $# != 2 && $# != 4 )); then
    printf 'Usage: %s baseline.jar candidate.jar [bundled-scenario-directory game-assets-directory]\n' "$0" >&2
    exit 2
fi
: "${ANDROID_JAR:?Set ANDROID_JAR to a compile-time Android SDK JAR}"
baseline=$(realpath -- "$1")
candidate=$(realpath -- "$2")
android=$(realpath -- "$ANDROID_JAR")
source_dir=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
mkdir "$work/classes"
"${JAVA_HOME:+$JAVA_HOME/bin/}javac" -encoding UTF-8 -cp "$candidate:$android" -d "$work/classes" \
    "$source_dir/StudioExportProbe.java"
main=age.of.civilizations2.jakowski.lukasz.StudioExportProbe
"${JAVA_HOME:+$JAVA_HOME/bin/}java" -Xverify:all -cp "$work/classes:$baseline:$candidate:$android" \
    "$main" "$work/baseline" baseline
official=()
if [[ $# == 4 ]]; then official+=("$(realpath -- "$3")" "$(realpath -- "$4")"); fi
"${JAVA_HOME:+$JAVA_HOME/bin/}java" -Xverify:all -cp "$work/classes:$candidate:$android" \
    "$main" "$work/candidate" candidate "${official[@]}"
