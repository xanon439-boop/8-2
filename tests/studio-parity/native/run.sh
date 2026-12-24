#!/usr/bin/env bash
set -euo pipefail

root=$(cd "$(dirname "$0")/../../.." && pwd)
cd "$root"
game_jar=$(realpath "${1:?usage: bash tests/studio-parity/native/run.sh /path/to/translated-game.jar}")
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
mkdir "$work/classes"
java_bin=${JAVA_HOME:+$JAVA_HOME/bin/}
regression=tests/v399s3-p0-01
probes=tests/studio-parity/native
"${java_bin}javac" -encoding UTF-8 -cp "$game_jar" -d "$work/classes" "$regression"/*.java "$probes"/*.java

AOC2_GLOBAL_INSTALL_FIXTURES="$work" python3 tests/studio-parity/test_global_install.py
"${java_bin}java" -Xverify:all -cp "$work/classes:$game_jar" \
    age.of.civilizations2.jakowski.lukasz.GlobalInstallProbe "$work/global" "$work/second.apk"

scenario=assets/map/Earth/scenarios/kaissreich
AOC2_NATIVE_STATS_OUTPUT="$work/workbench.json" python3 tests/studio-parity/test_provinces.py
python3 - "$work" <<'PY'
from pathlib import Path
import sys
from zipfile import ZipFile, ZIP_DEFLATED

work = Path(sys.argv[1])
with ZipFile(work / "workbench.zip", "w", ZIP_DEFLATED) as archive:
    archive.write(work / "workbench.json", "assets/map/Earth/scenarios/kaissreich/kaissreich_PROVINCES.json")
PY
"${java_bin}java" -Xverify:all -cp "$work/classes:$game_jar" \
    age.of.civilizations2.jakowski.lukasz.NativeStatsProbe "$work/provinces" "$scenario" "$work/workbench.zip" "$work/native.json"
AOC2_NATIVE_STATS_INPUT="$work/native.json" python3 tests/studio-parity/test_provinces.py
