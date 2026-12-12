#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
export TMPDIR="${TMPDIR:-/tmp}"
export JAVA_HOME=${JAVA_HOME:-/workspace/aoc2-toolchain/temurin-21.0.11+10}
export PATH="$JAVA_HOME/bin:$PATH"
jar=${1:-/tmp/s9b/dip/build/game.jar}
tmp=$(mktemp -d)
trap 'rm -rf -- "$tmp"' EXIT
javac -encoding UTF-8 -cp "$jar" -d "$tmp" PartyAudit.java
java -Xverify:all -cp "$tmp:$jar" age.of.civilizations2.jakowski.lukasz.PartyAudit
