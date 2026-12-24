#!/usr/bin/env python3
"""v503: keep HUD display checks independent of midnight input locks."""
import re
from pathlib import Path
from tempfile import TemporaryDirectory

import build_v501
import build_v502

version = "v503"
sources = build_v502.sources
base = build_v502.base


def patch_method(folder, owner, method):
    path = folder / (owner + ".smali")
    if not path.is_file():
        raise ValueError(f"Missing {path}")
    text = path.read_bytes().decode("utf-8")
    pattern = rf"(?ms)^\.method [^\n]* {method}\(\)Z\r?\n(?:(?!^\.method ).)*?^\.end method"
    matches = list(re.finditer(pattern, text))
    if len(matches) != 1:
        raise ValueError(f"{path}: expected one {method}()Z")
    match = matches[0]
    body = match[0]
    if owner == "MapRail":
        old = "FrontRoster;->country()I"
        new = "ClausewitzEngine399s50;->hudRosterCountry()I"
        # The other four identical branches guard game, manager, country and view.
        turn = (r"(?m)^([ \t]*iget v0, p0, " + re.escape(base.P) + r"MapRail;->turn:I\s+"
                r"invoke-static \{\}, " + re.escape(base.P) + r"Game_Calendar;->currentTurn\(\)I\s+"
                r"move-result v1\s+)(?:if-ne v0, v1, :cond_28|nop)(?=\r?$)")
        body, count = re.subn(turn, r"\g<1>nop", body)
        if count != 1:
            raise ValueError(f"{path}: expected one turn comparison or patched nop")
    else:
        old = "DivisionTouch;->inputReady()Z"
        new = "ClausewitzEngine399s50;->isHudDisplayReady()Z"

    prefix = "invoke-static {}, " + base.P
    call = (r"(?m)^([ \t]*" + re.escape(prefix) + r")(?:"
            + re.escape(old) + "|" + re.escape(new) + r")(?=\r?$)")
    body, count = re.subn(call, r"\g<1>" + new, body)
    if count != 1:
        raise ValueError(f"{path}: expected one {old} or {new} in {method}()Z")
    if body != match[0]:
        path.write_bytes((text[:match.start()] + body + text[match.end():]).encode("utf-8"))


def overlay(work_dir):
    build_v501.overlay(work_dir)
    folder = Path(work_dir) / base.PKG
    patch_method(folder, "MapRail", "current")
    patch_method(folder, "ArmyDesk", "active")
    patch_method(folder, "TopMetrics399s19", "ready")
    patch_method(folder, "ProductionDesk", "railVisible")
    build_v502.verify_smali_integrity(work_dir)


if __name__ == "__main__":
    with TemporaryDirectory(prefix=version + "-") as d:
        base.prev.old.prev.prev.old.s34.build(
            version, list(sources(Path(d))), overlay, __doc__, base.prev.old.prev.api,
        )
