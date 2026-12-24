#!/usr/bin/env bash
set -euo pipefail

if (( $# != 2 )); then
    printf '%s\n' '用法：run.sh 候选classes.dex dex2jar依赖目录' >&2
    exit 2
fi
suite=$(cd -- "$(dirname -- "$0")" && pwd)
repo=$(cd -- "$suite/../.." && pwd)
candidate=$(realpath -- "$1")
deps=$(realpath -- "$2")
export JAVA_HOME=${JAVA_HOME:-${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}/temurin-21.0.11+10}
export PATH="$JAVA_HOME/bin:$PATH"
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
unzip -p "$repo/release/v399s3-resources/AoC2_v399s3_省份资源修复.zip" classes.dex > "$work/before.dex"
for period in before after; do
    dex=$candidate
    if [[ $period == before ]]; then
        dex="$work/before.dex"
    fi
    sha256sum "$dex"
    java -Xmx1536m -cp "$deps/*" com.googlecode.dex2jar.tools.Dex2jarCmd -f -o "$work/$period.jar" "$dex"
done
before="$work/before.jar"
after="$work/after.jar"
bash "$suite/market/run.sh" "$before" "$after"
bash "$suite/influence/run.sh" "$after"
bash "$suite/subject/run.sh" "$after"
bash "$suite/gameplay/run.sh" "$before" "$deps" baseline
bash "$suite/gameplay/run.sh" "$after" "$deps" complete
bash "$suite/budget/run.sh" "$after" "$deps" check
bash "$suite/budget/run.sh" "$before" "$deps" legacy-write "$work/old-country.bin"
bash "$suite/budget/run.sh" "$after" "$deps" legacy-read "$work/old-country.bin"
bash "$suite/embargo/run.sh" "$before" "$deps" baseline
bash "$suite/embargo/run.sh" "$after" "$deps" check
bash "$suite/ui/run.sh" "$after" candidate
bash "$suite/desk/run.sh" "$after" "$candidate"
JAVA_TOOL_OPTIONS="-DverifyConvoyBonus=true -DverifySubjectPacked=true -DverifySubjectValidation=true -DverifyBudget=true" \
    bash "$suite/receipts/run.sh" "$before" "$after"
bash "$suite/pressure/run.sh" "$after"
printf '%s\n' 'PASS v399s3 原料贸易、UI、整屏面板、跨版存档及 130 买家压力'
