#!/usr/bin/env bash
set -euo pipefail
if [[ $# != 3 || ( $3 != check && $3 != baseline ) ]]; then
    printf 'usage: %s DEX_OR_JAR DEX2JAR_JARS check|baseline \n' "$0" >&2
    exit 2
fi
script_dir=$(cd -- "$(dirname -- "$0")" && pwd)
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
java=${JAVA_HOME:+$JAVA_HOME/bin/}java
javac=${JAVA_HOME:+$JAVA_HOME/bin/}javac
javap=${JAVA_HOME:+$JAVA_HOME/bin/}javap
game=$1
if [[ $game == *.dex ]]; then
    "$java" -cp "$2/*" com.googlecode.dex2jar.tools.Dex2jarCmd -f -o "$work/game.jar" "$game" > "$work/dex2jar.log" 2>&1 || { cat "$work/dex2jar.log"; exit 1; }
    game=$work/game.jar
fi
"$javac" -cp "$game" -d "$work/classes" "$script_dir/CFG.java" "$script_dir/MenuManager.java" "$script_dir/platform/android/app/Activity.java" "$script_dir/../influence/TradeFixture.java" "$script_dir/EmbargoProbe.java"
"$java" -Xverify:all -cp "$work/classes:$game" age.of.civilizations2.jakowski.lukasz.EmbargoProbe "$3"

price=50
if [[ $3 == baseline ]]; then price=25; fi
row=$("$javap" -p -c -classpath "$game" age.of.civilizations2.jakowski.lukasz.Dip345 |
    awk '/void embargoRow\(/ { in_row = 1 } in_row { print } in_row && /^$/ { in_row = 0 }')
for wording in "政治点数不足（需要 $price）" "禁运：$price PP" "禁运 · $price PP"; do
    if [[ $row != *"$wording"* ]]; then
        printf 'Embargo menu row missing %s\n' "$wording" >&2
        exit 1
    fi
done
raw=$((price * 10))
if ! awk -v price="$raw" '/PoliticalPower.canAfford/ && prior == "sipush " price { matched = 1 } { prior = $2 " " $3 } END { exit !matched }' <<< "$row"; then
    printf 'Embargo menu row missing affordability threshold %s\n' "$raw" >&2
    exit 1
fi
printf 'Embargo menu displays %s PP in three strings and tests raw %s.\n' "$price" "$raw"
