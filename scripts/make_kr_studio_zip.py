#!/usr/bin/env python3
"""生成 v399s6j 制作台剧本包：只把 FOCUSES、RULES 换成用户实际安装的 rus1/cangv 版本。"""
import hashlib
import json
import re
import shutil
import sys
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / "release/v399s6/kaissreich-Studio.zip"
PATCH = ROOT / "release/v399s6i-kr-rules/KR修复_APK覆盖包.zip"
OUT_DIR = ROOT / "release/v399s6j-kr-studio"
OUT = OUT_DIR / "kaissreich-Studio.zip"
PART_DIR = OUT_DIR / "分卷"
PART_SIZE = 3145728
APK_PREFIX = "assets/map/Earth/scenarios/kaissreich/"
REPLACED = ["kaissreich/kaissreich_FOCUSES.json", "kaissreich/kaissreich_RULES.json"]
SAME = [
    "kaissreich/kaissreich",
    "kaissreich/kaissreich_INFO.json",
    "kaissreich/kaissreich_OWNER_RECOVERY.json",
    "kaissreich/events/kaissreich_E",
]


def sha(data):
    return hashlib.sha256(data).hexdigest()


def load_jsonc(raw):
    text = raw.decode("utf-8-sig")
    return json.loads(re.sub(r"^[ \t]*//[^\r\n]*", "", text, flags=re.M))


def build():
    with zipfile.ZipFile(SRC) as src, zipfile.ZipFile(PATCH) as patch:
        pnames = [i.filename for i in patch.infolist() if not i.is_dir()]
        assert len(pnames) == 6, pnames
        new = {}
        for name in REPLACED:
            new[name] = patch.read(APK_PREFIX + name[len("kaissreich/"):])
        for name in SAME:
            assert patch.read(APK_PREFIX + name[len("kaissreich/"):]) == src.read(name), name
        for name in REPLACED:
            repo = (ROOT / APK_PREFIX / name.split("/", 1)[1]).read_bytes()
            assert new[name] == repo, f"仓库与覆盖包不一致：{name}"
        focuses = load_jsonc(new[REPLACED[0]])
        trees = focuses["trees"]
        assert len(trees["rus1"]) == 450 and len(trees["cangv"]) == 104
        assert "rus" not in trees and "can" not in trees
        rj = json.loads(new[REPLACED[1]].decode("utf-8-sig"))
        ft = rj["focusTrees"]
        assert ft["RUS"] == [{"tree": "rus1"}] and ft["CAN"] == [{"tree": "cangv"}]
        for tag, entries in ft.items():
            for e in entries:
                assert e["tree"] in trees, (tag, e)
        tmp = OUT.with_suffix(".tmp")
        OUT_DIR.mkdir(parents=True, exist_ok=True)
        with zipfile.ZipFile(tmp, "w") as dst:
            for info in src.infolist():
                data = new.get(info.filename, src.read(info.filename))
                zi = zipfile.ZipInfo(info.filename, info.date_time)
                zi.compress_type = info.compress_type
                zi.external_attr = info.external_attr
                zi.create_system = info.create_system
                dst.writestr(zi, data, compresslevel=9)
        tmp.replace(OUT)
    with zipfile.ZipFile(SRC) as a, zipfile.ZipFile(OUT) as b:
        assert [i.filename for i in a.infolist()] == [i.filename for i in b.infolist()]
        for i in a.infolist():
            if i.filename in REPLACED:
                assert a.read(i.filename) != b.read(i.filename)
            else:
                assert a.read(i.filename) == b.read(i.filename), i.filename
            j = b.getinfo(i.filename)
            assert (i.date_time, i.compress_type, i.external_attr) == (j.date_time, j.compress_type, j.external_attr)
        for name in REPLACED:
            assert b.read(name) == (ROOT / APK_PREFIX / name.split("/", 1)[1]).read_bytes()
    if PART_DIR.exists():
        shutil.rmtree(PART_DIR)
    PART_DIR.mkdir()
    sums = [f"{sha(OUT.read_bytes())}  kaissreich-Studio.zip"]
    data = OUT.read_bytes()
    for n, off in enumerate(range(0, len(data), PART_SIZE), 1):
        p = PART_DIR / f"kaissreich-Studio.zip.{n:03d}"
        p.write_bytes(data[off:off + PART_SIZE])
        sums.append(f"{sha(p.read_bytes())}  分卷/{p.name}")
    (OUT_DIR / "SHA256SUMS.txt").write_text("\n".join(sums) + "\n", encoding="utf-8")
    print("\n".join(sums))


if __name__ == "__main__":
    build()
