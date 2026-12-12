#!/usr/bin/env bash
set -eu
here=$(cd "$(dirname "$0")" && pwd)
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
"${JAVA_HOME:+$JAVA_HOME/bin/}javac" -encoding UTF-8 -cp "$1" -d "$work" "$here/RuleHost.java" "$here/ArmyDisplayProbe.java"
"${JAVA_HOME:+$JAVA_HOME/bin/}java" -Xverify:all -cp "$work:$1" age.of.civilizations2.jakowski.lukasz.ArmyDisplayProbe "$2"
