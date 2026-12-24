#!/usr/bin/env bash
# 用法：run.sh 候选DEX  （需设置 DEX2JAR_LIB 与 AOC2_TOOLCHAIN；JAVA_HOME 指向 JDK 21）
# 使用真实 KR 剧本文件验证导入防护、损坏本地副本只读自动恢复及 RUS1_国 选树，并做静态 DEX 核对。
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
export AOC2_FIXTURE_ASSETS=${AOC2_FIXTURE_ASSETS:-$root/assets}

work=$(mktemp -d "${TMPDIR:-/tmp}/aoc2-v399s6i-focus.XXXXXXXX")
trap 'rm -rf -- "$work"' EXIT
mkdir -p "$work/classes"

"$jdk/bin/java" -Xmx1536m -cp "$DEX2JAR_LIB/*" com.googlecode.dex2jar.tools.Dex2jarCmd \
    -f -o "$work/game.jar" "$dex" > "$work/dex2jar.log" 2>&1 || { cat "$work/dex2jar.log"; exit 1; }

sed '/^public class CFG {/a\    public static Ideologies_Manager ideologiesManager;' \
    "$root/tests/v399s3-p0-01/CFG.java" > "$work/CFG.java"
host=()
for source in "$root/tests/v399s3-p0-01/"*.java; do
    if [[ ${source##*/} != CFG.java ]]; then host+=("$source"); fi
done

"$jdk/bin/javac" -encoding UTF-8 -cp "$work/game.jar" -d "$work/classes" \
    "${host[@]}" "$work/CFG.java" "$here/FocusImportRecoveryProbe.java"

"$jdk/bin/java" -Xverify:all -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 \
    -cp "$work/classes:$work/game.jar" \
    age.of.civilizations2.jakowski.lukasz.FocusImportRecoveryProbe "$work/world" "$root/assets"

python3 -B "$here/check_dex.py" "$dex" "$tools"
