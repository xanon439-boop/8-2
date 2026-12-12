#!/bin/bash
set -euo pipefail
repo=${REPO:-/workspace/8-2-s9}
root=${REL:?请设置候选 DEX 和 JAR 的目录}
tool=${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}
art=${ART:-/tmp/aoc2-studio-port/interop-tests/android-runtime}
export PATH="$tool/temurin-21.0.11+10/bin:$PATH"
cd "$(dirname "$0")"
area=$(mktemp -d "$art/android-data/research-third.XXXXXXXX")
trap 'rm -rf -- "$area"' EXIT
guest=/data/${area##*/}
mkdir -p "$area"/{test,obj,internal}
cp "$root/classes.dex" "$area/game.dex"
cp -r "$repo/assets/map" "$repo/assets/frontline" "$area/internal/"
sc="$area/internal/map/Earth/scenarios"
mkdir -p "$sc/other" "$sc/empty" "$sc/broken"
echo '{"projects":[{"id":"fresh","name":"New","category":"Author","categoryId":"new_era","year":1936,"turns":10,"col":0,"row":1,"bonus":2,"effect":"science","prereq":[]}]}' >"$sc/other/other_RESEARCH.json"
echo '{"projects":[]}' >"$sc/empty/empty_RESEARCH.json"
sed '0,/"turns": 23/s//"turns": 0/' "$sc/kaissreich/kaissreich_RESEARCH.json" > "$sc/broken/broken_RESEARCH.json"
sha256sum "$root/classes.dex"
javac --release 11 -encoding UTF-8 -cp "$root/game.jar" -d "$area/obj" "$repo/tests/studio-parity/native/GlobalInstallProbe.java" "$repo/tests/v399s4/runtime/"{HeadlessBoundary,RuntimeRegression}.java ResearchSwitch.java
java -cp "$tool/jars/r8-8.5.35.jar" com.android.tools.r8.D8 --min-api 28 --release --output "$area/test" $(find "$area/obj" -name '*.class')
for first in 0 1 2 3; do
 "$art/enter-art.sh" /system/bin/dalvikvm64 -Xverify:all -cp "$guest/test/classes.dex:$guest/game.dex" age.of.civilizations2.jakowski.lukasz.ResearchSwitch "$guest/internal" "$first"
done
