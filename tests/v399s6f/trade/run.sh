#!/usr/bin/env bash
# 用法：run.sh 候选DEX  （需设置 DEX2JAR_LIB 与 AOC2_TOOLCHAIN）
set -euo pipefail
if (( $# != 1 )); then
    printf '%s\n' '用法：run.sh 候选DEX' >&2
    exit 2
fi
here=$(cd -- "$(dirname -- "$0")" && pwd)
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
java=${JAVA_HOME:+$JAVA_HOME/bin/}java
javac=${JAVA_HOME:+$JAVA_HOME/bin/}javac
dex=$1
: "${DEX2JAR_LIB:?请设置 dex2jar 依赖目录 DEX2JAR_LIB}"
"$java" -Xmx1536m -cp "$DEX2JAR_LIB/*" com.googlecode.dex2jar.tools.Dex2jarCmd -f -o "$work/game.jar" "$dex" > "$work/dex2jar.log" 2>&1 || { cat "$work/dex2jar.log"; exit 1; }
mkdir "$work/classes"
"$javac" -nowarn -encoding UTF-8 -cp "$work/game.jar" -d "$work/classes" "$here/LimitProbe.java"
"$java" -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -Xverify:all \
    -cp "$work/classes:$work/game.jar" age.of.civilizations2.jakowski.lukasz.LimitProbe
python3 -B "$here/check_dex.py" "$dex" "${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}"
