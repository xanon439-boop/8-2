#!/usr/bin/env bash
# 用发行 DEX 运行触屏按下、滚动、抬起及看板重开验收。编译仅依赖同版 dex2jar。
set -euo pipefail
here=$(cd -- "$(dirname -- "$0")" && pwd)
dex=$(realpath "${1:?请传入 classes.dex}")
jar=$(realpath "${2:?请传入 game.jar}")
sdk=${3:-/tmp/aoc2-studio-port/toolchain/android.jar}
runtime=${4:-/tmp/aoc2-studio-port/interop-tests/android-runtime}
r8=${5:-/workspace/aoc2-toolchain/jars/r8-8.5.35.jar}
export JAVA_HOME=${JAVA_HOME:-/workspace/aoc2-toolchain/temurin-21.0.11+10}
export PATH="$JAVA_HOME/bin:$PATH"
root=$(cd "$here/../../.." && pwd)
run=$(mktemp -d "${TMPDIR:-/tmp}/s9c-touch-XXXXXX")
trap 'rm -rf -- "$run"' EXIT
mkdir -p "$run/android-data/probe" "$run/classes"
ln -s "$(realpath "$runtime/root")" "$run/root"
cp "$runtime/enter-art.sh" "$run/"
cp "$dex" "$run/android-data/probe/game.dex"
cp "${KR_FILE:-$root/assets/map/Earth/scenarios/kaissreich/kaissreich}" "$run/android-data/probe/kr"
cp "${KR_FILE:-$root/assets/map/Earth/scenarios/kaissreich/kaissreich}_RULES.json" "$run/android-data/probe/rules"
mkdir "$run/android-data/probe/frontline"
cp "${FRONTLINE:-$root/assets/frontline}"/{parties,political_rules}.json "$run/android-data/probe/frontline"/
sha256sum "$dex"
javac --release 11 -encoding UTF-8 -cp "$jar:$sdk" -d "$run/classes" "$here"/*.java
java -cp "$r8" com.android.tools.r8.D8 --release --min-api 28 --output "$run/android-data/probe" $(find "$run/classes" -name '*.class')
for probe in ModalTouchProbe MapGestureProbe; do
    "$run/enter-art.sh" /system/bin/dalvikvm64 -Xverify:all -cp /data/probe/classes.dex:/data/probe/game.dex age.of.civilizations2.jakowski.lukasz."$probe"
done
