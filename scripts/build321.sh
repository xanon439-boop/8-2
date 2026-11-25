#!/bin/bash
# v321 构建：以 v320 classes.dex 为基线；TOOL_DIR 指向 smali/baksmali/r8lib.jar 所在目录。
# 用法：CLASSES="..." TOOL_DIR="..." JDK_HOME="..." bash build321.sh 基线DEX 源码根 工作目录
set -e -o pipefail
BASE_DEX=$(readlink -f "$1")
SRC=$(readlink -f "$2")
W=$3
T=${TOOL_DIR:-/home/claude/tools}
JDK=${JDK_HOME:-$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")}
CLASSES=${CLASSES:-"Manpower321 Navy321 GrowthRules292 PopExport320 Research321 Focus321 FocusLegacy321"}
mkdir -p "$W"
cd "$W"
rm -rf smali jbuild jdex jsmali out.dex api.jar
# 退出状态必须成功，过滤 Picked up 后的编译诊断必须为空。
run_checked() {
    local stage=$1
    shift
    if ! env JAVA_TOOL_OPTIONS= _JAVA_OPTIONS= "$@" > "$stage.raw.log" 2>&1; then
        cat "$stage.raw.log"
        return 1
    fi
    python3 - "$stage.raw.log" "$stage.log" <<'PY'
from pathlib import Path
import sys
p=Path(sys.argv[1]); out=''.join(s for s in p.read_text().splitlines(True) if not s.startswith('Picked up'))
Path(sys.argv[2]).write_text(out)
PY
    if test -s "$stage.log"; then cat "$stage.log"; return 1; fi
}
run_checked baksmali java -jar "$T/baksmali.jar" d "$BASE_DEX" -o smali
python3 -I "$SRC/scripts/patch321.py" smali > patch321.json
python3 -I "$SRC/scripts/gen_stubs.py" smali api.jar > api.log
mkdir jbuild jdex
SOURCES=()
for c in $CLASSES; do SOURCES+=("$SRC/java/age/of/civilizations2/jakowski/lukasz/$c.java"); done
run_checked javac javac --release 8 -Xlint:-options -nowarn -encoding UTF-8 -cp api.jar -d jbuild "${SOURCES[@]}"
mapfile -t BYTECODE < <(find jbuild -name '*.class' | sort)
run_checked d8 java -cp "$T/r8lib.jar" com.android.tools.r8.D8 --release --min-api 19 --lib "$JDK" --classpath api.jar --output jdex "${BYTECODE[@]}"
test -f jdex/classes.dex
run_checked java_disassemble java -jar "$T/baksmali.jar" d jdex/classes.dex -o jsmali
cp -r jsmali/. smali/
run_checked preflight_smali java -jar "$T/smali.jar" a smali -o preflight.dex
rm -rf formatted_smali
run_checked format_disassemble java -jar "$T/baksmali.jar" d preflight.dex -o formatted_smali
python3 -I "$SRC/scripts/normalize321.py" smali formatted_smali > normalization.log
cp -r formatted_smali/. smali/
run_checked smali java -jar "$T/smali.jar" a smali -o out.dex
test -f out.dex
