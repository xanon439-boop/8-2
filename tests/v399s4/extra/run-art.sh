#!/usr/bin/env bash
set -euo pipefail

: "${ANDROID_DATA_HOST:?Set the host directory mounted as /data}"
: "${D8_JAR:?Set the R8 or D8 JAR path}"
root=$(cd "$(dirname "$0")/../../.." && pwd)
candidate=$(realpath "${1:?usage: run-art.sh game.dex game.jar enter-art.sh}")
translated=$(realpath "${2:?expected baseline game compilation JAR}")
launcher=$(realpath "${3:?expected ART launcher}")
work=$(mktemp -d)
runtime=$(mktemp -d "$ANDROID_DATA_HOST/extra-regression.XXXXXXXX")
trap 'rm -rf "$work" "$runtime"' EXIT
mkdir "$work/classes" "$runtime/test" "$runtime/fixtures"
cp "$candidate" "$runtime/game.dex"
cp "$root"/assets/map/Earth/scenarios/kaissreich/kaissreich_{RESEARCH,COMPAT}.json "$runtime/fixtures/"
java_bin=${JAVA_HOME:+$JAVA_HOME/bin/}
"${java_bin}javac" --release 11 -encoding UTF-8 -cp "$translated" -d "$work/classes" \
    "$root/tests/studio-parity/native/GlobalInstallProbe.java" "$root/tests/v399s4/runtime/HeadlessBoundary.java" \
    "$root/tests/v399s4/runtime/RuntimeRegression.java" "$root/tests/v399s4/extra/ExtraRegression.java"
mapfile -t classes < <(find "$work/classes" -type f -name '*.class' | sort)
"${java_bin}java" -cp "$D8_JAR" com.android.tools.r8.D8 --min-api 28 --release --output "$runtime/test" "${classes[@]}"
guest="/data/${runtime##*/}"
"$launcher" /system/bin/dalvikvm64 -Xverify:all -cp "$guest/test/classes.dex:$guest/game.dex" \
    age.of.civilizations2.jakowski.lukasz.ExtraRegression "$guest/world" "$guest/fixtures"
