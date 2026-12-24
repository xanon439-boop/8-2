from pathlib import Path
import re


PKG = "Lage/of/civilizations2/jakowski/lukasz/"
SETTINGS = PKG + "Settings391;"
CIV = PKG + "Civilization;"
FLEET = PKG + "NavalRules$Fleet;"
GAME = PKG + "Game;"


def replace(body, old, new, count=1):
    if body.count(old) != count:
        raise ValueError(f"Expected {count} occurrences of {old!r}")
    return body.replace(old, new)


def edit(path, signature, transform):
    source = path.read_text()
    pattern = rf"(?m)^\.method (?:[^\n]+ )?{re.escape(signature)}\n[\s\S]*?^\.end method$"
    matches = list(re.finditer(pattern, source))
    if len(matches) != 1:
        raise ValueError(f"Expected one {signature} in {path.name}")
    match = matches[0]
    path.write_text(source[:match.start()] + transform(match[0]) + source[match.end():])


def fields(path, anchor, addition):
    path.write_text(replace(path.read_text(), anchor, anchor + "\n" + addition))


def party_cooldowns(body, count):
    old = f"{PKG}PartyGovernment;->option({CIV}Ljava/lang/String;III)I"
    return replace(body, old, f"{SETTINGS}->cooldown({CIV}Ljava/lang/String;III)I", count)


def experience_config(body):
    start = body.index('    const-string v5, "maxPerTurn"\n')
    end = body.index("    .line 73\n", start)
    return body[:start] + f"""    sget v5, {PKG}GeneralXp292;->PER_TURN:I

    invoke-static {{v3, v5}}, {SETTINGS}->experience(Lcom/badlogic/gdx/utils/JsonValue;I)I

    move-result v5

    sput v5, {PKG}GeneralXp292;->PER_TURN:I

""" + body[end:]


def experience_used(body):
    anchor = f"    sget v6, {PKG}GeneralXp292;->PER_TURN:I\n"
    return replace(body, anchor, anchor + f"\n    invoke-static {{v6}}, {SETTINGS}->experienceLimit(I)I\n\n    move-result v6\n")


def new_repair(body):
    old = f"repairWith({FLEET}II)Z"
    delegate = f""".method static {old}
    .registers 4

    invoke-static {{p0, p1, p2}}, {SETTINGS}->repair({FLEET}II)Z

    move-result v0

    return v0
.end method

"""
    body = replace(body, old, f"repairAmount391({FLEET}II)Z")
    for bonus in ("0xf", "0x14"):
        body = replace(body, f"    add-int/lit8 v10, v10, {bonus}\n\n", "")
    return delegate + body


def save_anchor(body, owner):
    anchor = f"    iput v0, p0, {owner}->tempoClock390:I\n"
    return replace(body, anchor, anchor + f"\n    invoke-static {{}}, {SETTINGS}->savedAnchor()I\n\n    move-result v0\n\n    iput v0, p0, {owner}->settings391Anchor:I\n")


def load_anchor(body, owner, saved_register, civ_count_register):
    anchor = f"    invoke-static {{v3}}, {PKG}Tempo390;->loadClock(I)V\n"
    body = replace(body, anchor, anchor + f"\n    iget v3, {saved_register}, {owner}->settings391Anchor:I\n\n    iput v3, p0, {GAME}->settings391Anchor:I\n")
    anchor = f"    iput {civ_count_register}, p0, {GAME}->iCivsSize:I\n"
    return replace(body, anchor, anchor + f"\n    invoke-static/range {{p0 .. p0}}, {SETTINGS}->loaded({GAME})V\n")


def scenario_anchor(body):
    anchor = f"    iput-object v0, p0, {GAME}->campaignTension:{PKG}TensionBalance$Snapshot;\n"
    return replace(body, anchor, anchor + f"\n    iput v0, p0, {GAME}->settings391Anchor:I\n\n"
                   f"    sput-object v0, {PKG}DecisionsUi;->sessionGame:Ljava/lang/Object;\n")


def ai_propaganda(body):
    anchor = f"    invoke-static {{v0, v9, v5, v2}}, {PKG}DecisionsUi;->adoptDecision(ILjava/lang/String;II)Z\n"
    decision = PKG + "DecisionDesk$Decision;"
    return replace(body, anchor, f"""    sget-object v10, {decision}->PROPAGANDA:{decision}

    iget v10, v10, {decision}->cooldown:I

    invoke-static {{v0, v9, v5, v10}}, {PKG}DecisionsUi;->adoptDecision(ILjava/lang/String;II)Z
""")


def tension_decision_cooldowns(body):
    body = replace(body, "    const/16 v7, 0xf\n", "    const/16 v7, 0x1e\n")
    return replace(body, '    const/16 v8, 0x14\n\n    const-string v9, "\\u4e16',
                   '    const/16 v8, 0x28\n\n    const-string v9, "\\u4e16')


def patch(root: Path):
    edit(root / "PartyDecisions.smali", f"cooldown({CIV}{PKG}PartyDecisions$Action;)I", lambda b: party_cooldowns(b, 2))
    edit(root / "PartyRoutes.smali", f"execute({GAME}I{PKG}PartyPolitics$State;I{PKG}PartyRoutes$Route;Z)Z",
         lambda b: party_cooldowns(b, 2))
    edit(root / "GeneralXp292.smali", "load()V", experience_config)
    edit(root / "GeneralXp292.smali", f"combat(I{PKG}DivisionModel$Division;Z)D", experience_used)
    fields(root / "NavalRules$Fleet.smali", f".field combat:{PKG}SeaBattle$Status;\n",
           ".field repairTurn391:J\n\n.field repairCarry391:I\n")
    edit(root / "SeaBattle.smali", f"repairWith({FLEET}II)Z", new_repair)

    anchor = f".field campaignTension:{PKG}TensionBalance$Snapshot;\n"
    for name in ("Game", "Save_GameData", "Save_GameData_1"):
        fields(root / f"{name}.smali", anchor, ".field settings391Anchor:I\n")
    for mode, save, saved_reg, civ_reg in (
        ("loadSavedGame", "Save_GameData", "v0", "v3"),
        ("loadSavedGame_NEW", "Save_GameData_1", "v1", "v1"),
    ):
        owner = PKG + save + ";"
        edit(root / f"{save}.smali", "buildData()V", lambda b: save_anchor(b, owner))
        edit(root / "Game.smali", f"{mode}(I)V", lambda b: load_anchor(b, owner, saved_reg, civ_reg))
    for method in ("loadScenario(Z)V", "loadScenario_RandomGame()V"):
        edit(root / "Game.smali", method, scenario_anchor)

    edit(root / "EconomyRules.smali", f"cooldown({CIV})I",
         lambda b: replace(b, "    const-wide/16 v4, 0xa\n", "    const-wide/16 v4, 0x14\n"))
    decision = PKG + "DecisionDesk$Decision;"
    edit(root / "DecisionDesk$Decision.smali", "<clinit>()V", tension_decision_cooldowns)
    edit(root / "DecisionDesk$Status.smali", f"effect({decision})Ljava/lang/String;",
         lambda b: replace(b, r"\uff08\u5168\u7403\u6bcf\u56de\u5408\u5171\u7528\u989d\u5ea6\uff09",
                           "（执行后立即生效）"))
    edit(root / "DecisionDesk$Status.smali", f"requirement({decision})Ljava/lang/String;",
         lambda b: replace(b, r"\u672c\u56de\u5408\u5168\u7403\u964d\u538b\u989d\u5ea6\u5df2\u7528\u5b8c",
                           "当前世界紧张度无法进一步降低"))
    edit(root / "DecisionsUi.smali", "ai(I)V", ai_propaganda)
