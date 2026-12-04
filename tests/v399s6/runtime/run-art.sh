#!/usr/bin/env bash
set -euo pipefail

if [[ $# != 6 && $# != 7 ]]; then
    echo 'Usage: run-art.sh MODE GAME_DEX GAME_ABI_JAR ART_RUNTIME ANDROID_JAR ASSETS_DIR [AUTHORED_ZIP]' >&2
    exit 2
fi
mode=$1
dex=$2
abi=$3
runtime=$4
android=$5
assets=$6
author_zip=${7:-}
fixture=$mode
probe_args=()
case "$mode" in
    split) probe=SplitSaveProbe ;;
    campaign) probe=CampaignGenerationProbe ;;
    mirror) probe=NativeFocusMirrorProbe ;;
    review)
        probe=ReviewFocusProbe
        fixture=mirror
        probe_args=("${AOC2_REVIEW_EXPECT:-fixed}")
        ;;
    *) echo "Unknown case $mode" >&2; exit 2 ;;
esac
here=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
toolchain=${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}
jdk=${AOC2_JDK:-$toolchain/temurin-21.0.11+10}
work=$(mktemp -d "$runtime/android-data/runtime-s6-$mode.XXXXXXXX")
trap 'rm -rf -- "$work"' EXIT
cp -a --reflink=auto -- "$assets" "$work/internal"
mkdir -p "$work/java" "$work/probe" "$work/local"
if [[ "$mode" != split ]]; then
    python3 -B "$here/fixtures.py" "$fixture" "$work" "$author_zip"
fi
cp -- "$dex" "$work/game.dex"
sha256sum -- "$dex"
sources=("$here/RuntimeFiles.java" "$here/$probe.java")
if [[ "$mode" == split ]]; then
    sources+=("$here/Texture.java")
else
    sources+=("$here/../../v399s4/scenario/ArtBoundary.java")
fi
"$jdk/bin/javac" --release 11 -encoding UTF-8 -cp "$abi:$android" -d "$work/java" "${sources[@]}"
mapfile -t classes < <(find "$work/java" -name '*.class' | sort)
"$jdk/bin/java" -cp "$toolchain/jars/r8-8.5.35.jar" com.android.tools.r8.D8 \
    --min-api 28 --release --output "$work/probe" "${classes[@]}"
guest=/data/${work##*/}
"$runtime/enter-art.sh" /system/bin/dalvikvm64 -Xverify:all -cp "$guest/probe/classes.dex:$guest/game.dex" \
    "age.of.civilizations2.jakowski.lukasz.$probe" "$guest" "${probe_args[@]}"
