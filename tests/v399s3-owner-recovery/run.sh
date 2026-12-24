#!/usr/bin/env bash
set -euo pipefail
if (( $# != 2 )); then
    echo "Usage: $0 TRANSLATED_RECOVERY_JAR RECOVERY_ASSETS_DIRECTORY" >&2
    exit 2
fi
here=$(cd -- "$(dirname -- "$0")" && pwd)
repo=$(cd -- "$here/../.." && pwd)
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
java="${JAVA_HOME:+$JAVA_HOME/bin/}java"
javac="${JAVA_HOME:+$JAVA_HOME/bin/}javac"
"$javac" -encoding UTF-8 -cp "$1" -d "$work" "$here/RecoveryProbe.java" "$here/DirectorySyncProbe.java" \
    "$repo/tests/v399s3-file-authority/mapdata/ActualGameFailureProbe.java"
"$java" -Xverify:all -cp "$work:$1" age.of.civilizations2.jakowski.lukasz.RecoveryProbe "$2" "$work"
"$java" -Xverify:all -cp "$work:$1" age.of.civilizations2.jakowski.lukasz.DirectorySyncProbe
