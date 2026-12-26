#!/usr/bin/env python3
"""v539: state tracking, waypoints, state cards and map overlay guards."""
import argparse
import hashlib
import re
from pathlib import Path
from tempfile import TemporaryDirectory
from unittest.mock import patch

import build_v538 as prev

version = "v539"
base = prev.base
P = "Lage/of/civilizations2/jakowski/lukasz/"
SB = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"
PLAN = P + "BattlePlans$Plan;"
PROVINCE = P + "Province;"
SRC = Path(__file__).resolve().parents[1] / "src"
TURN_PERF = SRC / "v399s15-complete/TurnPerf399s15.java"


def sources(root):
    return [
        *prev.sources(root),
        TURN_PERF,
        SRC / "v500-hoi4engine/Hoi4State539.java",
        SRC / "v506-hoi4world/Hoi4Waypoint539.java",
        SRC / "v506-hoi4world/Hoi4StateCard539.java",
    ]


def _one(text, pattern, name):
    matches = list(re.finditer(pattern, text, re.M))
    if len(matches) != 1:
        raise ValueError(f"v539 expected one {name}, found {len(matches)}")
    return matches[0]


def _insert(text, sig, before, guard, after, target=None):
    method = _one(text, r"^\.method " + re.escape(sig) + r"\n[\s\S]*?^\.end method$", sig)
    body = method[0]
    if target:
        _one(body, target, sig + " branch target")
    # Match the same instructions on a second pass, including the entire guard.
    block = "\n" + "\n".join("    " + line for line in guard)
    anchor = _one(body, before + "(?P<guard>" + re.escape(block) + r")?(?=\s+" + after + ")",
                  sig + " anchor")
    if anchor["guard"]:
        return text
    pos = method.start() + anchor.end()
    return text[:pos] + block + text[pos:]


def patch_counters(text):
    # v5 is the box top. v6 is overwritten by the width index on fallthrough.
    return _insert(
        text, f"static drawSelection({SB}ILjava/util/Set;)V",
        r"^    add-int/lit8 v5, v2, 0x1\s+aget v5, v0, v5$",
        (f"invoke-static {{}}, {P}HudRoot399s43;->topHudSafeBottom()I",
         "move-result v6", "if-lt v5, v6, :goto_4f"),
        r"add-int/lit8 v6, v2, 0x2$",
        r"^    :goto_4f\s+add-int/lit8 v2, v2, 0x6$",
    )


def patch_game(text):
    # A static wrapper keeps the original registers and instruction width.
    # DivisionMap.drawOrders and all other rendering stay on their original paths.
    line = P + "MoveUnits_Line;"
    draw = f"{line}->drawLine({SB}F)V"
    wrapper = f"drawLegacyArrow539({line}{SB}F)V"
    target = f"{P}Game;->{wrapper}"
    helper = f""".method private static {wrapper}
    .locals 1

    invoke-static {{}}, {P}Hoi4HourlyMarch506;->suppressLegacyArrows()Z
    move-result v0
    if-nez v0, :skip_arrow
    invoke-virtual {{p0, p1, p2}}, {draw}

    :skip_arrow
    return-void
.end method"""
    call = re.compile(r"^    invoke-virtual (\{v\d+, p1, p2\}), " + re.escape(draw) + "$", re.M)
    for name, minimum in (("drawMoveUnits", 6), ("drawMoveUnits_CurrentMove", 8)):
        sig = f"public final {name}({SB}F)V"
        method = _one(text, r"^\.method " + re.escape(sig) + r"\n[\s\S]*?^\.end method$", sig)
        body = call.sub(r"    invoke-static \1, " + target, method[0])
        if body.count(target) < minimum or line + "->drawLine(" in body:
            raise ValueError(f"v539 unexpected legacy arrow calls in {name}")
        text = text[:method.start()] + body + text[method.end():]
    if helper in text:
        return text
    if ".method private static " + wrapper in text:
        raise ValueError("v539 conflicting legacy arrow helper")
    return text.rstrip("\n") + "\n\n" + helper + "\n"


def patch_battle_plans(text):
    # Reuse the draft-front label. Both branches still run the front renderer.
    return _insert(
        text, f"static drawPlan({SB}{PLAN}FZ)V",
        rf"^    iget-object v4, v0, {re.escape(PLAN)}->units:Ljava/util/List;\s+"
        r"invoke-interface \{v4\}, Ljava/util/List;->size\(\)I\s+move-result v4$",
        ("if-eqz v4, :cond_ce",),
        r"invoke-virtual \{v3, v4\}, Ljava/lang/StringBuilder;->append\(I\)Ljava/lang/StringBuilder;$",
        r'^    :cond_ce\s+const-string v2, "\\u8349\\u7a3f\\u524d\\u7ebf"\s+:goto_d0\s+move-object v5, v2$',
    )


def patch_industry_rules(text):
    # The changed-owner branch still holds old/new civ IDs in p1/v0.
    # v1 (the earlier CFG.game comparison) is dead before the site lookup.
    sig = f"static ownerChanged({PROVINCE}I)V"
    method = _one(text, r"^\.method " + re.escape(sig) + r"\n[\s\S]*?^\.end method$", sig)
    directive = _one(method[0], r"^[ \t]*\.(locals|registers)[ \t]+(0x[0-9a-fA-F]+|[0-9]+)[ \t]*(?:#.*)?$",
                     sig + " register directive")
    # This static method has two single-register parameters, p0 and p1.
    if int(directive[2], 0) < (2 if directive[1] == "locals" else 4):
        raise ValueError("v539 IndustryRules.ownerChanged needs two locals for v0 and v1")
    return _insert(
        text, sig,
        rf"^    invoke-virtual \{{p0\}}, {re.escape(PROVINCE)}->getCivID\(\)I\s+"
        r"move-result v0\s+if-ne p1, v0, :cond_20\s+goto/16 :goto_aa\s+:cond_20$",
        (f"invoke-virtual {{p0}}, {PROVINCE}->getProvinceID()I", "move-result v1",
         f"invoke-static {{v1, p1, v0}}, {P}Hoi4State539;->onControlChanged(III)V"),
        re.escape(f"invoke-static {{p0, p1}}, {P}NavalDockWorks;->ownerChanged({PROVINCE}I)V") + "$",
    )


def post_overlay(smali):
    root = Path(smali) / base.PKG
    changes = {}
    for name, patch in (("UprightCounters", patch_counters), ("Game", patch_game),
                        ("BattlePlans", patch_battle_plans), ("IndustryRules", patch_industry_rules)):
        path = root / (name + ".smali")
        raw = path.read_bytes().decode("utf-8")
        nl = "\r\n" if "\r\n" in raw else "\n"
        original = raw.replace(nl, "\n")
        patched = patch(original)
        if patch(patched) != patched:
            raise ValueError(f"{name}: non-idempotent v539 patch")
        if patched != original:
            changes[path] = patched.replace("\n", nl).encode("utf-8")
    for path, data in changes.items():
        path.write_bytes(data)


def overlay(work_dir):
    prev.overlay(work_dir)
    post_overlay(work_dir)


patch_smali_tree = overlay


def main():
    parser = argparse.ArgumentParser(add_help=False)
    parser.add_argument(
        "--output",
        type=Path,
        default=Path(__file__).resolve().parents[1] / "release" / version / "classes.dex",
    )
    args, _ = parser.parse_known_args()
    dex = args.output.resolve()
    sums = dex.with_name("SHA256SUMS.txt")
    if dex == sums:
        parser.error("DEX output conflicts with SHA256SUMS.txt")
    with TemporaryDirectory(prefix=version + "-") as d:
        # The base compiler already includes v399s15-complete/*.java.
        extra = [path for path in sources(Path(d)) if path != TURN_PERF]
        s34 = base.prev.old.prev.prev.old.s34
        s31 = s34.s33.s32.s31
        # Keep the v539 cache changes instead of substituting the older s23 copy.
        overrides = s31.source_overrides().copy()
        overrides.pop(TURN_PERF, None)
        with patch.object(s31, "source_overrides", overrides.copy):
            s34.build(version, extra, overlay, __doc__, base.prev.old.prev.api)
    digest = hashlib.sha256(dex.read_bytes()).hexdigest()
    sums.write_bytes(f"{digest}  {dex.name}\n".encode("utf-8"))


if __name__ == "__main__":
    main()
