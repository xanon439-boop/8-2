"""Load the distributed KR scenario through the whole v399s28 DEX export."""
import argparse
from hashlib import sha256
import json
import os
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory
from zipfile import ZipFile

from test_v399s26_combat import HERE, JAVA, JAVAC, PACKAGE

EVENT = "kaissreich/events/kaissreich_E"
ORIGINAL_EMPTY_EVENT = "eee158fd7ab0153a3ccc7c1f601faa44fe9102258bde58ca31ebc64655a704ad"


def prepare(scenario, root):
    with ZipFile(scenario) as archive:
        names = archive.namelist()
        if len(names) != len(set(names)) or any(not n.startswith("kaissreich/") for n in names):
            raise AssertionError("Expected a single kaissreich/ tree with unique entries")
        for path in names:
            if path.endswith(("_FOCUSES.json", "_CONTENT.json")):
                raise AssertionError(path)
            if path.startswith("kaissreich/events/") and not path.endswith("/") and path != EVENT:
                raise AssertionError(path)
        # Verify the original shard before passing it to ObjectInputStream.
        if sha256(archive.read(EVENT)).hexdigest() != ORIGINAL_EMPTY_EVENT:
            raise AssertionError("Expected the author's original empty _E")
        row, = json.loads(archive.read("kaissreich/kaissreich_INFO.json"))["Data_Scenario_Info"]
        if type(row["iEventSize"]) is not int or row["iEventSize"] != 0:
            raise AssertionError("Expected iEventSize = 0")
        for source in ("internal", "local"):
            index = root / source / source / "map/Earth/scenarios"
            archive.extractall(index)
            (index / "Age_of_Civilizations").write_text("kaissreich;", encoding="utf-8")
            shared = root / source / "external/AoC2_Frontline/focuses.json"
            shared.parent.mkdir(parents=True)
            shared.write_text('{"trees":{"any":[{"id":"shared","name":"Shared"}],'
                              '"__v147_generic":[{"id":"legacy","name":"Legacy"}]}}', encoding="utf-8")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for option in ("jar", "gdx", "scenario"):
        parser.add_argument("--" + option, required=True, type=Path)
    args = parser.parse_args()
    cp = os.pathsep.join(str(path.resolve()) for path in (args.jar, args.gdx))
    src = HERE / "v399s28/scenario"
    with TemporaryDirectory(prefix="scenario28-") as temp:
        root = Path(temp).resolve()
        prepare(args.scenario, root)
        subprocess.run([JAVAC, "--release", "8", "-encoding", "UTF-8", "-cp", cp, "-d", root,
                        src / "Host.java", src / "ScenarioProbe.java"], check=True)
        for source in ("internal", "local"):
            subprocess.run([JAVA, "-Xverify:all", "-ea", "-Dfile.encoding=UTF-8", "-cp",
                            str(root) + os.pathsep + cp, PACKAGE + "ScenarioProbe", source],
                           cwd=root / source, check=True, timeout=90)


if __name__ == "__main__":
    main()
