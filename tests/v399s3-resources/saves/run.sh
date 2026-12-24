#!/usr/bin/env bash
set -euo pipefail
if [[ $# != 4 || ( "$4" != baseline && "$4" != fixed ) ]]; then
    printf 'usage: %s DEX_OR_JAR DEX2JAR_JAR_DIRECTORY AUTHOR_KR_ZIP_OR_MAIN baseline|fixed\n' "$0" >&2
    exit 2
fi
here=$(cd -- "$(dirname -- "$0")" && pwd)
game=$(realpath "$1")
tools=$(realpath "$2")
author=$(realpath "$3")
mode=$4
java_bin=${AOC2_JDK:+$AOC2_JDK/bin/}
work=$(mktemp -d "${TMPDIR:-/tmp}/aoc2-resource-load-test.XXXXXXXX")
trap 'find "$work" -depth -delete' EXIT
if [[ "$game" == *.dex ]]; then
    "${java_bin}java" -cp "$tools/*" com.googlecode.dex2jar.tools.Dex2jarCmd \
        -f -o "$work/game.jar" "$game" > "$work/dex2jar.log" 2>&1 || { cat "$work/dex2jar.log"; exit 1; }
    game=$work/game.jar
fi
"${java_bin}javac" -cp "$game" -d "$work/classes" "$here/ResourceLoadProbe.java"
"${java_bin}javac" -cp "$tools/*" -d "$work/weaver" "$here/WeaveReview.java"
"${java_bin}java" -cp "$tools/*:$work/weaver" WeaveReview "$game" "$work/classes"
"${java_bin}java" -Xverify:all -cp "$work/classes:$game${AOC2_ANDROID_JAR:+:$AOC2_ANDROID_JAR}" \
    age.of.civilizations2.jakowski.lukasz.ResourceLoadProbe "$author" "$mode"
