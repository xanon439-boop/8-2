#!/bin/bash
set -eu
j=$(realpath "$1")
cd "$(dirname "$0")"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
javac -nowarn -encoding UTF-8 -cp "$j" -d "$tmp" TouchHost.java TouchProbe.java SpriteBatch.java
java -Xverify:all -cp "$tmp:$j" age.of.civilizations2.jakowski.lukasz.TouchProbe
