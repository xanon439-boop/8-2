"""Production experience, same-family model changes and matching previews."""
from hashlib import sha256
import json
from pathlib import Path

PKG = "age/of/civilizations2/jakowski/lukasz"
P = "L" + PKG + "/"
HOOK = "Industry399s28"
TARGETS = {
    "Works398o": "c64b870c862b65efdeec86be9a2aa495afd2f671bd23017f89f98a05a5fff185",
    "CampaignTrade": "ebcfd2123f981e2364c897836c423db32a29b6f84d380974232f251677efc2f0",
    "IndustryRules": "f39f33707211e235f36786a6e6274a62935c8473b77fff24d2e48d0ca778c2ac",
    "Rifles350": "b425a8e043b974aa1d63c3791976936267b37f5e58089eb071eaafa8e1e952ec",
    "RifleMenu350": "2e66abc90997ff352d0ce17e0d9986d159738954db3466224e4945f20b381645",
    "EquipmentPlanning": "3465bf6d0617806e05362f000c14e8b892d4eb1e7aa447055ae06e67b5bcf425",
}
FACTORY = P + "IndustryRules$Factory;"
PANEL, SITE = P + "IndustryUi$Panel;", P + "IndustryRules$Site;"
COUNTRY = P + "IndustryRules$Country;"
BEGIN = ("Rifles350", "beginOutput", f"(I{COUNTRY})V")
SELECT = ("RifleMenu350", "lambda$models$7", f"({COUNTRY}I{FACTORY}{SITE}{PANEL}II)V")
HISTORY = ("EquipmentPlanning", "historicalOutput", "(ILjava/util/List;)[D")
START = ("Works398o", "opening", f"(IZ{P}Equipment$Need;)Ljava/util/Map;")
CAP = ("IndustryResearch399s28", "cap", "(I)D")
EFFECTIVE = (HOOK, "effective", f"(I{FACTORY})D")
PLANNED = (HOOK, "planned", "(IID)D")
ORDER = (HOOK, "order", "(I)Ljava/util/Comparator;")
CHANGE = (HOOK, "switchLine", f"(I{FACTORY}I)V")
PRODUCTION = ("IndustryRules", "production", "(ILjava/util/List;)D")
EFFICIENCY = ("CampaignTrade", "efficiency", f"(I{FACTORY})V")
SWITCH = ("Rifles350", "switchLine", f"({FACTORY}I)V")
MODELS = ("RifleMenu350", "models", f"({PANEL}{SITE}{FACTORY}I)V")
ASSIGN = ("EquipmentPlanning", "assignments", f"(IZZ{P}Equipment$Need;)Ljava/util/Map;")
FORECAST = ("EquipmentPlanning", "forecast", f"(I{P}Equipment$Need;)[D")
SUPPLY = ("CampaignTrade", "equipment", "(II)D")
PREVIEW = ("CampaignTrade", "previewEquipment", "(II)D")
RATE = ("Works398o", "rate", f"(II{FACTORY})D")
RIFLE = ("Works398o", "rifle", "(I)D")
PLAYER = ("CountryControl", "player", "(I)I")
GROW = (HOOK, "efficiency", EFFICIENCY[2])
RETAIN = (HOOK, "retained", "(D)D")
AVAILABLE = (HOOK, "available", "(I)I")
FIRST = (HOOK, "first", f"(ILjava/util/List;I){FACTORY}")
OPENING = (HOOK, "opening", "(I)Z")
MODEL = (HOOK, "model", f"(I{FACTORY}I)I")
CALLS = {
    PRODUCTION: {EFFICIENCY: 1, RATE: 1, EFFECTIVE: 1},
    BEGIN: {CHANGE: 1, SWITCH: 0},
    SELECT: {CHANGE: 1, SWITCH: 0},
    CHANGE: {EFFECTIVE: 1, SWITCH: 1},
    HISTORY: {EFFECTIVE: 1},
    START: {EFFECTIVE: 1},
    PLANNED: {CAP: 1},
    EFFECTIVE: {CAP: 1},
    EFFICIENCY: {GROW: 1},
    GROW: {SUPPLY: 1, CAP: 1, ("Research", "effect", "(II)D"): 0},
    SWITCH: {RETAIN: 1},
    MODELS: {EFFECTIVE: 2, RETAIN: 1, SUPPLY: 0, PREVIEW: 1, SWITCH: 0},
    ASSIGN: {FIRST: 1, AVAILABLE: 1, MODEL: 1, PLAYER: 2, RETAIN: 1, RATE: 1,
             RIFLE: 1, SWITCH: 0, ORDER: 1, EFFECTIVE: 1},
    OPENING: {("Production398z", "opening", "(IZ)Z"): 1},
    FORECAST: {AVAILABLE: 1, OPENING: 1, MODEL: 1, PLAYER: 1, RETAIN: 1, RATE: 1, RIFLE: 1,
               PREVIEW: 1, SWITCH: 0, PLANNED: 1},
}


def _call(target, registers):
    owner, name, proto = target
    return f"    invoke-static {{{registers}}}, {P}{owner};->{name}{proto}\n"


def _title(label):
    return "    const-string v0, " + json.dumps(" 套/回合\n" + label) + "\n"


OLD_GROW = f"""    iget-wide v0, p1, {FACTORY}->efficiency:D

    iget v2, p1, {FACTORY}->product:I

{_call(SUPPLY, "p0, v2")}
    move-result-wide v2

    const-wide v4, 0x3f847ae147ae147bL    # 0.01

    mul-double/2addr v2, v4

    add-double/2addr v0, v2

    const-wide/high16 v2, 0x3ff0000000000000L    # 1.0

    invoke-static {{v2, v3, v0, v1}}, Ljava/lang/Math;->min(DD)D

    move-result-wide v0

    iput-wide v0, p1, {FACTORY}->efficiency:D
"""
OLD_SWITCH = f"""    const-wide/high16 v0, 0x3fe0000000000000L    # 0.5

    iget-wide v2, p0, {FACTORY}->efficiency:D

    invoke-static {{v0, v1, v2, v3}}, Ljava/lang/Math;->min(DD)D
"""
# v17:v18 is this factory's output before materials. v8:v9 is zero.
ACTIVE = _call(EFFICIENCY, "v0, v14")
ASSIGNED = "    move-result-object v1\n\n    .line 23\n"
ACCUMULATOR = "    aget-wide v11, v3, v10\n"
BASE_RATE = _call(RATE, "v0, v10, v9") + "\n    move-result-wide v15\n"
# v21 stores whether the automatic upgrade has been used. v22 keeps the
# exact same opening exemption checked by assignments, once for all factories.
CONTROLLED = "    move-result-object v6\n\n    :goto_1a\n"
OPENING_TEST = f"""    invoke-static {{v0}}, {P}IndustryRules;->country(I){P}IndustryRules$Country;

    move-result-object v11

    iget-boolean v11, v11, {P}IndustryRules$Country;->opening398o:Z
"""
PLAN_ORDER = f"""    new-instance v5, {P}EquipmentPlanning$$ExternalSyntheticLambda0;

    invoke-direct {{v5}}, {P}EquipmentPlanning$$ExternalSyntheticLambda0;-><init>()V
"""
PLAN_START = (_call(AVAILABLE, "v0") + "    move-result v5\n    move/16 p3, v5\n" +
              _call(FIRST, "v0, v4, v5") + "    move-result-object v32\n")
PLAN_GATE = """    move-object/from16 v12, v32
    if-eqz v12, :industry_reserve
    if-ne v12, v13, :industry_rifle
    :industry_reserve
    move-object/16 v32, v13
"""
FORECAST_GATE = """    if-nez v21, :industry_rifle
    const/16 v21, 0x1
"""
PLAN_RATE = _call(RATE, "v0, v1, v13") + "\n    move-result-wide v12\n"


def _project(base, gate, *, product, factory, ceiling, available, current, efficiency, rate):
    """Share the first batch projection between demand allocation and the final forecast."""
    lookup = _call(MODEL, f"v0, {factory}, {available}")
    keep = _call(RETAIN, f"v{efficiency}, v{efficiency + 1}")
    return f"""    if-nez {product}, :industry_base
    move/from16 {available}, {ceiling}
    if-lez {available}, :industry_base
{lookup}    move-result {current}
    if-ge {current}, {available}, :industry_rifle
{_call(PLAYER, "v0")}    move-result {rate}
    if-gez {rate}, :industry_rifle
{gate}    move {current}, {available}
{keep}    move-result-wide v{efficiency}
    :industry_rifle
{_call(RIFLE, current)}    move-result-wide {rate}
    goto :industry_join
    :industry_base
{base}    :industry_join
"""


# assignments saved the need in v3 and no longer uses p3 (v36). At line 103
# v2 and v9 are dead, v6:v7 already accounts for a product change. The rate
# overwrites v12:v13 only after the last use of v13 as the factory.
PROJECT_PLAN = _project(PLAN_RATE, PLAN_GATE, product="v1", factory="v13", ceiling="p3",
                        available="v2", current="v9", efficiency=6, rate="v12")
# forecast no longer needs p1 (v24) after assignments. v13:v14 already includes
# cross-category resets and the opening exemption. Delay loading v11:v12 until
# both rate branches join so those two registers can hold the model IDs.
PROJECT_FORECAST = _project(BASE_RATE, FORECAST_GATE, product="v10", factory="v9", ceiling="p1",
                            available="v11", current="v12", efficiency=13, rate="v15")

def _read(civ, factory, result):
    return _call(EFFECTIVE, f"{civ}, {factory}") + f"    move-result-wide {result}\n"


def _replace_read(civ, factory, result):
    return (f"    iget-wide {result}, {factory}, {FACTORY}->efficiency:D\n",
            _read(civ, factory, result))


EDITS = {
    PRODUCTION: [
        _replace_read("v0", "v14", "v2"),
        (ACTIVE, "    cmpl-double v4, v17, v8\n    if-lez v4, :cond_8b\n" + ACTIVE),
    ],
    HISTORY: [_replace_read("v0", "v8", "v12")],
    START: [_replace_read("v0", "v1", "v10")],
    # beginOutput reuses p0 for its iterator. Keep the country in v3.
    BEGIN: [
        ("    .registers 5\n", "    .registers 6\n    move v3, p0\n"),
        (_call(SWITCH, "v1, v0"), _call(CHANGE, "v3, v1, v0")),
    ],
    # v0 is the province owner just checked against the menu country p1.
    SELECT: [(_call(SWITCH, "p2, p6"), _call(CHANGE, "v0, p2, p6"))],
    EFFICIENCY: [(OLD_GROW, _call(GROW, "p0, p1"))],
    SWITCH: [(OLD_SWITCH, f"    iget-wide v2, p0, {FACTORY}->efficiency:D\n" +
              _call(RETAIN, "v2, v3"))],
    MODELS: [
        _replace_read("v2", "v3", "v10"),
        (_call(SUPPLY, "v2, v5"), _call(PREVIEW, "v2, v5")),
        ("    const-wide/high16 v14, 0x3fe0000000000000L    # 0.5\n",
         _read("v2", "v3", "v14") +
         _call(RETAIN, "v14, v15") + "    move-result-wide v14\n"),
        (_title("换型后生产效率降至 50%"), _title("换型保留原效率的80%，最低50%")),
    ],
    ASSIGN: [
        ("    .registers 36\n", "    .registers 37\n"),
        (PLAN_ORDER, PLAN_START + _call(ORDER, "v0") + "    move-result-object v5\n"),
        _replace_read("v0", "v4", "v6"),
        (PLAN_RATE, PROJECT_PLAN),
    ],
    FORECAST: [
        ("    .registers 23\n", "    .registers 25\n"),
        (ASSIGNED, ASSIGNED + _call(AVAILABLE, "v0") + "    move-result p1\n"),
        (CONTROLLED, "    move-result-object v6\n" + _call(OPENING, "v0") +
         "    move-result v22\n    const/16 v21, 0x0\n\n    :goto_1a\n"),
        (OPENING_TEST, "    move/from16 v11, v22\n"),
        ("    move-wide v13, v11\n",
         _call(PLANNED, "v0, v10, v11, v12") + "    move-result-wide v13\n"),
        (ACCUMULATOR + "\n" + BASE_RATE, PROJECT_FORECAST + ACCUMULATOR),
    ],
}


def _change(name, source, reverse):
    if name not in TARGETS:
        raise ValueError(f"Unknown industry target {name}")
    for (owner, method, proto), edits in EDITS.items():
        if owner != name:
            continue
        header = f" {method}{proto}\n"
        head, _, rest = source.partition(header)
        body, end, tail = rest.partition(".end method")
        for old, new in (reversed(edits) if reverse else edits):
            if reverse:
                old, new = new, old
            if not end or source.count(header) != 1 or body.count(old) != 1:
                raise ValueError(f"Unexpected industry anchor in {name}.{method}: {old[:70]!r}")
            body = body.replace(old, new)
        source = head + header + body + end + tail
    return source


def _normalize(raw):
    newline = "\r\n" if "\r\n" in raw else "\n"
    source = raw.replace("\r\n", "\n")
    if "\r" in source or source.replace("\n", newline) != raw:
        raise ValueError("Mixed line endings in industry overlay")
    return source, newline


def restore(name: str, source: str) -> str:
    source, newline = _normalize(source)
    original = _change(name, source, True)
    if sha256(original.encode()).hexdigest() != TARGETS[name]:
        raise ValueError(f"Unexpected industry baseline in {name}")
    return original.replace("\n", newline)


def patch_all(smali: Path) -> None:
    root = smali / PKG if (smali / PKG).is_dir() else smali
    staged = {}
    for name, digest in TARGETS.items():
        path = root / (name + ".smali")
        source, newline = _normalize(path.read_bytes().decode("utf-8"))
        if sha256(source.encode()).hexdigest() != digest:
            restore(name, source)
            continue
        updated = _change(name, source, False)
        if restore(name, updated) != source:
            raise ValueError(f"Nonreversible industry patch in {name}")
        staged[path] = updated.replace("\n", newline).encode("utf-8")
    if staged and len(staged) != len(TARGETS):
        raise ValueError("Partial industry installation")
    for path, data in staged.items():
        path.write_bytes(data)
