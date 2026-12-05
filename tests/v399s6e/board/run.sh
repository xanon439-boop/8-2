#!/usr/bin/env bash
# 用法：run.sh 候选DEX  （需设置 AOC2_TOOLCHAIN 指向含 jars/ 的工具链目录）
# 看板静态挂钩核对：五个整屏面板的守卫顺序、三个入口改道、存档字段与字库。版式探针待补。
set -euo pipefail
if (( $# != 1 )); then
    printf '%s\n' '用法：run.sh 候选DEX' >&2
    exit 2
fi
here=$(cd -- "$(dirname -- "$0")" && pwd)
python3 -B "$here/check_dex.py" "$1" "${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}"
