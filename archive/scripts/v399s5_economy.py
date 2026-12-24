"""Economic and calendar corrections layered on the screen-2 DEX."""

from pathlib import Path

from patch388 import P, PKG, cut, method, once

SOURCES = [
    "src/v399s5/economy/Economy399s5.java",
    "src/v399s5/economy/LegacyEconomyClock399s5.java",
]

ECON = P + "Economy399s5;"
CLOCK = P + "LegacyEconomyClock399s5;"
COUNTRY = P + "IndustryRules$Country;"
MARKET = P + "CampaignTrade$Market;"
RESULT = P + "CampaignTrade$Result;"
TRADE = P + "CampaignTrade;"
DESK = P + "CampaignTrade$Desk;"
SNAP = P + "TradeDeskData400$Snap;"
LAYOUT = P + "TradeDeskLayout400$Layout;"
PANELS = P + "TradePanels399s;"
FIGURES = P + "TradePanels399s$Figures;"
TEMPO = P + "Tempo390;"
CALENDAR = P + "Game_Calendar;"
RECRUIT = P + "DivisionModel$Recruit;"
STRING = "Ljava/lang/String;"
BUILDER = "Ljava/lang/StringBuilder;"


def source_field(source, anchor, *fields):
    return once(source, anchor, "\n\n".join((*fields, anchor)))


def seed_market(source):
    new_result = f"    invoke-direct {{v4, p2}}, {RESULT}-><init>(I)V\n\n    aput-object v4, v3, v2"
    return method(source, f"<init>({P}Game;IZ)V", lambda body: once(
        body, new_result, new_result + f"\n\n    invoke-static {{p0, v2}}, {ECON}->seed({MARKET}I)V"))


def trade(source):
    new_result = f"    invoke-direct {{v5, v6}}, {RESULT}-><init>(I)V"
    source = method(source, f"productionEstimate(I){RESULT}", lambda body: once(
        body, new_result, new_result + f"\n\n    invoke-static {{v5, v4}}, {ECON}->seed({RESULT}{COUNTRY})V"))
    saved = f"    invoke-static {{v3, v2, v5}}, {TRADE}->saveStock({COUNTRY}{RESULT}Z)V"
    return method(source, f"settle({P}Game;I)V", lambda body: once(
        body, saved, saved + f"\n\n    invoke-static {{v3, v2, v5}}, {ECON}->publish({COUNTRY}{RESULT}Z)V"))


def material_carry(source):
    source = source_field(source, ".field materialStock148:[I", ".field materialHalfCarry399s5:I")
    fields = """    invoke-virtual {p1}, Ljava/io/ObjectInputStream;->readFields()Ljava/io/ObjectInputStream$GetField;

    move-result-object v0"""
    return method(source, "readObject(Ljava/io/ObjectInputStream;)V", lambda body: once(
        body, fields, fields + f"""

    const-string v1, "materialHalfCarry399s5"
    const/4 v2, 0x0
    invoke-virtual {{v0, v1, v2}}, Ljava/io/ObjectInputStream$GetField;->get({STRING}I)I
    move-result v4
    iput v4, p0, {COUNTRY}->materialHalfCarry399s5:I"""))


def trade_panels(source):
    source = method(source, f"figures({DESK}{RESULT}I){FIGURES}", lambda body: once(
        body, "    return-object v0", f"""    invoke-static {{v0, p1, p2}}, {ECON}->exactFigures({FIGURES}{RESULT}I)V

    return-object v0"""))

    def account(body):
        for field, exact, register in (("domestic", "domesticExact399s5", "v0"), ("net", "netExact399s5", "p1")):
            find = f"""    iget {register}, p1, {FIGURES}->{field}:I

    invoke-virtual {{p0, {register}}}, {BUILDER}->append(I){BUILDER}"""
            replacement = f"""    iget-wide v0, p1, {FIGURES}->{exact}:D

    invoke-static {{v0, v1}}, {ECON}->exactNumber(D){STRING}

    move-result-object v0

    invoke-virtual {{p0, v0}}, {BUILDER}->append({STRING}){BUILDER}"""
            body = once(body, find, replacement)
        return body

    return method(source, f"account({BUILDER}{DESK}{RESULT}I)V", account)


def trade_view(source):
    def figures(body):
        for field, exact, annotation in (("domestic", "domesticExact399s5", ""), ("net", "netExact399s5", "    .line 289\n")):
            find = f"""    iget v0, p0, {FIGURES}->{field}:I

{annotation}    invoke-static {{v0}}, Ljava/lang/String;->valueOf(I){STRING}"""
            replacement = f"""    iget-wide v0, p0, {FIGURES}->{exact}:D

{annotation}    invoke-static {{v0, v1}}, {ECON}->exactNumber(D){STRING}"""
            body = once(body, find, replacement)
        return body

    source = method(source, f"figureValues({FIGURES}Z)[{STRING}", figures)
    batch = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"
    return method(source, f"drawHeader({batch}{LAYOUT}{SNAP}I)V", lambda body: cut(
        body, '    .line 308\n    const-string v1, "-"', "    :goto_d0\n", f"""    invoke-static {{v9, v14}}, {ECON}->headerBalance({SNAP}I){STRING}
    move-result-object v1

"""))


def law(source):
    return method(source, f"ai({P}Game;)V", lambda body: once(
        body, f"    invoke-static {{v4, v6}}, {P}Law341;->setTrade(II)V",
        f"    invoke-static {{v4, v6}}, {ECON}->chooseTradeLaw(II)V"))


def save_header(source, name):
    owner = P + name + ";"
    source = source_field(source, ".field tempoClock390:I", ".field legacyDay399s5:J", ".field legacySpeed399s5:F")
    seal = f"    iput v0, p0, {owner}->tempoClock390:I"
    return method(source, "buildData()V", lambda body: once(body, seal, seal + f"""

    invoke-static {{}}, {CLOCK}->savedDay()J
    move-result-wide v0
    iput-wide v0, p0, {owner}->legacyDay399s5:J

    invoke-static {{}}, {CLOCK}->savedSpeed()F
    move-result v0
    iput v0, p0, {owner}->legacySpeed399s5:F"""))


def restore_headers(source):
    for name, receiver in (("Save_GameData", "v0"), ("Save_GameData_1", "v1")):
        owner = P + name + ";"
        anchor = f"""    iget v3, {receiver}, {owner}->GAME_SPEED:F

    sput v3, {CALENDAR}->GAME_SPEED:F"""
        source = once(source, anchor, anchor + f"""

    invoke-static {{{receiver}}}, {TEMPO}->restoreLegacyDate399s5({owner})V""")
    return source


def legacy_clock(source):
    source = method(source, "deadline(I)I", lambda _: f""".method static deadline(I)I
    .registers 2

    invoke-static {{}}, {TEMPO}->legacyAnchor399s5()I
    move-result v0
    invoke-static {{p0, v0}}, {CLOCK}->deadline(II)I
    move-result p0
    return p0
.end method""")
    for signature in ("newWorld()V", "loadClock(I)V"):
        source = method(source, signature, lambda body: once(
            body, "    return-void", f"    invoke-static {{}}, {CLOCK}->reset()V\n\n    return-void"))
    source = method(source, "oldGuarantee(I)I", lambda body: once(
        body, f"    invoke-static {{p0}}, {TEMPO}->doubleTurns(I)I", f"""    invoke-static {{}}, {TEMPO}->legacyAnchor399s5()I
    move-result v0
    invoke-static {{p0, v0}}, {CLOCK}->guarantee(II)I"""))
    source = method(source, f"recruitEnd({RECRUIT})I", lambda body: cut(
        body, f"    iget v0, p0, {RECRUIT}->due:I\n\n    int-to-long v0, v0",
        f"    iput v1, p0, {RECRUIT}->duration390:I", f"""    iget v0, p0, {RECRUIT}->created:I
    iget v1, p0, {RECRUIT}->due:I
    invoke-static {{}}, {TEMPO}->legacyAnchor399s5()I
    move-result v2
    invoke-static {{v0, v1, v2}}, {CLOCK}->trainingDuration(III)I
    move-result v1

"""))
    source += f"""
.method private static legacyAnchor399s5()I
    .registers 2

    sget v0, {TEMPO}->cutover:I
    if-gtz v0, :ready
    invoke-static {{}}, {CLOCK}->hasAnchor()Z
    move-result v1
    if-nez v1, :ready
    sget v0, {CALENDAR}->TURN_ID:I
    :ready
    return v0
.end method

"""
    for name in ("Save_GameData", "Save_GameData_1"):
        owner = P + name + ";"
        source += f"""
.method static restoreLegacyDate399s5({owner})V
    .registers 6

    sget v0, {TEMPO}->cutover:I
    iget-wide v1, p0, {owner}->legacyDay399s5:J
    iget v3, p0, {owner}->legacySpeed399s5:F
    sget-boolean v4, {TEMPO}->legacyLoad:Z
    invoke-static {{v0, v1, v2, v3, v4}}, {CLOCK}->loaded(IJFZ)V
    return-void
.end method
"""
    return source


def checked_cost(source):
    return method(source, "cost(Ljava/util/Map;)I", lambda body: once(
        body, "    long-to-int p0, v0", """    const-wide/32 v2, 0xccccccc
    cmp-long p0, v0, v2
    if-gtz p0, :cond_1b

    long-to-int p0, v0"""))


def apply(smali_root):
    root = Path(smali_root)
    if (root / PKG).is_dir():
        root /= PKG
    transformations = {
        "IndustryRules$Country": material_carry,
        "CampaignTrade$Market": seed_market,
        "CampaignTrade": trade,
        "TradePanels399s$Figures": lambda source: source_field(
            source, ".field net:I", ".field domesticExact399s5:D", ".field netExact399s5:D"),
        "TradePanels399s": trade_panels,
        "TradeDeskView400": trade_view,
        "Law341": law,
        "Save_GameData": lambda source: save_header(source, "Save_GameData"),
        "Save_GameData_1": lambda source: save_header(source, "Save_GameData_1"),
        "Game": restore_headers,
        "Tempo390": legacy_clock,
        "CatalogFilesAuthority": checked_cost,
    }
    patched = {}
    for name, transform in transformations.items():
        target = root / (name + ".smali")
        patched[target] = transform(target.read_text(encoding="utf-8"))
    for target, source in patched.items():
        target.write_text(source, encoding="utf-8")
