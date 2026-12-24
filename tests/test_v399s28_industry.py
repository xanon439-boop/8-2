"""Compare three-day production using each DEX export and its own research catalog."""
import argparse
import csv
from hashlib import sha256
import json
import os
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory

from test_v399s26_combat import HERE, JAVA, JAVAC, PACKAGE

ASSETS = HERE.parent / "assets"
SHARED = "frontline/research.json"
SCENARIO = "map/Earth/scenarios/kaissreich/kaissreich_RESEARCH.json"
ORIGINAL = {
    SHARED: "f7e5ece6f7e1b85d1c94621c5246ff73bc0943e799b32eb5e190a27cb19f6033",
    SCENARIO: "060aa1efc3330685652cf2e2f3881cdc988d8b857efd3b6809d92ebe2d0f8869",
}
# Project ID, name, s27 output bonus, s28 cap increase in percentage points.
PROJECTS = (
    ("industry1", "基础机床", 6, 10), ("industry2", "改进机床", 13, 10),
    ("industry3", "先进机床", 20, 10), ("industry4", "流水线生产", 25, 5),
    ("tools", "柔性生产线", 6, 5),
)


def parse(text):
    return json.loads("\n".join(line for line in text.splitlines() if not line.lstrip().startswith("//")))


def old_catalog(relative):
    text = (ASSETS / relative).read_text(encoding="utf-8")
    projects = parse(text)["projects"]
    selected = [p for p in projects if p["effect"] == "industry"]
    assert len(selected) == len(PROJECTS), relative
    for i, (key, name, old_bonus, cap) in enumerate(PROJECTS):
        p = selected[i]
        assert (p["id"], p["name"], p["bonus"], p["efficiencyCap"]) == (key, name, 2, cap), relative
        assert p["prereq"] == ([PROJECTS[i - 1][0]] if i else []), relative
        # Revert just this project's two lines, preserving comments and the rest of the catalog.
        index = text.index(f'"id": "{key}"')
        prefix = text[:index]
        body, end, tail = text[index:].partition("\n    }")
        block = f'"bonus": 2,\n      "efficiencyCap": {cap},'
        assert end and body.count(block) == 1, key
        text = prefix + body.replace(block, f'"bonus": {old_bonus},') + end + tail
    original = text.encode("utf-8")
    if sha256(original).hexdigest() != ORIGINAL[relative]:
        raise AssertionError(f"Cannot restore original s27 catalog: {relative}")
    return original


def test_catalogs():
    for relative in ORIGINAL:
        old_catalog(relative)


def variants(root):
    # Split the two sources deliberately. KR overrides level one, inherits a
    # different level two, and an unrelated scenario has no cap fields at all.
    for relative in ORIGINAL:
        items = parse((ASSETS / relative).read_text(encoding="utf-8"))
        rows = {p["id"]: p for p in items["projects"]}
        if relative == SHARED:
            rows["industry2"]["efficiencyCap"] = 9
        else:
            rows["industry1"]["efficiencyCap"] = 8
            del rows["industry2"]["efficiencyCap"]
        dest = root / relative
        dest.parent.mkdir(parents=True, exist_ok=True)
        dest.write_text(json.dumps(items, ensure_ascii=False), encoding="utf-8")
    custom = root / SCENARIO.replace("kaissreich", "custom")
    custom.parent.mkdir(parents=True)
    custom.write_bytes(old_catalog(SCENARIO))


def run(version, jar, gdx, folder, catalogs):
    cp = os.pathsep.join((str(folder), str(jar.resolve()), str(gdx.resolve())))
    result = subprocess.run([JAVA, "-Xverify:all", "-ea", "-Dfile.encoding=UTF-8",
                             f"-Dindustry.catalogs={catalogs}", "-cp", cp, PACKAGE + "IndustryProbe", str(version),
                             folder / "variants"],
                            cwd=HERE.parent, check=True, timeout=90, stdout=subprocess.PIPE, encoding="utf-8")
    rows = {}
    for kind, level, supply, turn, *values in csv.reader(result.stdout.splitlines()):
        entry = rows.setdefault((int(level), int(supply)), {})
        if kind == "CAP":
            entry["cap"] = int(turn) or "停产"
        else:
            assert kind == "ROW"
            efficiency, stock = values
            entry[int(turn)] = efficiency + "%", int(stock)
    assert len(rows) == 10
    return rows


def compare(old, new, output):
    assert old.keys() == new.keys()
    output.parent.mkdir(parents=True, exist_ok=True)
    with output.open("w", encoding="utf-8", newline="") as stream:
        writer = csv.writer(stream, lineterminator="\n")
        writer.writerow(["已完成工业科研至", "供料率", "s27累计产量加成", "s28累计产量加成",
                         "s27效率上限", "s28效率上限",
                         *(f"s{v}第{turn}回合末效率" for turn in (1, 50, 100) for v in (27, 28)),
                         "s27达到上限回合", "s28达到上限回合",
                         "s27旧式步兵装备125回合累计入库（套）", "s28旧式步兵装备125回合累计入库（套）"])
        for level, supply in sorted(new, key=lambda key: (-key[1], key[0])):
            a, b = old[level, supply], new[level, supply]
            projects = PROJECTS[:level]
            label = projects[-1][1] if projects else "无"
            old_bonus = sum(p[2] for p in projects)
            cap = 60 + sum(p[3] for p in projects)
            writer.writerow([label, f"{supply}%", f"{old_bonus}%", f"{2 * level}%", "100%", f"{cap}%",
                             *(row[t][0] for t in (1, 50, 100) for row in (a, b)),
                             a["cap"], b["cap"], a[125][1], b[125][1]])


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for option in ("baseline-jar", "jar", "gdx", "output"):
        parser.add_argument("--" + option, required=True, type=Path)
    args = parser.parse_args()
    src = HERE / "v399s28"
    with TemporaryDirectory(prefix="industry28-") as temp:
        folder = Path(temp)
        baseline = folder / "s27"
        for relative in ORIGINAL:
            path = baseline / relative
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(old_catalog(relative))
        variants(folder / "variants")
        # Compile once against the old API and run identical bytecode on each export in isolation.
        cp = os.pathsep.join(map(str, (args.baseline_jar, args.gdx)))
        subprocess.run([JAVAC, "--release", "8", "-encoding", "UTF-8", "-cp", cp, "-d", folder,
                        src / "industry_host.java", src / "IndustryProbe.java"], check=True)
        compare(run(27, args.baseline_jar, args.gdx, folder, baseline),
                run(28, args.jar, args.gdx, folder, ASSETS), args.output)
    print("s27/s28 research, caps, production, switch, previews and inventory passed")
