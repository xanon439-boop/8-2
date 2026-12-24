import argparse
from hashlib import sha256
import json
from pathlib import Path
from shutil import copyfile
from zipfile import ZIP_DEFLATED, ZipFile


TAG = "kaissreich"
DIR = f"assets/map/Earth/scenarios/{TAG}/"
RULES = f"{TAG}_RULES.json"
FOCUS = f"{TAG}_FOCUSES.json"


def document(raw):
    return json.loads("\n".join(line for line in raw.decode().splitlines()
                                if not line.lstrip().startswith("//")))


def delta(path, target, original, data):
    member = DIR + target
    manifest = {"version": 1, "map": "Earth", "tag": TAG, "files": {member: sha256(original).hexdigest()}}
    with ZipFile(path, "w", ZIP_DEFLATED) as archive:
        archive.writestr("studio-base.json", json.dumps(manifest))
        archive.writestr(member, json.dumps(data, ensure_ascii=False))


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("mode", choices=("campaign", "mirror"))
    parser.add_argument("stage", type=Path)
    parser.add_argument("input", type=Path)
    args = parser.parse_args()
    if args.mode == "campaign":
        copyfile(args.input, args.stage / "kr-initial-real-studio-update.zip")
        original = (args.stage / "internal/map/Earth/scenarios" / TAG / RULES).read_bytes()
        rules = document(original)
        rules["catalogs"]["parties"] = False
        delta(args.stage / "kr-update-rules.zip", RULES, original, rules)
        return

    scenarios = args.stage / "local/map/Earth/scenarios"
    scenarios.mkdir(parents=True, exist_ok=True)
    (scenarios / "Age_of_Civilizations").write_text(f"{TAG};")
    with ZipFile(args.input) as backup:
        for name in backup.namelist():
            if not name.startswith(DIR) or name.endswith("/"):
                continue
            relative = Path(name.removeprefix(DIR))
            if relative.is_absolute() or ".." in relative.parts:
                raise ValueError(f"unexpected native backup path: {name}")
            target = scenarios / TAG / relative
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(backup.read(name))
        original = backup.read(DIR + FOCUS)
    name = "跨党团委员会·联合审议"
    assert original.decode().count(name) == 1
    updated = document(original.decode().replace(name, "跨党团委员会·第二轮审议").encode())
    delta(args.stage / "next-normal-update.zip", FOCUS, original, updated)


if __name__ == "__main__":
    main()
