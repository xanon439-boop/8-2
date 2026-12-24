"""Settle shore fuel, proposal terms and conference skips in the release DEX."""
import re


SOURCES = [
    "src/v399s4/command/PeaceTreatyTerms399s4.java",
    "src/v399s4/command/PeacePass399s4.java",
]

P = "Lage/of/civilizations2/jakowski/lukasz/"
GAME = P + "Game;"
CFG = P + "CFG;"
FUEL = P + "FuelLogistics;"
USAGE = P + "FuelLogistics$Usage;"
NAVAL = P + "NavalRules;"
FLEET = P + "NavalRules$Fleet;"
NAVY = P + "NavalRules$SavedState;"
DATA = P + "PeaceTreaty_GameData;"
MESSAGE = P + "PeaceTreaty_GameData_MessageData;"
VIEW = P + "PeaceTreaty_Data;"
IDENTITY = P + "PeaceIdentity399;"
RULES = P + "WarDiplomacyRules;"
TERMS = P + "PeaceTreatyTerms399s4;"
PASS = P + "PeacePass399s4;"


def once(source, before, after):
    if source.count(before) != 1:
        raise ValueError(f"Command patch expected one anchor: {before}")
    return source.replace(before, after, 1)


def edit(source, signature, transform):
    pattern = re.compile(r"^\.method [^\n]*\b" + re.escape(signature) + r"\n.*?^\.end method", re.M | re.S)
    methods = list(pattern.finditer(source))
    if len(methods) != 1:
        raise ValueError(f"Command patch expected one method: {signature}")
    method = methods[0]
    return source[:method.start()] + transform(method[0]) + source[method.end():]


def shore_fuel(read):
    signature = f"navalTurn(I{NAVY})V"
    wrapper = f""".method static declared-synchronized {signature}
    .registers 5

    if-eqz p1, :return

    invoke-static {{}}, {P}PhaseClock;->turn()I

    move-result v0

    invoke-static {{}}, {P}Game_Calendar;->currentTurn()I

    move-result v1

    if-ne v0, v1, :return

    add-int/lit8 v0, v0, 0x1

    const-class v2, {FUEL}

    monitor-enter v2

    :try_start
    iget v1, p1, {NAVY}->navalFuelTurnPlusOne399s4:I

    if-eq v1, v0, :done

    invoke-static {{p0, p1}}, {FUEL}->allocateNavalFuel399s4(I{NAVY})V

    iput v0, p1, {NAVY}->navalFuelTurnPlusOne399s4:I

    :done
    monitor-exit v2
    :try_end
    .catchall {{:try_start .. :try_end}} :failed

    :return
    return-void

    :failed
    move-exception v0

    monitor-exit v2

    throw v0
.end method"""
    body = edit(read("FuelLogistics"), signature, lambda source: wrapper + "\n\n" + once(
        source, f".method static {signature}", f".method private static allocateNavalFuel399s4(I{NAVY})V",
    ))
    body += f"""
.method static prepareShoreFuel399s4()V
    .registers 5

    sget-object v0, {CFG}->game:{GAME}

    if-eqz v0, :done

    invoke-static {{}}, {P}PhaseClock;->turn()I

    move-result v1

    invoke-static {{}}, {P}Game_Calendar;->currentTurn()I

    move-result v2

    if-ne v1, v2, :done

    invoke-static {{}}, {NAVAL}->ensureZones()V

    invoke-virtual {{v0}}, {GAME}->getCivsSize()I

    move-result v1

    const/4 v2, 0x1

    :next_country
    if-ge v2, v1, :done

    invoke-static {{v2}}, {P}FrontlineRules;->valid(I)Z

    move-result v3

    if-eqz v3, :increment

    sget-object v3, {NAVAL}->STATES:Ljava/util/Map;

    invoke-static {{v2}}, Ljava/lang/Integer;->valueOf(I)Ljava/lang/Integer;

    move-result-object v4

    invoke-interface {{v3, v4}}, Ljava/util/Map;->containsKey(Ljava/lang/Object;)Z

    move-result v3

    if-nez v3, :allocate

    invoke-virtual {{v0, v2}}, {GAME}->getCiv(I){P}Civilization;

    move-result-object v3

    iget-object v3, v3, {P}Civilization;->civGameData:{P}Save_Civ_GameData;

    iget-object v3, v3, {P}Save_Civ_GameData;->industry:{P}IndustryRules$Country;

    if-eqz v3, :increment

    iget-object v3, v3, {P}IndustryRules$Country;->persistedNaval:{NAVY}

    if-eqz v3, :increment

    :allocate
    invoke-static {{v2}}, {NAVAL}->state(I){NAVY}

    move-result-object v3

    invoke-static {{v2, v3}}, {FUEL}->navalTurn(I{NAVY})V

    :increment
    add-int/lit8 v2, v2, 0x1

    goto :next_country

    :done
    return-void
.end method

.method static shoreMissionPower399s4({FLEET}D)D
    .registers 7

    iget-object v0, p0, {FLEET}->fuel230:{USAGE}

    if-eqz v0, :unpowered

    iget v1, v0, {USAGE}->turn:I

    invoke-static {{}}, {P}PhaseClock;->turn()I

    move-result v2

    if-ne v1, v2, :unpowered

    iget-boolean v1, v0, {USAGE}->blocked235:Z

    if-nez v1, :unpowered

    invoke-virtual {{v0}}, {USAGE}->ratio()D

    move-result-wide v2

    mul-double/2addr v2, p1

    return-wide v2

    :unpowered
    const-wide/16 v2, 0x0

    return-wide v2
.end method
"""
    stored = once(read("NavalRules$SavedState"), ".field navalProductionTurnPlusOne:I",
                  ".field navalFuelTurnPlusOne399s4:I\n\n.field navalProductionTurnPlusOne:I")
    power = once(read("ShoreSupport399s"), f"{FUEL}->missionPower({FLEET}D)D",
                 f"{FUEL}->shoreMissionPower399s4({FLEET}D)D")
    combat = "TurnRecovery$$ExternalSyntheticLambda7"
    call = f"    invoke-static {{}}, {P}DivisionCombat;->advance()V"
    return {"FuelLogistics": body, "NavalRules$SavedState": stored, "ShoreSupport399s": power,
            combat: once(read(combat), call, f"    invoke-static {{}}, {FUEL}->prepareShoreFuel399s4()V\n\n" + call)}


def proposal_terms(read):
    stored = once(read("PeaceTreaty_GameData"), ".field pending359e:Z",
                  f".field pending359e:Z\n\n.field terms399s4:{TERMS}")
    enqueue = f"    :cond_c\n    sget-object p0, {CFG}->game:{GAME}\n"
    capture = f"""    :cond_c
    sget-object p0, {CFG}->peaceTreatyData:{VIEW}

    invoke-static {{p2, p0}}, {TERMS}->capture({DATA}{VIEW}){TERMS}

    move-result-object p0

    iput-object p0, p2, {DATA}->terms399s4:{TERMS}

    sget-object p0, {CFG}->game:{GAME}
"""
    diplomacy = edit(read("DiplomacyManager"), f"sendPeaceNative399(ZI{DATA})V",
                     lambda source: once(source, enqueue, capture))
    callback = f""".method static nativeSucceeded()V
    .registers 3

    const/4 v0, 0x1

    sput-boolean v0, {IDENTITY}->nativeSucceeded:Z

    sget-object v0, {IDENTITY}->answering:{MESSAGE}

    if-eqz v0, :done

    iget-object v1, v0, {MESSAGE}->peaceTreaty_GameData:{DATA}

    iget-object v1, v1, {DATA}->terms399s4:{TERMS}

    sget-object v2, {CFG}->game:{GAME}

    invoke-static {{v2, v0, v1}}, {TERMS}->finish({GAME}{MESSAGE}{TERMS})V

    :done
    return-void
.end method"""
    identity = edit(read("PeaceIdentity399"), "nativeSucceeded()V", lambda _: callback)
    forced_effects = (
        f"    .line 231\n    invoke-static {{p0}}, {RULES}->transferEquipmentReparations({DATA})V\n\n"
        f"    .line 232\n    invoke-static {{p0}}, {RULES}->applyTreatyDmz({DATA})V\n\n"
        f"    .line 233\n    invoke-static {{}}, {RULES}->syncPersistence()V\n"
    )
    identity = edit(identity, f"force({DATA})V", lambda source: once(source, forced_effects, ""))
    return {"PeaceTreaty_GameData": stored, "PeaceIdentity399": identity, "DiplomacyManager": diplomacy}


def pass_rules(source):
    signature = f"passTurn({VIEW}I)I"
    wrapper = f""".method static {signature}
    .registers 2

    invoke-static {{p0, p1}}, {PASS}->passTurn({VIEW}I)I

    move-result p0

    return p0
.end method"""
    source = edit(source, signature, lambda _: wrapper)
    source = once(source, r'    const-string v8, "\u8df3\u8fc7+15%"',
                  f"    invoke-static {{}}, {PASS}->buttonText()Ljava/lang/String;\n\n    move-result-object v8")
    blocked = r'"\u672c\u573a\u548c\u4f1a\u5df2\u8fbe\u6700\u5927\u8df3\u8fc7\u6b21\u6570\uff082\u6b21\uff09"'
    for method, register, label in (("onPassButtonClick()V", "v0", "3a"),
                                    (f"onPeaceAction(I{P}SliderMenu;)V", "p0", "9e")):
        def update(body):
            body = once(body, f"    if-lez {register}, :cond_{label}",
                        f"    if-ltz {register}, :cond_{label}")
            if register == "p0":
                # toast() already performs this null check and preserves the result register here.
                body = once(body, f"    sget-object p0, {CFG}->toast:{P}Toast;\n\n"
                            "    if-eqz p0, :cond_a8\n\n", "")
            return once(body, f"    const-string {register}, {blocked}",
                        f"    invoke-static {{{register}}}, {PASS}->blockedText(I)Ljava/lang/String;\n\n"
                        f"    move-result-object {register}")

        source = edit(source, method, update)
    return source


def apply(root):
    def read(name):
        return (root / f"{name}.smali").read_text()

    changes = shore_fuel(read)
    changes.update(proposal_terms(read))
    dmz = f""".method static applyTreatyDmz({DATA})V
    .registers 2

    if-eqz p0, :done

    iget-object v0, p0, {DATA}->terms399s4:{TERMS}

    invoke-static {{p0, v0}}, {TERMS}->applyDmz({DATA}{TERMS})V

    :done
    return-void
.end method"""
    rules = edit(read("WarDiplomacyRules"), f"applyTreatyDmz({DATA})V", lambda _: dmz)
    changes["WarDiplomacyRules"] = pass_rules(rules)
    for name, source in changes.items():
        (root / f"{name}.smali").write_text(source)
