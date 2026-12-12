#!/usr/bin/env bash
# 旧探针按 1.23 的固定行号提取 JS。按 1.24 的同名代码段重新定位，保留原断言。
set -euo pipefail
cd "$(dirname "$0")/../../.."
export REPO="$PWD"
work=$(mktemp -d "${TMPDIR:-/tmp}/interop9d.XXXXXXXX")
trap 'rm -rf -- "$work"' EXIT
cp tests/v399s9c/editor/{run.sh,run.cjs,tests.js,InteropProbe.java,SlotProbe.java} "$work/"
python3 - "$work/run.cjs" <<'PY'
import base64
import difflib
import json
import os
import re
import sys
import zipfile
from pathlib import Path

def page(apk):
    with zipfile.ZipFile(apk) as archive:
        html = archive.read('assets/studio.html')
    blob = re.search(b'id="page-events" type="application/octet-stream">([^<]+)<', html)[1]
    return base64.b64decode(blob).decode().split('\n')

a = page("release/studio-1.23/KR-Studio-1.23.apk")
b = page(os.environ["STUDIO_APK"])
blocks = difflib.SequenceMatcher(None, a, b, autojunk=False).get_matching_blocks()

def line(i):
    for start, to, n in blocks:
        if start <= i-1 < start+n:
            return i + to - start
    raise ValueError("旧探针边界已改变 " + str(i))

source = Path(sys.argv[1])
js = source.read_text()
span = re.search(r'const lines=(.+);', js)[1]
new = [[line(x), line(y)] for x,y in json.loads(span)]
source.write_text(js.replace(span, json.dumps(new)).replace("studio123.js", "studio124.js"))
PY
bash "$work/run.sh"
