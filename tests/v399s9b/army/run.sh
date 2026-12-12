#!/usr/bin/env bash
set -euo pipefail
here=$(cd -- "$(dirname -- "$0")" && pwd)
repo=$(cd "$here/../../.." && pwd)
: "${JDK:=/workspace/aoc2-toolchain/temurin-21.0.11+10}" "${R8:=/workspace/aoc2-toolchain/jars/r8-8.5.35.jar}"
: "${ART:=/tmp/aoc2-studio-port/interop-tests/android-runtime}" "${AJAR:=/tmp/aoc2-studio-port/toolchain/android.jar}"
build=$(cd "${1:?传入含 game.jar 和 classes.dex 的构建目录}" && pwd)
work=$(mktemp -d "${TMPDIR:-/tmp}/army.XXXXXXXX")
trap 'find "$work" -depth -delete' EXIT
mkdir -p "$work"/{jvm,classes,data}
pkg=age.of.civilizations2.jakowski.lukasz
sha256sum "$build/classes.dex"
if [[ ${2:-both} != editor ]]; then
    "$JDK/bin/javac" -encoding UTF-8 -cp "$build/game.jar" -d "$work/jvm" "$here"/{RuleHost,ArmyProbe}.java
    "$JDK/bin/java" -Xverify:all -cp "$work/jvm:$build/game.jar" "$pkg.ArmyProbe" "$repo/assets"
fi
if [[ ${2:-both} != army ]]; then
    cp "$build/classes.dex" "$work/data/game.dex"
    sed -e "s|^here=.*|here=$ART|" -e "s|^data=.*|data=$work/data|" "$ART/enter-art.sh" > "$work/guest.sh"
    "$JDK/bin/javac" --release 8 -Xlint:-options -encoding UTF-8 -cp "$build/game.jar:$AJAR" -d "$work/classes" "$here/AssignProbe.java"
    mapfile -d '' classes < <(find "$work/classes" -name '*.class' -print0)
    "$JDK/bin/java" -cp "$R8" com.android.tools.r8.D8 --release --min-api 28 --output "$work/data" "${classes[@]}"
    bash "$work/guest.sh" /system/bin/dalvikvm64 -Xverify:all -cp /data/classes.dex:/data/game.dex "$pkg.AssignProbe"
fi
