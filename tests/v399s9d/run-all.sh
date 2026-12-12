#!/usr/bin/env bash
# 全部行为回归使用同一个候选 DEX 和由它转出的 game.jar。
set -euo pipefail
cd "$(dirname "$0")/../.."
export REPO="$PWD"
REL=$(realpath "${1:?候选目录}")
BASE_JAR=$(realpath "${2:?v399s9b 的 game.jar}")
SPLIT_INTERNAL=$(realpath "${3:?测试地图及游戏资源目录}")
out=$(realpath -m "${4:?日志输出目录}")
export REL BASE_JAR SPLIT_INTERNAL
export STUDIO_APK=${STUDIO_APK:-"$REPO/release/studio-1.24/KR-Studio-1.24.apk"}
export AOC2_TOOLCHAIN=${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}
export JDK=${AOC2_JDK:-"$AOC2_TOOLCHAIN/temurin-21.0.11+10"}
export JAVA_HOME="$JDK" PATH="$JDK/bin:$PATH"
export AJAR=${ANDROID_JAR:?请指定 android.jar} ART=${ART:?请指定测试运行时}
export R8="$AOC2_TOOLCHAIN/jars/r8-8.5.35.jar"
export ANDROID_DATA_HOST="$ART/android-data" D8_JAR="$R8" ANDROID_RUNTIME="$ART/root" ENTER_ART="$ART/enter-art.sh"
export PARTY_TEST_DIR="$out" EDITOR_TEST_DIR="$out" PYTHONDONTWRITEBYTECODE=1
mkdir -p "$out"
export EARTH_PATCH=${EARTH_PATCH:-"$REPO/release/v399s9d/Earth_patch.zip"}
suite=tests/v399s9c
new=tests/v399s9d
dex="$REL/classes.dex"
jar="$REL/game.jar"
sha256sum "$dex" "$jar" "$STUDIO_APK"
run() {
    local name=$1 rc=0
    shift
    "$@" >"$out/$name.log" 2>&1 || rc=$?
    echo "$name EXIT $rc"
    if (( rc )); then tail -10 "$out/$name.log"; failed=1; fi
}
saves() {
    local failed=0
    run load9d bash "$new/load/all.sh"
    run army9d bash "$new/army/run.sh" "$REL"
    run load bash "$suite/load/all.sh"
    run peace bash "$suite/peace/run-art.sh" "$dex" "$jar" "$AJAR" "$ART" "$SPLIT_INTERNAL"
    run army bash "$suite/army/run.sh" "$REL"
    run oldSaves bash tests/v399s9b/persistence/run-art.sh "$dex" "$BASE_JAR" "$AJAR" "$ART" "$SPLIT_INTERNAL"
    run oldNavy bash tests/v399s9b/navy/run.sh "$jar" "$dex"
    run oldArmy bash tests/v399s9b/army/run.sh "$REL"
    return "$failed"
}
creator() {
    local failed=0
    run editor9d bash "$new/editor/run.sh"
    run author9d python3 "$new/rules/author.py"
    run rules9d bash "$new/rules/run.sh"
    if [ -n "${EARTH_ORIGINAL:-}" ]; then
        run earth9d python3 "$new/rules/earth.py" "$EARTH_ORIGINAL" "$EARTH_PATCH"
    fi
    run editor bash "$new/editor/interop.sh"
    run catalog bash "$suite/rules/run.sh"
    run opening bash "$suite/rules/kr-play.sh"
    run author python3 "$suite/rules/author.py"
    run manifest python3 scripts/sync_owner_recovery.py assets/map/Earth/scenarios/kaissreich --check
    run owner bash tests/v399s3-owner-recovery/run.sh "$jar" "$REPO/assets"
    run scenario bash tests/v399s4/scenario/run-art.sh "$dex" "$jar" "$ENTER_ART"
    return "$failed"
}
play() {
    local failed=0
    run trade9d env ANDROID_RUNTIME="$ART" bash "$new/trade/run.sh" "$jar" "$dex"
    run dip9d bash "$new/dip/run.sh" "$REL"
    run industry bash "$suite/trade/industry/run.sh" "$jar" "$dex"
    run market bash "$suite/trade/market/run.sh" "$jar" "$dex"
    run politics bash "$new/army/dip-regression.sh" "$jar" "$BASE_JAR"
    run parties bash "$suite/dip/art/kr.sh"
    run touch bash "$suite/touch/run.sh" "$dex" "$jar" "$AJAR" "$ART" "$R8"
    run oldTouch bash tests/v399s9b/touch/run.sh "$dex" "$jar" "$AJAR" "$ART" "$R8"
    run oldEcon bash tests/v399s9b/econ/run.sh "$jar" "$dex"
    return "$failed"
}
saves & a=$!
creator & b=$!
play & c=$!
rc=0
for pid in "$a" "$b" "$c"; do wait "$pid" || rc=1; done
exit "$rc"
