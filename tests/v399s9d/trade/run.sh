#!/usr/bin/env bash
set -euo pipefail
suite=$(cd "$(dirname "$0")" && pwd)
jar=$(realpath "$1")
dex=$(realpath "$2")
export PATH="${AOC2_JDK:-/workspace/aoc2-toolchain/temurin-21.0.11+10}/bin:$PATH"
runtime=${ANDROID_RUNTIME:-/tmp/aoc2-studio-port/interop-tests/android-runtime}
d8=${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}/jars/r8-8.5.35.jar
work=$(mktemp -d "${TMPDIR:-/tmp}/next-trade.XXXXXX")
trap 'rm -rf -- "$work"' EXIT
sha256sum "$jar" "$dex"
test_group() {
    local group=$1
    shift
    local dir="$work/$group"
    local rt="$dir/rt"
    mkdir -p "$dir/test" "$rt/android-data/obs"
    # 沿用前两版世界及 UI 宿主，避免维护多份完全一样的测试桩。
    local root="${REPO:-$(cd "$suite/../../.." && pwd)}"
    local -a host
    if [[ $group = market ]]; then
        host=("$root"/tests/v399s9b/econ/src/{Activity,CFG,Roll,TradeFixture}.java
              "$root"/tests/v399s9c/trade/market/src/NewProbe.java)
    else
        host=("$root"/tests/v399s9c/trade/industry/src/{Activity,BuildProbe,CFG,TradeProbe}.java)
    fi
    javac -Xlint:-options -source 11 -target 11 -encoding UTF-8 -cp "$jar" -d "$dir/test" "${host[@]}" "$suite/$group"/*.java > "$dir/compile.log" 2>&1 || { cat "$dir/compile.log";exit 1; }
    ln -s "$runtime/root" "$rt/root"
    cp "$runtime/enter-art.sh" "$rt/"
    cp "$dex" "$rt/android-data/obs/game.dex"
    java -cp "$d8" com.android.tools.r8.D8 --min-api 28 --release --output "$rt/android-data/obs" $(find "$dir/test" -name '*.class' ! -name Activity.class | sort)
    for name in "$@"; do
        entry=age.of.civilizations2.jakowski.lukasz.$name
        java -Xverify:all -cp "$dir/test:$jar" "$entry" > "$dir/jvm.log"
        "$rt/enter-art.sh" /system/bin/dalvikvm64 -Xverify:all -cp /data/obs/classes.dex:/data/obs/game.dex "$entry" > "$dir/art.log"
        cat "$dir/jvm.log"
        diff -u "$dir/jvm.log" "$dir/art.log"
        echo "MATCH JVM ART $name"
    done
}
test_group market ExtraMarket
test_group industry AutoWork FuelEvent ExtraIndustry
# 同回合重复结算三次应一致，读档与连续游玩的八组七回合记录逐条比较。
awk '
/^repeat / {
    $2 = ""
    if (repeats++ && last != $0) exit 1
    last = $0
}
/^cycle save=false / { $2 = ""; control[++n] = $0 }
/^cycle save=true / { $2 = ""; if (control[++m] != $0) exit 1 }
END { if (repeats != 3 || n != 56 || m != 56) exit 1 }
' "$work/industry/jvm.log"
echo 'PASS repeated turn + 56 save/load comparisons'
