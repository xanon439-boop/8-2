#!/usr/bin/env bash
set -euo pipefail
if [[ $# != 5 ]]; then
    printf 'usage: %s DEX_OR_JAR DEX2JAR_JARS OLD_KR_MAIN AUTHOR_KR_ZIP_OR_MAIN baseline|fixed\n' "$0" >&2
    exit 2
fi
script_dir=$(cd -- "$(dirname -- "$0")" && pwd)
game=$1
dex2jar=$2
old=$3
author=$4
mode=$5
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
if [[ $game == *.dex ]]; then
    java -cp "$dex2jar/*" com.googlecode.dex2jar.tools.Dex2jarCmd -f -o "$out/game.jar" "$game" > "$out/dex2jar.log" 2>&1 || { cat "$out/dex2jar.log"; exit 1; }
    game=$out/game.jar
fi
javac -cp "$game" -d "$out/classes" "$script_dir/CFG.java" "$script_dir/AoCMap.java" "$script_dir/FixtureGeometry.java" "$script_dir/ResourceRegression.java" "$script_dir/platform/android/app/Activity.java"
javac -cp "$dex2jar/*" -d "$out/weaver" "$script_dir/WeaveGeometry.java" "$script_dir/../saves/WeaveReview.java"
java -cp "$dex2jar/*:$out/weaver" WeaveGeometry "$game" "$out/classes"
java -cp "$dex2jar/*:$out/weaver" WeaveReview "$game" "$out/classes"
java -Dkr.migration.file="$script_dir/../../../assets/frontline/migration/earth-resource-pairs.tsv" -Xverify:all \
    -cp "$out/classes:$game${ANDROID_JAR:+:$ANDROID_JAR}" age.of.civilizations2.jakowski.lukasz.ResourceRegression "$old" "$author" "$mode"
