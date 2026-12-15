"""Visual hooks for the v399s9 map and city lights."""

import hashlib
import re
from pathlib import Path


PACKAGE = "age/of/civilizations2/jakowski/lukasz"
STYLE = f"L{PACKAGE}/MapStyle399s17;->"
BATCH = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"
RELIEF = (
    "650753ad2cc1f0b666bd9cfd551887edd553e05ab0877b06f9cf0bee964b84b5",
    "add-float/2addr v1, v3",
    "v1", "reliefAlpha(F)F",
)
OUTER_CALL = f"invoke-virtual {{v6, v4, v2, v3, v14}}, {BATCH}->setColor(FFFF)V"
OUTER_HOOK = f"invoke-static {{v6, v4, v2, v3, v14}}, {STYLE}outerColor({BATCH}FFFF)V"
GLOW_FLOATS = (
    ("const/high16 v1, 0x41100000", "v1", "outerWidth"),
    ("const/high16 v1, 0x40900000", "v1", "innerWidth"),
    ("const v0, 0x3f051eb8", "v0", "innerAlpha"),
)

# Pin the reference instructions (including register layouts, GLSL and
# fallback branches). Ignore indentation, empty lines and line endings.
HOOKS = {
    "drawGlow": (
        "1958fc07600d1f4a5e6fe8d8c6ff540931b8eb59ef3b2c9017414edf34946fc3",
        "sub-float v11, v1, v0",
        "v11", "glowScale(F)F",
    ),
    "borders": (
        "c7a59fbf90302a9a8903e7d2c144fdf8f300423a8d486082868ff8490bd6f2ea",
        "mul-float v3, v3, v1",
        "v3", "provinceAlpha(F)F",
    ),
}


def _patch_method(source: str, name: str) -> str:
    relief = name == "draw"
    owner = "Relief394" if relief else "Map382"
    digest, anchor, reg, signature = RELIEF if relief else HOOKS[name]
    pattern = rf"(?ms)^\.method [^\n]* {name}\(.*?^\.end method"
    matches = list(re.finditer(pattern, source))
    if len(matches) != 1:
        raise ValueError(f"{owner}.{name}: expected one method")
    match = matches[0]
    body = match.group()
    nl = "\r\n" if "\r\n" in body else "\n"
    hooks = [(anchor, reg, signature)]
    original = body
    if name == "drawGlow":
        hooks.extend((a, r, method + "(F)F") for a, r, method in GLOW_FLOATS)
        original = original.replace(OUTER_HOOK, OUTER_CALL, 1)
    blocks = {}
    legacy = None
    for anchor, reg, signature in hooks:
        block = (f"{nl}    invoke-static {{{reg}}}, {STYLE}{signature}"
                 f"{nl}    move-result {reg}")
        blocks[anchor] = block
        original = original.replace(block, "", 1)
    normalized = "\n".join(line.strip() for line in original.splitlines() if line.strip())
    if hashlib.sha256(normalized.encode()).hexdigest() != digest:
        raise ValueError(f"{owner}.{name}: unexpected instructions or registers")
    lines = original.split(nl)
    for anchor, reg, signature in hooks:
        targets = [i for i, line in enumerate(lines) if line.strip().startswith(anchor)]
        if len(targets) != 1 or int(reg[1:]) > 15:
            raise ValueError(f"{owner}.{name}: ambiguous anchor or invalid invoke register")
        lines[targets[0]] += blocks[anchor]
        if name == "drawGlow" and signature == "glowScale(F)F":
            legacy = nl.join(lines)
    patched = nl.join(lines)
    if name == "drawGlow":
        if patched.count(OUTER_CALL) != 1:
            raise ValueError("Map382.drawGlow: unexpected outer color call")
        patched = patched.replace(OUTER_CALL, OUTER_HOOK)
    # Accept the previous release's single glowScale hook during upgrades.
    if body not in (original, patched, legacy):
        raise ValueError(f"{owner}.{name}: partial or misplaced hook")
    return source[:match.start()] + patched + source[match.end():]


def patch_relief(smali_dir: Path) -> None:
    path = smali_dir / PACKAGE / "Relief394.smali"
    source = path.read_bytes().decode("utf-8")
    updated = _patch_method(source, "draw")
    if updated != source:
        path.write_bytes(updated.encode("utf-8"))


POLITICAL = STYLE + "politicalFragmentShader(Ljava/lang/String;)Ljava/lang/String;"
PROGRAM = "Lcom/badlogic/gdx/graphics/glutils/ShaderProgram;"
SITE = re.compile(
    r'^(?P<indent>[ \t]*)const-string v4, "[^"\r\n]*'
    r'gl_FragColor = vec4\(mix\(fill\.rgb, grain\.rgb, grain\.a \* u_strength\), fill\.a\);'
    r'[^"\r\n]*"(?P<nl>\r?\n)'
    r'(?=\s*invoke-direct \{v1, v3, v4\}, ' + re.escape(PROGRAM) +
    r'-><init>\(Ljava/lang/String;Ljava/lang/String;\)V\s+'
    rf'sput-object v1, L{PACKAGE}/Map382;->paperShader:' + re.escape(PROGRAM) + ")",
    re.MULTILINE,
)


def patch_city_lights(smali_dir: Path) -> None:
    path = smali_dir / PACKAGE / "CityLights399a.smali"
    source = path.read_bytes().decode("utf-8")
    matches = list(re.finditer(r"(?ms)^\.method static draw\(.*?^\.end method", source))
    if len(matches) != 1:
        raise ValueError("CityLights399a: expected one draw method")
    match = matches[0]
    body = match.group()
    nl = "\r\n" if "\r\n" in body else "\n"
    # Center is already fixed. v1 is dead, p4..p6 are contiguous high registers.
    hooks = {
        "add-float v10, p3, v1": [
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
        ],
        "const v12, 0x3e8f5c29": [
            f"invoke-static {{v0}}, {STYLE}cityHalo(F)F",
            "move-result v0",
        ],
    }
    original = body
    blocks = {}
    for anchor, instructions in hooks.items():
        block = "".join(nl + "    " + op for op in instructions)
        blocks[anchor] = block
        original = original.replace(block, "", 1)
    normalized = "\n".join(line.strip() for line in original.splitlines() if line.strip())
    if hashlib.sha256(normalized.encode()).hexdigest() != (
        "d88c2c8e78ec4424288d6e8de44a3f0edc7502586ca9796a1b5e205a1121e1fc"
    ):
        raise ValueError("CityLights399a.draw: unexpected instructions or registers")
    lines = original.split(nl)
    for anchor, block in blocks.items():
        index, = [i for i, line in enumerate(lines) if line.strip().startswith(anchor)]
        lines[index] += block
    patched = nl.join(lines)
    if body == patched:
        return
    if body != original:
        raise ValueError("CityLights399a.draw: partial or misplaced hooks")
    path.write_bytes((source[:match.start()] + patched + source[match.end():]).encode("utf-8"))


def patch_ocean(smali_dir: Path) -> None:
    path = smali_dir / PACKAGE / "Map394.smali"
    source = path.read_bytes().decode("utf-8")
    signature = STYLE + "oceanFragmentShader(Ljava/lang/String;)Ljava/lang/String;"
    nl = "\r\n" if "\r\n" in source else "\n"
    hook = (f"    invoke-static {{v2}}, {signature}{nl}"
            f"    move-result-object v2{nl}")
    clean = source.replace(hook, "", 1)
    ctor = f"invoke-direct {{v0, v1, v2}}, {PROGRAM}-><init>(Ljava/lang/String;Ljava/lang/String;)V"
    pattern = (re.escape(".method private static seaShader()" + PROGRAM)
               + r"(?:(?!^\.end method)[\s\S])*?"
               + re.escape("new-instance v0, " + PROGRAM)
               + r'\s+(const-string v1, "[^\r\n]*")\s+(const-string v2, "[^\r\n]*")'
               + r'\s+' + re.escape(ctor))
    sites = list(re.finditer(pattern, clean, re.MULTILINE))
    if len(sites) != 1 or signature in clean:
        raise ValueError("Map394: missing or ambiguous sea shader")
    site = sites[0]
    pair = "\n".join(site.groups())
    if hashlib.sha256(pair.encode()).hexdigest() != (
        "56078e6824683f6f7d692ff5df31012c9c5684ffb8935a8540e3503721c1270b"
    ):
        raise ValueError("Map394: incompatible sea shader sources")
    pos = clean.index("\n", site.end(2)) + 1
    updated = clean[:pos] + hook + clean[pos:]
    if source == updated:
        return
    if source != clean:
        raise ValueError("Map394: misplaced ocean hook")
    path.write_bytes(updated.encode("utf-8"))


def patch_all(smali_dir: Path) -> None:
    path = smali_dir / PACKAGE / "Map382.smali"
    source = path.read_bytes().decode("utf-8")
    # Remove only the exact pair for validation, then verify its position.
    clean = re.sub(
        r"^[ \t]*invoke-static \{v4\}, " + re.escape(POLITICAL)
        + r"\r?\n[ \t]*move-result-object v4\r?\n", "", source, flags=re.MULTILINE,
    )
    sites = list(SITE.finditer(clean))
    if len(sites) != 1 or POLITICAL in clean:
        raise ValueError("Map382: missing, ambiguous or incompatible paper shader")
    site = sites[0]
    indent, nl = site.group("indent", "nl")
    hook = (f"{indent}invoke-static {{v4}}, {POLITICAL}{nl}"
            f"{indent}move-result-object v4{nl}")
    updated = clean[:site.end()] + hook + clean[site.end():]
    if source != updated and clean != source:
        raise ValueError("Map382: misplaced or duplicate political shader hook")
    for name in HOOKS:
        updated = _patch_method(updated, name)
    patch_relief(smali_dir)
    patch_city_lights(smali_dir)
    patch_ocean(smali_dir)
    if source != updated:
        path.write_bytes(updated.encode("utf-8"))
