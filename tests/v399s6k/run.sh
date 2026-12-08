#!/usr/bin/env bash
# 用法：run.sh 候选DEX 基线DEX(v399s6j)  （需设置 DEX2JAR_LIB 与 AOC2_TOOLCHAIN；JAVA_HOME 指向 JDK 21）
# v399s6k 死方法清理回归：静态核对（check_dex.py），再对候选 DEX 运行 v399s6j 的 perf 回归与 legacy 回归。
set -euo pipefail
if (( $# != 2 )); then
    printf '%s\n' '用法：run.sh 候选DEX 基线DEX(v399s6j)' >&2
    exit 2
fi
dex=$(realpath -- "$1")
base=$(realpath -- "$2")
here=$(cd -- "$(dirname -- "$0")" && pwd)
root=$(cd -- "$here/../.." && pwd)
tools=${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}
: "${DEX2JAR_LIB:?请设置 dex2jar 依赖目录 DEX2JAR_LIB}"
: "${JAVA_HOME:?请设置 JAVA_HOME 指向 JDK 21}"
export LC_ALL=${LC_ALL:-C.UTF-8}
python3 -B "$here/check_dex.py" "$dex" "$base" "$tools"
bash "$root/tests/v399s6j/perf/run.sh" "$dex"
bash "$root/tests/v399s6j/legacy_checks.sh" "$dex"
