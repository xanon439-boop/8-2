#!/usr/bin/env bash
set -euo pipefail

: "${ANDROID_DATA_HOST:?Set ANDROID_DATA_HOST to the host directory mounted as /data}"
: "${D8_JAR:?Set D8_JAR to the Android build-tools D8 JAR}"
root=$(cd "$(dirname "$0")/../../.." && pwd)
cd "$root"
candidate=$(realpath "${1:?usage: bash tests/studio-parity/native/run-art.sh game.dex game.jar enter-art.sh}")
translated=$(realpath "${2:?expected translated JAR}")
launcher=$(realpath "${3:?expected ART launcher}")
work=$(mktemp -d)
runtime=$(mktemp -d "$ANDROID_DATA_HOST/studio-global.XXXXXXXX")
trap 'rm -rf "$work" "$runtime"' EXIT
mkdir "$work/classes" "$runtime/test"
java_bin=${JAVA_HOME:+$JAVA_HOME/bin/}
AOC2_GLOBAL_INSTALL_FIXTURES="$work" python3 tests/studio-parity/test_global_install.py
cp "$candidate" "$runtime/game.dex"
cp "$work/second.apk" "$runtime/studio-updated.apk"
"${java_bin}javac" --release 8 -encoding UTF-8 -cp "$translated" -d "$work/classes" \
    tests/studio-parity/native/GlobalInstallProbe.java
mapfile -t classes < <(find "$work/classes" -type f -name '*.class' | sort)
"${java_bin}java" -cp "$D8_JAR" com.android.tools.r8.D8 --min-api 28 --release \
    --output "$runtime/test" "${classes[@]}"
guest="/data/${runtime##*/}"
"$launcher" /system/bin/dalvikvm64 -Xverify:all -cp "$guest/test/classes.dex:$guest/game.dex" \
    age.of.civilizations2.jakowski.lukasz.GlobalInstallProbe "$guest/global" "$guest/studio-updated.apk"
