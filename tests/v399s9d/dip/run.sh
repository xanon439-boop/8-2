#!/bin/bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=$(cd "$here/../../.." && pwd)
R=${ART:-/tmp/aoc2-studio-port/interop-tests/android-runtime}
T=${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}
L=$(realpath "${1:-${REL:?请设置待验证的 DEX 和 JAR 目录}}")
A=${ANDROID_JAR:-/tmp/aoc2-studio-port/toolchain/android.jar}
pkg=age.of.civilizations2.jakowski.lukasz
sha256sum "$L/classes.dex" "$L/game.jar"
export PATH="${JAVA_HOME:-$T/temurin-21.0.11+10}/bin:$PATH"
out=$(mktemp -d)
trap 'find "$out" -depth -delete' EXIT
mkdir -p "$out/class" "$out/data"
sed -e "s|^here=.*|here=$R|" -e "s|^data=.*|data=$out/data|" "$R/enter-art.sh" > "$out/art.sh"
assets=${SPLIT_INTERNAL:-$(cat /tmp/aoc2-audit-latest/runtime/split.path)/internal}
sed '/        if(mode.startsWith("save"))/,$d' "$root/tests/v399s9c/load/SplitSaveProbe.java" > "$out/SplitSaveProbe.java"
cat "$here/ClaimLoad.inc" >> "$out/SplitSaveProbe.java"
javac --release 11 -encoding UTF-8 -cp "$L/game.jar:$A" -d "$out/class" "$root"/tests/v399s6/runtime/{Texture,RuntimeFiles}.java "$out/SplitSaveProbe.java"
cp "$L/classes.dex" "$out/data/game.dex"
java -cp "$T/jars/r8-8.5.35.jar" com.android.tools.r8.D8 --release --thread-count 1 --min-api 28 --output "$out/data" $(find "$out/class" -name '*.class')
cp -a --reflink=auto -- "$assets" "$out/data/internal"
for mode in dead paused interrupted stale; do
    mkdir -p "$out/data/$mode/local"
    ln -s ../internal "$out/data/$mode/internal"
    bash "$out/art.sh" /system/bin/dalvikvm64 -Xverify:all -cp /data/classes.dex:/data/game.dex "$pkg.SplitSaveProbe" "/data/$mode" "$mode"
done

# 复用已有的和会、紧张度宿主，只替换测试数据和断言。
sed -e '/    static void occupation(/,$d' -e 's/int getPuppetOfCivID(){return id;}/int lord; int getPuppetOfCivID(){return lord==0?id:lord;}/' \
    "$root/tests/v399s9c/peace/StoreProbe.java" > "$out/StoreProbe.java"
cat "$here/Conference.inc" >> "$out/StoreProbe.java"
base="$root/tests/v399s9b/dip/TensionAudit.java"
sed '/        for(int i=0;i<600;i++)/,$d' "$base" > "$out/TensionAudit.java"
cat "$here/Tension.inc" >> "$out/TensionAudit.java"
sed -n '/^class CFG /,$p' "$base" >> "$out/TensionAudit.java"
focus=$(python3 - "$root/assets/map/Earth/scenarios/kaissreich/kaissreich_FOCUSES.json" <<'PY'
import json, pathlib, sys
lines = pathlib.Path(sys.argv[1]).read_text().splitlines()
node = next(json.loads(line.strip().rstrip(',')) for line in lines if line.strip().startswith('{"id":"GER_russo_german_consortium"'))
print(node['effects']['tension'])
PY
)
for test in StoreProbe TensionAudit; do
    mkdir "$out/$test"
    javac --release 11 -encoding UTF-8 -cp "$L/game.jar" -d "$out/$test" "$out/$test.java"
    java -Xverify:all -cp "$out/$test:$L/game.jar" "$pkg.$test" GER_russo_german_consortium "$focus"
    mkdir "$out/data/$test"
    java -cp "$T/jars/r8-8.5.35.jar" com.android.tools.r8.D8 --release --thread-count 1 --min-api 28 \
        --output "$out/data/$test" $(find "$out/$test" -name '*.class')
    bash "$out/art.sh" /system/bin/dalvikvm64 -Xverify:all -cp "/data/$test/classes.dex:/data/game.dex" \
        "$pkg.$test" GER_russo_german_consortium "$focus"
done
# 正常和强制和会应共用初始化入口，玩家及 AI 路径不能再次调用分配函数。
javap -c -p -cp "$L/game.jar" "$pkg.WarDiplomacyRules" > "$out/war"
javap -c -p -cp "$L/game.jar" "$pkg.PeaceTreaty_Data" > "$out/peace"
test "$(grep -c 'invokestatic .*Method applyWarParticipationScores:' "$out/war")" = 1
test "$(grep -c 'invokestatic .*WarDiplomacyRules.onInitPeaceTreaty:' "$out/peace")" = 1
echo "D02 PASS one allocation call site"
