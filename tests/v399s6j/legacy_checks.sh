#!/usr/bin/env bash
# 用法：legacy_checks.sh 候选DEX  （需设置 DEX2JAR_LIB、AOC2_TOOLCHAIN、JAVA_HOME）
# 对候选 DEX 运行 law、army、board、editor、trade6f 五个旧回归，只容忍清单内被删类的“基线类消失”，详见 legacy_checks.py。
set -euo pipefail
here=$(cd -- "$(dirname -- "$0")" && pwd)
exec python3 -B "$here/legacy_checks.py" "$@"
