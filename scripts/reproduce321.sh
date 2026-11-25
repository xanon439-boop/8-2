#!/bin/bash
# 需要 JDK 21、Python 3，TOOL_DIR 包含 baksmali/smali 3.0.4 与 R8 8.5.35。
set -e -o pipefail
SRC=$(cd "$(dirname "$0")/.." && pwd)
W=$(realpath -m "$1")
mkdir -p "$W"
python3 - "$SRC/baseline/AoC2_Campaign_v320.zip" "$W/base.dex" <<'PY'
import sys,zipfile
from pathlib import Path
with zipfile.ZipFile(sys.argv[1]) as z:Path(sys.argv[2]).write_bytes(z.read('classes.dex'))
PY
bash "$SRC/scripts/build321.sh" "$W/base.dex" "$SRC" "$W/build"
python3 -I "$SRC/scripts/package321.py" "$SRC/baseline/AoC2_Campaign_v320.zip" "$W/build/out.dex" "$SRC" "$W/AoC2_Campaign_v321.zip"
