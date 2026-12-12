#!/bin/bash
# 用项目测试地图和临时存档覆盖单文件及分片入口。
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
out=$(mktemp -d "$art/android-data/peace-s9c.XXXXXXXX")
trap 'rm -rf -- "$out"' EXIT
guest=/data/${out##*/}
cp "$dex" "$out/game.dex"
sha256sum "$out/game.dex"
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
compile store "$here/StoreProbe.java"
"$art/enter-art.sh" /system/bin/dalvikvm64 -Xverify:all -cp "$guest/store/classes.dex:$guest/game.dex" "$pkg.StoreProbe"
sed '/        String mode=args/,$d' "$root/tests/v399s9b/persistence/SplitSaveProbe.java" > "$out/SplitSaveProbe.java"
cat "$here/WarSave.inc" >> "$out/SplitSaveProbe.java"
compile split "$out/SplitSaveProbe.java" "$runtime/RuntimeFiles.java" "$runtime/Texture.java"
cp -a --reflink=auto -- "$assets" "$out/internal"
for mode in split single; do
    mkdir -p "$out/$mode/local"
    ln -s ../internal "$out/$mode/internal"
    "$art/enter-art.sh" /system/bin/dalvikvm64 -Xverify:all -cp "$guest/split/classes.dex:$guest/game.dex" \
        "$pkg.SplitSaveProbe" "$guest/$mode" "$mode"
done
