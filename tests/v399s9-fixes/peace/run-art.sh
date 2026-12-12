#!/bin/bash
# 在 Android ART 加载待测 DEX，先加载测试世界，并可选加载单项补丁。
set -eu
cd "$(dirname "$0")"
dex=$(realpath "$1")
game=$(realpath "$2")
api=$(realpath "$3")
art=$(realpath "$4")
r8=$(realpath "$5")
out=$(mktemp -d "$art/android-data/v399s9-peace.XXXXXXX")
trap 'rm -rf -- "$out"' EXIT
guest=/data/${out##*/}
cp "$dex" "$out/game.dex"
mkdir "$out/java" "$out/d8"
javac --release 11 -encoding UTF-8 -cp "$game:$api" -d "$out/java" PeaceProbe.java
java -cp "$r8" com.android.tools.r8.D8 --release --min-api 28 --output "$out/d8" "$out"/java/age/of/civilizations2/jakowski/lukasz/*.class
cp_art="$guest/d8/classes.dex"
if [ "$#" -eq 6 ]; then
    cp "$6" "$out/fix.dex"
    cp_art="$cp_art:$guest/fix.dex"
fi
"$art/enter-art.sh" /system/bin/dalvikvm64 -Xverify:all -cp "$cp_art:$guest/game.dex" age.of.civilizations2.jakowski.lukasz.PeaceProbe
