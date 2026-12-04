"""Stage formal KR data and isolated author catalogues for Android ART."""
import json
from pathlib import Path
import re
import sys
from zipfile import ZipFile


scenario_zip, game_zip, root = map(Path, sys.argv[1:])
internal = root / "internal"
stock = internal / "map/Earth/scenarios/kaissreich"
stock.mkdir(parents=True)
with ZipFile(scenario_zip) as archive:
    for name in ("kaissreich", "kaissreich_RULES.json", "kaissreich_BOOKMARK.json", "kaissreich_FOCUSES.json"):
        (stock / name).write_bytes(archive.read("kaissreich/" + name))
frontline = internal / "frontline"
frontline.mkdir()
with ZipFile(game_zip) as archive:
    for name in ("parties.json", "political_rules.json"):
        (frontline / name).write_bytes(archive.read("assets/frontline/" + name))


def roster():
    original = (frontline / "parties.json").read_text(encoding="utf-8-sig")
    return json.loads(re.sub(r"^[ \t]*//[^\r\n]*", "", original, flags=re.M))


def write(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, ensure_ascii=False), encoding="utf-8")


incumbent = "kr_ger_social_conservative"
catalog = roster()
catalog["parties"] = [row for row in catalog["parties"] if row["id"] != incumbent]
write(root / "partial-parties.json", catalog)
catalog = roster()
next(row for row in catalog["parties"] if row["id"] == incumbent).update(
    name="作者自定义保守联盟", color="#1B82AC")
write(root / "renamed-parties.json", catalog)

party = {"id": "author_civic", "slot": "civic", "name": "作者议事会", "color": "#367AC0"}
for name, defaults in (("no-defaults", {}), ("declared-defaults", {"civic": party["id"]})):
    path = root / "local/map/Earth/scenarios" / name / (name + "_RULES.json")
    write(path, {"catalogs": {"parties": {"parties": [party], "defaults": defaults}}})
