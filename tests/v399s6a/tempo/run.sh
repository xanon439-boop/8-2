#!/usr/bin/env bash
# 用法：run.sh DEX或JAR [dex2jar依赖目录]
set -euo pipefail
if (( $# < 1 || $# > 2 )); then
    printf '%s\n' '用法：run.sh DEX或JAR [dex2jar依赖目录]' >&2
    exit 2
fi
here=$(cd -- "$(dirname -- "$0")" && pwd)
repo=$(cd -- "$here/../../.." && pwd)
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
java=${JAVA_HOME:+$JAVA_HOME/bin/}java
javac=${JAVA_HOME:+$JAVA_HOME/bin/}javac
game=$(realpath -- "$1")
if [[ $game == *.dex ]]; then
    deps=$(realpath -- "${2:?DEX 输入需要 dex2jar 依赖目录}")
    "$java" -Xmx1536m -cp "$deps/*" com.googlecode.dex2jar.tools.Dex2jarCmd -f -o "$work/game.jar" "$game" > "$work/dex2jar.log" 2>&1 || { cat "$work/dex2jar.log"; exit 1; }
    game=$work/game.jar
fi
mkdir "$work/classes"
# ClockFixtureCFG 只提供 gameAges 等静态成员；TradeFixture 负责无构造分配。
"$javac" -nowarn -cp "$game" -d "$work/classes" "$repo/tests/v399s6/command/ClockFixtureCFG.java" \
    "$repo/tests/v399s3-trade/influence/TradeFixture.java" "$here/LegacyDeadlineProbe.java" 2>&1 | grep -v 'Unsafe\|^Note:\|^Picked\|\^$\|warning' || true
"$java" -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -Xverify:all -cp "$work/classes:$game" age.of.civilizations2.jakowski.lukasz.LegacyDeadlineProbe
