#!/usr/bin/env bash
set -euo pipefail
if (( $# < 1 )); then
    printf 'Usage: %s /path/to/game.dex|game.jar [v2|v1|delete|isolated|first|first-missing|readonly ...]\n' "$0" >&2
    exit 2
fi
artifact=$(realpath -- "$1")
shift
if (( $# == 0 )); then
    set -- v2 v1 delete isolated first first-missing readonly
fi
fixtures=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
scratch=$(mktemp -d "${TMPDIR:-/tmp}/aoc2-campaign-test.XXXXXXXX")
trap 'rm -rf -- "$scratch"' EXIT

toolchain=${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}
jdk=${JAVA_HOME:-}
if [[ -z "$jdk" ]]; then
    for java_dir in "$toolchain"/temurin-*; do
        if [[ -x "$java_dir/bin/javac" ]]; then
            jdk=$java_dir
            break
        fi
    done
fi
java="${jdk:+$jdk/bin/}java"
javac="${jdk:+$jdk/bin/}javac"

if [[ "$artifact" == *.dex ]]; then
    : "${DEX2JAR_CP:?Set dex2jar classpath, for example /path/to/dex2jar/lib/*}"
    sha256sum "$artifact"
    "$java" -cp "$DEX2JAR_CP" com.googlecode.dex2jar.tools.Dex2jarCmd --force -o "$scratch/game.jar" "$artifact"
    artifact="$scratch/game.jar"
fi
"$javac" -encoding UTF-8 -cp "$artifact" -d "$scratch/classes" "$fixtures/"*.java
"$java" -Xverify:all -cp "$scratch/classes:$artifact" \
    age.of.civilizations2.jakowski.lukasz.CampaignSaveRegression "$scratch/io" "$@"
