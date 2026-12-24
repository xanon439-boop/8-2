#!/usr/bin/env bash
set -euo pipefail

if [[ $# -ne 3 ]]; then
    printf 'Usage: %s /path/game.jar /path/full-scenario.zip /path/to/release/v399s6i-kr-rules\n' "$0" >&2
    exit 2
fi
game=$(realpath -- "$1")
scenario=$(realpath -- "$2")
fix=$(realpath -- "$3")
source_dir=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
root=$(cd -- "$source_dir/../../.." && pwd)
jdk=${JAVA_HOME:?Set JAVA_HOME to JDK 21}
export AOC2_FIXTURE_ASSETS=${AOC2_FIXTURE_ASSETS:-$root/assets}
work=$(mktemp -d "${TMPDIR:-/tmp}/aoc2-kr-rules-test.XXXXXXXX")
trap 'rm -rf -- "$work"' EXIT
mkdir "$work/classes"
sed '/^public class CFG {/a\    public static Ideologies_Manager ideologiesManager;' \
    "$root/tests/v399s3-p0-01/CFG.java" > "$work/CFG.java"
host=()
for source in "$root/tests/v399s3-p0-01/"*.java; do
    if [[ ${source##*/} != CFG.java ]]; then host+=("$source"); fi
done
"$jdk/bin/javac" -encoding UTF-8 -cp "$game" -d "$work/classes" \
    "${host[@]}" "$work/CFG.java" "$source_dir/KrRulesFixProbe.java"
export LC_ALL=${LC_ALL_JAVA:-C.UTF-8}
"$jdk/bin/java" -Dsun.jnu.encoding=UTF-8 -Dfile.encoding=UTF-8 -Xverify:all -cp "$work/classes:$game" \
    age.of.civilizations2.jakowski.lukasz.KrRulesFixProbe "$work/world" "$scenario" "$fix" "$root"
