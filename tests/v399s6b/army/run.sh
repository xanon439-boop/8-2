#!/usr/bin/env bash
# 用法：run.sh 候选DEX或JAR  （DEX 需设置 DEX2JAR_LIB；另可设置 AOC2_TOOLCHAIN 做静态挂钩核对）
set -euo pipefail
if (( $# != 1 )); then
    printf '%s\n' '用法：run.sh DEX或JAR  （DEX 需设置 DEX2JAR_LIB；另可设置 AOC2_TOOLCHAIN 做静态挂钩核对）' >&2
    exit 2
fi
here=$(cd -- "$(dirname -- "$0")" && pwd)
repo=$(cd -- "$here/../../.." && pwd)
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
# 规则探针：真实类 + 最小宿主替身，核对调入矩阵与旧 Army378Ops.commit 逐项一致、编制、解散新建、将领任命与守恒。
mkdir "$work/rule" "$work/ui"
"$javac" -nowarn -encoding UTF-8 -cp "$game" -d "$work/rule" "$here/rule/RuleHost.java" "$here/rule/ArmyRuleProbe.java" 2>&1 \
    | grep -v 'Unsafe\|^Note:\|^Picked\|\^$\|warning' || true
"$java" -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -Xverify:all \
    -cp "$work/rule:$game" age.of.civilizations2.jakowski.lukasz.ArmyRuleProbe "$repo/assets"
# 界面探针：真实面板类与真实世界对象 + 图形替身，核对布局、互斥、拦截、调入与超编确认、解散与任命、滚动与缓存。
"$javac" -nowarn -encoding UTF-8 -cp "$game" -d "$work/ui" "$here/ui/ArmyHost.java" "$here/ui/ArmyUiProbe.java" \
    "$here/ui/com/badlogic/gdx/graphics/g2d/SpriteBatch.java" 2>&1 | grep -v 'Unsafe\|^Note:\|^Picked\|\^$\|warning' || true
"$java" -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -Xverify:all \
    -cp "$work/ui:$game" age.of.civilizations2.jakowski.lukasz.ArmyUiProbe "$repo/assets"
if [[ -n ${dex:-} ]]; then
    python3 -B "$here/check_dex.py" "$dex" "${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}"
fi
