#!/usr/bin/env python3
"""生成 KR 规则修复补件（游戏导入包、仅规则导入包、APK 覆盖包），结果确定。"""
import argparse
import hashlib
import json
import sys
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PREFIX = "assets/map/Earth/scenarios/kaissreich/"
NAMES = ["kaissreich", "kaissreich_INFO.json", "kaissreich_OWNER_RECOVERY.json",
         "kaissreich_RULES.json", "events/kaissreich_E",
         "kaissreich_FOCUSES.json"]
RULES = PREFIX + "kaissreich_RULES.json"
FOCUS = PREFIX + "kaissreich_FOCUSES.json"
# 手机上的国策文件：v399s3 国策经重新排版后的版本（941797 字节）
PHONE_FOCUS_SHA = "8fe0e3e3e967a2c19330d6c5117352d9b5a83ceced7f5e741ee35dfd256b1351"
GAME_ZIP = ROOT / "release/v399s6/AoC2-v399s6-Game.zip"
OLD_PARTY = ROOT / "release/v399s5-party-legacy/KR-Old-Earth-Party-Import.zip"
S3_ZIP = ROOT / "release/v399s3-local-owner-recovery/AoC2_v399s3_本地4397归属恢复.zip"


def sha(data):
    return hashlib.sha256(data).hexdigest()


def write_zip(path, files):
    with zipfile.ZipFile(path, "w", zipfile.ZIP_DEFLATED) as archive:
        for name in sorted(files):
            info = zipfile.ZipInfo(name, (1980, 1, 1, 0, 0, 0))
            info.compress_type = zipfile.ZIP_DEFLATED
            info.external_attr = 0o644 << 16
            info.create_system = 3
            archive.writestr(info, files[name])


def manifest(bad):
    return json.dumps({"version": 1, "map": "Earth", "tag": "kaissreich",
                       "files": {path: sha(data) for path, data in sorted(bad.items())}},
                      indent=2, ensure_ascii=False).encode("utf-8")


def check_renamed(focus_bytes, rules_bytes):
    """国策树改名后：FOCUSES 含 rus1(450)/cangv(104) 且不含 rus/can，RULES 绑定 rus1/cangv。"""
    lines = [line for line in focus_bytes.decode("utf-8").split("\n") if not line.lstrip().startswith("//")]
    trees = json.loads("\n".join(lines))["trees"]
    if len(trees.get("rus1", [])) != 450 or len(trees.get("cangv", [])) != 104 or "rus" in trees or "can" in trees:
        sys.exit("kaissreich_FOCUSES.json 的树名不是 rus1/cangv")
    bindings = json.loads(rules_bytes.decode("utf-8"))["focusTrees"]
    if bindings["RUS"][0]["tree"] != "rus1" or bindings["CAN"][0]["tree"] != "cangv":
        sys.exit("kaissreich_RULES.json 的国策树绑定不是 rus1/cangv")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--output", default=str(ROOT / "release/v399s6i-kr-rules"))
    parser.add_argument("--focus-baseline", default=PHONE_FOCUS_SHA,
                        help="国策导入包 studio-base.json 的基线 sha256，默认为手机上的重新排版版")
    args = parser.parse_args()
    out = Path(args.output)
    out.mkdir(parents=True, exist_ok=True)

    good = {}
    with zipfile.ZipFile(GAME_ZIP) as game:
        for name in NAMES:
            path = PREFIX + name
            good[path] = (ROOT / "assets/map/Earth/scenarios/kaissreich" / name).read_bytes()
            if path in (FOCUS, RULES):
                continue  # 这两个文件已改树名，不再要求等于 v399s6 Game 包，下面单独断言
            if game.read(path) != good[path]:
                sys.exit("仓库文件与 v399s6 Game.zip 不一致: " + path)

    check_renamed(good[FOCUS], good[RULES])

    bad = {}
    with zipfile.ZipFile(OLD_PARTY) as old:
        bad[RULES] = old.read(RULES)
    with zipfile.ZipFile(S3_ZIP) as s3:
        for name in NAMES:
            path = PREFIX + name
            if path != RULES:
                bad[path] = s3.read(path)

    outputs = {
        "KR修复_仅规则导入包.zip": {RULES: good[RULES],
                                    "studio-base.json": manifest({RULES: bad[RULES]})},
        "KR修复_国策导入包.zip": {FOCUS: good[FOCUS], "studio-base.json": json.dumps(
            {"version": 1, "map": "Earth", "tag": "kaissreich", "files": {FOCUS: args.focus_baseline}},
            indent=2, ensure_ascii=False).encode("utf-8")},
        "KR修复_APK覆盖包.zip": dict(good),
    }
    lines = []
    for name, files in outputs.items():
        write_zip(out / name, files)
        data = (out / name).read_bytes()
        lines.append(f"{sha(data)}  {name}")
        print(f"{len(data):>10}  {sha(data)}  {name}")
    (out / "SHA256SUMS.txt").write_text("\n".join(lines) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
