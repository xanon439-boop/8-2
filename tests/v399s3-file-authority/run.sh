#!/usr/bin/env bash
set -euo pipefail
if (( $# != 3 )); then
    echo "用法：run.sh 候选classes.dex 完整候选剧本.zip dex2jar依赖目录" >&2
    exit 2
fi
dex=$(realpath -- "$1")
scenario=$(realpath -- "$2")
tools=$(realpath -- "$3")
suite=$(cd -- "$(dirname -- "$0")" && pwd)
repo=$(cd -- "$suite/../.." && pwd)
export JAVA_HOME=${JAVA_HOME:-${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}/temurin-21.0.11+10}
base="$repo/release/kaissreich-6596/kaissreich_6596_完整剧本.zip"
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
cd "$work"
unzip -p "$repo/release/v399s3-trade-arrival/AoC2_v399s3_贸易到货说明补丁.zip" classes.dex > before.dex
"$JAVA_HOME/bin/java" -cp "$tools/*" com.googlecode.dex2jar.tools.Dex2jarCmd -f -o game.jar "$dex"
python3 -B -m unittest discover -s "$suite/audit" -p 'test_*.py'
python3 -B "$repo/scripts/check_kr_scenario.py" "$scenario"
bash "$suite/catalogs/run.sh" candidate "$work/game.jar"
bash "$suite/politics/run.sh" candidate "$work/game.jar"
bash "$suite/focus/run.sh" "$work/game.jar"
bash "$suite/mapdata/run.sh" "$work/game.jar" "$base" "$dex"
bash "$suite/formations/run.sh" "$work/game.jar" "$tools" "$base" "$scenario"
mkdir -p "$work/units"
"$JAVA_HOME/bin/javac" -encoding UTF-8 -cp game.jar -d units "$suite/audit/DivisionAudit.java"
"$JAVA_HOME/bin/java" -Xverify:all -cp units:game.jar age.of.civilizations2.jakowski.lukasz.DivisionAudit "$base" "$scenario"
bash "$suite/opening/run.sh" "$dex" "$tools"
bash "$suite/events/run.sh" "$work/before.dex" "$dex" "$tools" "$scenario"
echo "PASS 剧本、国策、原生编制、政治规则、开局来源及两代事件"
