#!/usr/bin/env bash
set -euo pipefail
mkdir -p "$3/menu"
javac -encoding UTF-8 -cp "$2" -d "$3/menu" tests/v399s41/MenuProbe.java
java -Xverify:all -ea -cp "$3/menu:$2" age.of.civilizations2.jakowski.lukasz.MenuProbe
sed 's/into s40/into s41/g;s/in s40/in s41/g' tests/v399s40/run.sh > "$3/previous.sh"
bash "$3/previous.sh" "$@"
