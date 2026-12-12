#!/usr/bin/env bash
set -euo pipefail
suite=$(cd "$(dirname "$0")" && pwd)
jar=$(realpath "${1:?game.jar}")
dex=
if test "$#" -gt 1; then dex=$(realpath "$2");fi
work=$(mktemp -d "${TMPDIR:-/tmp}/s9b-econ.XXXXXX")
echo "logs $work"
export TMPDIR="$work"
run() {
    local name=$1 group=$2 test=$3
    local runtime="$work/$name/rt"
    local entry=age.of.civilizations2.jakowski.lukasz.$test
    mkdir -p "$work/$name/test"
    javac -Xlint:-options -source 11 -target 11 -encoding UTF-8 -cp "$jar" -d "$work/$name/test" "$suite/$group"/*.java > "$work/$name/compile.log" 2>&1 || { cat "$work/$name/compile.log"; exit 1; }
    java -Djava.io.tmpdir="$work" -Xverify:all -cp "$work/$name/test:$jar" "$entry" | tee "$work/$name/jvm.log"
    if test -n "$dex";then
        local android="${ANDROID_RUNTIME:-/tmp/aoc2-studio-port/interop-tests/android-runtime}"
        local root="$android/root"
        if test -d "$android/system"; then root="$android"; fi
        local d8="${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}/jars/r8-8.5.35.jar"
        mkdir -p "$runtime/android-data/obs"
        ln -s "$root" "$runtime/root"
        cp "${ENTER_ART:-$android/enter-art.sh}" "$runtime/"
        cp "$dex" "$runtime/android-data/obs/game.dex"
        java -cp "$d8" com.android.tools.r8.D8 --min-api 28 --release --output "$runtime/android-data/obs" $(find "$work/$name/test" -name '*.class' ! -name Activity.class | sort)
        "$runtime/enter-art.sh" /system/bin/dalvikvm64 -Xverify:all -cp /data/obs/classes.dex:/data/obs/game.dex "$entry" >"$work/$name/art.log"
        diff -u "$work/$name"/{jvm,art}.log
        echo "PASS JVM/ART $test"
    fi
}
run market src Roll
run ui ui DeskProbe
run game game GameProbe
