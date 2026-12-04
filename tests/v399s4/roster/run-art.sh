#!/usr/bin/env bash
set -euo pipefail

: "${ANDROID_DATA_HOST:?Set ANDROID_DATA_HOST to the host directory mounted as /data}"
: "${D8_JAR:?Set D8_JAR to the Android build-tools D8 JAR}"
root=$(cd "$(dirname "$0")/../../.." && pwd)
candidate=$(realpath "${1:?usage: run-art.sh game.dex baseline.dex baseline.jar enter-art.sh}")
baseline=$(realpath "${2:?expected original DEX for a genuine old save stream}")
translated=$(realpath "${3:?expected translated baseline JAR}")
launcher=$(realpath "${4:?expected ART launcher}")
work=$(mktemp -d)
runtime=$(mktemp -d "$ANDROID_DATA_HOST/roster.XXXXXXXX")
trap 'rm -rf "$work" "$runtime"' EXIT
mkdir -p "$work/classes" "$runtime/test" "$runtime/files/local/map/Earth/scenarios/kaissreich" \
    "$runtime/files/internal/map/Earth/scenarios/kaissreich" "$runtime/files/internal/frontline"
cp "$candidate" "$runtime/game.dex"
cp "$baseline" "$runtime/original.dex"
author="$root/assets/map/Earth/scenarios/kaissreich"
cp "$author/kaissreich_NAVY.json" "$author/kaissreich_ECONOMY.json" "$runtime/files/internal/map/Earth/scenarios/kaissreich/"
cp "$author/kaissreich" "$runtime/author-main"
cp "$root/assets/frontline/opening_navy.json" "$root/assets/frontline/growth_rules.json" "$runtime/files/internal/frontline/"
printf '%s\n' '{"countries":{}}' > "$runtime/files/local/map/Earth/scenarios/kaissreich/kaissreich_NAVY.json"
printf '%s\n' '{"aiTemplates":[],"equipmentTargets":[],"industry":{}}' > "$runtime/files/local/map/Earth/scenarios/kaissreich/kaissreich_ECONOMY.json"
java_bin=${JAVA_HOME:+$JAVA_HOME/bin/}
"${java_bin}javac" -Xlint:-options -source 11 -target 11 -encoding UTF-8 -cp "$translated" -d "$work/classes" \
    "$root/tests/v399s3-trade/influence/TradeFixture.java" "$root/tests/v399s4/roster/"*.java
mapfile -t classes < <(find "$work/classes" -type f -name '*.class' | sort)
"${java_bin}java" -cp "$D8_JAR" com.android.tools.r8.D8 --min-api 28 --release \
    --output "$runtime/test" "${classes[@]}"
guest="/data/${runtime##*/}"
probe=age.of.civilizations2.jakowski.lukasz.RosterRegression
"$launcher" /system/bin/dalvikvm64 -Xverify:all -cp "$guest/test/classes.dex:$guest/original.dex" \
    "$probe" make-legacy "$guest/legacy.bin"
"$launcher" /system/bin/dalvikvm64 -Xverify:all -cp "$guest/test/classes.dex:$guest/game.dex" \
    "$probe" candidate "$guest/files" "$guest/legacy.bin" "$guest/author-main"
