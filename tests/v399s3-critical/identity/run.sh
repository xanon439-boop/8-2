#!/usr/bin/env bash
set -euo pipefail

if [[ $# != 3 ]]; then
    printf 'Usage: %s BASE_JAR CANDIDATE_JAR DEX2JAR_LIB\n' "$0" >&2
    exit 2
fi
jdk=${JAVA_HOME:?Set JAVA_HOME to your JDK installation}
source_dir=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
base=$(realpath -- "$1")
candidate=$(realpath -- "$2")
tools=$(realpath -- "$3")
if [[ ! -f "$base" || ! -f "$candidate" || ! -d "$tools" ]]; then
    printf 'Expected two game JAR files and the dex2jar library directory.\n' >&2
    exit 2
fi
work=$(mktemp -d -t aoc2-critical-identity-test.XXXXXXXX)
trap 'rm -rf -- "$work"' EXIT

run_case() {
    local mode=$1 artifact=$2 classes="$work/$1"
    mkdir "$classes"
    "$jdk/bin/javac" -encoding UTF-8 -cp "$candidate:$tools/*" -d "$classes" "$source_dir"/*.java
    "$jdk/bin/java" -Xverify:all -cp "$classes:$candidate:$tools/*" Weave "$artifact" "$classes"
    "$jdk/bin/java" -Xverify:all -cp "$classes:$artifact" \
        age.of.civilizations2.jakowski.lukasz.IdentityRegression "$mode" "$work"
}

run_case baseline "$base"
run_case candidate "$candidate"
