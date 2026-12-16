"""Share the three-day exchange across battle, AI, preview and sector assessment."""
from hashlib import sha256
from pathlib import Path

PKG = "age/of/civilizations2/jakowski/lukasz"
P = "L" + PKG + "/"
HOOK = "LandExchange399s26"
COMBAT = "DivisionCombat"
PREVIEW = "CombatPreview399q"
ASSESS = "BattleAssessment"
AI = "DivisionAi"
MAIN = "AiBreakthrough399s20"
TARGETS = {
    COMBAT: "81feea42418980f29e4929257ca0494bc4417c2595bb629f0a23f030a0df2488",
    PREVIEW: "f3372e0f9b501a529371fda4f3e9535c6fc046a08fd3f8a50df7201de8409092",
    AI: "fcf08910f9293722c6f15183d4bd93f03fc4d57052180b95ed3c1b952bf5b651",
    ASSESS: "062aebe1829a7a0e178aa7a0119617a5955c0f666a8e0fb06098fe894914d5c6",
    MAIN: "82118238e04c2687f47277eb44f21c2a99170ea7958f0c0399a4b287493ef629",
}
L = "Ljava/util/List;"
RESULT = P + "DivisionCombat$CombatEstimate;"
EXCHANGE = f"({L}{L}IDDI){RESULT}"
CHECK = f"({L}{L}I)Z"
LOSS = f"({P}DivisionModel$Division;IDDD)I"
ENABLED = (HOOK, "enabled", CHECK)
WIDTH = (COMBAT, "widthEstimate", EXCHANGE)
RESOLVE = (COMBAT, "turnlogBody_resolve", f"({L}I)V")
CASUALTIES = (COMBAT, "turnlogBody_casualties", f"({L}IIIDDDDZ)V")
FORECAST = (AI, "organizationRatio", f"(I{L}I)D")
EVALUATE = (PREVIEW, "evaluate", f"({L}{L}{L}II){P}{PREVIEW};")
SECTOR = (ASSESS, "percent", f"({L}{L}IDD)D")
PLANNED = (ASSESS, "percent", f"({L}{L}I)D")
RANK = (MAIN, "evaluate", f"(IILjava/util/Set;{P}DivisionRuntime$World;DD){P}{MAIN}$Wave;")
CALLS = {
    WIDTH: {(HOOK, "estimate", EXCHANGE): 1,
            ("LandBalance399s20", "adjust", f"({RESULT}{L}{L}I)V"): 1},
    RESOLVE: {WIDTH: 1, ENABLED: 1},
    CASUALTIES: {(HOOK, "loss", LOSS): 1},
    FORECAST: {WIDTH: 1, ENABLED: 1},
    EVALUATE: {WIDTH: 1, ENABLED: 1},
    SECTOR: {ENABLED: 1, PLANNED: 1},
    RANK: {(HOOK, "mainScore", "(DI)D"): 1, FORECAST: 1},
}

H = f"{P}{HOOK};->"
C = f"{P}{COMBAT};->"
T = P + "DivisionTactics;->"


def before(anchor, block):
    return anchor, block + anchor


# Operate within a single method. No register expansion. A null estimate
# preserves the complete s25 branch including the single common adjustment.
EDITS = {
    # On a single-origin wave v15 is its committed count, v9 is one,
    # and p2 contains exactly that origin. Use the existing filtered count
    # of defended sectors. Reuse v4 before the target constructor and adjust
    # only the score contribution in v2:v3. The stored ratio stays unchanged.
    RANK: (
        before(f"    new-instance v4, {P}AiAssault288$Target;", f"""\
    if-nez v10, :s26_target
    if-le v15, v9, :s26_target
    invoke-interface/range {{p2 .. p2}}, Ljava/util/Set;->iterator()Ljava/util/Iterator;
    move-result-object v4
    invoke-interface {{v4}}, Ljava/util/Iterator;->next()Ljava/lang/Object;
    move-result-object v4
    check-cast v4, {P}{MAIN}$Origin;
    iget v4, v4, {P}{MAIN}$Origin;->sectors:I
    invoke-static {{v2, v3, v4}}, {H}mainScore(DI)D
    move-result-wide v2
    :s26_target
"""),
    ),
    WIDTH: (
        before("    .line 15\n    move-object/from16 v0, p0\n", f"""\
    invoke-static/range {{p0 .. p7}}, {H}estimate{EXCHANGE}
    move-result-object v0
    if-nez v0, :s26_adjust

"""),
        before("    move-object/from16 v1, p0\n    move-object/from16 v2, p1\n",
               "    :s26_adjust\n"),
    ),
    RESOLVE: (
        # v86 dies after attackSuffix. Keep the opening decision across both
        # reports and daily settlement, even if the reserve roster changes.
        # Save aLimit in v35:v36 on both branches. Supply neutral doubles
        # instead of rescanning both sides for unused legacy piercing scores.
        before(f"    invoke-static {{v1}}, {C}piercing({L})D", f"""\
    invoke-static {{v1, v2, v3}}, {H}enabled{CHECK}
    move-result v86
    if-eqz v86, :s26_old_tactics
    move-wide/from16 v35, v5
    const-wide/16 v5, 0x0
    const-wide/16 v22, 0x0
    const-wide/16 v38, 0x0
    const-wide/high16 v40, 0x3ff0000000000000L
    goto :s26_pursuit

    :s26_old_tactics
"""),
        before(f"    invoke-static {{v1}}, {C}pursuit({L})D", "    :s26_pursuit\n"),
        # Bypass the obsolete shock and breakthrough percentages. Initialize
        # v56:v57 too, as ART checks even the later legacy report path.
        before(r'    const-string v6, " \u00b7 \u7a33\u56fa\u6253\u51fb \u00d7"', """\
    if-eqz v86, :s26_old_note
    const-wide/16 v56, 0x0
    const-string v6, " · 软硬攻按硬度折算 · 攻看突破，守看防御"
    invoke-virtual {v5, v6}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    move-result-object v5
    goto :s26_note_done

    :s26_old_note
"""),
        before("    :try_end_274\n", "    :s26_note_done\n"),
        # Daily398t$Hit.piercing is read only by Hit.apply, forwarded unchanged
        # to casualties p6. Set the internal -2.0 token only for these two
        # calls. v16:v17 (attacker hit) is copied to v11:v12 after the call,
        # but that value is consumed only by the skipped armorEnvironment note.
        before(f"    invoke-static/range {{v10 .. v21}}, {P}Daily398t;->attack({L}IIIDDDD)V", """\
    if-eqz v86, :s26_attack
    const-wide/high16 v16, -0x4000000000000000L
    :s26_attack
"""),
        before(f"    invoke-static/range {{v16 .. v27}}, {P}Daily398t;->defense({L}IIIDDDD)V", """\
    if-eqz v86, :s26_defense
    const-wide/high16 v22, -0x4000000000000000L
    :s26_defense
"""),
        before(r'    const-string v5, "\n\u7a81\u7834\u9632\u62a4\u51cf\u8f7b\u7ec4\u7ec7\u53cd\u51fb "', """\
    if-eqz v86, :s26_old_armor
    const-string v5, "\\n装甲按敌方穿甲分档减伤\\n"
    goto :s26_armor_done

    :s26_old_armor
"""),
        ('    const-string v5, "%\\n"\n',
         '    const-string v5, "%\\n"\n    :s26_armor_done\n'),
    ),
    CASUALTIES: (
        (f"    invoke-static/range {{v0 .. v7}}, {P}DivisionModel;->battleLoss{LOSS}",
         f"    invoke-static/range {{v0 .. v7}}, {H}loss{LOSS}"),
    ),
    # Keep the existing pursuit, s14 scaling, reserve discount and organization
    # weighting. v6 is dead after widthEstimate in organizationRatio.
    FORECAST: (
        before(f"    invoke-static {{v1}}, {C}piercing({L})D", f"""\
    invoke-static {{v0, v1, v2}}, {H}enabled{CHECK}
    move-result v6
    const-wide/16 v4, 0x0
    if-nez v6, :s26_predicted

"""),
        before(f"    iget-wide v12, v3, {RESULT}->dPressure:D", "    :s26_predicted\n"),
        before(f"    invoke-static {{v0, v2, v4, v5}}, {T}shock({L}ID)D",
               "    if-nez v6, :s26_pursuit\n"),
        before(f"    invoke-static {{v0}}, {C}pursuit({L})D", "    :s26_pursuit\n"),
        before(f"    invoke-static {{v0, v2, v4, v5}}, {T}breakthrough({L}ID)D",
               "    if-nez v6, :s26_ratio\n"),
        before(f"    invoke-static {{v7}}, {C}count({L})J", "    :s26_ratio\n"),
    ),
    # v9 was the high half of a temporary. Use v1 instead as the branch
    # result until dPressure is loaded over v0:v1, then reuse v9.
    EVALUATE: (
        before(f"    invoke-static {{p2}}, {C}piercing({L})D", f"""\
    invoke-static {{p1, p2, p3}}, {H}enabled{CHECK}
    move-result v1
    const-wide/16 v2, 0x0
    if-nez v1, :s26_incoming

"""),
        before(f"    iget-wide v4, v0, {RESULT}->aPressure:D", "    :s26_incoming\n"),
        before(f"    invoke-static {{p1, p3, v2, v3}}, {T}breakthrough({L}ID)D",
               "    if-nez v1, :s26_pressure\n"),
        before(f"    iget-wide v0, v0, {RESULT}->dPressure:D",
               "    :s26_pressure\n    move v9, v1\n"),
        before(f"    invoke-static {{p1, p3, v2, v3}}, {T}shock({L}ID)D",
               "    if-nez v9, :s26_pursuit\n"),
        before("    const-wide/high16 v2, 0x3ff0000000000000L    # 1.0\n",
               "    :s26_pursuit\n"),
    ),
    # Sector estimates may contain legacy power outside the two force lists.
    # Only a pure division battle can safely reuse the ordinary planned preview.
    SECTOR: (
        before("    .line 123\n", f"""\
    const-wide/16 v2, 0x0
    cmpl-double v4, p3, v2
    if-nez v4, :s26_legacy_sector
    cmpl-double v4, p5, v2
    if-nez v4, :s26_legacy_sector
    invoke-static {{v0, v1, p2}}, {H}enabled{CHECK}
    move-result v4
    if-eqz v4, :s26_legacy_sector
    invoke-static {{v0, v1, p2}}, {P}{ASSESS};->percent{PLANNED[2]}
    move-result-wide v2
    return-wide v2

    :s26_legacy_sector
"""),
    ),
}


def _transform(name, source, reverse):
    if name not in TARGETS:
        raise ValueError(f"Unknown combat class {name}")
    for (owner, method, proto), edits in EDITS.items():
        if owner != name:
            continue
        header = f" {method}{proto}\n"
        if source.count(header) != 1:
            raise ValueError(f"Missing or ambiguous method {name}.{method}")
        head, _, rest = source.partition(header)
        body, end, tail = rest.partition(".end method")
        for old, new in reversed(edits) if reverse else edits:
            if reverse:
                old, new = new, old
            if body.count(old) != 1:
                raise ValueError(f"Missing or ambiguous anchor in {name}.{method}: {old}")
            body = body.replace(old, new)
        source = head + header + body + end + tail
    return source


def restore(name: str, source: str) -> str:
    original = _transform(name, source, True)
    if sha256(original.encode()).hexdigest() != TARGETS[name]:
        raise ValueError(f"Combat baseline mismatch in {name}")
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
        raise ValueError("Partial combat installation")
    for path, data in staged.items():
        path.write_bytes(data)
