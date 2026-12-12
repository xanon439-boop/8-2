#!/usr/bin/env python3
"""在最终剧本目录上更新或核验归属恢复供体。仅更新声明的文件，不改变迁移策略。"""
import argparse
import hashlib
import json
from pathlib import Path
import tempfile

from check_kr_scenario import json_data


def build_manifest(scenario, staged=None):
    path = scenario / (scenario.name + "_OWNER_RECOVERY.json")
    doc = json_data(path.read_bytes())
    if doc["tag"] != scenario.name or doc["version"] != 1:
        raise ValueError("归属恢复清单与剧本不匹配 " + str(path))
    hashes = doc["donorSha256"]
    for key in hashes:
        file = scenario / key
        if scenario not in file.resolve().parents:
            raise ValueError("供体路径超出剧本目录 " + key)
        if staged is not None and (staged / key).is_file():
            file = staged / key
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
