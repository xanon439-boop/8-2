#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
game=$(realpath "${1:?需要最终 DEX 转换的 JAR}")
android=$(realpath "${2:?需要 Android SDK 的 android.jar}")
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
"${JAVA_HOME:+$JAVA_HOME/bin/}javac" -encoding UTF-8 -cp "$game:$android" -d "$work" "$here"/*.java
for probe in ModalProbe MapModeProbe HudResizeProbe; do
    "${JAVA_HOME:+$JAVA_HOME/bin/}java" -Xverify:all -cp "$work:$game:$android" "age.of.civilizations2.jakowski.lukasz.$probe"
done
