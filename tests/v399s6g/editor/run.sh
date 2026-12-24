#!/usr/bin/env bash
# 用法：run.sh 候选DEX  （需设置 AOC2_TOOLCHAIN 指向含 jars/ 的工具链目录）
# 剧本编辑器“省份归属”页离线纯逻辑探针 + 静态 DEX 核对。
set -euo pipefail
if (( $# != 1 )); then
    printf '%s\n' '用法：run.sh 候选DEX' >&2
    exit 2
fi
here=$(cd -- "$(dirname -- "$0")" && pwd)
root=$(cd -- "$here/../../.." && pwd)
tools=${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
java=${JAVA_HOME:+$JAVA_HOME/bin/}java
javac=${JAVA_HOME:+$JAVA_HOME/bin/}javac
dex=$1

"$java" -cp "$tools/jars/*" com.android.tools.smali.baksmali.Main disassemble --jobs 4 "$dex" -o "$work/smali" >/dev/null
python3 -B "$root/scripts/gpt378a/gen_stubs.py" "$work/smali" "$work/api.jar" --declared-exceptions
mkdir -p "$work/classes"
"$javac" --release 8 -encoding UTF-8 -cp "$work/api.jar" -d "$work/classes" \
    "$root/src/v399s6g-editor/AssignTools400.java" \
    "$root/src/v399s6g-editor/AssignBar400.java" \
    "$root/src/v399s6g-editor/CoreBatch400.java" \
    "$root/src/v399s6g-editor/ScenarioGuard400.java" \
    "$here/FillProbe.java" \
    "$here/GuardProbe.java" \
    "$here/BarLayoutProbe.java"
"$java" -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 \
    -cp "$work/classes" age.of.civilizations2.jakowski.lukasz.FillProbe
"$java" -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 \
    -cp "$work/classes:$work/api.jar" age.of.civilizations2.jakowski.lukasz.GuardProbe
"$java" -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 \
    -cp "$work/classes:$work/api.jar" age.of.civilizations2.jakowski.lukasz.BarLayoutProbe
python3 -B "$here/check_dex.py" "$dex" "$tools"
