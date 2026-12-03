#!/usr/bin/env bash
set -euo pipefail
if [[ $# != 2 || ($1 != baseline && $1 != candidate) ]]; then
    printf '%s\n' '用法：run.sh baseline|candidate 游戏转译.jar' >&2
    exit 2
fi
here=$(cd -- "$(dirname -- "$0")" && pwd)
repo=$(cd -- "$here/../../.." && pwd)
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
java=${JAVA_HOME:+$JAVA_HOME/bin/}java
javac=${JAVA_HOME:+$JAVA_HOME/bin/}javac
"$javac" -encoding UTF-8 -cp "$2" -d "$work" "$here/FixtureHost.java" "$here/PoliticsProbe.java"
"$java" -Xverify:all -cp "$work:$2" age.of.civilizations2.jakowski.lukasz.PoliticsProbe "$1" "$repo/assets"
