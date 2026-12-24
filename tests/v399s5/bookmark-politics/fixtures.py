"""Keep the published KR unchanged and generate one author-only rules fixture."""
import json
from pathlib import Path
import re
import sys
from zipfile import ZipFile


def main():
    archive, parties, root = map(Path, sys.argv[1:4])
    internal = root / "internal/map/Earth/scenarios"
    stock = internal / "kaissreich"
    stock.mkdir(parents=True)
    with ZipFile(archive) as source:
        for name in ("kaissreich", "kaissreich_RULES.json", "kaissreich_BOOKMARK.json"):
            (stock / name).write_bytes(source.read("kaissreich/" + name))
    (internal / "blank").mkdir()
    if len(sys.argv) > 4:
        target = root / "internal/frontline"
        target.mkdir()
        with ZipFile(sys.argv[4]) as game:
            for name in ("parties.json", "political_rules.json"):
                (target / name).write_bytes(game.read("assets/frontline/" + name))
    catalog = json.loads(re.sub(r"^[ \t]*//[^\r\n]*", "", parties.read_text(encoding="utf-8-sig"), flags=re.M))
    entries = {party["id"]: party for party in catalog["parties"]}
    for entry in ("kr_ger_social_conservative", "kr_fra_syndicalist"):
        print(entries[entry]["name"])
        print(entries[entry]["color"].lstrip("#") + "ff")
    entries["kr_ger_social_conservative"].update(name="作者自定义保守联盟", color="#1B82AC")
    custom = root / "local/map/Earth/scenarios/custom"
    custom.mkdir(parents=True)
    rules = {"catalogs": {"parties": catalog}}
    (custom / "custom_RULES.json").write_text(json.dumps(rules, ensure_ascii=False), encoding="utf-8")


if __name__ == "__main__":
    main()
