#!/usr/bin/env python3
"""v514: adaptive political colors and gradient borders."""
import argparse
import hashlib
from pathlib import Path
from tempfile import TemporaryDirectory

import build_v502
import build_v513

version = "v514"
base = build_v513.base
BATCH = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"


def sources(root):
    style = Path(__file__).resolve().parents[1] / "src/v506-hoi4world/Hoi4MapStyle514.java"
    return [*build_v513.sources(root), style]


def patch_method(path, header, replacement):
    original = path.read_bytes()
    lines = original.decode("utf-8").splitlines(keepends=True)
    starts = [i for i, line in enumerate(lines) if line.rstrip() == header]
    if len(starts) != 1:
        raise ValueError(f"{path}: expected one {header}")
    start = starts[0] + 1
    for end in range(start, len(lines)):
        if lines[end].startswith(".method "):
            raise ValueError(f"{path}: nested method after {header}")
        if lines[end].strip() == ".end method":
            break
    else:
        raise ValueError(f"{path}: unterminated {header}")
    newline = "\r\n" if lines[start - 1].endswith("\r\n") else "\n"
    lines[start:end] = replacement(lines[start:end], newline)
    patched = "".join(lines).encode("utf-8")
    if patched != original:
        path.write_bytes(patched)


def color_body(body, newline):
    call = "invoke-static {p1, p2, p3}, " + base.P + "Hoi4MapStyle514;->applyCivColor(" + BATCH + "IF)V"
    return ["    " + line + newline for line in (".registers 4", call, "return-void")]


def border_body(body, newline):
    draw = "invoke-static {p0}, " + base.P
    anchor = draw + "Relief394;->draw(" + BATCH + ")V"
    hook = draw + "Hoi4MapStyle514;->drawGradientBorders(" + BATCH + ")V"
    instructions = [line.strip() for line in body]
    if instructions.count(anchor) != 1:
        raise ValueError("Expected one Relief394.draw in Game_Render.draw")
    pos = instructions.index(anchor)
    if hook in instructions:
        if instructions.count(hook) != 1 or instructions.index(hook) != pos - 1:
            raise ValueError("Duplicate or misplaced gradient border hook")
    else:
        body.insert(pos, "    " + hook + newline)
    return body


def overlay(work_dir):
    build_v513.overlay(work_dir)
    folder = Path(work_dir) / base.PKG
    patch_method(folder / "Province.smali",
                 ".method public final setCivilizationProvinceColor(" + BATCH + "IF)V", color_body)
    patch_method(folder / "Game_Render.smali",
                 ".method protected static draw(" + BATCH + ")V", border_body)
    build_v502.verify_smali_integrity(work_dir)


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
