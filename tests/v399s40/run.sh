#!/usr/bin/env bash
set -euo pipefail
mkdir -p "$3/ground"
javac -encoding UTF-8 -cp "$2" -d "$3/ground" tests/v399s40/*.java
java -Xverify:all -ea -cp "$3/ground:$2" age.of.civilizations2.jakowski.lukasz.GroundProbe
# Reuse the input and save hosts with the renamed quad stub.
sed 's/railSegment(/railGround399s40(/' tests/v399s39/BuildProbe.java > "$3/BuildProbe.java"
sed "s|tests/v399s39/BuildProbe.java|$3/BuildProbe.java|g;s/into s39/into s40/g;s/in s39/in s40/g" tests/v399s39/run.sh > "$3/regress.sh"
bash "$3/regress.sh" "$@"
