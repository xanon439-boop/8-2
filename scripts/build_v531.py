#!/usr/bin/env python3
"""v531: suppress duplicate night lighting and retire legacy menu actions."""
import argparse
import hashlib
import re
from pathlib import Path
from tempfile import TemporaryDirectory

import build_v530 as prev
import v399s10_startup

version = "v531"
P = prev.P
ELEMENT = P + "MenuElement;"
GET = P + "SliderMenu;->getMenuElement(I)" + ELEMENT
VISIBLE = "protected setVisible(Z)V"
REQUIRED = (
    "v399s10-startup/StartupMenu399s10.java",
    "v399s10-startup/StartupLobby399s10.java",
    "v506-hoi4world/Hoi4TacticalHud517.java",
    "v399s43-hud/HudRoot399s43.java",
    "v399s43-hud/HudLayout399s43.java",
    "v399s15-complete/CommanderLedger399s15.java",
    "v399s6j-perf/Board400.java",
    "v399s6b-dip/DipDesk400.java",
    "v399s6j-perf/DipView400.java",
    "v399s6j-perf/LawDesk400.java",
    "v399s6j-perf/LawView400.java",
    "v399s43-gameplay/Clock399s43.java",
    "v399s57-engine/HourlyScheduler399s57.java",
    "v399s50-engine/ClausewitzEngine399s50.java",
    "v506-hoi4world/Hoi4MapStyle514.java",
    "v506-hoi4world/Hoi4MobileCmd517.java",
)


def sources(root):
    repo = Path(__file__).resolve().parents[1]
    extra = list(prev.sources(root))
    # build_v399s15 adds startup and complete before extras, rejecting duplicates.
    inputs = [repo / path for path in v399s10_startup.SOURCES]
    inputs.extend((repo / "src/v399s15-complete").glob("*.java"))
    inputs.extend(extra)
    for relative in REQUIRED:
        expected = repo / "src" / relative
        matches = [path for path in inputs if path.name == expected.name]
        if matches != [expected] or not expected.is_file():
            raise ValueError(f"Expected exactly {expected}, got {matches}")
    return extra


def patch_light(text):
    marker = "    # v531: skip duplicate city preparation"
    prepare = (r"^[ \t]*invoke-static/range \{[^}\n]+\}, " + re.escape(P)
               + r"UrbanGlow399s28;->prepare\(\[F\[F\[FI\[D\[D\)V$")
    call = prev.unique(prepare + "|^" + re.escape(marker) + "$", text, "Light397.prepare")
    signature = "private static lights(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;FIFFFF)V"
    body = prev.method(text, signature)
    gap = r"(?:\s|\.line \d+)+"
    blackout = prev.unique(r"Light397;->getBlackout\([^\n]+\)\[B$", body, "blackout")
    loop = prev.unique(
        r"^    sget (v\d+), " + re.escape(P + "Light397;->cn:I")
        + r"(?=" + gap + r"if-ge (v\d+), \1, :cond_\w+$)", body, "city loop"
    ) if call[0] != marker else prev.unique(
        r"^    const/4 (v\d+), 0x0(?=" + gap + r"if-ge (v\d+), \1, :cond_\w+$)",
        body, "disabled city loop")
    if int(loop[1][1:]) > 15 or not re.fullmatch(
            gap + r"move-result-object v\d+" + gap + "const/4 " + loop[2]
            + ", 0x0" + gap + r":goto_\w+" + gap, body[blackout.end():loop.start()]):
        raise ValueError("Unexpected city loop entry or const/4 register")
    start = text.index(body) + loop.start()
    if call.end() >= start:
        raise ValueError("Unexpected city preparation order")
    return (text[:call.start()] + marker + text[call.end():start]
            + f"    const/4 {loop[1]}, 0x0" + text[start + len(loop[0]):])


def guard(text, signature, registers, indices):
    # Each instance method has two parameters and at least two free locals.
    head = f".method {signature}\n    .registers {registers}"
    lines = [head]
    for index in indices:
        lines.extend((f"    const/4 v0, 0x{index:x}", "    if-eq p1, v0, :v531_block"))
    lines[-1] = "    if-ne p1, v0, :v531_continue"
    if len(indices) > 1:
        lines.append("    :v531_block")
    lines.extend(("    return-void", "    :v531_continue"))
    block = "\n".join(lines)
    text = prev.edit(text, signature, head, block)
    body = prev.method(text, signature)
    if body.count(":v531_") != block.count(":v531_"):
        raise ValueError(f"Conflicting action labels in {signature}")
    return text


def patch_province(text):
    text = guard(text, "protected final actionElement(I)V", 5, (4, 5, 6))
    old = f"""    iget v1, v1, {P}Ideology;->CAN_BECOME_CIVILIZED:I
    if-ltz v1, :cond_36
    const/4 v1, 0x1
    goto :goto_37
    :cond_36
    const/4 v1, 0x0
    :goto_37
    invoke-virtual {{v0, v1}}, {ELEMENT}->setVisible(Z)V"""
    new = f"""    const/4 v1, 0x0
    invoke-virtual {{v0, v1}}, {ELEMENT}->setVisible(Z)V
    invoke-virtual {{v0, v1}}, {ELEMENT}->setClickable(Z)V"""
    body = prev.method(text, VISIBLE)
    prev.unique(r"^    \.registers 6$", body, "province registers")
    prev.unique(r"^    const/4 p1, 0x5\s+invoke-virtual \{p0, p1\}, " + re.escape(GET)
                + r"\s+move-result-object v0$", body, "Migrate")
    return prev.edit(text, VISIBLE, old, new)


def patch_flag(text):
    text = guard(text, "protected actionElement(I)V", 5, (0, 1, 3))
    # With four registers p0/p1 are v2/v3. Only v0 and v1 are locals.
    old = f"""    .registers 3
    invoke-super {{p0, p1}}, {P}SliderMenu;->setVisible(Z)V
    invoke-static {{p0, p1}}, {P}Fix358k;->refreshChat({P}SliderMenu;Z)V"""
    new = old.replace(".registers 3", ".registers 4") + "\n    const/4 v1, 0x0"
    for index in (1, 3):
        new += f"""
    const/4 v0, 0x{index:x}
    invoke-virtual {{p0, v0}}, {GET}
    move-result-object v0
    invoke-virtual {{v0, v1}}, {ELEMENT}->setVisible(Z)V
    invoke-virtual {{v0, v1}}, {ELEMENT}->setClickable(Z)V"""
    return prev.edit(text, VISIBLE, old, new)


def patch_options(text):
    text = guard(text, "protected final actionElement(I)V", 4, (5,))
    signature = "protected constructor <init>()V"
    prev.unique(r"^    \.registers 22$", prev.method(text, signature), "Options registers")
    init = (f"    invoke-direct/range {{v0 .. v8}}, {P}Menu_InGame_Options$5;-><init>"
            f"({P}Menu_InGame_Options;Ljava/lang/String;IIIIIZ)V")
    add = "\n    invoke-virtual {v10, v12}, Ljava/util/ArrayList;->add(Ljava/lang/Object;)Z"
    hide = f"""
    const/4 v0, 0x0
    invoke-virtual {{v12, v0}}, {ELEMENT}->setVisible(Z)V
    invoke-virtual {{v12, v0}}, {ELEMENT}->setClickable(Z)V
    invoke-virtual {{v12, v0}}, {ELEMENT}->setHeight(I)V"""
    text = prev.edit(text, signature, init + add, init + hide + add)
    # Zero height removes the row. Drop its padding from both layout passes.
    padding = f"""    sget v2, {P}CFG;->PADDING:I
    mul-int/2addr v0, v2"""
    iterator = "\n    invoke-virtual {v10}, Ljava/util/ArrayList;->iterator()Ljava/util/Iterator;"
    text = prev.edit(text, signature, padding + "\n    add-int/2addr v0, v2" + iterator,
                     padding + iterator)
    row = f"""    :cond_17c
    invoke-virtual {{v10, v1}}, Ljava/util/ArrayList;->get(I)Ljava/lang/Object;
    move-result-object v3
    check-cast v3, {ELEMENT}"""
    pos = f"\n    sget v4, {P}CFG;->GAME_HEIGHT:I"
    skip = f"""
    invoke-virtual {{v3}}, {ELEMENT}->getVisible()Z
    move-result v4
    if-eqz v4, :v531_next"""
    text = prev.edit(text, signature, row + pos, row + skip + pos)
    tail = "    add-int/2addr v2, v3"
    step = "\n    add-int/lit8 v1, v1, 0x1\n    goto :goto_171"
    text = prev.edit(text, signature, tail + step, tail + "\n    :v531_next" + step)
    if prev.method(text, signature).count(":v531_next") != 2:
        raise ValueError("Conflicting Options loop label")
    return text


def overlay(work_dir):
    prev.overlay(work_dir)
    root = Path(work_dir) / prev.base.PKG
    changes = {}
    for name, patch in (("Light397", patch_light),
                        ("Menu_InGame_ProvinceAction", patch_province),
                        ("Menu_InGame_FlagAction", patch_flag),
                        ("Menu_InGame_Options", patch_options)):
        path = root / (name + ".smali")
        raw = path.read_bytes().decode("utf-8")
        nl = "\r\n" if "\r\n" in raw else "\n"
        original = raw.replace(nl, "\n")
        patched = patch(original)
        if patch(patched) != patched:
            raise ValueError(f"{name}: non-idempotent v531 patch")
        if patched != original:
            changes[path] = patched.replace("\n", nl).encode("utf-8")
    for path, data in changes.items():
        path.write_bytes(data)


patch_smali_tree = overlay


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
        prev.base.prev.old.prev.prev.old.s34.build(
            version, list(sources(Path(d))), overlay, __doc__, prev.base.prev.old.prev.api,
        )
    digest = hashlib.sha256(dex.read_bytes()).hexdigest()
    sums.write_bytes(f"{digest}  {dex.name}\n".encode("utf-8"))


if __name__ == "__main__":
    main()
