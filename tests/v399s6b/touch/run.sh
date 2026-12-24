#!/usr/bin/env bash
set -euo pipefail
if (( $# != 1 )); then
    printf '%s\n' '用法：run.sh DEX或JAR  （DEX 需设置 DEX2JAR_LIB；另可设置 AOC2_TOOLCHAIN 做静态挂钩核对）' >&2
    exit 2
fi
here=$(cd -- "$(dirname -- "$0")" && pwd)
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
java=${JAVA_HOME:+$JAVA_HOME/bin/}java
javac=${JAVA_HOME:+$JAVA_HOME/bin/}javac
game=$1
if [[ $game == *.dex ]]; then
    : "${DEX2JAR_LIB:?请设置 dex2jar 依赖目录 DEX2JAR_LIB}"
    "$java" -Xmx1536m -cp "$DEX2JAR_LIB/*" com.googlecode.dex2jar.tools.Dex2jarCmd -f -o "$work/game.jar" "$game" > "$work/dex2jar.log" 2>&1 || { cat "$work/dex2jar.log"; exit 1; }
    dex=$game
    game=$work/game.jar
fi
mkdir "$work/classes"
"$javac" -nowarn -encoding UTF-8 -cp "$game" -d "$work/classes" "$here/TouchHost.java" "$here/TouchProbe.java" 2>&1 | grep -v 'Unsafe\|^Note:\|^Picked\|\^$\|warning' || true
"$java" -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -Dfile.encoding=UTF-8 -Xverify:all -cp "$work/classes:$game" age.of.civilizations2.jakowski.lukasz.TouchProbe
if [[ -n ${dex:-} ]]; then
    python3 -B "$here/check_dex.py" "$dex" "${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}"
fi
