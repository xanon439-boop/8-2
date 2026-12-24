#!/usr/bin/env python3
"""v519: province-aware combat damage and HUD GL invalidation."""
import argparse
import hashlib
from pathlib import Path
from tempfile import TemporaryDirectory

import build_v502
import build_v518 as prev

version = "v519"
base = prev.base
WAR = base.P + "HourlyWarfare399s60;"
OLD_HIT = "invoke-static/range {p3 .. p4}, " + WAR + "->scaleCombatHit(D)D"
LEGACY_HIT = "invoke-static/range {p2 .. p4}, " + WAR + "->scaleCombatHitInProvince(ID)D"
NEW_HIT = ("invoke-static/range {p0 .. p4}, " + WAR + "->scaleCombatHitForHit("
           + base.P + "Daily398t$Hit;Ljava/util/List;ID)D")
RESUME = (["invoke-static {}, " + prev.H + "->invalidateGl()V"], ["return-void"])
HUD = "invoke-static {}, " + base.P + "HudSkin399s43;->invalidateGl()V"


def sources(gen):
    folder = Path(__file__).resolve().parents[1] / "src/v500-hoi4engine"
    return [*prev.sources(gen), folder / "Hoi4LandBattle500.java"]


def edit_hit(prepare):
    def edit(body, newline):
        lines = [line.strip() for line in body]
        if prepare and NEW_HIT not in lines and LEGACY_HIT not in lines:
            return body
        if sum(lines.count(call) for call in (OLD_HIT, LEGACY_HIT, NEW_HIT)) != 1:
            raise ValueError("Missing or ambiguous combat hit scale")
        old, new = (NEW_HIT, OLD_HIT) if prepare else (OLD_HIT, NEW_HIT)
        if LEGACY_HIT in lines:
            old = LEGACY_HIT
        return prev.build_v515.splice(body, newline, [".end annotation"], [old],
                                      ["move-result-wide p3"], [new])
    return edit


def overlay(smali_root):
    folder = Path(smali_root) / base.PKG
    patch = prev.build_v515.build_v514.patch_method
    # Restore s60's scale call and v518's adjacent resume instructions on replay.
    for prepare in (True, False):
        if not prepare:
            prev.overlay(smali_root)
        for name, signature, marker, edit in (
            ("Daily398t$Hit", "apply(Ljava/util/List;ID)V", WAR + "->scaleCombatHit", edit_hit(prepare)),
            ("AoCGame", "public resume()V", HUD, prev.edit_hook(RESUME, [HUD], prepare)),
        ):
            path = folder / (name + ".smali")
            if prepare and (not path.exists() or marker.encode() not in path.read_bytes()):
                continue
            patch(path, ".method " + signature, edit)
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
