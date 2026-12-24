#!/usr/bin/env bash
set -euo pipefail
d=$1
cp=$2
pkg=age.of.civilizations2.jakowski.lukasz
mkdir -p "$d/loader" "$d/sim" "$d/battle"
unzip -oq "$d/release/AoC2_v399s34_PATCH.zip" -d "$d/sim"
javac -encoding UTF-8 -cp "$cp" -d "$d/config" scripts/v399s34/MapIO.java tests/v399s34/ConfigProbe.java
java -Xverify:all -ea -cp "$d/config:$cp" $pkg.ConfigProbe "$d/release/assets/map/Earth/config.json"
javac -encoding UTF-8 -cp "$cp" -d "$d/loader" scripts/v399s34/MapIO.java tests/v399s34/LoaderProbe.java
java -Xmx2g -Xverify:all -ea -cp "$d/loader:$cp" $pkg.LoaderProbe "$d/sim"
sed -e 's/class Province {/class Province { int getTerrainTypeID(){return 7;}/' -e 's/static void profileOut(int i) {}/static void profileOut(int i) { if(i==10) ThreeDayCampaign.hit(); }/' -e 's/class ArmyTransit {/class ArmyTransit { static boolean landfall(int c,int from,int to){return true;}/' tests/v399s20/player_host.java > "$d/battle/player_host.java"
sed -i "s/class RiverCombat397j {/class RiverCombat397j { static double attackMultiplier(DivisionModel.Division d,int target){return 1;}/" "$d/battle/player_host.java"
javac -encoding UTF-8 -cp "$cp" -d "$d/battle" "$d/battle/player_host.java" tests/v399s20/PlayerOrderProbe.java tests/v399s26/ThreeDayCampaign.java tests/v399s34/BattleProbe.java
java -Xverify:all -ea -cp "$d/battle:$cp" $pkg.BattleProbe "$d/sim/assets/game/terrain_types" | tee "$d/battle.csv"
