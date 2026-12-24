#!/usr/bin/env python3
"""v518: mobile commands and tactical HUD."""
import argparse
import hashlib
from pathlib import Path
from tempfile import TemporaryDirectory

import build_v502
import build_v515
import build_v516

version = "v518"
base = build_v516.base
P = base.P
H = P + "Hoi4MobileCmd517;"
B = build_v515.BATCH
TOUCH = P + "Map_TouchManager;II"


def sources(root):
    folder = Path(__file__).resolve().parents[1] / "src/v506-hoi4world"
    return [*build_v516.sources(root), folder / "Hoi4MobileCmd517.java",
            folder / "Hoi4TacticalHud517.java", folder / "Hoi4ArmyQuick517.java"]


def guard(name, args, callback, result="return v0"):
    label = ":v518_" + name + "_fall"
    return ["invoke-static {" + args + "}, " + H + "->" + callback,
            "move-result v0", "if-eqz v0, " + label, result, label]


def hooks():
    yield ("FieldTouch", "static down(" + TOUCH + ")Z",
           ([":cond_35"], ["sget-boolean v0, " + P + "FieldTouch;->boxReady:Z"]),
           guard("down", "p0, p1, p2", "onFieldDown(" + TOUCH + ")Z"))
    for name in ("move", "up"):
        yield ("FieldTouch", "static " + name + "(II)Z",
               ([], ["sget-boolean v0, " + P + "FieldTouch;->tracking:Z",
                     "if-nez v0, :cond_6" if name == "move" else "const/4 v1, 0x0"]),
               guard(name, "p0, p1", "onField" + name.title() + "(II)Z"))
    yield ("FieldTouch", "static draw(" + B + ")V",
           (["invoke-static/range {p0 .. p0}, " + P + "SeaAreas;->draw(" + B + ")V"],
            [":try_end_22d"]),
           ["invoke-static/range {p0 .. p0}, " + H + "->drawMapOverlay(" + B + ")V"])
    yield ("Touch304", "static tapOrder()Z",
           ([], ["invoke-static {}, " + P + "Vol343;->active()Z", "move-result v0"]),
           guard("tap", "", "onSingleTapOrder()Z"))
    yield ("FormationDockUi", "private static createFromDock()V",
           ([".registers 2"], ["invoke-static {}, " + P + "ClausewitzEngine399s50;->hudRosterCountry()I",
                               "move-result v0"]),
           guard("create", "", "onCreateFromDock()Z", "return-void"))
    yield ("FormationDockUi", "private static tapArmyCard(J)V",
           ([".registers 6"], ["const-wide/16 v0, 0x0", "cmp-long v2, p0, v0"]),
           guard("card", "p0, p1", "onTapArmyCard(J)Z", "return-void"))
    yield ("AoCGame", "public resume()V",
           (["invoke-static {}, " + P + "Hoi4HourlyMarch506;->invalidateGl()V"], ["return-void"]),
           ["invoke-static {}, " + H + "->invalidateGl()V"])


def edit_hook(anchor, hook, prepare):
    def edit(body, newline):
        lines = [line.strip() for line in body]
        present = hook[0] in lines
        if len(hook) > 1 and lines.count(hook[-1]) != int(present):
            raise ValueError("Conflicting fallback label: " + hook[-1])
        if prepare and not present:
            return body
        before, after = anchor
        build_v515.splice(body, newline, before, [], after, hook)
        if prepare:
            start = lines.index(hook[0])
            indices = [i for i in range(start, len(lines)) if lines[i]]
            for i in reversed(indices[:len(hook)]):
                del body[i]
        return body
    return edit


def overlay(smali_root):
    folder = Path(smali_root) / base.PKG
    patch = build_v515.build_v514.patch_method
    # Restore adjacency required by v515 resume_body and earlier touch patches.
    for prepare in (True, False):
        if not prepare:
            build_v516.overlay(smali_root)
        for filename, signature, anchor, hook in hooks():
            path = folder / (filename + ".smali")
            if prepare and (not path.exists() or H.encode() not in path.read_bytes()):
                continue
            patch(path, ".method " + signature, edit_hook(anchor, hook, prepare))
    build_v502.verify_smali_integrity(smali_root)


def main():
    # Mirror the shared builder's output option without consuming its arguments.
    parser = argparse.ArgumentParser(add_help=False)
    parser.add_argument("--output", type=Path,
                        default=Path(__file__).resolve().parents[1] / "release" / version / "classes.dex")
    args, _ = parser.parse_known_args()
    dex = args.output.resolve()
    sums = dex.with_name("SHA256SUMS.txt")
    if dex == sums:
        parser.error("DEX output conflicts with SHA256SUMS.txt")
    with TemporaryDirectory(prefix=version + "-") as d:
        base.prev.old.prev.prev.old.s34.build(
            version, list(sources(Path(d))), overlay, __doc__, base.prev.old.prev.api,
        )
    digest = hashlib.sha256(dex.read_bytes()).hexdigest()
    sums.write_bytes(f"{digest}  {dex.name}\n".encode("utf-8"))


if __name__ == "__main__":
    main()
