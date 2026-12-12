#!/bin/bash
# 两个独立 ART 宿主，先用旧发行版创建战争存档，再由候选 DEX 读取。
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=$(cd "$here/../../.." && pwd)
runtime="$root/tests/v399s6/runtime"
toolchain=${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}
jdk=${AOC2_JDK:-$toolchain/temurin-21.0.11+10}
dex=$(realpath "${1:?candidate.dex}")
jar=$(realpath "${2:?game.jar}")
api=$(realpath "${3:?android.jar}")
art=$(realpath "${4:?ART runtime directory}")
assets=$(realpath "${5:?v399s6 split internal assets}")
out=$(mktemp -d "$art/android-data/peace-s9b.XXXXXXXX")
trap 'rm -rf -- "$out"' EXIT
guest=/data/${out##*/}
cp "$root/release/v399s9a/classes.dex" "$out/base.dex"
cp "$dex" "$out/game.dex"
sha256sum "$out/base.dex" "$out/game.dex"
pkg=age.of.civilizations2.jakowski.lukasz
compile() {
    local name=$1
    shift
    mkdir "$out/$name-java" "$out/$name"
    "$jdk/bin/javac" --release 11 -encoding UTF-8 -cp "$jar:$api" -d "$out/$name-java" "$@"
    mapfile -t classes < <(find "$out/$name-java" -type f -name '*.class' | sort)
    "$jdk/bin/java" -cp "$toolchain/jars/r8-8.5.35.jar" com.android.tools.r8.D8 \
        --release --min-api 28 --output "$out/$name" "${classes[@]}"
}
compile ledger "$here/LedgerProbe.java"
for version in base game; do
    "$art/enter-art.sh" /system/bin/dalvikvm64 -Xverify:all -cp "$guest/ledger/classes.dex:$guest/$version.dex" \
        "$pkg.LedgerProbe" "$version" "$guest/old-war.bin"
done
compile split "$here/SplitSaveProbe.java" "$runtime/RuntimeFiles.java" "$runtime/Texture.java"
cp -a --reflink=auto -- "$assets" "$out/internal"
for mode in normal multiPlayer monthEnd yearEnd playerGood playerBad legacyPlayerGood legacyPlayerBad invalidDate badSpeed legacyBadDate legacyBadSpeed modernGood modernBadSpeed modernBadAnchor legacySet legacyMissing native nativeSync nativeRemove nativeRemoveSync nativeCross nativeClosed nativeMixed; do
    mkdir -p "$out/$mode/local"
    ln -s ../internal "$out/$mode/internal"
    "$art/enter-art.sh" /system/bin/dalvikvm64 -Xverify:all -cp "$guest/split/classes.dex:$guest/game.dex" \
        "$pkg.SplitSaveProbe" "$guest/$mode" "$mode"
done
