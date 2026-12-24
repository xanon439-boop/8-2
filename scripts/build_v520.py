#!/usr/bin/env python3
"""v520: combat snapshots and unified mobile box selection."""
import argparse
import hashlib
from pathlib import Path
from tempfile import TemporaryDirectory

import build_v502
import build_v515
import build_v518
import build_v519 as prev

version = "v520"
base = prev.base
FIELD = base.P + "FieldTouch;->"
READY = FIELD + "boxReady:Z"
TOGGLE = "invoke-static {}, " + build_v518.H + "->toggleBoxSelect()V"


def sources(gen):
    folder = Path(__file__).resolve().parents[1] / "src/v500-hoi4engine"
    return [*prev.sources(gen), folder / "Hoi4CombatSnapshot520.java"]


def check_touch(body, name):
    # v399s25 expands up's register file. Anchor on the tracking read instead.
    lines = [line.strip() for line in body
             if line.strip() and not line.lstrip().startswith((".line ", "#"))]
    hook = build_v518.guard(name, "p0, p1", "onField" + name.title() + "(II)Z")
    tracking = "sget-boolean v0, " + FIELD + "tracking:Z"
    branch = []
    if name == "up":
        branch.append("const/4 v1, 0x0")
    branch.append("if-nez v0, :cond_6")
    if lines.count(tracking) != 1 or lines.count(hook[0]) != 1 or lines.count(hook[-1]) != 1:
        raise ValueError(f"FieldTouch.{name}: missing or ambiguous guard or tracking read")
    start = lines.index(hook[0])
    read = lines.index(tracking)
    if (start >= read or lines[start:read] != hook
            or lines[read + 1:read + 1 + len(branch)] != branch):
        raise ValueError(f"FieldTouch.{name}: expected one v518 guard before tracking")


def edit_move(body, newline):
    check_touch(body, "move")
    return body


def edit_menu(body, newline):
    return build_v515.splice(
        body, newline, [":pswitch_6"],
        ["invoke-static {}, " + base.P + "ProvinceBox389;->toggle()V"],
        ["return-void", ":pswitch_a"],
        [TOGGLE, "const/4 v0, 0x0", "sput-boolean v0, " + READY],
    )


def edit_up(body, newline):
    check_touch(body, "up")
    # v1 is the same false value used by the adjacent armyTarget reset.
    before = [
        ":cond_57", "const/4 p0, 0x3", "if-ne v0, p0, :cond_74",
        "invoke-static {}, " + FIELD + "canBox()Z", "move-result p0",
        "if-eqz p0, :cond_74", "invoke-static {}, " + base.P + "ArmyAllocation;->cancel()V",
        "sput-boolean v1, " + FIELD + "armyTarget:Z",
    ]
    old = [
        "sget-boolean p0, " + READY, "xor-int/2addr p0, v2",
        "sput-boolean p0, " + READY, "sget-boolean p0, " + READY,
        "if-eqz p0, :cond_7f",
        r'const-string p0, "\u62d6\u52a8\u5730\u56fe\u6846\u9009\u9646\u519b\u5e08\uff0c\u677e\u624b\u786e\u8ba4"',
        "invoke-static {p0}, " + FIELD + "note(Ljava/lang/String;)V",
    ]
    return build_v515.splice(body, newline, before, old, ["goto :goto_7f", ":cond_74"],
                             [TOGGLE, "sput-boolean v1, " + READY])


def patch_smali_tree(smali_root):
    prev.overlay(smali_root)
    folder = Path(smali_root) / base.PKG
    patch = build_v515.build_v514.patch_method
    field = folder / "FieldTouch.smali"
    patch(field, ".method static move(II)Z", edit_move)
    patch(folder / "Menu_InGame_ProvinceAction.smali",
          ".method protected final actionElement(I)V", edit_menu)
    patch(field, ".method static up(II)Z", edit_up)
    build_v502.verify_smali_integrity(smali_root)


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
