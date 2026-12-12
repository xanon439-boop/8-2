#!/usr/bin/env bash
set -euo pipefail
here=$(cd -- "$(dirname -- "$0")" && pwd)
cd "$here"
: "${JDK:=/workspace/aoc2-toolchain/temurin-21.0.11+10}" "${R8:=/workspace/aoc2-toolchain/jars/r8-8.5.35.jar}"
: "${REL:=/tmp/s9c/dip/build}" "${REPO:=/workspace/8-2-s9}" "${ART:=/tmp/aoc2-studio-port/interop-tests/android-runtime}"
: "${AJAR:=/tmp/aoc2-studio-port/toolchain/android.jar}"
target=${1:-KrParty}
case "$target" in
    KrParty) ;;
    *) echo "Usage: $0 KrParty" >&2; exit 2 ;;
esac
dir=${PARTY_TEST_DIR:-/tmp/s9c/dip}
mkdir -p "$dir"
work=$(mktemp -d "$dir/$target.XXXXXXXX")
trap 'find "$work" -depth -delete' EXIT
mkdir -p "$work/classes" "$work/data/kr"
cp "$REL/classes.dex" "$work/data/game.dex"
for f in C Zetvl PD W; do cp "$REPO/assets/map/Earth/scenarios/kaissreich/kaissreich_$f" "$work/data/kr/test_$f"; done
cp "$REPO/assets/map/Earth/scenarios/kaissreich/kaissreich" "$work/data/kr/test"
sed -e "s|^here=.*|here=$ART|" -e "s|^data=.*|data=$work/data|" "$ART/enter-art.sh" > "$work/guest.sh"
"$JDK/bin/javac" --release 8 -Xlint:-options -cp "$REL/game.jar:$AJAR" -d "$work/classes" "$target.java"
mapfile -d '' classes < <(find "$work/classes" -name '*.class' -print0)
"$JDK/bin/java" -cp "$R8" com.android.tools.r8.D8 --release --min-api 28 --thread-count 1 --output "$work/data" "${classes[@]}"
{ sha256sum "$REL/classes.dex"; bash "$work/guest.sh" /system/bin/dalvikvm64 -Xverify:all -cp /data/classes.dex:/data/game.dex age.of.civilizations2.jakowski.lukasz."$target"; } 2>&1 | tee "$dir/$target.log"
