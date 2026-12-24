"""Pin the map renderer methods and upgrade complete s17 hooks in place."""

import hashlib
import re
from pathlib import Path


PACKAGE = "age/of/civilizations2/jakowski/lukasz"
STYLE = f"L{PACKAGE}/MapStyle399s17;->"
BATCH = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"


def _scalar(reg, signature, extra=""):
    return (f"invoke-static {{{reg}{extra}}}, {STYLE}{signature}", f"move-result {reg}")


def _color(regs, name):
    return (f"invoke-virtual {{{regs}}}, {BATCH}->setColor(FFFF)V",
            f"invoke-static {{{regs}}}, {STYLE}{name}({BATCH}FFFF)V")


def _shader(reg, method):
    return (f"invoke-static {{{reg}}}, {STYLE}{method}(Ljava/lang/String;)Ljava/lang/String;",
            f"move-result-object {reg}")


OUTER = _color("v6, v4, v2, v3, v14", "outerColor")
INNER = _color("v6, v15, v8, v13, v0", "innerColor")
GLOW_SCALE = {"sub-float v11, v1, v0": _scalar("v11", "glowScale(F)F")}
GLOW_S17 = {
    **GLOW_SCALE,
    "const/high16 v1, 0x41100000": _scalar("v1", "outerWidth(F)F"),
    "const/high16 v1, 0x40900000": _scalar("v1", "innerWidth(F)F"),
    "const v0, 0x3f051eb8": _scalar("v0", "innerAlpha(F)F"),
}
GLOW = {
    **GLOW_S17,
    # v0 holds p1 (zoom) through both width divisions.
    "const/high16 v1, 0x41100000": _scalar("v1", "outerWidth(FF)F", ", v0"),
    "const/high16 v1, 0x40900000": _scalar("v1", "innerWidth(FF)F", ", v0"),
}
RELIEF_S17 = {"add-float/2addr v1, v3": _scalar("v1", "reliefAlpha(F)F")}
RELIEF = {
    # Save getCurrentScale() before v1 is reused. v8 is first initialized
    # to the integer tile index after setColor, before entering the loop.
    "div-float v16, v0, v1": ("move v8, v1",),
    "add-float/2addr v1, v3": _scalar("v1", "reliefAlpha(FF)F", ", v8"),
}
CITY_S17 = {
    # Center is already fixed. v1 is dead, p4..p6 are contiguous high registers.
    "add-float v10, p3, v1": (
        f"invoke-static {{}}, {STYLE}isCityLights()Z",
        "move-result v1",
        "if-eqz v1, :mapstyle_city_original",
        f"invoke-static/range {{p4 .. p6}}, {STYLE}cityDrawFade(FIF)F",
        "move-result v1",
        # v12 is first defined later (0.82f). Keep v1 as the fade factor.
        "const/4 v12, 0x0",
        "cmpl-float v12, v1, v12",
        "if-gtz v12, :mapstyle_city_visible",
        "return-void",
        ":mapstyle_city_visible",
        "mul-float/2addr v0, v1",
        f"invoke-static/range {{p4 .. p4}}, {STYLE}cityDiameter(F)F",
        "move-result p4",
        ":mapstyle_city_original",
    ),
    "const v12, 0x3e8f5c29": _scalar("v0", "cityHalo(F)F"),
}
CITY = {
    **CITY_S17,
    # v12 bounds the satellite loop. v5 is its index until it is saved to p2.
    "move v12, v3": _scalar("v12", "satelliteCount(I)I"),
    "mul-float v4, v4, v21": _scalar("v4", "satelliteAlpha(FI)F", ", v5"),
}

# Each digest covers the complete base method (registers, branches, shader
# sources and fallback paths). List current (insertions, replacements) first,
# followed by the exact previous editions accepted for an upgrade.
RULES = {
    "Map382": {
        "drawGlow": (
            "1958fc07600d1f4a5e6fe8d8c6ff540931b8eb59ef3b2c9017414edf34946fc3",
            (GLOW, (OUTER, INNER)), (GLOW_S17, (OUTER,)), (GLOW_SCALE, ()),
        ),
        "borders": (
            "c7a59fbf90302a9a8903e7d2c144fdf8f300423a8d486082868ff8490bd6f2ea",
            ({"mul-float v3, v3, v1": _scalar("v3", "provinceAlpha(F)F")}, ()),
        ),
        "paintCountries": (
            "a417904e28566df749dabb460e8588da265e8c6efda67d38ddcd9428d60d7518",
            ({'const-string v4, "#ifdef GL_ES': _shader("v4", "politicalFragmentShader")}, ()),
        ),
    },
    "Map394": {
        "seaShader": (
            "e3820601be50d9e79c46b8e60bfc0df23d2e3389fbda5fb54f67c39ad029bcc7",
            ({'const-string v2, "#ifdef GL_ES': _shader("v2", "oceanFragmentShader")}, ()),
        ),
    },
    "Relief394": {
        "draw": (
            "650753ad2cc1f0b666bd9cfd551887edd553e05ab0877b06f9cf0bee964b84b5",
            (RELIEF, ()), (RELIEF_S17, ()),
        ),
    },
    "Light397": {
        "lights": (
            "8a3089673f9f7d8498f627948a410604f46b6bc87a30082f7a01fb1f25117ff7",
            ({"move/from16 v0, p1": (f"invoke-static {{v0}}, {STYLE}beginLights(F)V",)}, ()),
        ),
    },
    "CityLights399a": {
        "draw": (
            "d88c2c8e78ec4424288d6e8de44a3f0edc7502586ca9796a1b5e205a1121e1fc",
            (CITY, ()), (CITY_S17, ()),
        ),
    },
}


def _patch_method(source, owner, name):
    digest, *editions = RULES[owner][name]
    pattern = rf"(?ms)^\.method [^\n]* {name}\(.*?^\.end method"
    matches = list(re.finditer(pattern, source))
    if len(matches) != 1:
        raise ValueError(f"{owner}.{name}: expected one method")
    match = matches[0]
    body = match.group()
    nl = "\r\n" if "\r\n" in body else "\n"

    def block(ops):
        return "".join(nl + "    " + op for op in ops)

    original = body
    for insertions, replacements in editions:
        for ops in insertions.values():
            original = original.replace(block(ops), "", 1)
        for before, after in replacements:
            original = original.replace(after, before, 1)
    normalized = "\n".join(line.strip() for line in original.splitlines() if line.strip())
    if hashlib.sha256(normalized.encode()).hexdigest() != digest:
        raise ValueError(f"{owner}.{name}: unexpected instructions or registers")

    def assemble(insertions, replacements):
        lines = original.split(nl)
        for anchor, ops in insertions.items():
            targets = [i for i, line in enumerate(lines) if line.strip().startswith(anchor)]
            if len(targets) != 1:
                raise ValueError(f"{owner}.{name}: ambiguous anchor {anchor}")
            lines[targets[0]] += block(ops)
        patched = nl.join(lines)
        for before, after in replacements:
            if patched.count(before) != 1:
                raise ValueError(f"{owner}.{name}: ambiguous color call")
            patched = patched.replace(before, after)
        return patched

    patched = assemble(*editions[0])
    if body not in (original, patched) and not any(body == assemble(*old) for old in editions[1:]):
        raise ValueError(f"{owner}.{name}: partial or misplaced hooks")
    return source[:match.start()] + patched + source[match.end():]


def _patch_files(smali_dir, owners):
    staged = {}
    for owner in owners:
        path = smali_dir / PACKAGE / (owner + ".smali")
        source = path.read_bytes().decode("utf-8")
        updated = source
        for name in RULES[owner]:
            updated = _patch_method(updated, owner, name)
            if _patch_method(updated, owner, name) != updated:
                raise ValueError(f"{owner}.{name}: non-idempotent patch")
        if source != updated:
            staged[path] = updated.encode("utf-8")
    for path, data in staged.items():
        path.write_bytes(data)


def patch_relief(smali_dir: Path) -> None:
    _patch_files(smali_dir, ("Relief394",))


def patch_city_lights(smali_dir: Path) -> None:
    _patch_files(smali_dir, ("Light397", "CityLights399a"))


def patch_ocean(smali_dir: Path) -> None:
    _patch_files(smali_dir, ("Map394",))


def patch_all(smali_dir: Path) -> None:
    _patch_files(smali_dir, RULES)
