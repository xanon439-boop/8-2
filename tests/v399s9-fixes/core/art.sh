#!/bin/bash
# Run the two core probes plus the four round-one UI probes on the candidate game DEX.
set -eu
cd "$(dirname "$0")"
dex=$(realpath "$1")
game=$(realpath "$2")
api=$(realpath "$3")
art=$(realpath "$4")
r8=$(realpath "$5")
first=$(realpath "$6")
root=$(mktemp -d "$art/android-data/v399s9-audit.XXXXXXX")
trap 'rm -rf -- "$root"' EXIT
guest=/data/${root##*/}
sha256sum "$dex"
cp "$dex" "$root/game.dex"
for part in touch row; do
    out="$root/$part"
    mkdir -p "$out/java" "$out/d8"
    if [ "$part" = touch ]; then
        names=(ExitProbe PauseProbe ExtendedTouchProbe FocusProbe BackProbe CancelProbe KeysProbe)
        cp ExitProbe.java PauseProbe.java ExtendedTouchProbe.java FocusProbe.java "$first/"{BackProbe,CancelProbe,KeysProbe}.java "$out/"
    else
        names=(RowProbe)
        cp "$first/RowProbe.java" "$out/"
    fi
    sed -i -e 's/instanceof Class<?> type ? type.getDeclaredField/instanceof Class<?> ? ((Class<?>)bean).getDeclaredField/g' "$out"/*.java
    javac --release 11 -encoding UTF-8 -cp "$game:$api" -d "$out/java" "$out"/*.java UnionFlagsToGenerate_Manager.java
    java -cp "$r8" com.android.tools.r8.D8 --release --min-api 28 --output "$out/d8" $(find "$out/java" -name '*.class')
    for probe in "${names[@]}"; do
        echo "$probe"
        "$art/enter-art.sh" /system/bin/dalvikvm64 -Xverify:all -cp "$guest/$part/d8/classes.dex:$guest/game.dex" "age.of.civilizations2.jakowski.lukasz.$probe"
    done
done
