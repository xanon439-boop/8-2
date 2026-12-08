#!/usr/bin/env bash
# 用法：run.sh 候选DEX 基线DEX(v399s6l) [预览输出目录]  （需设置 DEX2JAR_LIB 与 AOC2_TOOLCHAIN；JAVA_HOME 指向 JDK 21）
# v399s7 民族精神界面（第一批：精神栏、图标、点按说明框）回归：
#   1. gen_fixture.py --check：KR 夹具与剧本一致；
#   2. check_dex.py：静态核对（新增类、被改方法、字段不变、钩子锚点各一次、classes2 引用可解析）；
#   3. SpiritProbe：JVM 探针（真实 CountrySpirits/View + 离线宿主，-Xverify:all），可选输出 PNG 预览。
set -euo pipefail
if (( $# < 2 || $# > 3 )); then
    printf '%s\n' '用法：run.sh 候选DEX 基线DEX(v399s6l) [预览输出目录]' >&2
    exit 2
fi
dex=$(realpath -- "$1")
base=$(realpath -- "$2")
preview=${3:-}
here=$(cd -- "$(dirname -- "$0")" && pwd)
root=$(cd -- "$here/../.." && pwd)
tools=${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}
: "${DEX2JAR_LIB:?请设置 dex2jar 依赖目录 DEX2JAR_LIB}"
jdk=${JAVA_HOME:?请设置 JAVA_HOME 指向 JDK 21}
export LC_ALL=${LC_ALL:-C.UTF-8}
work=$(mktemp -d "${TMPDIR:-/tmp}/aoc2-v399s7.XXXXXXXX")
trap 'rm -rf -- "$work"' EXIT
python3 -B "$here/gen_fixture.py" --check
python3 -B "$here/check_dex.py" "$dex" "$base" "$tools"
"$jdk/bin/java" -Xmx1536m -cp "$DEX2JAR_LIB/*" com.googlecode.dex2jar.tools.Dex2jarCmd \
    -f -o "$work/game.jar" "$dex" > "$work/dex2jar.log" 2>&1 || { cat "$work/dex2jar.log"; exit 1; }
mkdir "$work/classes"
"$jdk/bin/javac" -nowarn -encoding UTF-8 -cp "$work/game.jar" -d "$work/classes" \
    $(find "$here/host" -name '*.java') "$here/SpiritProbe.java" "$here/SpiritPreview.java" 2>&1 \
    | grep -v '^Picked\|^Note:' || true
"$jdk/bin/java" -Djava.awt.headless=true -Daoc.root="$root" -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 \
    -Xverify:all -cp "$work/classes:$work/game.jar" age.of.civilizations2.jakowski.lukasz.SpiritProbe "$root" ${preview:+"$preview"} 2>&1 \
    | grep -v '^Picked'
exit "${PIPESTATUS[0]}"
