#!/usr/bin/env bash
set -euo pipefail
mode=${1:?Usage: run.sh baseline-or-candidate /path/to/translated.jar}
game=$(realpath -- "${2:?Missing game JAR}")
case "$mode" in baseline|candidate) ;; *) exit 2 ;; esac
source_dir=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
work=$(mktemp -d "${TMPDIR:-/tmp}/aoc2-touch-cancel.XXXXXXXX")
trap 'rm -rf -- "$work"' EXIT
"${JAVA_HOME:+$JAVA_HOME/bin/}javac" -encoding UTF-8 -cp "$game" -d "$work" "$source_dir/TouchCancelRegression.java"
"${JAVA_HOME:+$JAVA_HOME/bin/}java" -Xverify:all -cp "$work:$game" \
    age.of.civilizations2.jakowski.lukasz.TouchCancelRegression "$mode"
