#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
export TMPDIR="${TMPDIR:-/tmp}"
export JAVA_HOME=${JAVA_HOME:-/workspace/aoc2-toolchain/temurin-21.0.11+10}
export PATH="$JAVA_HOME/bin:$PATH"
jar=${1:-/tmp/s9b/dip/build/game.jar}
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
for probe in VolAudit ClaimAudit TensionAudit; do
    dir="$work/$probe"
    mkdir -p "$dir"
    javac -encoding UTF-8 -cp "$jar" -d "$dir" "$probe.java"
    java -Xverify:all -cp "$dir:$jar" "age.of.civilizations2.jakowski.lukasz.$probe"
done
