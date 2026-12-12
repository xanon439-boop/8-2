#!/usr/bin/env bash
set -euo pipefail
here=$(cd -- "$(dirname -- "$0")" && pwd)
repo=$(cd "$here/../../.." && pwd)
: "${JDK:=/workspace/aoc2-toolchain/temurin-21.0.11+10}" "${R8:=/workspace/aoc2-toolchain/jars/r8-8.5.35.jar}"
: "${ART:=/tmp/aoc2-studio-port/interop-tests/android-runtime}" "${AJAR:=/tmp/aoc2-studio-port/toolchain/android.jar}"
build=$(cd "${1:?传入含 game.jar 和 classes.dex 的构建目录}" && pwd)
work=$(mktemp -d "${TMPDIR:-/tmp}/army9d.XXXXXXXX")
trap 'find "$work" -depth -delete' EXIT
pkg=age.of.civilizations2.jakowski.lukasz
sha256sum "$build/classes.dex"
mkdir -p "$work/data"
cp "$build/classes.dex" "$work/data/game.dex"
cp "$repo/assets/frontline/formation_rules.json" "$work/data/rules.json"
sed -e "s|^here=.*|here=$ART|" -e "s|^data=.*|data=$work/data|" "$ART/enter-art.sh" > "$work/guest.sh"
cp "$repo/assets/frontline/growth_rules.json" "$work/data/growth.json"
# 复用 s9c 最小地图和师工厂。这里加载真实的 FieldTouch，点击由宿主派发。
sed -e '/    public static void main/,$d' -e 's/CommandProbe/RosterProbe/g' \
    -e 's/FieldTouch.notes.clear();/FieldTouch.civ = ME;/' \
    "$repo/tests/v399s9c/army/CommandProbe.java" > "$work/RosterProbe.java"
cat "$here/RosterProbe.inc" >> "$work/RosterProbe.java"
mkdir -p "$work/obj" "$work/data/host"
"$JDK/bin/javac" --release 11 -encoding UTF-8 -cp "$build/game.jar:$AJAR" -d "$work/obj" \
    "$here/RuleHost.java" "$work/RosterProbe.java"
mapfile -d '' classes < <(find "$work/obj" -name '*.class' -print0)
"$JDK/bin/java" -cp "$R8" com.android.tools.r8.D8 --release --min-api 28 --output "$work/data/host" "${classes[@]}"
for test in paused active foreign transit switch changed-army changed-authority same-army marshal landing \
            stale-roster recovery collision roundtrip mixed-launch field-recall sea-switch; do
    bash "$work/guest.sh" /system/bin/dalvikvm64 -Xverify:all -cp "/data/host/classes.dex:/data/game.dex" \
        "$pkg.RosterProbe" /data/rules.json "$test"
done
