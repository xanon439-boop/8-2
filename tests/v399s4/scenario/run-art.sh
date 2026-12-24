#!/usr/bin/env bash
set -euo pipefail

: "${ANDROID_DATA_HOST:?Set the host directory mounted as /data}"
: "${D8_JAR:?Set the R8 or D8 JAR path}"
root=$(cd "$(dirname "$0")/../../.." && pwd)
candidate=$(realpath "${1:?usage: run-art.sh game.dex game.jar enter-art.sh}")
translated=$(realpath "${2:?expected game compilation JAR}")
launcher=$(realpath "${3:?expected ART launcher}")
work=$(mktemp -d)
runtime=$(mktemp -d "$ANDROID_DATA_HOST/scenario-regression.XXXXXXXX")
trap 'rm -rf "$work" "$runtime"' EXIT
mkdir "$work/classes" "$runtime/test" "$runtime/internal"
cp "$candidate" "$runtime/game.dex"
cp -a "$root/assets/map" "$root/assets/frontline" "$runtime/internal/"
unzip -p "$root/release/v399s5/kaissreich.zip" kaissreich/events/kaissreich_E > "$runtime/internal/legacy_kr_events"
scenario_dir="$runtime/internal/map/Earth/scenarios"
mkdir -p "$scenario_dir/renamed/events" "$scenario_dir/empty"
cp "$scenario_dir/kaissreich/events/kaissreich_E" "$scenario_dir/renamed/events/renamed_E"
for part in CONTENT FOCUSES RULES; do
    cp "$scenario_dir/kaissreich/kaissreich_$part.json" "$scenario_dir/renamed/renamed_$part.json"
done
printf '%s\n' '{"focuses":true}' > "$scenario_dir/empty/empty_CONTENT.json"
printf '%s\n' '{"trees":{}}' > "$scenario_dir/empty/empty_FOCUSES.json"
java_bin=${JAVA_HOME:+$JAVA_HOME/bin/}
"${java_bin}javac" --release 11 -encoding UTF-8 -cp "$translated" -d "$work/classes" \
    "$root/tests/v399s4/scenario/ScenarioProbe.java" "$root/tests/v399s4/scenario/ArtBoundary.java"
mapfile -t classes < <(find "$work/classes" -type f -name '*.class' | sort)
"${java_bin}java" -cp "$D8_JAR" com.android.tools.r8.D8 --min-api 28 --release --output "$runtime/test" "${classes[@]}"
guest="/data/${runtime##*/}"
"$launcher" /system/bin/dalvikvm64 -Xverify:all -cp "$guest/test/classes.dex:$guest/game.dex" \
    age.of.civilizations2.jakowski.lukasz.ScenarioProbe "$guest/internal"
