#!/bin/bash
set -euo pipefail
repo=${REPO:-/workspace/8-2-s9}
root=${REL:?请设置候选 DEX 和 JAR 的目录}
tool=${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}
art=${ART:-/tmp/aoc2-studio-port/interop-tests/android-runtime}
export PATH="$tool/temurin-21.0.11+10/bin:$PATH"
cd "$(dirname "$0")"
area=$(mktemp -d "$art/android-data/research-play.XXXXXXXX")
trap 'rm -rf -- "$area"' EXIT
guest=/data/${area##*/}
mkdir -p "$area"/{test,obj,internal}
cp "$root/classes.dex" "$area/game.dex"
cp -r "$repo/assets/map" "$repo/assets/frontline" "$area/internal/"
sc="$area/internal/map/Earth/scenarios"
mkdir -p "$sc/empty"
echo '{"projects":[]}' > "$sc/empty/empty_RESEARCH.json"
echo '{"focuses":true}' > "$sc/empty/empty_CONTENT.json"
echo '{"trees":{}}' > "$sc/empty/empty_FOCUSES.json"
target="$repo/tests/v399s4/scenario"
sed '/        opening();/,$d' "$target/ScenarioProbe.java" > "$area/ScenarioProbe.java"
cat >> "$area/ScenarioProbe.java" <<'JAVA'
        if(args[1].equals("empty")){
            game.setScenarioID(2);
            Research.load();
            System.out.println("first empty projects="+Research.catalog.size()+" menu keys="+TechnologyRetirement.eventSpecs().size());
            game.setScenarioID(0);
        }
        date(1936,1,1);
        Research.load();
        System.out.println("KR projects="+Research.catalog.size()+" menu keys="+TechnologyRetirement.eventSpecs().size());
        for(String[] item : List.of(
            new String[]{"ger","GER_army_reform_stuff","GER_保"},
            new String[]{"usa","USA_war_department","USA_自"},
            new String[]{"rus1","RUS_relief_work","RUS1_国"},
            new String[]{"jap","JAP_revise_imperial_defence_policy","JAP_保"})){
             int id=index(item[2]);
             FocusTrees.Node node=focus(item[0],item[1]);
             System.out.println("tag="+item[2]+" nation="+id+" node="+node.id+" bonus="+node.statEffects+" canStart="+FocusTrees.canStart(id,node)+" start="+FocusTrees.start(id,node.id)+" active="+FocusTrees.state(id).activeId);
             if (!node.id.equals(FocusTrees.state(id).activeId)) throw new AssertionError(node.id);
        }
    }
}
JAVA
sha256sum "$root/classes.dex"
javac --release 11 -encoding UTF-8 -cp "$root/game.jar" -d "$area/obj" "$target/ArtBoundary.java" "$area/ScenarioProbe.java"
java -cp "$tool/jars/r8-8.5.35.jar" com.android.tools.r8.D8 --min-api 28 --release --output "$area/test" $(find "$area/obj" -name '*.class')
for first in kr empty; do
 "$art/enter-art.sh" /system/bin/dalvikvm64 -Xverify:all -cp "$guest/test/classes.dex:$guest/game.dex" age.of.civilizations2.jakowski.lukasz.ScenarioProbe "$guest/internal" "$first"
done
