#!/bin/bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
cd "$here"
R=${ART:-/tmp/aoc2-studio-port/interop-tests/android-runtime}
T=${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}
L=${REL:?请设置待验证的 DEX 和 JAR 目录}
pkg=age.of.civilizations2.jakowski.lukasz
sha256sum "$L/classes.dex" "$L/game.jar"
export PATH="$T/temurin-21.0.11+10/bin:$PATH"
out=$(mktemp -d "${TMPDIR:-/tmp}/aoc2-load9d.XXXXXXXX")
trap 'rm -rf -- "$out"' EXIT
mkdir -p "$out/class" "$out/data"
sed -e "s|^here=.*|here=$R|" -e "s|^data=.*|data=$out/data|" "$R/enter-art.sh" > "$out/art.sh"
A=${ANDROID_JAR:-/tmp/aoc2-studio-port/toolchain/android.jar}
assets=${SPLIT_INTERNAL:-$(cat /tmp/aoc2-audit-latest/runtime/split.path)/internal}
javac --release 11 -encoding UTF-8 -cp "$L/game.jar:$A" -d "$out/class" "$here"/../../v399s6/runtime/{Texture,RuntimeFiles}.java "$here/SplitSaveProbe.java"
cp "$L/classes.dex" "$out/data/game.dex"
java -cp "$T/jars/r8-8.5.35.jar" com.android.tools.r8.D8 --release --min-api 28 --output "$out/data" $(find "$out/class" -name '*.class')
cp -a --reflink=auto -- "$assets" "$out/data/internal"
if [[ $# == 0 ]]; then
    set -- malformed malformedOld tables tablesOld normal normalOld missing missingOld broken brokenOld \
        oneBased stale invalid partial downgrade downgradeOld shadowOld
fi
for mode in "$@"; do
    mkdir -p "$out/data/$mode/local"
    ln -s ../internal "$out/data/$mode/internal"
    rc=0
    bash "$out/art.sh" /system/bin/dalvikvm64 -Xverify:all -cp /data/classes.dex:/data/game.dex "$pkg.SplitSaveProbe" "/data/$mode" "$mode" || rc=$?
    echo "$mode return $rc"
    if [[ $rc != 0 ]]; then exit "$rc"; fi
done
