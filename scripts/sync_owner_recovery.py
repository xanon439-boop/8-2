#!/usr/bin/env python3
"""在最终剧本目录上更新或核验归属恢复供体。仅更新声明的文件，不改变迁移策略。"""
import argparse
import hashlib
import json
import re
from pathlib import Path
import tempfile

from check_kr_scenario import json_data


def donor_table(doc, tag):
    """与游戏 OwnerRecovery399s.Manifest 的版本、布局、别名和必需分片约束一致。"""
    if (not isinstance(doc, dict) or doc.get("tag") != tag
            or isinstance(doc.get("version"), bool) or doc.get("version") != 1):
        raise ValueError("归属恢复清单与剧本不匹配 " + tag)
    geometry = re.compile(r"([^:|]+):([1-9][0-9]{0,7}):shape-[0-9a-f]{1,16}")
    layouts = []
    for field in ("legacyLayout", "targetLayout"):
        value = doc.get(field)
        match = isinstance(value, str) and geometry.fullmatch(value)
        if not match:
            raise ValueError("恢复清单的地图几何标记无效 " + field)
        layouts.append((match[1], int(match[2])))
    (old_map, old_count), (new_map, new_count) = layouts
    if (old_map != new_map or old_count >= new_count or isinstance(doc.get("sourceCount"), bool)
            or doc.get("sourceCount") != old_count):
        raise ValueError("恢复清单的地图大小不一致")
    if not isinstance(doc.get("archiveUnmarked"), bool):
        raise ValueError("恢复清单须明确未标记主档的保全选择")
    if not isinstance(doc.get("aliases"), list):
        raise ValueError("国家标签别名须为数组")
    seen = set()
    for pair in doc["aliases"]:
        if not isinstance(pair, list) or len(pair) != 2:
            raise ValueError("国家标签别名无效")
        for alias in pair:
            if not isinstance(alias, str) or not alias or alias in seen:
                raise ValueError("国家标签别名重复或为空")
            seen.add(alias)
    hashes = doc.get("donorSha256")
    if not isinstance(hashes, dict):
        raise ValueError("内置供体校验表无效")
    for suffix in ("", "_PD", "_A", "_C", "_D", "_INFO.json", "_W"):
        if tag + suffix not in hashes:
            raise ValueError("恢复清单缺少内置供体 " + tag + suffix)
    for key in hashes:
        if (not re.fullmatch(r"[A-Za-z0-9_.-]+(?:/[A-Za-z0-9_.-]+)*", key)
                or any(part in (".", "..") for part in key.split("/"))
                or key == tag + "_OWNER_RECOVERY.json"):
            raise ValueError("内置供体文件名无效 " + key)
    return hashes


def build_manifest(scenario, staged=None):
    scenario = scenario.resolve()
    path = scenario / (scenario.name + "_OWNER_RECOVERY.json")
    doc = json_data(path.read_bytes())
    hashes = donor_table(doc, scenario.name)
    for key in hashes:
        root = staged.resolve() if staged is not None and (staged / key).is_file() else scenario
        file = root / key
        if root not in file.resolve().parents:
            raise ValueError("供体路径超出剧本目录 " + key)
        hashes[key] = hashlib.sha256(file.read_bytes()).hexdigest()
    return path, (json.dumps(doc, ensure_ascii=False, indent=2) + "\n").encode("utf-8")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("scenario", type=Path)
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()
    path, contents = build_manifest(args.scenario.resolve())
    if path.read_bytes() != contents:
        if args.check:
            raise ValueError("剧本发布文件与归属恢复清单不符 " + str(path))
        with tempfile.TemporaryDirectory(dir=path.parent.parent) as tmp:
            fresh = Path(tmp) / path.name
            fresh.write_bytes(contents)
            fresh.replace(path)
    print("归属恢复清单一致", path.name)


if __name__ == "__main__":
    main()
