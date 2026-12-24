#!/usr/bin/env bash
set -euo pipefail

if [[ $# != 2 ]]; then
    printf '用法: %s 旧版转译.jar 候选转译.jar\n' "$0" >&2
    exit 2
fi

source_dir=$(cd -- "$(dirname -- "$0")" && pwd)
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
java=${JAVA_HOME:+$JAVA_HOME/bin/}java
javac=${JAVA_HOME:+$JAVA_HOME/bin/}javac
main=age.of.civilizations2.jakowski.lukasz.MarketRegression

"$javac" -cp "$1" -d "$work/classes" "$source_dir/CFG.java" "$source_dir/MarketRegression.java"
"$java" -Xverify:all -cp "$work/classes:$1" "$main" "$work/before.save"
"$java" -Xverify:all -cp "$work/classes:$2" "$main" "$work/before.save" "$work/after.save"
