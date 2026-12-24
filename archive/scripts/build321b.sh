#!/bin/bash
set -e -o pipefail
T=/home/claude/tools; W=/home/claude/w/v321b; S=/home/claude/w/v321/src/v321/scripts
J="env JAVA_TOOL_OPTIONS= _JAVA_OPTIONS= java"
JDK=$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")
cd $W; rm -rf smali jbuild jdex jsmali out.dex api.jar
$J -jar $T/baksmali.jar d /home/claude/w/v321a/in/classes.dex -o smali 2>&1 | grep -v "^Picked up" || true
python3 -I $W/focus_default.py smali
python3 -I $S/gen_stubs.py smali api.jar > api.log
mkdir jbuild jdex
env JAVA_TOOL_OPTIONS= _JAVA_OPTIONS= javac --release 8 -Xlint:-options -nowarn -encoding UTF-8 -cp api.jar -d jbuild java/age/of/civilizations2/jakowski/lukasz/Navy320.java 2>&1 | grep -v "^Picked up" | tee javac.log || true
test ! -s javac.log
$J -cp $T/r8lib.jar com.android.tools.r8.D8 --release --min-api 19 --lib "$JDK" --classpath api.jar --output jdex $(find jbuild -name '*.class') 2>&1 | grep -v "^Picked up" | tee d8.log || true
test ! -s d8.log
$J -jar $T/baksmali.jar d jdex/classes.dex -o jsmali 2>&1 | grep -v "^Picked up" || true
ls jsmali/age/of/civilizations2/jakowski/lukasz/
cp jsmali/age/of/civilizations2/jakowski/lukasz/* smali/age/of/civilizations2/jakowski/lukasz/
$J -jar $T/smali.jar a smali -o out.dex 2>&1 | grep -v "^Picked up" > smali.log || true
test ! -s smali.log; ls -l out.dex
