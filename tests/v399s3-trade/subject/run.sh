#!/usr/bin/env bash
set -euo pipefail
if [[ $# != 1 ]]; then
    printf '用法: %s 候选转译.jar\n' "$0" >&2
    exit 2
fi
source_dir=$(cd -- "$(dirname -- "$0")" && pwd)
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
java=${JAVA_HOME:+$JAVA_HOME/bin/}java
javac=${JAVA_HOME:+$JAVA_HOME/bin/}javac
"$javac" -cp "$1" -d "$work/classes" "$source_dir/../influence/CFG.java" "$source_dir/SubjectRegression.java" \
    "$source_dir/../gameplay/platform/android/app/Activity.java"
"$java" -Xverify:all -cp "$work/classes:$1" age.of.civilizations2.jakowski.lukasz.SubjectRegression
