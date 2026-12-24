#!/usr/bin/env bash
set -euo pipefail

if [[ $# != 4 ]]; then
    echo 'Usage: run-art.sh GAME_JAR ANDROID_JAR BASELINE_DEX CANDIDATE_DEX' >&2
    exit 2
fi
: "${ART_RUNTIME:?Set the extracted Android ART runtime directory}"
: "${D8_JAR:?Set the R8 or D8 JAR path}"
root=$(cd "$(dirname "$0")" && pwd)
java_bin=${JAVA_HOME:+$JAVA_HOME/bin/}
work=$(mktemp -d)
runtime=$(mktemp -d "$ART_RUNTIME/android-data/screen-regression.XXXXXXXX")
device_tmp=
cleanup() {
    if [[ -n "$device_tmp" ]]; then "${ADB_BIN:-adb}" -s "$SCREEN_ADB_SERIAL" shell rm -rf "$device_tmp"; fi
    rm -rf "$work" "$runtime"
}
trap cleanup EXIT
mkdir "$work/classes" "$runtime/test"
probe=age.of.civilizations2.jakowski.lukasz.ScreenGeometry
motion_mode=motion
sources=("$root/ScreenGeometry.java")
if [[ "${SCREEN_PATCH_LEVEL:-1}" == 2 ]]; then
    sources+=("$root/Screen2Geometry.java")
    probe=age.of.civilizations2.jakowski.lukasz.Screen2Geometry
    motion_mode=sdk
fi
"${java_bin}javac" --release 11 -encoding UTF-8 -cp "$1:$2" -d "$work/classes" "${sources[@]}"
mapfile -t classes < <(find "$work/classes" -type f -name '*.class' | sort)
"${java_bin}java" -cp "$D8_JAR" com.android.tools.r8.D8 --min-api 28 --release --output "$runtime/test" "${classes[@]}"
cp "$3" "$runtime/base.dex"
cp "$4" "$runtime/game.dex"
guest="/data/${runtime##*/}"
"$ART_RUNTIME/enter-art.sh" /system/bin/dalvikvm64 -Xverify:all -cp "$guest/test/classes.dex:$guest/base.dex" "$probe" baseline
"$ART_RUNTIME/enter-art.sh" /system/bin/dalvikvm64 -Xverify:all -cp "$guest/test/classes.dex:$guest/game.dex" "$probe"
if [[ -n "${SCREEN_ADB_SERIAL:-}" ]]; then
    adb=("${ADB_BIN:-adb}" -s "$SCREEN_ADB_SERIAL")
    sdk=$("${adb[@]}" shell getprop ro.build.version.sdk | tr -d '\r')
    if [[ "$sdk" -lt 31 ]]; then
        echo "RoundedCorner requires Android 31 or newer, found $sdk" >&2
        exit 1
    fi
    device_tmp=$("${adb[@]}" shell mktemp -d /data/local/tmp/screen-regression.XXXXXXXX | tr -d '\r')
    "${adb[@]}" push "$runtime/test/classes.dex" "$device_tmp/probe.dex"
    "${adb[@]}" push "$runtime/game.dex" "$device_tmp/game.dex"
    if [[ "${SCREEN_PATCH_LEVEL:-1}" == 2 ]]; then
        "${adb[@]}" push "$runtime/base.dex" "$device_tmp/base.dex"
        "${adb[@]}" shell "CLASSPATH=$device_tmp/probe.dex:$device_tmp/base.dex app_process /system/bin $probe baseline-sdk"
    fi
    "${adb[@]}" shell "CLASSPATH=$device_tmp/probe.dex:$device_tmp/game.dex app_process /system/bin $probe $motion_mode"
fi
