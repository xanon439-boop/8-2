#!/usr/bin/env bash
set -euo pipefail

if [[ $# -lt 1 || $# -gt 2 ]]; then
    printf 'Usage: %s GAME_JAR_OR_DEX [CANDIDATE_DEX_FOR_HOOK_CHECK]\n' "$0" >&2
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

# 先放测试宿主，再放游戏 JAR：宿主里的 CFG、SpriteBatch、UiLayout 等同名类覆盖真实类，只服务离线断言。
"$javac" -encoding UTF-8 -cp "$game_jar" -d "$scratch_dir/classes" \
    "$script_dir/UIHost.java" "$script_dir/DeskProbe.java" "$script_dir/com/badlogic/gdx/graphics/g2d/SpriteBatch.java"
"$java" -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 --add-exports "$exports" -javaagent:"$scratch_dir/preview-bridge.jar" -Xverify:all \
    -cp "$scratch_dir/classes:$game_jar" age.of.civilizations2.jakowski.lukasz.DeskProbe

if [[ $# == 2 ]]; then
    python3 -B "$script_dir/check_hooks.py" "$2" "${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}"
fi
