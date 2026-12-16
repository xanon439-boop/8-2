"""Replay order settlement, combat, forced retreat and rail transfers in two DEX exports."""

import argparse
import os
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory

from test_v399s26_combat import HERE, JAVA, JAVAC, PACKAGE
from test_v399s27_campaign import fixtures, replace_once


def run(version, jar, gdx):
    with TemporaryDirectory(prefix="movement28-") as folder:
        host, campaign = fixtures(Path(folder))
        # Let the DEX collect all due jobs and commit per-order receipts. The
        # neutral map has no sea transport. Count daily hits for both sides.
        source = host.read_text(encoding="utf-8")
        for marker, replacement in (
            ("class Province {", """class Province {
    int terrain;
    int getTerrainTypeID() { return terrain; }"""),
            ("class CFG {", """class TerrainTypesManager {
    float[] costs = {0, .25f, -.25f, -1.25f};
    int getTerrainsSize() { return costs.length; }
    String getName(int terrain) { return "Plains"; }
    float getMovementCost(int terrain) { return costs[terrain]; }
}

class CFG {"""),
            ("class WarDiplomacyRules {", "class WarDiplomacyRules { static void advanceTurn() {}"),
            ("class FuelLogistics {", "class FuelLogistics { static void prepareShoreFuel399s4() {}"),
            ("class ArmyTransit {", "class ArmyTransit { static void checkAll() {}"),
            ("class Game {", "class Game { BitSet phaseLandDone; boolean landReceiptFormat = true;"),
            ("throw new AssertionError(failure);",
             "if (failure != MovementProbe.retry) throw new AssertionError(failure);"),
            ("if (i == 10) ThreeDayCampaign.hit();", "MovementProbe.profileOut(i);"),
        ):
            source = replace_once(source, marker, replacement)
        host.write_text(source, encoding="utf-8")
        cp = os.pathsep.join(map(str, (jar, gdx)))
        subprocess.run([JAVAC, "--release", "8", "-encoding", "UTF-8", "-cp", cp, "-d", folder,
                        host, campaign, HERE / "v399s20/PlayerOrderProbe.java",
                        HERE / "v399s27/TurnProbe.java", HERE / "v399s28/MovementProbe.java"], check=True)
        subprocess.run([JAVA, "-Xverify:all", "-ea", "-Dfile.encoding=UTF-8", "-cp",
                        folder + os.pathsep + cp, PACKAGE + "MovementProbe", str(version)],
                       check=True, timeout=90)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for option in ("baseline-jar", "jar", "gdx"):
        parser.add_argument("--" + option, required=True, type=Path)
    args = parser.parse_args()
    run(27, args.baseline_jar, args.gdx)
    run(28, args.jar, args.gdx)
