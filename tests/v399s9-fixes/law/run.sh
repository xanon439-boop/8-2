#!/usr/bin/env bash
set -euo pipefail
base=$(cd -- "$(dirname -- "$0")" && pwd)
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
"${JAVA_HOME:+$JAVA_HOME/bin/}javac" -encoding UTF-8 -cp "$1" -d "$work" "$base"/{RuleHost,SpiritProbe}.java
"${JAVA_HOME:+$JAVA_HOME/bin/}java" -cp "$work:$1" age.of.civilizations2.jakowski.lukasz.SpiritProbe "$2"
