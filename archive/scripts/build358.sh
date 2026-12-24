#!/bin/bash
# v352 起的构建：以 GPT 交付的 v351j DEX 反汇编结果为基线，只叠加新补丁和新 Java 类。
set -e -o pipefail
T=/home/claude/tools; W=/home/claude/w/v358; S=/home/claude/w/v321/src/v321/scripts
J="env JAVA_TOOL_OPTIONS= _JAVA_OPTIONS= java"
JDK=$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")
cd $W; rm -rf work jbuild jdex jsmali out.dex api.jar; : > patch.log
cp -r base work
for p in /home/claude/w/v352/patch352.py /home/claude/w/v353/patch353.py /home/claude/w/v354/patch354.py /home/claude/w/v356/patch356.py /home/claude/w/v357/patch357.py $(ls $W/patch3*.py 2>/dev/null | sort); do python3 -I $p work >> patch.log; done
python3 -I $S/gen_stubs.py work api.jar > api.log
mkdir jbuild jdex
if ls java/age/of/civilizations2/jakowski/lukasz/*.java >/dev/null 2>&1; then
env JAVA_TOOL_OPTIONS= _JAVA_OPTIONS= javac --release 8 -Xlint:-options -nowarn -encoding UTF-8 -cp api.jar -d jbuild /home/claude/w/v352/java/age/of/civilizations2/jakowski/lukasz/*.java /home/claude/w/v353/java/age/of/civilizations2/jakowski/lukasz/*.java /home/claude/w/v354/java/age/of/civilizations2/jakowski/lukasz/*.java /home/claude/w/v355/java/age/of/civilizations2/jakowski/lukasz/*.java /home/claude/w/v356/java/age/of/civilizations2/jakowski/lukasz/*.java /home/claude/w/v357/java/age/of/civilizations2/jakowski/lukasz/*.java java/age/of/civilizations2/jakowski/lukasz/*.java 2>&1 | grep -v "^Picked up" | tee javac.log || true
test ! -s javac.log
$J -cp $T/r8lib.jar com.android.tools.r8.D8 --release --min-api 19 --lib "$JDK" --classpath api.jar --output jdex $(find jbuild -name '*.class') 2>&1 | grep -v "^Picked up" | tee d8.log || true
test ! -s d8.log
$J -jar $T/baksmali.jar d jdex/classes.dex -o jsmali 2>&1 | grep -v "^Picked up" || true
cp jsmali/age/of/civilizations2/jakowski/lukasz/* work/age/of/civilizations2/jakowski/lukasz/
fi
# 类型描述符检查：v343 的 LLage 双 L 错误就是漏在这里
if grep -rn "LL[a-z]\+/" work --include=*.smali | grep -v "const-string" | head -5 | grep .; then echo "bad descriptor"; exit 1; fi
$J -jar $T/smali.jar a work -o out.dex 2>&1 | grep -v "^Picked up" > smali.log || true
cat smali.log | head -20
test ! -s smali.log; ls -l out.dex
