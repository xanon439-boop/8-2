#!/usr/bin/env bash
set -euo pipefail
here=$(cd -- "$(dirname -- "$0")" && pwd)
cd "$here"
: "${JDK:=/workspace/aoc2-toolchain/temurin-21.0.11+10}" "${R8:=/workspace/aoc2-toolchain/jars/r8-8.5.35.jar}"
: "${REL:=/tmp/s9c/release}" "${REPO:=/workspace/8-2-s9}" "${ART:=/tmp/aoc2-studio-port/interop-tests/android-runtime}"
: "${AJAR:=/tmp/aoc2-studio-port/toolchain/android.jar}"
export STUDIO_APK=${STUDIO_APK:-"$REPO/release/studio-1.23/KR-Studio-1.23.apk"}
export REPO
sha256sum "$STUDIO_APK" "$REL/classes.dex"
target=InteropProbe
work=$(mktemp -d "${TMPDIR:-/tmp}/$target.XXXXXXXX")
trap 'find "$work" -depth -delete' EXIT
mkdir -p "$work/data/kr"
cp "$REL/classes.dex" "$work/data/game.dex"
for f in C Zetvl A PD; do cp "$REPO/assets/map/Earth/scenarios/kaissreich/kaissreich_$f" "$work/data/kr/$f"; done
cp "$REPO/assets/map/Earth/scenarios/kaissreich/kaissreich" "$work/data/kr/test"; cp "$work/data/kr/PD" "$work/data/kr/test_PD"; cp "$REPO/assets/map/Earth/scenarios/kaissreich/kaissreich_W" "$work/data/kr/test_W"
cp "$work/data/kr/C" "$work/data/kr/test_C"
node run.cjs "$work/data/kr"
sed -e "s|^here=.*|here=$ART|" -e "s|^data=.*|data=$work/data|" "$ART/enter-art.sh" > "$work/guest.sh"
for target in InteropProbe SlotProbe; do
mkdir -p "$work/$target"
"$JDK/bin/javac" --release 8 -Xlint:-options -cp "$REL/game.jar:$AJAR" -d "$work/$target" "$target.java"
mapfile -d '' classes < <(find "$work/$target" -name '*.class' -print0)
"$JDK/bin/java" -cp "$R8" com.android.tools.r8.D8 --release --min-api 28 --output "$work/data" "${classes[@]}"
bash "$work/guest.sh" /system/bin/dalvikvm64 -Xverify:all -cp /data/classes.dex:/data/game.dex age.of.civilizations2.jakowski.lukasz."$target" "${FULL:-0}"
done
