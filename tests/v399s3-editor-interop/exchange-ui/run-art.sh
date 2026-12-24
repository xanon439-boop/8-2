#!/usr/bin/env bash
set -euo pipefail

if (( $# != 3 )); then
    printf 'Usage: %s candidate.dex candidate.jar /path/to/enter-art.sh\n' "$0" >&2
    exit 2
fi
: "${ANDROID_FRAMEWORK_JAR:?Set ANDROID_FRAMEWORK_JAR to a full Android 28 framework JAR for the test resolver}"
: "${ANDROID_DATA_HOST:?Set ANDROID_DATA_HOST to the host directory mounted as /data}"
: "${D8_JAR:?Set D8_JAR to the R8/D8 JAR}"
source_dir=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
candidate_dex=$(realpath -- "$1")
candidate_jar=$(realpath -- "$2")
launcher=$(realpath -- "$3")
work=$(mktemp -d)
runtime=$(mktemp -d "$ANDROID_DATA_HOST/studio-picker.XXXXXXXX")
trap 'rm -rf -- "$work"' EXIT
mkdir "$work/classes" "$runtime/test"
cp -- "$candidate_dex" "$runtime/game.dex"
"${JAVA_HOME:+$JAVA_HOME/bin/}javac" --release 8 -encoding UTF-8 \
    -cp "$candidate_jar:$ANDROID_FRAMEWORK_JAR" -d "$work/classes" "$source_dir/LegacyPickerArtProbe.java"
mapfile -t classes < <(find "$work/classes" -type f -name '*.class' | sort)
"${JAVA_HOME:+$JAVA_HOME/bin/}java" -cp "$D8_JAR" com.android.tools.r8.D8 --min-api 28 \
    --release --output "$runtime/test" "${classes[@]}"
guest="/data/${runtime##*/}"
"$launcher" /system/bin/dalvikvm64 -Xverify:all -cp "$guest/test/classes.dex:$guest/game.dex" \
    age.of.civilizations2.jakowski.lukasz.LegacyPickerArtProbe "$guest" |& tee "$runtime/result.log"
printf 'ART output %s\n' "$runtime/result.log"
