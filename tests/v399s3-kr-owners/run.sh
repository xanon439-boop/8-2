#!/usr/bin/env bash
set -euo pipefail

if [[ $# != 3 || ($1 != baseline && $1 != candidate) ]]; then
    printf 'Usage: %s baseline|candidate /path/to/translated-game.jar /path/to/dex2jar-libdir\n' "$0" >&2
    exit 2
fi

test_source=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
repo=$(cd -- "$test_source/../.." && pwd)
scenario="$repo/release/kaissreich-6596/kaissreich_6596_完整剧本.zip"
mode=$1
game_jar=$(realpath -- "$2")
tools=$(realpath -- "$3")
jdk=${JAVA_HOME:?Set JAVA_HOME to JDK 21}
java="$jdk/bin/java"
javac="$jdk/bin/javac"
jdk_version=$("$javac" -version 2>&1)
if [[ $jdk_version != 'javac 21' && $jdk_version != 'javac 21.'* ]]; then
    printf 'JDK 21 required, found %s\n' "$jdk_version" >&2
    exit 2
fi
if [[ ! -f $game_jar || ! -d $tools || ! -f $scenario ]]; then
    printf 'Expected a translated game JAR, dex2jar library directory and repository scenario ZIP.\n' >&2
    exit 2
fi

work=$(mktemp -d "${TMPDIR:-/tmp}/aoc2-kr-owners-tests.XXXXXXXX")
trap 'rm -rf -- "$work"' EXIT
mkdir "$work/owners-classes" "$work/bookmark-classes" "$work/scenarios"
package=age.of.civilizations2.jakowski.lukasz

printf '[1/2] Checking %s province ownership and file sources\n' "$mode"
"$javac" -encoding UTF-8 -cp "$game_jar" -d "$work/owners-classes" "$test_source"/owners/*.java
"$java" -Xverify:all -cp "$work/owners-classes:$game_jar" \
    "$package.YunnanRegression" "$scenario" "$work/scenarios" "$mode"

printf '[2/2] Checking %s country picker and its cache\n' "$mode"
"$javac" -encoding UTF-8 -cp "$game_jar:$tools/*" -d "$work/bookmark-classes" "$test_source"/bookmark/*.java
"$java" -Xverify:all -cp "$work/bookmark-classes:$game_jar:$tools/*" \
    Weave "$game_jar" "$work/bookmark-classes"
"$java" -Xverify:all -cp "$work/bookmark-classes:$game_jar" \
    "$package.BookmarkTest" "$mode" "$scenario" "$work"
printf 'PASS %s: country picker and cache\n' "$mode"
