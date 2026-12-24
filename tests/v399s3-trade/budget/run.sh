#!/usr/bin/env bash
set -euo pipefail
if [[ $# -lt 3 || $# -gt 4 ]]; then
    printf 'usage: %s DEX_OR_JAR DEX2JAR_JARS check|legacy-write|legacy-read [COUNTRY_SAVE]\n' "$0" >&2
    exit 2
fi
script_dir=$(cd -- "$(dirname -- "$0")" && pwd)
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
java=${JAVA_HOME:+$JAVA_HOME/bin/}java
javac=${JAVA_HOME:+$JAVA_HOME/bin/}javac
game=$1
if [[ $game == *.dex ]]; then
    "$java" -cp "$2/*" com.googlecode.dex2jar.tools.Dex2jarCmd -f -o "$work/game.jar" "$game" > "$work/dex2jar.log" 2>&1 || { cat "$work/dex2jar.log"; exit 1; }
    game=$work/game.jar
fi
"$javac" -cp "$game" -d "$work/classes" "$script_dir/CFG.java" "$script_dir/../influence/TradeFixture.java" "$script_dir/BudgetProbe.java"
"$java" -Xverify:all -cp "$work/classes:$game" age.of.civilizations2.jakowski.lukasz.BudgetProbe "${@:3}"
