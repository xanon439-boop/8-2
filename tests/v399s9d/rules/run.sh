#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
repo=$(realpath ../../..)
root=${REL:?候选 DEX 和 JAR 所在目录}
tool=${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}
art=${ART:-/tmp/aoc2-studio-port/interop-tests/android-runtime}
target=$repo/tests/v399s4/scenario
area=$(mktemp -d "$art/android-data/rule9d.XXXXXXXX")
trap 'rm -rf -- "$area"' EXIT
guest=/data/${area##*/}
mkdir -p "$area"/{test,obj,internal}
cp "$root/classes.dex" "$area/game.dex"
cp -r "$repo/assets/map" "$repo/assets/frontline" "$area/internal/"
sed '/        opening();/,$d' "$target/ScenarioProbe.java" > "$area/ScenarioProbe.java"
cat extra.java.inc >> "$area/ScenarioProbe.java"
javac --release 11 -d "$area/legacy" Legacy.java
java -cp "$area/legacy" age.of.civilizations2.jakowski.lukasz.Legacy "$area/internal/legacy.dat"
javac --release 11 -encoding UTF-8 -cp "$root/game.jar" -d "$area/obj" "$target/ArtBoundary.java" "$area/ScenarioProbe.java"
java -cp "$tool/jars/r8-8.5.35.jar" com.android.tools.r8.D8 --min-api 28 --release --output "$area/test" $(find "$area/obj" -name '*.class')
if [ -n "${EARTH_PATCH:-}" ]; then
    unzip -p "$EARTH_PATCH" assets/map/Earth/data/Earth_6596.dat > "$area/internal/world.dat"
fi
sha256sum "$area/game.dex"
"$art/enter-art.sh" /system/bin/dalvikvm64 -Xverify:all -cp "$guest/test/classes.dex:$guest/game.dex" age.of.civilizations2.jakowski.lukasz.ScenarioProbe "$guest/internal"
javac --release 11 -encoding UTF-8 -cp "$root/game.jar" -d "$area/keys" "$repo/scripts/kr_file_authority/event_tools/CFG.java" Specs.java
java -cp "$area/keys:$root/game.jar" age.of.civilizations2.jakowski.lukasz.Specs > "$area/keys.tsv"
diff -u "$repo/scripts/event_stats.tsv" "$area/keys.tsv"
