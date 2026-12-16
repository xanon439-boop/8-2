#!/usr/bin/env bash
set -euo pipefail
pkg=age.of.civilizations2.jakowski.lukasz
mkdir -p "$3"
d=$(mktemp -d "$3/work.XXXXXX")
cp=$2
# Reuse s36's host and map regression with extra industry, menu and rendering stubs.
sed -n '/^mkdir -p .*battle/,/^javac /{ /^javac /!p; }' tests/v399s36/run.sh > "$d/host36.sh"
source "$d/host36.sh"
sed -i '
/^class CFG {/a\    static int frontTextWidth(String s){return s.length()*16;} static void drawText(com.badlogic.gdx.graphics.g2d.SpriteBatch b,String s,int x,int y,com.badlogic.gdx.graphics.Color c){DeskProbe.labels.add(s);assert x>=0 && y>=0;}
/^class Civilization {/a\    float getStability(){return 1;}
/^class Province {/a\    String getName(){return "Test";}
/^class Save_Civ_GameData {/a\    List<Construction_GameData> lConstructions=new ArrayList<>();
/^class Research {/a\    static double work(int c,double d){return 1;}
/^class Advisors {/a\    static double factorySpeedBonus(int c){return 0;}
/^class ConscriptionRules {/a\    static float penalty(Civilization c){return 0;}
/^class CampaignTrade {/a\    static double labor(int c,double d){return d;} static void includeExportCapacity(int c,IndustryRules.Labor l){} static void invalidatePreview(){}
' "$d/battle/player_host.java"
sed -e 's/class OrderMenu {/class OrderMenu { boolean open; static String caption; static List options;/' \
    -e 's/action=callback;/action=callback;caption=title;options=list;/' \
    -e 's/class DivisionTouch {/class DivisionTouch {static boolean handledMapTap;/' \
    -e 's/class Tilt381 {/class Tilt381 {static boolean tap(){return true;}/' \
    -e 's/class Map_Scale {/class Map_Scale {boolean getScaleMode(){return false;}/' \
    -e 's/class SeaMap{/class SeaMap{static boolean port(int i,int c){return true;}/' \
    -e 's/getVisible_InGame(){return true;/getVisible_InGame(){return false;/' \
    -e 's/ThreeDayCampaign.setup();rails();/ThreeDayCampaign.setup();DeskProbe.setup();rails();/' \
    tests/v399s36/RailProbe.java >"$d/battle/RailProbe.java"
javac -encoding UTF-8 -cp "$cp" -d "$d/battle" "$d/battle/"*.java tests/v399s20/PlayerOrderProbe.java tests/v399s26/ThreeDayCampaign.java tests/v399s34/BattleProbe.java tests/v399s37/{DeskProbe,SpriteBatch,QueueProbe,BeforeAfter}.java
mv "$d/battle/${pkg//.//}/NavalRules.class" "$d/"
javac -encoding UTF-8 -cp "$d/battle:$cp" -d "$d/battle" tests/v399s37/DockProbe.java
mv "$d/NavalRules.class" "$d/battle/${pkg//.//}/"
java -Xverify:all -ea -cp "$d/battle:$cp" $pkg.DeskProbe
java -Xverify:all -ea -cp "$d/battle:$cp" $pkg.QueueProbe
java -Xverify:all -ea -cp "$d/battle:$cp" $pkg.DockProbe
sed -n '/^java .*RailProbe/,$p' tests/v399s36/run.sh > "$d/verify36.sh"
sed 's/into s36/into s37/' tests/v399s36/SaveProbe.java > "$d/SaveProbe.java"
sed -i 's|tests/v399s36/SaveProbe.java|"$d/SaveProbe.java"|' "$d/verify36.sh"
source "$d/verify36.sh"
if [[ -n "${5:-}" ]]; then
    java -Xverify:all -ea -cp "$d/battle:$5:$cp" "$pkg.BeforeAfter" s36
    java -Xverify:all -ea -cp "$d/battle:$cp" "$pkg.BeforeAfter" s37
    sed -e '/c.repairShare=.37;/a\                c.railJob36=new int[]{4,3,42,40,10,11,12};' \
        -e '/cell.hubRange=3;/a\                cell.hubReady36=46;cell.railReady36=45;' \
        -e 's/c.railJob36==null .*;/Arrays.equals(c.railJob36,new int[]{4,3,42,40,10,11,12}) \&\& p.hubReady36==46 \&\& p.railReady36==45;/' \
        -e 's/s35 saved industry and province read into s36/s36 rail job and repair deadlines loaded in s37/' \
        tests/v399s36/SaveProbe.java > "$d/SaveProbe.java"
    javac -encoding UTF-8 -cp "$cp" -d "$d/job" "$d/SaveProbe.java"
    java -Xverify:all -ea -cp "$d/job:$5:$cp" "$pkg.SaveProbe" write "$d/s36.dat"
    java -Xverify:all -ea -cp "$d/job:$cp" "$pkg.SaveProbe" read "$d/s36.dat"
fi
