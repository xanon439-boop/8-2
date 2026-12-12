#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
dex=$(realpath "$1")
smali=$(realpath "$2")
art=$(realpath "$3")
r8=$(realpath "$4")
root=$(mktemp -d "$art/android-data/s9a-verify.XXXXXXX")
trap 'rm -rf -- "$root"' EXIT
guest=/data/${root##*/}
sha256sum "$dex"
cp "$dex" "$root/game.dex"
javac --release 8 -d "$root" first/VerifyCandidate.java
java -cp "$r8" com.android.tools.r8.D8 --release --min-api 28 --output "$root" "$root/VerifyCandidate.class"
mapfile -t names < <(find "$smali/age/of/civilizations2/jakowski/lukasz" -maxdepth 1 -type f -name '*.smali' -printf '%f\n'|sed 's/\.smali$//'| LC_ALL=C sort)
test "${#names[@]}" -gt 8000
"$art/enter-art.sh" /system/bin/dalvikvm64 -Xverify:all -cp "$guest/classes.dex:$guest/game.dex" VerifyCandidate "${names[@]}"
