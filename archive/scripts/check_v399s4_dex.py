#!/usr/bin/env python3
"""核对 DEX 校验和、单文件上限及剧本内容是否进入字符串表。"""
import argparse
import hashlib
import json
from pathlib import Path
import re
import struct
import zlib
from zipfile import ZipFile, is_zipfile

ROOT = Path(__file__).resolve().parents[1]
SCENARIO = ROOT / "assets/map/Earth/scenarios/kaissreich"


def strings(dex):
    count, address = struct.unpack_from("<II", dex, 56)
    for index in range(count):
        pos, = struct.unpack_from("<I", dex, address + 4 * index)
        while dex[pos] >= 128:
            pos += 1
        pos += 1
        yield dex[pos:dex.index(b"\0", pos)].replace(b"\xc0\x80", b"\0").decode("utf8", "surrogatepass")


def check(path):
    if is_zipfile(path):
        with ZipFile(path) as archive:
            dex = archive.read("classes.dex")
    else:
        dex = path.read_bytes()
    if (dex[:4] != b"dex\n" or len(dex) != struct.unpack_from("<I", dex, 32)[0]
            or hashlib.sha1(dex[32:]).digest() != dex[12:32]
            or zlib.adler32(dex[12:]) != struct.unpack_from("<I", dex, 8)[0]):
        raise ValueError("DEX 签名、长度或校验和错误")
    method_count, = struct.unpack_from("<I", dex, 88)
    if method_count >= 65536:
        raise ValueError("超出单 DEX 方法索引容量")
    raw = (SCENARIO / "kaissreich_FOCUSES.json").read_text()
    trees = json.loads("\n".join(line for line in raw.splitlines() if not line.lstrip().startswith("//")))["trees"]
    focus = {node["id"] for nodes in trees.values() for node in nodes}
    blocked = {"kaissreich", "kaiserreich", "Earth:4397", "Earth:6596", "1936 · 钢铁年代",
               "RUS_land_reform_in_progress", "RUS_political_apathy", "russia_elections_events.51",
               "russia_elections_events.52", "Earth:4397:shape-334f2fdc239896c8",
               "Earth:6596:shape-afe27708bf02fd6",
               "479437e1e865ccfbcf49c1b3f3cc5ed90b7c7cecbf0f81d2f1e05c09b3b9195f",
               "526f592ecd67a566c5821c1f9255f77ae3099aab5fc4082224535d45535ed896",
               "7ab577a7f584a224c7308f5dcb3c0ba7e894a7b2bb7b159495de5a334341262e",
               "cfb83e853c020d28662733aaf84b7acae44c28d33e37a198a3b24b9c9fb17dbc"}
    ids = set(focus) | blocked
    corpus = json.loads((SCENARIO / "events/kaissreich_equivalent_events.json").read_text())
    for event in corpus.get("events", []):
        ids.add(event["id"])
    all_strings = set(strings(dex))
    found = set(all_strings & ids)
    # These native age-schema fields use the English verb "can".
    age_schema = {"CAN_BECOME_CIVILIZED", "CAN_MIGRATE_EVERY_X_TURNS"}
    for value in all_strings:
        if value not in age_schema and re.fullmatch(r"(?:GER|RUS|USA|ENG|FRA|JAP|CAN|AUS)_[A-Za-z][\w@.-]+", value, re.ASCII):
            found.add(value)
        if any(token in ids for token in re.findall(r"[A-Za-z][A-Za-z0-9_@.-]+", value)):
            found.add(value)
    print(f"DEX {hashlib.sha256(dex).hexdigest()} · 方法 {method_count} · 字符串 {len(all_strings)} · "
          f"国策 {len(focus)} · 已知剧本内容命中 {len(found)}")
    if found:
        for entry in sorted(found):
            print(ascii(entry[:155]))
        raise ValueError("成品 DEX 包含已知作者数据")


if __name__ == "__main__":
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("dex", type=Path)
    check(ap.parse_args().dex)
