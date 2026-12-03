#!/usr/bin/env bash
set -euo pipefail

if [[ $# != 2 || ( $2 != baseline && $2 != candidate ) ]]; then
    printf 'Usage: %s GAME_JAR_OR_DEX baseline|candidate\n' "$0" >&2
    exit 2
fi

script_dir=$(cd -- "$(dirname -- "$0")" && pwd)
scratch_dir=$(mktemp -d)
trap 'rm -rf -- "$scratch_dir"' EXIT
java=java
javac=javac
jar=jar
if [[ -n ${JAVA_HOME:-} ]]; then
    java="$JAVA_HOME/bin/java"
    javac="$JAVA_HOME/bin/javac"
    jar="$JAVA_HOME/bin/jar"
fi

game_jar=$1
if [[ $game_jar == *.dex ]]; then
    : "${DEX2JAR_LIB:?Provide the directory of dex2jar dependency JARs for a DEX input}"
    game_jar="$scratch_dir/game.jar"
    "$java" -cp "$DEX2JAR_LIB/*" com.googlecode.dex2jar.tools.Dex2jarCmd -f -o "$game_jar" "$1"
fi

exports=java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED
agent_package=age/of/civilizations2/jakowski/lukasz
mkdir -p "$scratch_dir/classes" "$scratch_dir/agent"
"$javac" --add-exports "$exports" -d "$scratch_dir/agent" "$script_dir/PreviewBridge.java"
printf 'Premain-Class: age.of.civilizations2.jakowski.lukasz.PreviewBridge\n' > "$scratch_dir/manifest"
"$jar" cfm "$scratch_dir/preview-bridge.jar" "$scratch_dir/manifest" -C "$scratch_dir/agent" "$agent_package"

"$javac" -cp "$game_jar" -d "$scratch_dir/classes" "$script_dir/UIHost.java" "$script_dir/TradeUIProbe.java"
"$java" --add-exports "$exports" -javaagent:"$scratch_dir/preview-bridge.jar" -Xverify:all -cp "$scratch_dir/classes:$game_jar" age.of.civilizations2.jakowski.lukasz.TradeUIProbe "$2"
