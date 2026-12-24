"""Add editable presets, expose existing support companies and stage AI upgrades."""
from hashlib import sha256
from pathlib import Path

PKG = "age/of/civilizations2/jakowski/lukasz"
P = f"L{PKG}/"
PANEL = "DivisionUi$Panel"
AI = "AiForceProd399s15"
LAND = "LandWarfare399s14"
HELPER = "Presets399s26"
HOOK = P + HELPER + ";->"
STATE = P + "DivisionModel$State;"
TPL = P + "DivisionModel$Template;"

TARGETS = {
    PANEL: "65d811b269646e4135e178e62ed4b3a84d4dd9e124ce2eb309ba6cee34301747",
    "TemplateSupport": "0098da07fa64e386827a4f7f0f064e1ef26e01ae46a617d0aa377af7bc53975d",
    "Ai310": "a3d3e2ae9f346966c627d24e5e345e737a2c3fa3b507de636b175388a72f777a",
    AI: "3ef11f17e8f7b2ba6cb4d8ad9da4dfc5054bbc4b0822356acf5faa157684c8d4",
    LAND: "5c31d604353e3863b5ce4172741ba19b2557e00b0d619344bd863eb5450adb03",
    "DivisionModel$State": "2f1e1ed3baf52e871be576b9dba19f997dc5ca3afa6dae33a913873f0fcf2501",
}

CALLS = {
    ("DivisionModel$State", "next", "()J"): {(HELPER, "skipTaken", f"({STATE})V"): 1},
    (PANEL, "templates", "()V"): {(HELPER, "button", f"({P}{PANEL};)V"): 1},
    ("TemplateSupport", "slots", f"({TPL})[I"): {(HELPER, "visible", "([I)V"): 1},
    (AI, "ensureUpgradedAiTemplates", f"(I{STATE})V"): {
        (HELPER, "owns", f"(I{STATE})Z"): 1,
        (HELPER, "infantry", f"({STATE}D)V"): 1,
        (HELPER, "armor", f"({STATE})V"): 1,
    },
    (AI, "addMissingTemplate", f"({STATE}Z)V"): {
        (HELPER, "freeId", f"({STATE})J"): 1,
        ("ArmyDesign398s", "groupNew", f"({TPL})V"): 1,
        (HELPER, "appendWide", f"({STATE}{TPL})V"): 1,
    },
    (AI, "shouldSkipDisabledAiTemplate", f"({TPL})Z"): {(HELPER, "disabled", f"({TPL})Z"): 1},
    (LAND, "ensureAiWideTemplates", f"(I{STATE})V"): {
        (HELPER, "owns", f"(I{STATE})Z"): 1,
        (HELPER, "freeId", f"({STATE})J"): 1,
        ("ArmyDesign398s", "groupNew", f"({TPL})V"): 1,
        (HELPER, "appendWide", f"({STATE}{TPL})V"): 1,
    },
}

CREATE = (r'    const-string v1, "\u521b\u5efa\u65b0\u7f16\u5236  +"' + "\n\n"
          f"    invoke-virtual {{p0, v1, v0}}, {P}{PANEL};->button(Ljava/lang/String;Ljava/lang/Runnable;)V")
GATE = "    :cond_1e\n    const/4 v0, 0x1\n\n    .line 30"
ARMOR = f"    invoke-static {{p1, v0}}, {P}{AI};->addMissingTemplate({STATE}Z)V"
APPEND = (f"    iget-object p0, p0, {STATE}->templates:Ljava/util/List;\n\n"
          "    invoke-interface {p0, v5}, Ljava/util/List;->add(Ljava/lang/Object;)Z")
SKIP = "    .line 206\n    invoke-static {}, " + P + "CompleteConfig399s15;->ensureLoaded()V"
FALLBACK = (f"    iget-object p0, p1, {STATE}->templates:Ljava/util/List;\n\n"
            "    invoke-interface {p0, v2}, Ljava/util/List;->add(Ljava/lang/Object;)Z")

EDITS = {
    "DivisionModel$State": (
        (".method next()J\n    .registers 6",
         f".method next()J\n    .registers 6\n\n    invoke-static {{p0}}, {HOOK}skipTaken({STATE})V"),
    ),
    PANEL: (
        (CREATE, CREATE + f"\n\n    invoke-static {{p0}}, {HOOK}button({P}{PANEL};)V"),
    ),
    "TemplateSupport": (
        # The index must be below five. Restore six as the type bound before checking p2.
        ("    const/4 v0, 0x6\n\n    if-ge p1, v0, :cond_53",
         "    const/4 v0, 0x5\n\n    if-ge p1, v0, :cond_53\n\n    const/4 v0, 0x6"),
        ("    return-object v2",
         f"    invoke-static {{v2}}, {HOOK}visible([I)V\n\n    return-object v2"),
    ),
    "Ai310": (
        # Scan all six for existing types, only the five visible positions for insertions.
        ("    :goto_14\n    array-length v1, v0", "    :goto_14\n    const/4 v1, 0x5"),
    ),
    LAND: (
        # The legacy pure-infantry fallback runs independently of the industry gates.
        # p0 is still the country at cond_23. Later v2 is a copy and v0:v1 is zero.
        ("    .line 65\n    :cond_23", "    .line 65\n    :cond_23\n"
         f"    invoke-static {{p0, p1}}, {HOOK}owns(I{STATE})Z\n\n"
         "    move-result v0\n\n    if-eqz v0, :cond_117\n"),
        ("    :cond_a4\n    const-wide/16 v8, 0x1\n\n    add-long/2addr v3, v8",
         "    :cond_a4\n"
         f"    invoke-static {{p1}}, {HOOK}freeId({STATE})J\n\n    move-result-wide v3\n\n"
         "    cmp-long p0, v3, v0\n\n    if-lez p0, :cond_117"),
        ("    :try_start_e0\n    invoke-virtual {v2},",
         f"    :try_start_e0\n    invoke-static {{v2}}, {P}ArmyDesign398s;->groupNew({TPL})V\n\n"
         "    invoke-virtual {v2},"),
        (FALLBACK, f"    invoke-static {{p1, v2}}, {HOOK}appendWide({STATE}{TPL})V"),
    ),
    AI: (
        (GATE, "    :cond_1e\n"
         f"    invoke-static {{p0, p1}}, {HOOK}owns(I{STATE})Z\n\n"
         "    move-result v0\n\n    if-eqz v0, :cond_4e\n\n    const/4 v0, 0x1\n\n    .line 30"),
        # After factories() v2:v3 holds the military capacity on every incoming path.
        # A disabled armor branch can still use infantry. Earlier exits bypass both.
        *((f"    {test}, :cond_4e", f"    {test}, :s26_foot")
          for test in ("if-eqz v4", "if-ltz v6", "if-ge v4, v1", "if-lez p0")),
        (ARMOR, ARMOR + f"\n\n    invoke-static {{p1}}, {HOOK}armor({STATE})V\n\n"
         "    :s26_foot\n"
         f"    invoke-static {{p1, v2, v3}}, {HOOK}infantry({STATE}D)V"),
        # v5 is the validated copy and v3:v4 remains zero. Only publish the new
        # sequence after the native duplicate, validation and size checks.
        ("    :cond_96\n    const-wide/16 v0, 0x1\n\n    add-long/2addr v6, v0",
         "    :cond_96\n"
         f"    invoke-static {{p0}}, {HOOK}freeId({STATE})J\n\n    move-result-wide v6\n\n"
         "    cmp-long v2, v6, v3\n\n    if-lez v2, :cond_e8\n\n"
         f"    invoke-static {{v5}}, {P}ArmyDesign398s;->groupNew({TPL})V"),
        (APPEND, f"    invoke-static {{p0, v5}}, {HOOK}appendWide({STATE}{TPL})V"),
        (SKIP, SKIP + f"\n\n    invoke-static {{p0}}, {HOOK}disabled({TPL})Z\n\n"
         "    move-result v0\n\n    if-eqz v0, :s26_enabled\n\n    return v0\n\n    :s26_enabled"),
    ),
}


def _transform(name: str, source: str, reverse: bool) -> str:
    if name not in TARGETS:
        raise ValueError(f"Unknown template target {name}")
    changes = reversed(EDITS[name]) if reverse else EDITS[name]
    for before, after in changes:
        old, new = (after, before) if reverse else (before, after)
        if source.count(old) != 1:
            raise ValueError(f"Missing or ambiguous template anchor in {name}: {old[:64]}")
        source = source.replace(old, new)
    return source


def restore(name: str, source: str) -> str:
    original = _transform(name, source, True)
    if sha256(original.encode()).hexdigest() != TARGETS[name]:
        raise ValueError(f"Template baseline mismatch in {name}")
    return original


def patch_all(smali: Path) -> None:
    root = smali / PKG if (smali / PKG).is_dir() else smali
    staged = {}
    for name, expected in TARGETS.items():
        path = root / (name + ".smali")
        raw = path.read_bytes().decode("utf-8")
        source = raw.replace("\r\n", "\n")
        if sha256(source.encode()).hexdigest() != expected:
            restore(name, source)
            continue
        updated = _transform(name, source, False)
        restore(name, updated)
        newline = "\r\n" if "\r\n" in raw else "\n"
        staged[path] = updated.replace("\n", newline).encode("utf-8")
    if staged and len(staged) != len(TARGETS):
        raise ValueError("Partial template installation")
    for path, data in staged.items():
        path.write_bytes(data)
