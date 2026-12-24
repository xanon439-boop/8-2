#!/usr/bin/env bash
# 用法：run.sh 候选DEX  （需设置 AOC2_TOOLCHAIN 指向含 jars/ 的工具链目录）
# 看板离线版式探针 + 静态挂钩核对：五个整屏面板的守卫顺序、三个入口改道、存档字段与字库。
set -euo pipefail
if (( $# != 1 )); then
    printf '%s\n' '用法：run.sh 候选DEX' >&2
    exit 2
fi
here=$(cd -- "$(dirname -- "$0")" && pwd)
root=$(cd -- "$here/../../.." && pwd)
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
java=${JAVA_HOME:+$JAVA_HOME/bin/}java
javac=${JAVA_HOME:+$JAVA_HOME/bin/}javac
"$javac" --release 8 -encoding UTF-8 -d "$work" \
    "$root/src/v399s6d-board/BoardLayout400.java" "$here/LayoutProbe.java"
"$java" -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 \
    -cp "$work" age.of.civilizations2.jakowski.lukasz.LayoutProbe
python3 -B "$here/check_dex.py" "$1" "${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}"
