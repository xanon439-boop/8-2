#!/bin/bash
# v318 构建：以 v317 classes.dex 为基线（不再需要 v290/v291）。
# 用法：build318.sh <v317 classes.dex> <源码根目录(v292)> <工作目录>
# 需要：/home/claude/tools/{smali,baksmali,r8lib}.jar，JDK（含 javac）。
set -e -o pipefail
BASE_DEX=$1; SRC=$2; W=$3
T=/home/claude/tools
J="env JAVA_TOOL_OPTIONS= _JAVA_OPTIONS= java"
JDK=$(dirname $(dirname $(readlink -f $(which javac))))
mkdir -p "$W"; cd "$W"
rm -rf smali jbuild jdex jsmali out.dex smali.log api.jar
$J -jar $T/baksmali.jar d "$BASE_DEX" -o smali
python3 -I "$SRC/scripts/patch318.py" smali
python3 -I "$SRC/scripts/gen_stubs.py" smali api.jar
mkdir jbuild jdex
# 只编译本版新增/改动的辅助类，其余辅助类沿用 v317 DEX 里的版本
env JAVA_TOOL_OPTIONS= _JAVA_OPTIONS= javac --release 8 -Xlint:-options -nowarn -encoding UTF-8 -cp api.jar -d jbuild \
    $(for c in $CLASSES; do echo "$SRC/java/age/of/civilizations2/jakowski/lukasz/$c.java"; done) > javac.log 2>&1 \
    || { cat javac.log; echo "javac 失败"; exit 1; }
$J -cp $T/r8lib.jar com.android.tools.r8.D8 --release --min-api 19 --lib "$JDK" --classpath api.jar --output jdex $(find jbuild -name "*.class") 2>&1 | grep -v "^Picked up" || true
test -f jdex/classes.dex
$J -jar $T/baksmali.jar d jdex/classes.dex -o jsmali
cp -r jsmali/* smali/
$J -jar $T/smali.jar a smali -o out.dex 2>&1 | grep -v "^Picked up" > smali.log || true
echo "smali 日志行数：$(wc -l < smali.log)"
test ! -s smali.log
test -f out.dex
ls -l out.dex
