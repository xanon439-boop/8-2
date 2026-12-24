#!/usr/bin/env bash
set -euo pipefail

if (( $# < 1 || $# > 3 )); then
    printf 'Usage: %s /path/to/game.jar [baseline|candidate] [/path/to/patch-classes.jar]\n' "$0" >&2
    exit 2
fi
game=$(realpath -- "$1")
mode=${2:-candidate}
classpath=$game
if [[ $# == 3 ]]; then classpath="$(realpath -- "$3"):$classpath"; fi
source_dir=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
index_fixture=$(cd -- "$source_dir/../../v399s3-p0-01" && pwd)
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
mkdir "$work/classes"
sed '/public int getActiveMapID()/a\    public int getNumOfMaps() { return 2; }' "$index_fixture/AoCMap.java" > "$work/AoCMap.java"
"${JAVA_HOME:+$JAVA_HOME/bin/}javac" -encoding UTF-8 -cp "$classpath" -d "$work/classes" \
    "$work/AoCMap.java" "$index_fixture"/{AoCGame,CFG,ScenarioIndexRegression}.java \
    "$source_dir/OpeningSourcesProbe.java"
"${JAVA_HOME:+$JAVA_HOME/bin/}java" -Xverify:all -cp "$work/classes:$classpath" \
    age.of.civilizations2.jakowski.lukasz.OpeningSourcesProbe "$work/data" "$mode"
