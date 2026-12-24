#!/usr/bin/env python3
"""v522: narrow top tabs, safe box selection and sound cleanup."""
import argparse
import hashlib
import re
from pathlib import Path
from tempfile import TemporaryDirectory

import build_v521

version = "v522"
base = build_v521.base
sources = build_v521.sources
P = base.P


def unique(pattern, text, name):
    hits = list(re.finditer(pattern, text, re.MULTILINE))
    if len(hits) != 1:
        raise ValueError(f"{name}: expected one anchor, found {len(hits)}")
    return hits[0]


def patch_field(text):
    label = ":v522_box_allowed"
    hit = unique(
        r"^    const/4 p0, 0x3\s+if-ne v0, p0, (?P<other>:\w+)\s+"
        + re.escape("invoke-static {}, " + P + "FieldTouch;->canBox()Z")
        + r"\s+move-result p0\s+(?P<guard>if-eqz p0, (?P=other)|"
        r"if-nez p0, :v522_box_allowed\s+return v2\s+:v522_box_allowed)\s+"
        + re.escape("invoke-static {}, " + P + "ArmyAllocation;->cancel()V"),
        text, "FieldTouch button 3")
    if text.count(label) != (2 if label in hit["guard"] else 0):
        raise ValueError("FieldTouch: conflicting box label")
    if label in hit["guard"]:
        return text
    return (text[:hit.start("guard")] + f"if-nez p0, {label}\n    return v2\n    {label}"
            + text[hit.end("guard"):])


def patch_hud(text):
    start = unique("^" + re.escape(build_v521.TAB) + "$", text, "tab").start()
    end = text.index("\n.end method", start)
    body = text[start:end]
    hit = unique(
        r"^    move-result v16\s+if-nez v11, (?P<skip>:\w+)\s+"
        r"if-lez v9, (?P=skip)\s+add-int v0, v16, v9\s+"
        r"mul-int/lit8 v1, v13, 0x(?P<factor>[13])\s+"
        r"add-int/2addr v0, v1\s+if-lt v7, v0, (?P=skip)\s+"
        r"sub-int v0, v7, v9\s+sub-int/2addr v0, v13\s+sub-int v0, v0, v16$",
        body, "tab width")
    # Keep native null fallback: getHeight() dereferences v0 before the label hook.
    if body.count(build_v521.HOOK) != 1 or body.index(build_v521.HOOK) < hit.end():
        raise ValueError("tab: missing or misplaced v521 hook")
    pos = start + hit.start("factor")
    return text[:pos] + "1" + text[pos + 1:]


def patch_game(text):
    start = unique(r"^\.method public dispose\(\)V$", text, "AoCGame.dispose").start()
    end = text.index("\n.end method", start)
    hud = "    invoke-static {}, " + P + "HudSkin399s43;->dispose()V"
    sound = "    invoke-static {}, " + P + "Hoi4Sound515;->dispose()V"
    body = text[start:end]
    hit = unique("^" + re.escape(hud) + "$", body, "HUD dispose")
    if "Hoi4Sound515;->dispose(" in body:
        if body.count("Hoi4Sound515;->dispose(") != 1 or not body[hit.end():].startswith("\n" + sound + "\n"):
            raise ValueError("AoCGame: inconsistent sound cleanup")
        return text
    pos = start + hit.end()
    return text[:pos] + "\n" + sound + text[pos:]


def patch_hit(text):
    start = unique(r"^\.method apply\(Ljava/util/List;ID\)V$", text, "Daily398t$Hit.apply").end()
    end = text.index("\n.end method", start)
    body = text[start:end]
    call = ("    invoke-static/range {v3 .. v15}, " + P
            + "DivisionCombat;->casualties(Ljava/util/List;IIIDDDDZ)V")
    hook = ("    invoke-static/range {p0 .. p2}, " + P
            + "HourlyWarfare399s60;->markCombatHitApplied(" + P + "Daily398t$Hit;Ljava/util/List;I)V")
    hit = unique("^" + re.escape(call) + "$", body, "Hit.apply casualties")
    tail = "\n\n    .line 68\n    return-void"
    if "->markCombatHitApplied(" in text:
        if text.count("->markCombatHitApplied(") != 1 or body[hit.end():] != "\n" + hook + tail:
            raise ValueError("Hit.apply: inconsistent combat hit hook")
        return text
    if body[hit.end():] != tail:
        raise ValueError("Hit.apply: unexpected casualties tail")
    pos = start + hit.end()
    return text[:pos] + "\n" + hook + text[pos:]


def patch_smali_tree(smali):
    build_v521.patch_smali_tree(smali)
    # P0-10: v521 recordCapacity([Ljava/util/Map;IIJ)V filters nonpositive
    # p3:p4 and boxes the original long for Map.merge. This does not establish
    # the caller's multiplier. Do not risk applying a second x2 at the sink.
    root = Path(smali) / base.PKG
    changes = {}
    for name, patch in (("FieldTouch", patch_field), ("CommandHud326", patch_hud),
                        ("AoCGame", patch_game), ("Daily398t$Hit", patch_hit)):
        path = root / (name + ".smali")
        raw = path.read_bytes().decode("utf-8")
        nl = "\r\n" if "\r\n" in raw else "\n"
        original = raw.replace(nl, "\n")
        patched = patch(original)
        if patch(patched) != patched:
            raise ValueError(f"{name}: non-idempotent v522 patch")
        if patched != original:
            changes[path] = patched.replace("\n", nl).encode("utf-8")
    for path, data in changes.items():
        path.write_bytes(data)
    build_v521.build_v520.build_v502.verify_smali_integrity(smali)


overlay = patch_smali_tree


def main():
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
