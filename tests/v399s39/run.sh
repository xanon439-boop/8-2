#!/usr/bin/env bash
set -euo pipefail
# Reuse the previous release's fixed industry conditions and exercise the actual
# ConstructionRows site, BuildButton and the new row from the converted phone DEX.
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
sed -n '1,/^javac /{ /^javac /!p; }' tests/v399s37/run.sh > "$tmp/setup"
source "$tmp/setup"
sed -i '
/^class Game_Action {/a\    enum TurnStates {LOAD_AI_RTO,LOADING_NEXT_TURN} TurnStates getActiveTurnState(){return null;}
/^class CFG {/a\    static boolean reverseDirectionX,reverseDirectionY; static int PADDING=6; static ViewsManager viewsManager=new ViewsManager();
s/Civilization getCurrentCiv() { return null; }/Civilization getCurrentCiv() { return BuildProbe.selecting ? getCiv(1) : null; }/
' "$d/battle/player_host.java"
sed -i '
/^class MenuManager{/a\    boolean visible;void setVisible_InGame_ProvinceBuild(boolean value,boolean keep){visible=value;}
s/static boolean mode(){return true;}/static boolean mode(){return CFG.viewsManager.id==8;}static Game game;static int[] hubs=new int[0];static int selected=-1;/
s/class MenuManager{/class MenuManager extends InputMenus {/
s/class AoCMap {/class AoCMap {Map_TouchManager touch=new Map_TouchManager();Map_TouchManager getMapTouchManager(){return touch;}Map_Scroll getMapScroll(){return new Map_Scroll();}Map_Coordinates getMapCoordinates(){return new Map_Coordinates();}/
s/class Map_Scale {/class Map_Scale {void resetScaleInfo(){}/
s/class Tilt381 {/class Tilt381 {static void down(int x,int y){}static void point(int x,int y){screenX=x;screenY=y;}static int mx(int x,int y){return x-100;}static int my(int x,int y){return y;}/
s/static boolean tap(){return true;}/static boolean tap(){return false;}/
s/assert SupplyMap399s36.tap(0,0);/assert RailTouch399s39.begin(Tilt381.screenX,Tilt381.screenY,0);assert RailTouch399s39.up(Tilt381.screenX+7,Tilt381.screenY+5,0);/
s/assert SupplyMap399s36.tap(n,300);/BuildProbe.hit(n);/
s/press(0);point(10);/BuildProbe.start();/g
s/press(0);OrderMenu.action.choose(1);/BuildProbe.start();OrderMenu.action.choose(1);/
' "$d/battle/RailProbe.java"
sed 's/class FieldTouch {/class FieldTouch {static void before(int x,int y,int p){} /;s/class MapPinch385 {/class MapPinch385 {static void mapDown(){}static boolean extraRelease(int p){return false;}/' tests/v399s37/DeskProbe.java > "$d/battle/DeskProbe.java"
cp tests/v399s39/InputHost.java "$d/battle/"
sed -e 's/DeskProbe,SpriteBatch,QueueProbe,BeforeAfter/SpriteBatch,QueueProbe/' \
    -e 's|^javac .*SpriteBatch.*|& tests/v399s39/BuildProbe.java|' \
    -e 's/\$pkg.DeskProbe$/\$pkg.BuildProbe/' -e '/BeforeAfter/d' \
    -e 's/into s37/into s39/g;s/in s37/in s39/g' \
    -n -e '/^javac /,$p' tests/v399s37/run.sh > "$tmp/check"
source "$tmp/check"
if [[ -n "${6:-}" && -n "${5:-}" ]]; then
    sed -i 's/s36 rail job/s37 rail job/' "$d/SaveProbe.java"
    javac -encoding UTF-8 -cp "$cp" -d "$d/job" "$d/SaveProbe.java"
    java -Xverify:all -ea -cp "$d/job:$6:$cp" "$pkg.SaveProbe" write "$d/s37.dat"
    java -Xverify:all -ea -cp "$d/job:$cp" "$pkg.SaveProbe" read "$d/s37.dat"
fi
