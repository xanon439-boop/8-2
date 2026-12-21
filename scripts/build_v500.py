#!/usr/bin/env python3
"""v500: HOI4 engine, province actions, theme and daily UI labels."""
import re
from pathlib import Path
from tempfile import TemporaryDirectory

import build_v400
from build_v400 import P, PKG, SRC, prev

version = "v500"
EXTRA = (
    SRC / "v500-hoi4engine/Hoi4Engine500.java",
    SRC / "v500-hoi4engine/Hoi4CombatTick500.java",
    SRC / "v500-hoi4ui/Hoi4Drawer500.java",
    SRC / "v500-hoi4ui/Hoi4Theme500.java",
    SRC / "v399s6d-board/BoardLayout400.java",
    SRC / "v399s6b-dip/DipLayout400.java",
    SRC / "v399s6c-army/ArmyLayout400.java",
)
PANELS = (
    "Board400", "DipView400", "LawView400", "ArmyView400", "TradeDeskView400",
    "CountryPanelRenderer399s9", "CountryPanelChrome399s9",
)
UI = (
    "BoardData400", "Board400", "DipData400", "DipDesk400", "DipView400",
    "TradeDeskView400", "TradeDeskData400", "TradeDesk400", "ArmyDesk400",
    "ArmyData400", "LawData400", "Law400", "CountryPanelText399s9",
    "IntelPanel399s9", "SpiritTile400s7", "SpiritHover400s7",
)


def sources(root):
    seen = {path.name for path in EXTRA}
    for path in build_v400.sources(root):
        name = Path(path).name
        if name not in seen:
            seen.add(name)
            yield path
    yield from EXTRA


MARKER = "# v500-pruned-legacy-btn"
PADDING = ("nop", "nop    " + MARKER, MARKER)
CTOR = re.compile(
    r"invoke-direct(?:/range)?\s+\{[^}]+\},\s+" + re.escape(P)
    + r"Menu_InGame_ProvinceAction\$([67]);-><init>\("
)
ADD = re.compile(
    r"invoke-(?:interface|virtual) \{v7, v8\}, "
    r"Ljava/util/(?:Array)?List;->add\(Ljava/lang/Object;\)Z"
)


def prune(text):
    lines = text.splitlines(keepends=True)
    code = [i for i, line in enumerate(lines)
            if line.strip() == MARKER or
            (line.strip() and not line.lstrip().startswith(("#", ".line ")))]
    targets = []
    for button in (6, 7):
        hits = [j for j, i in enumerate(code)
                if (match := CTOR.match(lines[i].lstrip())) and match[1] == str(button)]
        if len(hits) != 1 or hits[0] + 1 >= len(code):
            raise ValueError(f"Unexpected province button {button} constructor")
        j = hits[0] + 1
        i = code[j]
        call = lines[i].strip()
        # Older patched DEX files retain only a nop at the removed add.
        while call in PADDING and j + 1 < len(code):
            following = lines[code[j + 1]].strip()
            if following not in PADDING and not ADD.fullmatch(following):
                break
            j += 1
            i, call = code[j], following
        if (call not in PADDING and not ADD.fullmatch(call)) or (
            j + 1 < len(code) and lines[code[j + 1]].lstrip().startswith("move-result")
        ):
            raise ValueError(f"Unexpected province button {button} add")
        targets.append(i)
    for i in targets:
        lines[i] = lines[i].replace(lines[i].strip(), MARKER)
    return "".join(lines)


HOOK = re.compile(
    r"^([ \t]*invoke-static(?:/range)?[ \t]+\{[^}\n]+\},[ \t]*"
    + re.escape(P) + r")HudSkin399s43(?=;->rethemeColor\(Lcom/badlogic/gdx/graphics/Color;\)V)",
    re.MULTILINE,
)
STRING = re.compile(
    r'^([ \t]*const-string(?:/jumbo)?[ \t]+[vp]\d+,[ \t]*")((?:\\.|[^"\\\n])*)"',
    re.MULTILINE,
)


def decode_target(token):
    # Consume escaped backslashes as pairs, leaving literal escape text intact.
    if token[1]:
        char = chr(int(token[1], 16))
        if char in "每回合后":
            return char
    return token[0]


def label(match):
    value = re.sub(r"\\u([0-9a-fA-F]{4})|\\.", decode_target, match[2])
    if "回合" not in value:
        return match[0]
    value = value.replace("每回合", "每日").replace("回合后", "天后").replace("回合", "日")
    # Smali escapes use UTF-16 code units, including surrogate pairs.
    data = value.encode("utf-16-be", "surrogatepass")
    units = (int.from_bytes(data[i:i + 2], "big") for i in range(0, len(data), 2))
    escaped = "".join(chr(u) if u < 128 else f"\\u{u:04x}" for u in units)
    return match[1] + escaped + '"'


def overlay(work_dir):
    build_v400.overlay(work_dir)
    folder = work_dir / PKG
    menu = folder / "Menu_InGame_ProvinceAction.smali"
    panels = {folder / (name + ".smali") for name in PANELS}
    ui = {path for path in folder.glob("*.smali") if path.name.startswith(UI)}
    for path in sorted({menu} | panels | ui):
        text = after = path.read_text(encoding="utf-8")
        if path == menu:
            after = prune(after)
        if path in panels:
            after = HOOK.sub(r"\g<1>Hoi4Theme500", after)
        if path in ui:
            after = STRING.sub(label, after)
        if after != text:
            path.write_text(after, encoding="utf-8")


if __name__ == "__main__":
    with TemporaryDirectory(prefix=version + "-") as d:
        prev.old.prev.prev.old.s34.build(
            version, list(sources(Path(d))), overlay, __doc__, prev.old.prev.api,
        )
