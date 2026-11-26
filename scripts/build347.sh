#!/bin/bash
set -e -o pipefail
T=/home/claude/tools; W=/home/claude/w/v340; S=/home/claude/w/v321/src/v321/scripts
J="env JAVA_TOOL_OPTIONS= _JAVA_OPTIONS= java"
JDK=$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")
cd $W; rm -rf work jbuild jdex jsmali out.dex api.jar
cp -r /home/claude/w/gpt327/s work
python3 -I /home/claude/w/v328/patch328.py work > patch.log && python3 -I /home/claude/w/v329/patch329.py work >> patch.log && python3 -I /home/claude/w/v330/patch330.py work >> patch.log && python3 -I /home/claude/w/v331/patch331.py work >> patch.log && python3 -I /home/claude/w/v332/patch332.py work >> patch.log && python3 -I /home/claude/w/v333/patch333.py work >> patch.log && python3 -I /home/claude/w/v336/patch336.py work >> patch.log && python3 -I /home/claude/w/v337/patch337.py work >> patch.log && python3 -I /home/claude/w/v338/patch338.py work >> patch.log && python3 -I /home/claude/w/v339/patch339.py work >> patch.log && python3 -I $W/patch340.py work >> patch.log && python3 -I $W/patch341.py work >> patch.log && python3 -I $W/patch342.py work >> patch.log && python3 -I $W/patch343.py work >> patch.log && python3 -I $W/patch344.py work >> patch.log && python3 -I $W/patch345.py work >> patch.log && python3 -I $W/patch346.py work >> patch.log && python3 -I $W/patch347.py work >> patch.log
python3 -I $S/gen_stubs.py work api.jar > api.log
mkdir jbuild jdex
env JAVA_TOOL_OPTIONS= _JAVA_OPTIONS= javac --release 8 -Xlint:-options -nowarn -encoding UTF-8 -cp api.jar -d jbuild /home/claude/w/v328/java/age/of/civilizations2/jakowski/lukasz/*.java /home/claude/w/v329/java/age/of/civilizations2/jakowski/lukasz/*.java /home/claude/w/v330/java/age/of/civilizations2/jakowski/lukasz/*.java /home/claude/w/v331/java/age/of/civilizations2/jakowski/lukasz/*.java /home/claude/w/v332/java/age/of/civilizations2/jakowski/lukasz/*.java /home/claude/w/v333/java/age/of/civilizations2/jakowski/lukasz/*.java /home/claude/w/v336/java/age/of/civilizations2/jakowski/lukasz/*.java /home/claude/w/v337/java/age/of/civilizations2/jakowski/lukasz/*.java /home/claude/w/v338/java/age/of/civilizations2/jakowski/lukasz/*.java /home/claude/w/v339/java/age/of/civilizations2/jakowski/lukasz/*.java java/age/of/civilizations2/jakowski/lukasz/*.java 2>&1 | grep -v "^Picked up" | tee javac.log || true
test ! -s javac.log
$J -cp $T/r8lib.jar com.android.tools.r8.D8 --release --min-api 19 --lib "$JDK" --classpath api.jar --output jdex $(find jbuild -name '*.class') 2>&1 | grep -v "^Picked up" | tee d8.log || true
test ! -s d8.log
$J -jar $T/baksmali.jar d jdex/classes.dex -o jsmali 2>&1 | grep -v "^Picked up" || true
cp jsmali/age/of/civilizations2/jakowski/lukasz/* work/age/of/civilizations2/jakowski/lukasz/
$J -jar $T/smali.jar a work -o out.dex 2>&1 | grep -v "^Picked up" > smali.log || true
cat smali.log | head -20
test ! -s smali.log; ls -l out.dex
