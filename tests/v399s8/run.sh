#!/usr/bin/env bash
# 用法：run.sh 候选DEX 基线DEX(v399s7)  （需设置 DEX2JAR_LIB 与 AOC2_TOOLCHAIN；JAVA_HOME 指向 JDK 21）
# v399s8 事件添加/删除民族精神修复回归：
#   1. check_dex.py：静态核对（只多 3 个新类、只改 5 个方法、所有已有类 .field 不变、钩子锚点、classes2 引用可解析）；
#   2. test_ideas.py：KR 定义表生成脚本两次一致、表内 id 与开局数值一致、缺定义清单、校验函数；
#   3. SpiritRulesProbe：JVM 探针（真实 SpiritRules / Kr398g / CivBonus_GameData + 离线宿主，-Xverify:all）：
#      规则 0~3、P1~P6、序列化往返、removeName、计时边界（玩家国与 AI 国同一夹具）；
#   4. 开局复制路径快照：候选与基线（v399s7）逐行相同。
set -euo pipefail
if (( $# != 2 )); then
    printf '%s\n' '用法：run.sh 候选DEX 基线DEX(v399s7)' >&2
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
work=$(mktemp -d "${TMPDIR:-/tmp}/aoc2-v399s8.XXXXXXXX")
trap 'rm -rf -- "$work"' EXIT
python3 -B "$here/check_dex.py" "$dex" "$base" "$tools"
python3 -B "$here/test_ideas.py"
for name in game base; do
    src=$dex
    [[ $name == base ]] && src=$base
    "$jdk/bin/java" -Xmx1536m -cp "$DEX2JAR_LIB/*" com.googlecode.dex2jar.tools.Dex2jarCmd \
        -f -o "$work/$name.jar" "$src" > "$work/$name-dex2jar.log" 2>&1 || { cat "$work/$name-dex2jar.log"; exit 1; }
done
mkdir "$work/classes"
# 先放测试宿主，再放游戏 JAR：宿主里的 CFG、Game、Civilization 等同名类覆盖真实类，只服务离线断言。
"$jdk/bin/javac" -nowarn -encoding UTF-8 -cp "$work/game.jar" -d "$work/classes" \
    "$here/host/Host.java" "$here/SpiritRulesProbe.java" 2>&1 | grep -v '^Picked\|^Note:' || true
cls=age.of.civilizations2.jakowski.lukasz.SpiritRulesProbe
"$jdk/bin/java" -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -Xverify:all \
    -cp "$work/classes:$work/game.jar" $cls "$root" 2>&1 | grep -v '^Picked' | tee "$work/cand.out"
[[ ${PIPESTATUS[0]} == 0 ]] || exit 1
grep '^snapshot' "$work/cand.out" > "$work/cand.snap"
"$jdk/bin/java" -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -Xverify:all \
    -cp "$work/classes:$work/base.jar" $cls "$root" baseline 2>&1 | grep '^snapshot' > "$work/base.snap"
diff "$work/base.snap" "$work/cand.snap" > /dev/null || { diff "$work/base.snap" "$work/cand.snap"; echo '开局复制路径快照与基线不同' >&2; exit 1; }
echo "开局复制路径快照与基线 v399s7 逐行相同（$(wc -l < "$work/cand.snap") 行）"
