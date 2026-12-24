#!/usr/bin/env bash
set -euo pipefail

if [[ $# != 3 || ($1 != baseline && $1 != candidate) ]]; then
    printf 'Usage: %s baseline|candidate /path/to/game.jar /path/to/dex2jar-libdir\n' "$0" >&2
    exit 2
fi
source_dir=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
index_tests=$(cd -- "$source_dir/../../v399s3-p0-01" && pwd)
export AOC2_FIXTURE_ASSETS=${AOC2_FIXTURE_ASSETS:-$(cd -- "$source_dir/../../.." && pwd)/assets}
game=$(realpath -- "$2")
tools=$(realpath -- "$3")
jdk=${JAVA_HOME:?Set JAVA_HOME to JDK 21}
work=$(mktemp -d "${TMPDIR:-/tmp}/aoc2-critical-scenario-test.XXXXXXXX")
trap 'rm -rf -- "$work"' EXIT
mkdir "$work/classes"
"$jdk/bin/javac" -encoding UTF-8 -cp "$game:$tools/*" -d "$work/classes" \
    "$index_tests"/*.java "$source_dir"/*.java
"$jdk/bin/java" -Xverify:all -cp "$work/classes:$game:$tools/*" Weave "$game" "$work/classes" "$1"

test_java() {
    "$jdk/bin/java" -Xverify:all -cp "$work/classes:$game" \
        age.of.civilizations2.jakowski.lukasz.ScenarioSaveRegression "$@"
}

test_java "$1" "$work/io"
if [[ $1 == candidate ]]; then
    interrupt() {
        local test_name=$1
        local phase=$2
        local is_new=$3
        local expected=$4
        local previous=$5
        local corrupted=$6
        local result=0
        test_java interrupt "$work/$test_name" "$phase" "$is_new" || result=$?
        if [[ $result != 77 ]]; then
            printf 'Expected interrupted process (77), got %s at %s\n' "$result" "$test_name" >&2
            exit 1
        fi
        test_java restart "$work/$test_name" "$expected" "$previous" "$corrupted"
    }
    interrupt event KILL_AFTER_EVENT false 'before crash' false false
    interrupt old-dir KILL_OLD_MOVED false 'before crash' false false
    interrupt new-dir KILL_NEW_MOVED false 'after crash' true false
    interrupt first-new-dir KILL_NEW_MOVED true 'after crash' false false
    interrupt damaged-new-dir KILL_NEW_MOVED false 'before crash' false true
    for malformed in false true; do
        status=0
        test_java interrupt "$work/record-$malformed" KILL_OLD_MOVED false || status=$?
        [[ $status == 77 ]]
        test_java record "$work/record-$malformed" "$malformed"
    done
    status=0
    test_java interrupt "$work/same-map" KILL_INDEXED true || status=$?
    [[ $status == 77 ]]
    test_java save-other "$work/same-map"
    test_java reopen-other "$work/same-map"
fi
printf 'PASS %s scenario editor transaction\n' "$1"
