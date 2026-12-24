#!/usr/bin/env bash
# 用法：run.sh 候选DEX 基线DEX(v399s6k)  （需设置 DEX2JAR_LIB 与 AOC2_TOOLCHAIN；JAVA_HOME 指向 JDK 21）
# v399s6l 资源路径别名回归：
#   1. gen_asset_alias.py --check：已提交的别名表源码与 data/apk_dedupe_v1.tsv 一致；
#   2. check_dex.py：静态核对（只多出新类、只改 DefaultAndroidFiles 两个方法开头、字段不变、别名表与清单相同）；
#   3. AliasProbe：JVM 探针（纯逻辑 + 用测试替身 AssetManager 驱动打补丁后的 DefaultAndroidFiles，-Xverify:all）。
set -euo pipefail
if (( $# != 2 )); then
    printf '%s\n' '用法：run.sh 候选DEX 基线DEX(v399s6k)' >&2
    exit 2
fi
dex=$(realpath -- "$1")
base=$(realpath -- "$2")
here=$(cd -- "$(dirname -- "$0")" && pwd)
root=$(cd -- "$here/../.." && pwd)
tools=${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}
: "${DEX2JAR_LIB:?请设置 dex2jar 依赖目录 DEX2JAR_LIB}"
jdk=${JAVA_HOME:?请设置 JAVA_HOME 指向 JDK 21}
export LC_ALL=${LC_ALL:-C.UTF-8}
work=$(mktemp -d "${TMPDIR:-/tmp}/aoc2-v399s6l.XXXXXXXX")
trap 'rm -rf -- "$work"' EXIT
python3 -B "$root/scripts/gen_asset_alias.py" --check
python3 -B "$here/check_dex.py" "$dex" "$base" "$tools"
"$jdk/bin/java" -Xmx1536m -cp "$DEX2JAR_LIB/*" com.googlecode.dex2jar.tools.Dex2jarCmd \
    -f -o "$work/game.jar" "$dex" > "$work/dex2jar.log" 2>&1 || { cat "$work/dex2jar.log"; exit 1; }
mkdir "$work/classes"
"$jdk/bin/javac" -nowarn -encoding UTF-8 -cp "$work/game.jar" -d "$work/classes" \
    $(find "$here/shim" -name '*.java') "$here/AliasProbe.java" 2>&1 | grep -v '^Picked\|^Note:' || true
"$jdk/bin/java" -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -Xverify:all \
    -cp "$work/classes:$work/game.jar" age.of.civilizations2.jakowski.lukasz.AliasProbe "$root" 2>&1 | grep -v '^Picked'
exit "${PIPESTATUS[0]}"
