#!/usr/bin/env bash
set -euo pipefail
here=$(cd -- "$(dirname -- "$0")" && pwd)
repo=$(cd "$here/../../.." && pwd)
: "${JDK:=/workspace/aoc2-toolchain/temurin-21.0.11+10}" "${R8:=/workspace/aoc2-toolchain/jars/r8-8.5.35.jar}"
: "${ART:=/tmp/aoc2-studio-port/interop-tests/android-runtime}" "${AJAR:=/tmp/aoc2-studio-port/toolchain/android.jar}"
build=$(cd "${1:?传入含 game.jar 和 classes.dex 的构建目录}" && pwd)
work=$(mktemp -d "${TMPDIR:-/tmp}/army9c.XXXXXXXX")
trap 'find "$work" -depth -delete' EXIT
pkg=age.of.civilizations2.jakowski.lukasz
sha256sum "$build/classes.dex"
mkdir -p "$work/data"
cp "$build/classes.dex" "$work/data/game.dex"
cp "$repo/assets/frontline/formation_rules.json" "$work/data/rules.json"
sed -e "s|^here=.*|here=$ART|" -e "s|^data=.*|data=$work/data|" "$ART/enter-art.sh" > "$work/guest.sh"
run_probe() {
    local part=$1
    shift
    mkdir -p "$work/classes/$part" "$work/data/$part"
    "$JDK/bin/javac" --release 11 -encoding UTF-8 -cp "$build/game.jar:$AJAR" -d "$work/classes/$part" "$@"
    mapfile -d '' classes < <(find "$work/classes/$part" -name '*.class' -print0)
    "$JDK/bin/java" -cp "$R8" com.android.tools.r8.D8 --release --min-api 28 --output "$work/data/$part" "${classes[@]}"
    bash "$work/guest.sh" /system/bin/dalvikvm64 -Xverify:all -cp "/data/$part/classes.dex:/data/game.dex" "$pkg.$part" "${testargs[@]}"
}
testargs=(/data/rules.json)
if [[ ${2:-all} == all || $2 == land ]]; then
    run_probe CommandProbe "$here"/{RuleHost,CommandProbe}.java
fi
if [[ ${2:-all} == all || $2 == navy ]]; then
    run_probe Navy "$repo/tests/v399s9b/navy/src/Host.java" "$here/Navy.java"
fi
if [[ ${2:-all} == all || $2 == saves ]]; then
    : "${SPLIT_INTERNAL:=$(cat /tmp/aoc2-audit-latest/runtime/split.path)/internal}"
    : "${BASE_JAR:=/tmp/s9b/release/game.jar}"
    cp -a --reflink=auto "$SPLIT_INTERNAL" "$work/data/internal"
    cp "$repo/assets/frontline/generals.json" "$work/data/internal/frontline/generals.json"
    mkdir -p "$work/data/local"
    "$JDK/bin/javac" --release 11 -encoding UTF-8 -cp "$BASE_JAR" -d "$work/old" "$here/LegacyState.java"
    "$JDK/bin/java" -cp "$work/old:$BASE_JAR" "$pkg.LegacyState" "$work/data/legacy-state.bin"
    for part in Naval General; do
        sed -e '/        menu.loadGame(slot);/,$d' -e "s/SplitSaveProbe/${part}Reload/g" \
            "$repo/tests/v399s9b/persistence/SplitSaveProbe.java" > "$work/${part}Reload.java"
        cat "$here/${part}Reload.inc" >> "$work/${part}Reload.java"
        testargs=(/data playerGood appointed)
        run_probe "${part}Reload" "$repo"/tests/v399s6/runtime/{Texture,RuntimeFiles}.java "$work/${part}Reload.java"
        if [[ $part == General ]]; then
            bash "$work/guest.sh" /system/bin/dalvikvm64 -Xverify:all -cp "/data/GeneralReload/classes.dex:/data/game.dex" \
                "$pkg.GeneralReload" /data playerGood resigned
        fi
    done
fi
