#!/usr/bin/env bash
set -euo pipefail
script_dir=$(cd -- "$(dirname -- "$0")" && pwd)
input=$(realpath "${1:?usage: run.sh classes.dex-or-jar [reference]}")
validation=${2:-candidate}
trade_jdk=${JAVA_HOME:-}
if [[ -z "$trade_jdk" ]]; then
  toolchain=${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}
  for trade_jdk in "$toolchain"/temurin-*; do
    [[ ! -x "$trade_jdk/bin/javac" ]] || break
  done
fi
if [[ -x "$trade_jdk/bin/javac" ]]; then
  java="$trade_jdk/bin/java"
  javac="$trade_jdk/bin/javac"
else
  java=java
  javac=javac
fi
test_dir=$(mktemp -d "${TMPDIR:-/tmp}/aoc2-market-pressure.XXXXXXXX")
trap 'rm -rf -- "$test_dir"' EXIT
sha256sum "$input"
case "$input" in
  *.dex)
    : "${DEX2JAR_CP:?set DEX2JAR_CP to the dex2jar libraries, for example /path/to/lib/*}"
    runtime="$test_dir/real-candidate.jar"
    timeout 90 "$java" -Xmx1536m -cp "$DEX2JAR_CP" \
      com.googlecode.dex2jar.tools.Dex2jarCmd --force -o "$runtime" "$input"
    ;;
  *.jar) runtime=$input ;;
  *) exit 2 ;;
esac
"$javac" -cp "$runtime" -d "$test_dir/classes" "$script_dir/CFG.java" "$script_dir/MarketPressure.java"
run_case() {
  printf '\n%s\n' "$1"
  shift
  timeout 40 "$java" -Xmx768m -cp "$test_dir/classes:$runtime" \
    age.of.civilizations2.jakowski.lukasz.MarketPressure "$@" "$validation"
}
run_case mixed-land 130 18 1800 112 2 3
run_case mixed-sea 130 18 1800 112 6 3
run_case automated-land 130 18 245 120 5 3
run_case manual-sea 130 18 1800 112 3 3
run_case competition-land 130 1 910 16 8 3
run_case berth-exhaustion-sea 130 1 1900 16 9 3
