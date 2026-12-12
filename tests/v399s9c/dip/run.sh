#!/bin/bash
set -eu
cd "$(dirname "$0")"
export JAVA_HOME="${JAVA_HOME:-/workspace/aoc2-toolchain/temurin-21.0.11+10}"
jar=${1:-/tmp/s9c/dip/build/game.jar}
old=${2:-/tmp/s9b/release/game.jar}
work=$(mktemp -d)
trap 'find "$work" -depth -delete' EXIT
probe() {
    local main=$1
    shift
    local out="$work/$main"
    mkdir -p "$out"
    "$JAVA_HOME/bin/javac" -cp "$jar" -encoding UTF-8 -d "$out" "$@"
    if test "$main" = PolicyProbe; then
        "$JAVA_HOME/bin/java" -cp "$out:$old" age.of.civilizations2.jakowski.lukasz.OldPolicy "$work/old"
    fi
    "$JAVA_HOME/bin/java" -Xverify:all -cp "$out:$jar" "age.of.civilizations2.jakowski.lukasz.$main" ../../../assets "$work/old"
}
sha256sum "$jar"
for f in events/*.java; do probe "$(basename "$f" .java)" "$f"; done
probe Militia ai/*.java
probe PolicyProbe law/*.java ../../v399s9-fixes/first/RuleHost.java
# s9b 宿主没声明原本就存在的 retreatPort。只为测试桩补字段，保留原断言。
prev=../../v399s9b/dip
sed 's/static class Division {/static class Division { int retreatPort;/' "$prev/VolAudit.java" > "$work/VolAudit.java"
probe VolAudit "$work/VolAudit.java"
for f in ClaimAudit TensionAudit; do probe "$f" "$prev/$f.java"; done
