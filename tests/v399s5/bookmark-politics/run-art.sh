#!/usr/bin/env bash
set -euo pipefail
if [[ $# != 5 && $# != 6 ]]; then
    echo 'Usage: run-art.sh GAME_DEX GAME_API_JAR ART_RUNTIME KR_ZIP baseline|verify [GAME_ZIP]' >&2
    exit 2
fi
if [[ "$5" != baseline && "$5" != verify ]] || [[ "$5" == verify && $# != 6 ]]; then
    echo 'Use baseline without shared assets or verify with the game archive.' >&2
    exit 2
fi
here=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
root=$(cd -- "$here/../../.." && pwd)
runtime=$3
toolchain=${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}
jdk=${AOC2_JDK:-$toolchain/temurin-21.0.11+10}
work=$(mktemp -d "$runtime/android-data/bookmark-politics.XXXXXXXX")
trap 'rm -rf -- "$work"' EXIT
guest=/data/${work##*/}
mkdir -p "$work/java" "$work/probe"
cp -- "$1" "$work/game.dex"
sha256sum -- "$1" "$4" "${@:6}"
python3 -B "$here/fixtures.py" "$4" "$root/assets/frontline/parties.json" "$work/files" "${@:6}" > "$work/expected"
mapfile -t expected < "$work/expected"
"$jdk/bin/javac" --release 11 -encoding UTF-8 -cp "$2" -d "$work/java" \
    "$here/BookmarkPoliticsProbe.java" "$root/tests/v399s4/scenario/ArtBoundary.java"
mapfile -t classes < <(find "$work/java" -name '*.class' | sort)
"$jdk/bin/java" -cp "$toolchain/jars/r8-8.5.35.jar" com.android.tools.r8.D8 \
    --min-api 28 --release --output "$work/probe" "${classes[@]}"
"$runtime/enter-art.sh" /system/bin/dalvikvm64 -Xverify:all -cp "$guest/probe/classes.dex:$guest/game.dex" \
    age.of.civilizations2.jakowski.lukasz.BookmarkPoliticsProbe "$guest/files" "$5" "${expected[@]}"
