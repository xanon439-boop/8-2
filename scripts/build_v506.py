#!/usr/bin/env python3
"""v506: add terrain props and hourly march overlays to v503."""
from pathlib import Path
from tempfile import TemporaryDirectory

import build_v502
import build_v503

version = "v506"
base = build_v503.base


def sources(root):
    files = {Path(p).name: p for p in build_v503.sources(root)}
    folder = Path(__file__).resolve().parents[1] / "src" / "v506-hoi4world"
    for name in ("Hoi4HourlyMarch506.java", "Hoi4TerrainProps506.java"):
        files[name] = folder / name
    return list(files.values())


def insert_hooks(path, signature, anchor, hooks):
    lines = path.read_bytes().decode("utf-8").splitlines(keepends=True)
    starts = [i for i, line in enumerate(lines)
              if line.startswith(".method ") and line.rstrip().endswith(" " + signature)]
    if len(starts) != 1:
        raise ValueError(f"{path}: expected one {signature}")
    start = starts[0]
    end = next(i for i in range(start + 1, len(lines)) if lines[i].strip() == ".end method")
    body = [line.strip() for line in lines[start:end]]
    if body.count(anchor) != 1:
        raise ValueError(f"{path}: expected one {anchor}")
    pos = start + body.index(anchor)
    indent = lines[pos][:len(lines[pos]) - len(lines[pos].lstrip())]
    newline = "\r\n" if lines[pos].endswith("\r\n") else "\n"
    changed = False
    for hook in hooks:
        pos += 1
        if hook in body:
            if body.count(hook) != 1 or lines[pos].strip() != hook:
                raise ValueError(f"{path}: duplicate or misplaced {hook}")
            continue
        lines.insert(pos, indent + hook + newline)
        changed = True
    if changed:
        path.write_bytes("".join(lines).encode("utf-8"))


def patch_roster_country(path, signatures):
    lines = path.read_bytes().decode("utf-8").splitlines(keepends=True)
    prefix = "invoke-static {}, " + base.P
    old = prefix + "FrontRoster;->country()I"
    new = prefix + "ClausewitzEngine399s50;->hudRosterCountry()I"
    changed = False
    for signature in signatures:
        starts = [i for i, line in enumerate(lines)
                  if line.startswith(".method ") and line.rstrip().endswith(" " + signature)]
        if len(starts) != 1:
            raise ValueError(f"{path}: expected one {signature}")
        start = starts[0]
        end = next(i for i in range(start + 1, len(lines)) if lines[i].strip() == ".end method")
        body = [line.strip() for line in lines[start:end]]
        if new in body:
            continue
        if body.count(old) != 1:
            raise ValueError(f"{path}: expected one roster country call in {signature}")
        pos = start + body.index(old)
        lines[pos] = lines[pos].replace(old, new)
        changed = True
    if changed:
        path.write_bytes("".join(lines).encode("utf-8"))


def overlay(work_dir):
    build_v503.overlay(work_dir)
    folder = Path(work_dir) / base.PKG
    batch = "(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;)V"
    draw = "invoke-static {p0}, " + base.P
    dispose = "invoke-static {}, " + base.P
    insert_hooks(folder / "Game_Render.smali", "draw" + batch,
                 draw + "Light397;->draw" + batch, [
                     draw + "Hoi4TerrainProps506;->draw" + batch,
                     draw + "Hoi4HourlyMarch506;->drawLinearMarchOverlay" + batch,
                 ])
    insert_hooks(folder / "AoCGame.smali", "dispose()V",
                 dispose + "Relief394;->dispose()V",
                 [dispose + "Hoi4TerrainProps506;->dispose()V"])
    patch_roster_country(folder / "ArmyDesk.smali", ["active()Z"])
    patch_roster_country(folder / "Army379.smali", [
        "showing()Z", "layout()Z", "strip" + batch, "state()" + base.P + "DivisionModel$State;",
    ])
    build_v502.verify_smali_integrity(work_dir)


if __name__ == "__main__":
    with TemporaryDirectory(prefix=version + "-") as d:
        base.prev.old.prev.prev.old.s34.build(
            version, list(sources(Path(d))), overlay, __doc__, base.prev.old.prev.api,
        )
