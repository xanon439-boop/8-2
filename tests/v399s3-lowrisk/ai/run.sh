#!/usr/bin/env bash
set -euo pipefail

if (( $# < 3 || $# > 4 )); then
    printf 'Usage: %s <baksmali-root> <dex2jar-lib-dir> <translated-full-dex.jar> [candidate|baseline]\n' "$0" >&2
    exit 2
fi
source_dir=$(realpath "$1")
d2j_lib=$(realpath "$2")
game_jar=$(realpath "$3")
mode=${4:-candidate}
case "$mode" in candidate|baseline) ;; *) printf 'Invalid mode %s\n' "$mode" >&2; exit 2;; esac
if [[ ! -d "$source_dir" || ! -d "$d2j_lib" || ! -f "$game_jar" ]]; then
    printf 'Missing baksmali root, dex2jar library directory or translated full JAR.\n' >&2
    exit 2
fi

fixture=$(cd "$(dirname "$0")" && pwd)
toolchain=${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}
java=java
javac=javac
if [[ -n "${JAVA_HOME:-}" ]]; then
    java="$JAVA_HOME/bin/java"
    javac="$JAVA_HOME/bin/javac"
fi
work=$(mktemp -d "${TMPDIR:-/tmp}/aoc2-aggression-regression.XXXXXXXX")
trap 'rm -rf -- "$work"' EXIT
mkdir "$work/classes"
python3 -B "$fixture/extract.py" "$source_dir" "$work/smali" "$mode"
"$java" -cp "$toolchain/jars/*" com.android.tools.smali.smali.Main assemble "$work/smali" -o "$work/probe.dex"
"$java" -cp "$d2j_lib/*" com.googlecode.dex2jar.tools.Dex2jarCmd --force -o "$work/probe.jar" "$work/probe.dex"
"$javac" -cp "$work/probe.jar:$game_jar" -d "$work/classes" "$fixture/AggressionRegression.java"
"$java" -Xverify:all -cp "$work/classes:$work/probe.jar:$game_jar" \
    age.of.civilizations2.jakowski.lukasz.AggressionRegression "$work" "$mode"
