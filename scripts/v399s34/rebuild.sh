#!/usr/bin/env bash
# Usage: rebuild.sh WORK COMPLETE_DEX_JAR CLASSES_DEX
# WORK/input must contain original user files. See HANDOFF_CODEX_v399s34.md.
set -euo pipefail
work=$(realpath "$1")
jar=$(realpath "$2")
dex=$(realpath "$3")
here=$(cd "$(dirname "$0")" && pwd)
base=$work/base
src=$work/input
out=$work/output
mkdir -p "$base" "$work/bin" "$out"
cp="$jar:$work/gson.jar:$work/gdx.jar:$work/gdx-jnigen-loader-2.3.1.jar:$work/gdx-platform-1.12.1-natives-desktop.jar"
export PYTHONDONTWRITEBYTECODE=1
cd "$here/../.."
python "$here/prepare.py" "$src"
javac -encoding UTF-8 -cp "$cp" -d "$work/bin" "$here/MapIO.java"
reader=(java -Xmx2g -cp "$work/bin:$cp" age.of.civilizations2.jakowski.lukasz.MapIO)
"${reader[@]}" dump "$src/one.zip" release/v399s33/kaissreich.zip "$base"
python "$here/geometry.py" "$base" "$src"
python "$here/masks.py" "$base" "$src"
python "$here/terrain.py" "$base" "$src" "$src/terrain_types.zip" "$work/assets/game/terrain_types"
"${reader[@]}" emit "$src/one.zip" release/v399s33/kaissreich.zip "$base"
python "$here/package.py" "$base" "$src" "$dex" "$out/release"
python "$here/overview.py" "$base" "$src" "$out/release/地图对照.png"
mkdir -p "$out/read"
"${reader[@]}" dump "$out/release/data.zip" "$out/release/kaissreich.zip" "$out/read"
cp "$dex" "$out/classes.dex"
python tests/v399s34/verify.py "$base" "$out"
bash tests/v399s34/run.sh "$out" "$cp"
