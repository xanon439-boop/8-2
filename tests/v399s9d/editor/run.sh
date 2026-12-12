#!/usr/bin/env bash
set -euo pipefail
here=$(cd -- "$(dirname -- "$0")" && pwd)
repo=$(cd "$here/../../.." && pwd)
cd "$repo"
: "${JDK:=/workspace/aoc2-toolchain/temurin-21.0.11+10}" "${R8:=/workspace/aoc2-toolchain/jars/r8-8.5.35.jar}"
: "${REL:=/tmp/s9d/final}" "${ART:=/tmp/aoc2-studio-port/interop-tests/android-runtime}"
: "${AJAR:=/tmp/aoc2-studio-port/toolchain/android.jar}"
export STUDIO_APK=${STUDIO_APK:-"$repo/release/studio-1.24/KR-Studio-1.24.apk"}
export WORK
WORK=$(mktemp -d "${TMPDIR:-/tmp}/editor399d.XXXXXXXX")
trap 'find "$WORK" -depth -delete' EXIT
sha256sum "$STUDIO_APK" "$REL/classes.dex" "$REL/game.jar"
mkdir -p "$WORK/data" "$WORK/jvm"
cp "$REL/classes.dex" "$WORK/data/game.dex"
sed -e "s|^here=.*|here=$ART|" -e "s|^data=.*|data=$WORK/data|" "$ART/enter-art.sh" > "$WORK/guest.sh"
for target in NewScenarioProbe RemoveCountryProbe; do
    mkdir "$WORK/$target"
    "$JDK/bin/javac" --release 8 -Xlint:-options -cp "$REL/game.jar:$AJAR" -d "$WORK/$target" "$here/$target.java" "$here/Texture.java"
    mapfile -d '' classes < <(find "$WORK/$target" -name '*.class' -print0)
    "$JDK/bin/java" -cp "$R8" com.android.tools.r8.D8 --release --min-api 28 --output "$WORK/data" "${classes[@]}"
    bash "$WORK/guest.sh" /system/bin/dalvikvm64 -Xverify:all -cp /data/classes.dex:/data/game.dex age.of.civilizations2.jakowski.lukasz."$target"
done

# 导出包中的实际字节用于校验与恢复测试，绝不以仓库原始供体覆盖导出结果。
mkdir -p "$WORK/assets"
cp -a assets/map "$WORK/assets/"
python3 -B -u "$here/transfer.py"
python3 -B -u "$here/manifest.py"
s=tests/v399s3-owner-recovery
"$JDK/bin/javac" -encoding UTF-8 -cp "$REL/game.jar" -d "$WORK/jvm" "$s/RecoveryProbe.java" \
    "$s/DirectorySyncProbe.java" tests/v399s3-file-authority/mapdata/ActualGameFailureProbe.java
"$JDK/bin/java" -Xverify:all -cp "$WORK/jvm:$REL/game.jar" \
    age.of.civilizations2.jakowski.lukasz.RecoveryProbe "$WORK/assets" "$WORK/recovery"
