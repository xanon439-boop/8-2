"""Reuse local reads within existing scheduled city, occupation and relation passes."""
from hashlib import sha256
from pathlib import Path
import re

PKG = "age/of/civilizations2/jakowski/lukasz"
P = f"L{PKG}/"
GAME = P + "Game;"
NEXT = P + "Game_NextTurnUpdate;"
CITIES = P + "Cities399s24;"


def value(registers):
    return (f"invoke-virtual {{{registers}}}, {GAME}->getProvinceValue(I)I",
            f"invoke-static {{{registers}}}, {CITIES}->value({GAME}I)I")


SEP = "\n\n    "


def occupation(reuse):
    # v2 holds the Province until the last predicate. v3 is dead here and
    # overwritten before use on the occupied branch.
    reg = "v3" if reuse else "v2"
    lines = []
    for getter, branch in (("getSeaProvince()Z", "nez"), ("getWasteland()I", "gez"),
                           ("isOccupied()Z", "eqz")):
        if not reuse or not lines:
            lines.extend((f"sget-object v2, {P}CFG;->game:{GAME}",
                          f"invoke-virtual {{v2, v1}}, {GAME}->getProvince(I){P}Province;",
                          "move-result-object v2"))
        lines.extend((f"invoke-virtual {{v2}}, {P}Province;->{getter}",
                      f"move-result {reg}", f"if-{branch} {reg}, :cond_1c4"))
    return SEP.join(lines)


def relations(reverse):
    # Each direction begins with a real read (including short-row repair).
    # v9 is free at both entries. v5 holds comparisons or the Game receiver.
    pair, result, label = ("v4, v2", "v6", "83") if reverse else ("v2, v4", "v9", "4f")
    getter = f"invoke-virtual {{v5, {pair}}}, {GAME}->getCivRelation_OfCivB(II)F"
    receiver = f"sget-object v5, {P}CFG;->game:{GAME}"
    high = [] if reverse else ["const/high16 v6, 0x41f00000    # 30.0f"]
    first = SEP.join([getter, "move-result v5", *high, "cmpl-float v5, v5, v6"])
    yield first, SEP.join([getter, "move-result v9", *high, "cmpl-float v5, v9, v6"])
    prefix = f":cond_{label}\n    "
    yield (prefix + SEP.join([receiver, getter, "move-result v5", "cmpg-float v5, v5, v7"]),
           prefix + "cmpg-float v5, v9, v7")
    low = "const v7, 0x3d3851ec    # 0.045f" if reverse else "const v10, 0x3c6d9168    # 0.0145f"
    for op in (f"sub-float/2addr {result}, v8", low):
        yield (SEP.join([receiver, getter, f"move-result {result}", op]),
               SEP.join([receiver, "move v6, v9", op] if reverse else [receiver, op]))


OCCUPIED = "checkOccupiedProvincesIfAreAtWar()V"


# Pin the entire s23 callers, including the cadence, value formula, city
# mutations and both sorting paths. No new locals or result moves.
TARGETS = (
    ("Turn_NewTurn", "doAction()V",
     ((f"invoke-virtual {{v1}}, {NEXT}->updateCities()V",
       f"invoke-static {{v1}}, {CITIES}->update({NEXT})V"),),
     "34878e5bb0bbd5955acde67e9059ff35b1a6b805e0597edbd2c1ea2e376a5d3b"),
    ("Game_Action", "updateRelations()V", (*relations(False), *relations(True)),
     "cfb9d5959527107831213379cf973704a8a84f3f3cf4e9d19a23c0fbb6e53559"),
    ("Game_NextTurnUpdate", "updateCities(I)V",
     (value("v6, v7"), value("v5, v6"), value("v8, v9")),
     "d9749f415ae9147d81917c693d55398afbb471ee82664aa408b6d5a8040a88ea"),
    ("TurnWork370", f"selectCities({GAME}Ljava/util/List;I)V", (value("p0, v5"),),
     "4e8ed2796f6ee4fe08247908f5c65d9d555117915b6d6ff367841cf1dd31833c"),
    ("Game", "updateValueSort()V", (value("p0, v0"),),
     "efd128d3345c3fbd8e71c67eebaf69f681cd3889e449c55dff015aa79a8bb9df"),
)


def patch_all(smali: Path) -> None:
    root = smali / PKG if (smali / PKG).is_dir() else smali
    staged = {}
    for owner, signature, edits, digest in TARGETS:
        path = root / (owner + ".smali")
        raw = path.read_bytes().decode("utf-8")
        source = raw.replace("\r\n", "\n")
        replay = sha256(source.encode()).hexdigest() != digest
        methods = [(signature, edits)]
        if owner == "Turn_NewTurn":
            methods.append((OCCUPIED, ((occupation(False), occupation(True)),)))
        for signature, edits in methods:
            pattern = r"(?ms)^\.method [^\n]* " + re.escape(signature) + r"\n.*?^\.end method$"
            matches = list(re.finditer(pattern, source))
            if len(matches) != 1:
                raise ValueError(f"Expected one {owner}.{signature}")
            match = matches[0]
            body = match.group()
            for old, new in edits:
                before, after = (new, old) if replay else (old, new)
                if body.count(before) != 1:
                    raise ValueError(f"Unexpected cycle edit in {owner}.{signature}")
                body = body.replace(before, after)
            source = source[:match.start()] + body + source[match.end():]
        updated = source
        if replay:
            if sha256(updated.encode()).hexdigest() != digest:
                raise ValueError(f"Unexpected s23 class or partial patch in {owner}")
        else:
            staged[path] = updated.replace("\n", "\r\n") if "\r\n" in raw else updated
    if staged and len(staged) != len(TARGETS):
        raise ValueError("Mixed s23 and s24 city calls")
    for path, updated in staged.items():
        path.write_bytes(updated.encode("utf-8"))
