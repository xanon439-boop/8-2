#!/usr/bin/env bash
set -euo pipefail

if (( $# != 2 )); then
    printf 'Usage: %s CANDIDATE_DEX DEX2JAR_LIB\n' "$0" >&2
    exit 2
fi
candidate=$(realpath -- "$1")
d2j=$(realpath -- "$2")
suite=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
repo=$(cd -- "$suite/../.." && pwd)
export JAVA_HOME=${JAVA_HOME:-${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}/temurin-21.0.11+10}
export PATH="$JAVA_HOME/bin:$PATH"
export AOC2_JDK=$JAVA_HOME
export AOC2_ANDROID_JAR=${ANDROID_JAR:-}
scratch=$(mktemp -d "${TMPDIR:-/tmp}/aoc2-resource-regression.XXXXXXXX")
trap 'rm -rf -- "$scratch"' EXIT
export ROUNDTRIP_DIR="$scratch/old-saves"
mkdir "$ROUNDTRIP_DIR"
legacy="$repo/release/kaissreich/kaissreich"
author="$repo/release/kaissreich-6596/kaissreich_6596_完整剧本.zip"
python3 -B "$suite/author.py"
unzip -p "$repo/release/v399s3-critical/AoC2_v399s3_P0与P1七项修复.zip" classes.dex > "$scratch/baseline.dex"
for mode in baseline candidate; do
    dex=$candidate
    result=fixed
    if [[ $mode == baseline ]]; then
        dex="$scratch/baseline.dex"
        result=baseline
    fi
    jar="$scratch/$mode.jar"
    sha256sum "$dex"
    java -cp "$d2j/*" com.googlecode.dex2jar.tools.Dex2jarCmd -f -o "$jar" "$dex"
    bash "$suite/gameplay/run.sh" "$jar" "$d2j" "$legacy" "$author" "$result"
    bash "$suite/saves/run.sh" "$jar" "$d2j" "$author" "$result"
    bash "$suite/ui/run.sh" "$jar" "$author" "$repo/release/provinces_terrain.zip" "$repo/assets" "$mode" "$legacy"
done
printf 'PASS province resources, campaign saves, production, trade, province details and maps\n'
