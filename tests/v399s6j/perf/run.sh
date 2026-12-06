#!/usr/bin/env bash
# 用法：run.sh 候选DEX  （需设置 DEX2JAR_LIB 与 AOC2_TOOLCHAIN；JAVA_HOME 指向 JDK 21）
# v399s6j 性能改动回归：fit/wrap 缓存与原算法逐字一致、外交头部缓存失效规则、法律面板 layout 缓存与逐帧计算一致，
# 并静态核对已删冗余类不存在、无悬空引用、覆盖类只有 static 字段。
set -euo pipefail
if (( $# != 1 )); then
    printf '%s\n' '用法：run.sh 候选DEX' >&2
    exit 2
fi
dex=$(realpath -- "$1")
here=$(cd -- "$(dirname -- "$0")" && pwd)
root=$(cd -- "$here/../../.." && pwd)
tools=${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}
: "${DEX2JAR_LIB:?请设置 dex2jar 依赖目录 DEX2JAR_LIB}"
jdk=${JAVA_HOME:?请设置 JAVA_HOME 指向 JDK 21}
work=$(mktemp -d "${TMPDIR:-/tmp}/aoc2-v399s6j-perf.XXXXXXXX")
trap 'rm -rf -- "$work"' EXIT
"$jdk/bin/java" -Xmx1536m -cp "$DEX2JAR_LIB/*" com.googlecode.dex2jar.tools.Dex2jarCmd \
    -f -o "$work/game.jar" "$dex" > "$work/dex2jar.log" 2>&1 || { cat "$work/dex2jar.log"; exit 1; }
opts=(-Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -Xverify:all)
# 外交：宿主与 DipProbe 的 world/screen 沿用 tests/v399s6b/dip，探针在本目录。
mkdir "$work/dip" "$work/law"
"$jdk/bin/javac" -nowarn -encoding UTF-8 -cp "$work/game.jar" -d "$work/dip" \
    "$root/tests/v399s6b/dip/DipHost.java" "$root/tests/v399s6b/dip/DipProbe.java" "$here/DipPerfProbe.java" \
    "$root/tests/v399s6b/dip/com/badlogic/gdx/graphics/g2d/SpriteBatch.java" 2>&1 \
    | grep -v 'Unsafe\|^Note:\|^Picked\|\^$\|warning' || true
"$jdk/bin/java" "${opts[@]}" -cp "$work/dip:$work/game.jar" age.of.civilizations2.jakowski.lukasz.DipPerfProbe
# 法律：宿主与 LawUiProbe 的 world/screen 沿用 tests/v399s6b/law/ui。
"$jdk/bin/javac" -nowarn -encoding UTF-8 -cp "$work/game.jar" -d "$work/law" \
    "$root/tests/v399s6b/law/ui/LawHost.java" "$root/tests/v399s6b/law/ui/LawUiProbe.java" "$here/LawPerfProbe.java" \
    "$root/tests/v399s6b/law/ui/com/badlogic/gdx/graphics/g2d/SpriteBatch.java" 2>&1 \
    | grep -v 'Unsafe\|^Note:\|^Picked\|\^$\|warning' || true
"$jdk/bin/java" "${opts[@]}" -cp "$work/law:$work/game.jar" age.of.civilizations2.jakowski.lukasz.LawPerfProbe
python3 -B "$here/check_dex.py" "$dex" "$tools"
