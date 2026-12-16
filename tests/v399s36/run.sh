#!/usr/bin/env bash
# $1 extracted phone patch $2 converted DEX and dependencies $3 scratch
set -euo pipefail
pkg=age.of.civilizations2.jakowski.lukasz
mkdir -p "$3"
d=$(mktemp -d "$3/work.XXXXXX")
cp=$2
mkdir -p "$d/battle"
sed -n '/^sed -e .*class Province /,/^sed -i .*RiverCombat397j/p' tests/v399s34/run.sh > "$d/host.sh"
source "$d/host.sh"
sed -i -e '/^class Save_Provinces_GameData /d' -e '/^class Rail361 /d' \
    -e '/^class CFG {/a\    static MenuManager menuManager=new MenuManager(); static int PLAYER_TURNID; static boolean brushTool; static int GAME_WIDTH=1280,GAME_HEIGHT=640,TEXT_HEIGHT=16;' \
    -e '/^class Player {/a\    int getCivID(){return 1;}' \
    -e '/^class Game {/a\    int getPlayersSize(){return 1;} int setProvinceID_HoverAProvince(int x,int y){return x;}' \
    -e '/^class Province {/a\    int getTrueOwnerOfProvince(){return saveProvinceData.iTrueOwnerOfProvince;} int getIsNotSuppliedForXTurns(){return 0;}' \
    -e 's/getCapitalProvinceID() { return -1;/getCapitalProvinceID() { return 10;/' \
    -e '/^class SupplyNetwork {/a\    int stationFor(int c,int i){return nodes[i];} Map guestStations=new HashMap();' \
    -e '/^class SupplyRules {/a\    static boolean[] supplied=new boolean[100]; static void ensure(){} static void invalidate(){}' \
    "$d/battle/player_host.java"
javac -encoding UTF-8 -cp "$cp" -d "$d/battle" "$d/battle/player_host.java" tests/v399s20/PlayerOrderProbe.java tests/v399s26/ThreeDayCampaign.java tests/v399s34/BattleProbe.java tests/v399s36/RailProbe.java
java -Xverify:all -ea -cp "$d/battle:$cp" $pkg.RailProbe
java -Xverify:all -ea -cp "$d/battle:$cp" $pkg.BattleProbe "$1/assets/game/terrain_types" | tee "$d/battle.csv"
# Repeat the real province loader, map and cold/cache BFS checks at all three radii.
sed -e 's/setting+bonus/setting==3?10:setting+bonus/g' \
    -e 's/==Math.max(1,Math.min(3,setting))+bonus/==(setting>=3?10:Math.max(1,setting)+bonus)/' \
    -e 's/game,i,7)/game,i,10)/;s/game,i,6)/game,i,9)/' \
    tests/v399s35/WorldProbe.java > "$d/WorldProbe.java"
sed -e "s|tests/v399s35/{WorldProbe,SpriteBatch}.java|$d/WorldProbe.java tests/v399s35/SpriteBatch.java|" tests/v399s35/run.sh > "$d/map.sh"
bash "$d/map.sh" "$1" "$cp" "$d/world"
if [[ -n "${4:-}" ]]; then
    javac -encoding UTF-8 -cp "$cp" -d "$d/save" tests/v399s36/SaveProbe.java
    java -Xverify:all -ea -cp "$d/save:$4:$cp" "$pkg.SaveProbe" write "$d/s35.dat"
    java -Xverify:all -ea -cp "$d/save:$cp" "$pkg.SaveProbe" read "$d/s35.dat"
fi
