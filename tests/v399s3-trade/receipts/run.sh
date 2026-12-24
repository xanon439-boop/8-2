#!/usr/bin/env bash
set -euo pipefail
if (( $# != 2 )); then
    printf '%s\n' 'Usage: receipts.sh BASELINE_TRANSLATED_JAR CANDIDATE_TRANSLATED_JAR' >&2
    exit 2
fi
audit=$(cd -- "$(dirname -- "$0")" && pwd)
java=${JAVA_HOME:+$JAVA_HOME/bin/}java
javac=${JAVA_HOME:+$JAVA_HOME/bin/}javac
workspace=$(mktemp -d)
trap 'rm -rf -- "$workspace"' EXIT
"$javac" -d "$workspace" "$audit/ReceiptRoundTrip.java"
probe() {
    "$java" -Xverify:all -cp "$workspace:$1" ReceiptRoundTrip "${@:2}"
}
probe "$1" write baseline "$workspace/legacy.bin"
probe "$2" read candidate "$workspace/legacy.bin" legacy
probe "$2" write candidate "$workspace/frozen.bin"
probe "$2" read candidate "$workspace/frozen.bin" current
probe "$1" read baseline "$workspace/frozen.bin" current
