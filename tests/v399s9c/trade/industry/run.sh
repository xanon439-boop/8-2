#!/bin/bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
jar=$(realpath "${1:?game.jar}")
dex=$(realpath "${2:?classes.dex}")
export JAVA_HOME=${AOC2_JDK:-/workspace/aoc2-toolchain/temurin-21.0.11+10}
export PATH="$JAVA_HOME/bin:$PATH"
art=${ANDROID_RUNTIME:-${ART:-/tmp/aoc2-studio-port/interop-tests/android-runtime}}
out=$(mktemp -d "${TMPDIR:-/tmp}/industry9c.XXXXXX")
trap 'rm -rf -- "$out"' EXIT
export TMPDIR="$out"
sha256sum "$jar" "$dex"
javac -Xlint:-options --release 11 -encoding UTF-8 -cp "$jar" -d "$out/test" "$here"/src/*.java 2>"$out/compile.log" || { cat "$out/compile.log"; exit 1; }
entry=age.of.civilizations2.jakowski.lukasz.BuildProbe
java -Xverify:all -cp "$out/test:$jar" "$entry" | tee "$out/jvm.log"
mkdir -p "$out/rt/android-data/obs"
root="$art/root"
if test -d "$art/system"; then root="$art"; fi
ln -s "$root" "$out/rt/root"
cp "${ENTER_ART:-$art/enter-art.sh}" "$out/rt/"
cp "$dex" "$out/rt/android-data/obs/game.dex"
java -cp "${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}/jars/r8-8.5.35.jar" com.android.tools.r8.D8 --min-api 28 --release --output "$out/rt/android-data/obs" $(find "$out/test" -name '*.class' ! -name Activity.class | sort)
"$out/rt/enter-art.sh" /system/bin/dalvikvm64 -Xverify:all -cp /data/obs/classes.dex:/data/obs/game.dex "$entry" >"$out/art.log"
diff -u "$out"/{jvm,art}.log
echo "PASS JVM/ART BuildProbe"
