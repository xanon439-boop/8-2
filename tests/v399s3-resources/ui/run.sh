#!/usr/bin/env bash
set -euo pipefail

if [[ $# != 6 || ( $5 != baseline && $5 != candidate ) ]]; then
    printf 'Usage: %s TRANSLATED_JAR KR_SCENARIO_ZIP EARTH_GEOMETRY_ZIP ASSETS_DIR baseline|candidate LEGACY_SCENARIO_MAIN\n' "$0" >&2
    exit 2
fi

script_dir=$(cd -- "$(dirname -- "$0")" && pwd)
scratch_dir=$(mktemp -d)
trap 'rm -rf -- "$scratch_dir"' EXIT
java=java
javac=javac
if [[ -n ${JAVA_HOME:-} ]]; then
    java="$JAVA_HOME/bin/java"
    javac="$JAVA_HOME/bin/javac"
fi

unzip -q "$3" 'provinces/*' -d "$scratch_dir"
sources=("$script_dir"/gdx/com/badlogic/gdx/graphics/*.java "$script_dir"/gdx/com/badlogic/gdx/graphics/g2d/*.java)
"$javac" -cp "$1" -d "$scratch_dir/classes" "${sources[@]}" "$script_dir/UIHost.java" "$script_dir/ResourceUIProbe.java"
"$java" -Djava.awt.headless=true -Xverify:all -cp "$scratch_dir/classes:$1" \
    age.of.civilizations2.jakowski.lukasz.ResourceUIProbe "$2" "$scratch_dir/provinces" "$4" "$5" "$6"
