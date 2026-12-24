#!/usr/bin/env bash
set -euo pipefail
if [[ $# != 3 ]]; then
    printf 'usage: %s DEX_OR_JAR DEX2JAR_JARS baseline|market|laws|bonuses|transport-baseline|transport|fixed|complete\n' "$0" >&2
    exit 2
fi
src=$(cd -- "$(dirname -- "$0")" && pwd)
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
game=$1
if [[ $game == *.dex ]]; then
    java -cp "$2/*" com.googlecode.dex2jar.tools.Dex2jarCmd -f -o "$work/game.jar" "$game" > "$work/dex2jar.log" 2>&1 || { cat "$work/dex2jar.log"; exit 1; }
    game=$work/game.jar
fi
javac -cp "$game" -d "$work/classes" "$src/CFG.java" "$src/TradeProbe.java" "$src/platform/android/app/Activity.java"
java -Xverify:all -cp "$work/classes:$game" age.of.civilizations2.jakowski.lukasz.TradeProbe "$3"
