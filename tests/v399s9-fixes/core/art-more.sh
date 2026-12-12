#!/bin/bash
# Run module probes against classes.dex with isolated fixture classes.
set -eu
cd "$(dirname "$0")"
dex=$(realpath "$1")
game=$(realpath "$2")
api=$(realpath "$3")
art=$(realpath "$4")
r8=$(realpath "$5")
root=$(mktemp -d "$art/android-data/v399s9-more.XXXXXXX")
trap 'rm -rf -- "$root"' EXIT
guest=/data/${root##*/}
sha256sum "$dex"
cp "$dex" "$root/game.dex"
for part in "${@:6}"; do
    out="$root/$part"
    mkdir -p "$out/java" "$out/d8"
    case $part in
        scenario) names=(EditorProbe); files=(../scenario/EditorProbe.java) ;;
        reload) names=(EditorReloadProbe); files=(../scenario/EditorReloadProbe.java) ;;
        dip) names=(PeaceProbe); files=(../peace/PeaceProbe.java) ;;
        layout) names=(ScrollProbe SpiritProbe); files=(../layout/*.java) ;;
        trade) names=(DeskProbe); files=(../trade/*.java ../trade/com/badlogic/gdx/graphics/g2d/SpriteBatch.java) ;;
        market) names=(MarketProbe); files=(../trade/market/*.java) ;;
        *) exit 2 ;;
    esac
    if [ "$part" = trade ]; then
        sed "s/\.toList();/.collect(java.util.stream.Collectors.toList());/" ../trade/UIHost.java > "$out/UIHost.java"
        sed "s/getPackageName()/getPackage().getName()/g" ../trade/DeskProbe.java > "$out/DeskProbe.java"
        files=("$out/DeskProbe.java" "$out/UIHost.java" ../trade/com/badlogic/gdx/graphics/g2d/SpriteBatch.java)
    fi
    javac --release 11 -encoding UTF-8 -cp "$game:$api" -d "$out/java" "${files[@]}"
    java -cp "$r8" com.android.tools.r8.D8 --release --min-api 28 --output "$out/d8" $(find "$out/java" -name '*.class')
    for probe in "${names[@]}"; do
        echo "$probe"
        "$art/enter-art.sh" /system/bin/dalvikvm64 -Xverify:all -cp "$guest/$part/d8/classes.dex:$guest/game.dex" "age.of.civilizations2.jakowski.lukasz.$probe" "$guest"
    done
done
