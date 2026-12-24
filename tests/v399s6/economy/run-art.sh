#!/usr/bin/env bash
set -euo pipefail

: "${ANDROID_DATA_HOST:?Set ANDROID_DATA_HOST to the host directory mounted as /data}"
: "${D8_JAR:?Set D8_JAR to the Android build-tools D8 JAR}"
root=$(cd "$(dirname "$0")/../../.." && pwd)
candidate=$(realpath "${1:?usage: run-art.sh candidate.dex baseline.dex baseline.jar enter-art.sh}")
baseline=$(realpath "${2:?expected the v399s5 baseline DEX}")
translated=$(realpath "${3:?expected its translated ABI JAR}")
launcher=$(realpath "${4:?expected ART launcher}")
work=$(mktemp -d)
runtime=$(mktemp -d "$ANDROID_DATA_HOST/economy-v399s6.XXXXXXXX")
trap 'rm -rf "$work" "$runtime"' EXIT
mkdir "$work/classes" "$runtime/test" "$runtime/fixtures"
cp "$baseline" "$runtime/baseline.dex"
cp "$candidate" "$runtime/candidate.dex"
java_bin=${JAVA_HOME:+$JAVA_HOME/bin/}
"${java_bin}javac" -Xlint:-options -source 11 -target 11 -encoding UTF-8 -cp "$translated" -d "$work/classes" \
    "$root/tests/v399s3-trade/influence/TradeFixture.java" "$root/tests/v399s6/economy/"*.java
mapfile -t classes < <(find "$work/classes" -type f -name '*.class' | sort)
"${java_bin}java" -cp "$D8_JAR" com.android.tools.r8.D8 --min-api 28 --release \
    --output "$runtime/test" "${classes[@]}"
guest="/data/${runtime##*/}"
if (( $# == 6 )); then
    python3 -B "$root/tests/v399s6/economy/earth-points.py" "$5" "$runtime/earth-points.bin"
fi
for run in 'baseline write' 'candidate check'; do
    read -r game mode <<< "$run"
    "$launcher" /system/bin/dalvikvm64 -Xverify:all -cp "$guest/test/classes.dex:$guest/$game.dex" \
        age.of.civilizations2.jakowski.lukasz.OpeningEconomyCases "$mode" "$guest/fixtures/legacy.bin"
done

if (( $# == 6 )); then
    cp "$6" "$runtime/studio-kr-game.zip"
    cp "$root/release/v399s5/kaissreich.zip" "$runtime/original-kr.zip"
    "$launcher" /system/bin/dalvikvm64 -Xverify:all -cp "$guest/test/classes.dex:$guest/candidate.dex" \
        age.of.civilizations2.jakowski.lukasz.KrOpeningBundle "$guest/earth-points.bin" "$guest/studio-kr-game.zip" "$guest/original-kr.zip"
fi
