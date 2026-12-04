#!/usr/bin/env bash
set -euo pipefail

if [[ $# -lt 3 || ($1 != baseline && $1 != candidate) ]]; then
    printf 'Usage: %s baseline|candidate /path/to/game.jar /path/to/full-scenario.zip [workbench-delta.zip ...]\n' "$0" >&2
    exit 2
fi
mode=$1
game=$(realpath -- "$2")
scenario=$(realpath -- "$3")
shift 3
source_dir=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
root=$(cd -- "$source_dir/../../.." && pwd)
jdk=${JAVA_HOME:?Set JAVA_HOME to JDK 21}
export AOC2_FIXTURE_ASSETS=${AOC2_FIXTURE_ASSETS:-$root/assets}
work=$(mktemp -d "${TMPDIR:-/tmp}/aoc2-studio-import-test.XXXXXXXX")
trap 'rm -rf -- "$work"' EXIT
mkdir "$work/classes"
# Model the same static handles the real Game class has without starting its graphics.
sed '/^public class CFG {/a\    public static Ideologies_Manager ideologiesManager;' \
    "$root/tests/v399s3-p0-01/CFG.java" > "$work/CFG.java"
host=()
for source in "$root/tests/v399s3-p0-01/"*.java; do
    if [[ ${source##*/} != CFG.java ]]; then host+=("$source"); fi
done
"$jdk/bin/javac" -encoding UTF-8 -cp "$game" -d "$work/classes" \
    "${host[@]}" "$work/CFG.java" "$source_dir/ScenarioStudioImportRegression.java"
"$jdk/bin/java" -Xverify:all -cp "$work/classes:$game" \
    age.of.civilizations2.jakowski.lukasz.ScenarioStudioImportRegression "$mode" "$work/world" "$scenario" "$@"
