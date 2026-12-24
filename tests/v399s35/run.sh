#!/usr/bin/env bash
# $1 extracted PATCH tree, $2 DEX-converted jar with gdx/gson/natives, $3 scratch
set -euo pipefail
mkdir -p "$3"
d=$(mktemp -d "$3/probe.XXXXXX")
sed -e '/^class Province_Army /d' -e 's/return 5;} }/return scale;} int scale=5; }/' \
    -e "s/^class Game {/class Game extends GameHost {/" -e "s/^class CFG {/class CFG extends RenderHost {/" -e "s/^class AoCMap {/class AoCMap extends MapHost {/" \
    -e '/EarthAlignment386.published(job);/a\        if(!Boolean.getBoolean("prior"))WorldProbe.borders(game);' \
    -e '/require(ScenarioMapFiles.hubs/a\        WorldProbe.supply(game,sc,(Scenario_GameData_Province2)CFG.deserialize(CFG.eqFileRead(name+"_PD").readBytes()));' \
    tests/v399s34/LoaderProbe.java > "$d/LoaderProbe.java"
javac -encoding UTF-8 -cp "$2" -d "$d" scripts/v399s34/MapIO.java "$d/LoaderProbe.java" tests/v399s35/{WorldProbe,SpriteBatch}.java
java -Xmx2G -Xverify:all -ea -cp "$d:$2" age.of.civilizations2.jakowski.lukasz.LoaderProbe "$1"
if [[ -n "${4:-}" ]]; then
    java -Xmx2G -Xverify:all -ea -Dprior=true -cp "$d:$4:$2" age.of.civilizations2.jakowski.lukasz.LoaderProbe "$1"
fi
