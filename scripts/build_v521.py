#!/usr/bin/env python3
"""v521: label-based top bar icons with native fallback."""
import argparse
import hashlib
import re
from pathlib import Path
from tempfile import TemporaryDirectory

import build_v520

version = "v521"
base = build_v520.base
sources = build_v520.sources

BATCH = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"
LABEL = "Ljava/lang/String;"
TAB = f".method static tab({BATCH}IIIILcom/badlogic/gdx/graphics/Color;{LABEL})V"
HOOK = base.P + f"HudSkin399s43;->drawTopEntryIconByLabel({BATCH}{LABEL}IIII)Z"
DONE = ":v521_icon_done"
DRAW = "    invoke-virtual/range {v0 .. v5}, " + base.P + f"Image;->draw({BATCH}IIII)V"


def block_for(nl, patched=True):
    # v1 is screen top Y. Only native Image.draw needs the height bias.
    top = (nl * 2).join([
        "    sub-int v1, v8, v9",
        "    .line 54" + nl + "    div-int/2addr v1, v12",
        "    add-int v1, p2, v1",
    ])
    if patched:
        top += nl + "    move/from16 v21, v1"
    args = (nl * 2).join([
        top,
        "    invoke-virtual {v0}, " + base.P + "Image;->getHeight()I",
        "    move-result v2",
        "    sub-int v3, v1, v2",
        "    move-object/from16 v1, p0",
        "    move/from16 v2, v17",
        "    move v4, v9",
        "    move v5, v9",
    ]) + nl * 2
    if not patched:
        return args + DRAW
    # Private scratch locals: the native receiver and all five arguments stay live.
    return args + nl.join([
        "    move-object/from16 v18, v1",
        "    move-object/from16 v19, p6",
        "    move/from16 v20, v2",
        "    move/from16 v22, v4",
        "    move/from16 v23, v5",
        "    invoke-static/range {v18 .. v23}, " + HOOK,
        "    move-result v18",
        "    if-nez v18, " + DONE,
        DRAW,
        "    " + DONE,
    ])


def patch_text(text):
    nl = "\r\n" if "\r\n" in text else "\n"
    delegate = "invoke-static {p0}, " + base.P + f"Ops330;->icon({LABEL})I"
    if text.count(delegate) != 1 or text.count(TAB) != 1:
        raise ValueError("CommandHud326: missing or ambiguous icon delegate/tab")
    begin = text.index(TAB)
    end = text.index(nl + ".end method", begin)
    body = text[begin:end]
    lookup = base.P + f"CommandHud326;->icon({LABEL})I"
    if (body.count("Image;->draw(" + BATCH + "IIII)V") != 1
            or body.splitlines().count(DRAW) != 1 or body.count(lookup) != 1
            or not body.index("move-object/from16 v10, p6") < body.index(lookup) < body.index(DRAW)):
        raise ValueError("tab: expected one icon lookup followed by one Image.draw")
    block = block_for(nl)
    native = block_for(nl, patched=False)
    old = TAB + nl + "    .registers 25" + nl
    new = TAB + nl + "    .registers 31" + nl
    if HOOK in text or DONE in text:
        if (text.count(HOOK) != 1 or text.count(DONE) != 2
                or block not in body or not body.startswith(new)):
            raise ValueError("tab: inconsistent v521 hook")
        body = body.replace(block, native, 1).replace(new, old, 1)
    if body.count(nl + native + nl) != 1:
        raise ValueError("tab: unexpected icon Y calculation or Image.draw arguments")
    # All parameters were already above v15. Moving them six slots keeps
    # their instruction widths valid, provided there are no numeric aliases.
    if not body.startswith(old) or re.search(r"\bv(?:1[89]|[2-9]\d|\d{3,})\b", body):
        raise ValueError("tab: unexpected register layout")
    if re.search(r"(?m)^[ \t]*\S+[ \t]+p6\b", body[:body.index(DRAW)]):
        raise ValueError("tab: possible label parameter reuse")
    patched = body.replace(old, new, 1).replace(native, block, 1)
    return text[:begin] + patched + text[end:]


def patch_hud(path):
    original = path.read_bytes().decode("utf-8")
    patched = patch_text(original)
    if patched != original:
        path.write_bytes(patched.encode("utf-8"))


def patch_smali_tree(smali_root):
    build_v520.patch_smali_tree(smali_root)
    patch_hud(Path(smali_root) / base.PKG / "CommandHud326.smali")
    build_v520.build_v502.verify_smali_integrity(smali_root)


overlay = patch_smali_tree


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
