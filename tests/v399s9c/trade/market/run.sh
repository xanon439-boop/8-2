#!/bin/bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=${REPO:-$(cd "$here/../../../.." && pwd)}
export JAVA_HOME=${AOC2_JDK:-/workspace/aoc2-toolchain/temurin-21.0.11+10}
export PATH="$JAVA_HOME/bin:$PATH"
out=$(mktemp -d "${TMPDIR:-/tmp}/trade9c.XXXXXX")
echo "workspace $out"
trap 'rm -rf -- "$out"' EXIT
export TMPDIR="$out"
cp -R "$root/tests/v399s9b/econ/." "$out/"
cp "$here"/src/*.java "$out/src"
cp "$here"/game/*.java "$out/game"
cp "$here"/ui/*.java "$out/ui"
sed -i 's/^run market src Roll$/run market src NewProbe/;s/^run game game GameProbe$/run game game FuelProbe/;s/^run ui ui DeskProbe$/run ui ui OilProbe/' "$out/run.sh"
sha256sum "$@"
bash "$out/run.sh" "$@"
