#!/usr/bin/env bash
# 用同一份成品 DEX 与其 dex2jar 产物在 JVM/ART 双跑，I1–I6 与 M1–M4。
set -euo pipefail
suite=$(cd "$(dirname "$0")" && pwd)
export REPO=$(cd "$suite/../../.." && pwd)
export JAVA_HOME=${AOC2_JDK:-/workspace/aoc2-toolchain/temurin-21.0.11+10}
export PATH="$JAVA_HOME/bin:$PATH"
bash "$suite/industry/run.sh" "$@"
bash "$suite/market/run.sh" "$@"
