#!/bin/bash
# 以同一个 DEX 和由它转出的 JAR 完成全部反向验证。
set -euo pipefail
cd "$(dirname "$0")/../.."
export REPO="$PWD"
export REL=$(realpath "$1")
old=$(realpath "$2")
world=$(realpath "$3")
out=$(realpath -m "$4")
export ART=${ART:?需指定 Android 运行时目录}
export AJAR=${ANDROID_JAR:?需指定 Android API jar}
export JDK=${AOC2_JDK:-$AOC2_TOOLCHAIN/temurin-21.0.11+10}
export JAVA_HOME="$JDK" PATH="$JDK/bin:$PATH"
export R8="$AOC2_TOOLCHAIN/jars/r8-8.5.35.jar"
export ANDROID_RUNTIME="$ART/root" ENTER_ART="$ART/enter-art.sh"
export EDITOR_TEST_DIR="$out" PARTY_TEST_DIR="$out"
mkdir -p "$out"
jar="$REL/game.jar"
dex="$REL/classes.dex"
suite=tests/v399s9b
sha256sum "$dex" "$jar"
run() {
    local name=$1 rc=0
    shift
    "$@" >"$out/$name.log" 2>&1 || rc=$?
    echo "$name EXIT $rc"
    if [ "$rc" -ne 0 ]; then tail -15 "$out/$name.log"; fi
    return "$rc"
}
a(){
    run saves bash "$suite/persistence/run-art.sh" "$dex" "$old" "$AJAR" "$ART" "$world"
    run party bash "$suite/party/run.sh" "$jar"
    run diplomacy bash "$suite/dip/run.sh" "$jar"
    run army bash "$suite/army/run.sh" "$REL"
}
b(){
    run editor bash "$suite/editor/run.sh"
    run studio bash "$suite/studio/run.sh"
    run partyKR bash "$suite/party/kr.sh"
    run focus python3 -B "$suite/focus/check.py" --audit "$out/国策修正.csv"
}
c(){
    run trade bash "$suite/econ/run.sh" "$jar" "$dex"
    run navy bash "$suite/navy/run.sh" "$jar" "$dex"
    run touch bash "$suite/touch/run.sh" "$dex" "$jar" "$AJAR" "$ART" "$R8"
}
a & first=$!
b & second=$!
c & third=$!
rc=0
for child in "$first" "$second" "$third"; do wait "$child" || rc=1; done
exit "$rc"
