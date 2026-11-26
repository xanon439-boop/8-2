#!/bin/bash
# v358k：以 v358i_menu_clip_gesture_fix 的 DEX（用户提供）为基线，叠加 v358j 标题样式和 v358k 界面修正
set -e -o pipefail
T=/home/claude/tools; W=/home/claude/w/v358k; S=/home/claude/w/v321/src/v321/scripts
J="env JAVA_TOOL_OPTIONS= _JAVA_OPTIONS= java"
JDK=$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")
cd $W; rm -rf work jbuild jdex jsmali out.dex api.jar
cp -r /home/claude/j358 work
python3 -I /home/claude/w/v358j/patch358j.py work > patch.log; python3 -I $W/patch358k.py work >> patch.log
python3 -I $S/gen_stubs.py work api.jar > api.log
mkdir jbuild jdex
env JAVA_TOOL_OPTIONS= _JAVA_OPTIONS= javac --release 8 -Xlint:-options -nowarn -encoding UTF-8 -cp api.jar -d jbuild java/age/of/civilizations2/jakowski/lukasz/*.java 2>&1 | grep -v "^Picked up" | tee javac.log || true
test ! -s javac.log
$J -cp $T/r8lib.jar com.android.tools.r8.D8 --release --min-api 19 --lib "$JDK" --classpath api.jar --output jdex $(find jbuild -name '*.class') 2>&1 | grep -v "^Picked up" | tee d8.log || true
test ! -s d8.log
$J -jar $T/baksmali.jar d jdex/classes.dex -o jsmali 2>&1 | grep -v "^Picked up" || true
cp jsmali/age/of/civilizations2/jakowski/lukasz/* work/age/of/civilizations2/jakowski/lukasz/
if grep -rn "LL[a-z]\+/" work --include=*.smali | grep -v "const-string" | head -5 | grep .; then echo "bad descriptor"; exit 1; fi
$J -jar $T/smali.jar a work -o out.dex 2>&1 | grep -v "^Picked up" > smali.log || true
cat smali.log | head -20
test ! -s smali.log; ls -l out.dex
