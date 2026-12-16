#!/usr/bin/env bash
set -euo pipefail
# Reuse the previous release's fixed industry conditions and exercise the actual
# ConstructionRows site, BuildButton and the new row from the converted phone DEX.
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
sed -n '1,/^javac /{ /^javac /!p; }' tests/v399s37/run.sh > "$tmp/setup"
source "$tmp/setup"
sed -i '
/^class CFG {/a\    static int PADDING=6; static ViewsManager viewsManager=new ViewsManager();
s/Civilization getCurrentCiv() { return null; }/Civilization getCurrentCiv() { return BuildProbe.selecting ? getCiv(1) : null; }/
' "$d/battle/player_host.java"
sed -i '
/^class MenuManager{/a\    boolean visible;void setVisible_InGame_ProvinceBuild(boolean value,boolean keep){visible=value;}
s/static boolean mode(){return true;}/static boolean mode(){return CFG.viewsManager.id==8;}static Game game;static int[] hubs=new int[0];static int selected=-1;/
s/press(0);point(10);/BuildProbe.start();/g
s/press(0);OrderMenu.action.choose(1);/BuildProbe.start();OrderMenu.action.choose(1);/
' "$d/battle/RailProbe.java"
sed -e 's/DeskProbe,SpriteBatch,QueueProbe,BeforeAfter/DeskProbe,SpriteBatch,QueueProbe/' \
    -e 's|^javac .*DeskProbe.*|& tests/v399s38/BuildProbe.java|' \
    -e 's/\$pkg.DeskProbe$/\$pkg.BuildProbe/' -e '/BeforeAfter/d' \
    -e 's/into s37/into s38/g;s/in s37/in s38/g' \
    -n -e '/^javac /,$p' tests/v399s37/run.sh > "$tmp/check"
source "$tmp/check"
if [[ -n "${6:-}" && -n "${5:-}" ]]; then
    sed -i 's/s36 rail job/s37 rail job/' "$d/SaveProbe.java"
    javac -encoding UTF-8 -cp "$cp" -d "$d/job" "$d/SaveProbe.java"
    java -Xverify:all -ea -cp "$d/job:$6:$cp" "$pkg.SaveProbe" write "$d/s37.dat"
    java -Xverify:all -ea -cp "$d/job:$cp" "$pkg.SaveProbe" read "$d/s37.dat"
fi
