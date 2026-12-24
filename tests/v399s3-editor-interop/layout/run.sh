#!/usr/bin/env bash
set -euo pipefail
if [[ ($# != 2 && $# != 6) || ($1 != baseline && $1 != candidate) ]]; then
    echo "Usage: $0 baseline|candidate GAME_DEX2JAR_JAR [OLD_PACK NEW_PACK LAYOUT_JSON SCENARIO_ZIP]" >&2
    exit 2
fi
here=$(cd "$(dirname "$0")" && pwd)
root=$(cd "$here/../../.." && pwd)
jdk=${JAVA_HOME:?Set JAVA_HOME to JDK 21}/bin
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
sed '/^public class CFG {/a\    static Toast toast;\n    static boolean SPECTATOR_MODE;' "$root/tests/v399s3-p0-01/CFG.java" >"$work/CFG.java"
sed '/^public class AoCMap {/a\    public String getMapTag(int id) { return getFile_ActiveMap_Path().split("/")[0]; }\n    public int getMapScale(int id) { return 1; }\n    public int getNumOfMaps() { return 2; }' \
    "$root/tests/v399s3-p0-01/AoCMap.java" >"$work/AoCMap.java"
"$jdk/javac" -encoding UTF-8 -cp "$2" -d "$work" \
    "$work/CFG.java" "$work/AoCMap.java" "$here/MapLineageRegression.java"
"$jdk/java" -Xverify:all -cp "$work:$2" age.of.civilizations2.jakowski.lukasz.MapLineageRegression "$1" "$work" "${@:3}"
