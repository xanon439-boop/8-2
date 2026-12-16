"""Replay live panels, battle reports, balance and front-line figures on an s29 DEX export."""
import argparse
import os
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory

from test_v399s26_combat import HERE, JAVA, JAVAC, PACKAGE
from test_v399s27_campaign import replace_once

PROBES = ("PanelProbe", "FiguresProbe", "BalanceProbe", "StatusProbe")


def fixtures(work):
    # Keep the native map-tap, spectator reload, wide battle and finished-report checks.
    source = (HERE / "v399s27/BubbleProbe.java").read_text(encoding="utf-8")
    for marker, replacement in (
        ('standard("Inf", 0, 6)', 'standard("Inf", 9, 0)'),
        ('patched = args[0].equals("27");', 'patched = true;'),
        ('desk.country == 1 ? 14 : 13', 'desk.country == 1 ? 16 : 15'),
        ('assert panel.getMenuElementsSize() >= 8;', 'PanelProbe.check(panel);'),
        ('UiLayout.labels.contains("进攻方优势 64%")', 'UiLayout.labels.contains(PanelProbe.title(desk))'),
    ):
        source = replace_once(source, marker, replacement)
    if source.count("d.men = 6000;") != 2:
        raise AssertionError("Both infantry rosters must start at full strength")
    source = source.replace("d.men = 6000;", "d.men = d.template.manpower();")
    # RestoreBattles now reconstructs the live rating. Keep the initial 64/36
    # player checks on the original 63.6 record and the literal 35% report.
    source = source.replace('draw("64");', 'draw(PanelProbe.rating());')
    # Preserve row geometry so the native Tile.drawButtonBG runs unchanged.
    host = (HERE / "v399s27/bubble_host.java").read_text(encoding="utf-8")
    host = replace_once(host, "class FieldTouch {", """class FieldTouch {
    static Set<Long> locked(DivisionModel.State s) { return Collections.emptySet(); }""")
    host = replace_once(host, "BubbleProbe.verifyRoute(false);", """if (StatusProbe.inReport) {
            boolean found = false;
            for (StackTraceElement frame : Thread.currentThread().getStackTrace())
                if (frame.getClassName().endsWith(".CampaignOps") && frame.getMethodName().equals("battle"))
                    found = true;
            assert found;
        } else BubbleProbe.verifyRoute(false);""")
    host = replace_once(host, "boolean clickable;", """boolean clickable;
    int x, y, w, h;
    int getPosX() { return x; }
    int getPosY() { return y; }
    int getWidth() { return w; }
    int getHeight() { return h; }""")
    host = replace_once(host, "label = s; action = r;",
                        "label = s; action = r; this.x = x; this.y = y; this.w = w; this.h = h;")
    (work / "bubble_host.java").write_text(host, encoding="utf-8")
    probe = work / "BubbleProbe.java"
    probe.write_text(source, encoding="utf-8")
    return probe


def run(jar, gdx, work):
    cp = os.pathsep.join(map(str, (work, jar, gdx)))
    compile_host = [JAVAC, "--release", "8", "-encoding", "UTF-8", "-cp", cp, "-d", work]
    base = (HERE / "v399s26/bubble_host.java").read_text(encoding="utf-8")
    shared = work / "shared_host.java"
    shared.write_text(replace_once(base, "class SeaMap {", """class SeaMap {
    static String place(int id) { return "Town" + id; }"""), encoding="utf-8")
    subprocess.run([*compile_host, shared], check=True, timeout=60)
    keep = {"BubbleBatch", "WarRoomTheme", "UiPolish399b", "Game_Calendar",
            "AoCMap", "Map_Coordinates", "SeaMap", "SeaAreas", "OccMap340", "ResourceMap",
            "MenuManager", "Quick398t", "MapRail", "Touch397s"}
    for path in work.rglob("*.class"):
        if path.stem not in keep:
            path.unlink()
    probes = [HERE / "v399s29" / (name + ".java") for name in PROBES]
    subprocess.run([*compile_host, work / "bubble_host.java", fixtures(work), *probes],
                   check=True, timeout=60)
    output = []
    for name in PROBES:
        result = subprocess.check_output([JAVA, "-ea", "-Xverify:all", "-Dfile.encoding=UTF-8",
                                          "-cp", cp, PACKAGE + name], encoding="utf-8", timeout=60)
        print(result, end="")
        output.append(result)
    return "".join(output)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for option in ("jar", "gdx", "output"):
        parser.add_argument("--" + option, type=Path, required=True)
    args = parser.parse_args()
    with TemporaryDirectory() as folder:
        log = run(args.jar, args.gdx, Path(folder))
    args.output.parent.mkdir(parents=True, exist_ok=True)
    with args.output.open("x", encoding="utf-8") as stream:
        stream.write(log)
