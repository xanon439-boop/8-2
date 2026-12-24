"""Preserve opening industrial slots and authored resource overrides on v399s5."""

from pathlib import Path

from patch388 import PKG, P, cut, method, once, public_in_package

SOURCES = ["src/v399s6/economy/OpeningEconomy399s6.java"]

GAME = P + "Game;"
RESOURCE = P + "ResourceDeposits;"
SURVEY = P + "ResourceDeposits$Survey;"
OPEN = P + "OpeningEconomy399s6;"
SCENARIO = P + "Scenario_GameData;"
COUNTRY = P + "IndustryRules$Country;"
CIV = P + "Civilization;"
SETUP = P + "ScenarioSetup$Data;"
CHECK = P + "ResourceMigration399s$Check;"
MAP = "Ljava/util/Map;"
SET = "Ljava/util/Set;"


def opening_slots(source):
    mark = f"    invoke-static {{p0, v2}}, {P}ScenarioRoster399s;->markOpening({COUNTRY}Z)V"
    return method(source, f"apply({SETUP}{CIV})V", lambda body: once(
        body, mark, mark + f"\n\n    invoke-static {{p0}}, {OPEN}->resetSlotBaselines({COUNTRY})V"))


def game_opening(source):
    province_stats = f"    invoke-static {{p0}}, {P}ScenarioStudioProvinceStats;->load({GAME})V"
    return once(source, province_stats, province_stats + f"\n\n    invoke-static {{p0}}, {OPEN}->initializeOpeningSlots({GAME})V")


def deposits(source):
    source = public_in_package(source, ("preview", "previewGame", "copyOverrides"))
    source = method(source, f"overridesLocal({GAME})Z", lambda body: once(
        body, "    if-eqz v0, :cond_27", f"""    if-nez v0, :compare_shape
    invoke-static {{p0}}, {OPEN}->matchesOpeningSignature({GAME})Z
    move-result p0
    return p0

    :compare_shape"""))
    source = method(source, f"mergeLegacy({GAME}{MAP})V", lambda _: f""".method private static mergeLegacy({GAME}{MAP})V
    .registers 3

    invoke-static {{p0}}, {RESOURCE}->localOverrides({GAME}){MAP}
    move-result-object v0
    invoke-static {{p0, p1, v0}}, {OPEN}->install({GAME}{MAP}{MAP})V
    return-void
.end method""")

    # Successful and pending tables share the existing preview cache, invalidated by the resource revision.
    source = method(source, f"data({GAME}){MAP}", lambda body: once(
        body, f"""    iget-object p0, p0, {GAME}->resourceDeposits:{MAP}

    invoke-static/range {{p0 .. p0}}, {P}Res322;->padMap({MAP})V""", f"""    invoke-static {{p0}}, {OPEN}->activeDeposits({GAME}){MAP}
    move-result-object p0

    invoke-static/range {{p0 .. p0}}, {P}Res322;->padMap({MAP})V"""))

    for name in ("Save_GameData", "Save_GameData_1"):
        stored = f"    iput-object p1, p0, {GAME}->resourceEdits148:{MAP}"
        source = method(source, f"restore({GAME}{P}{name};)V", lambda body: once(
            body, stored, stored + f"\n\n    invoke-static {{p0}}, {OPEN}->receiveOverrides({GAME})V"))
    stored = f"    iput-object v1, v0, {GAME}->resourceEdits148:{MAP}"
    def restore_opening(body):
        body = once(body, stored, stored + f"\n\n    invoke-static {{v0}}, {OPEN}->receiveOverrides({GAME})V")
        signature = f"{GAME}Ljava/lang/String;"
        return once(body, f"    invoke-static {{v0, v2}}, {P}ScenarioMapFiles;->resourceSignature({signature})Ljava/lang/String;",
                    f"    invoke-static {{v0, v2, p0}}, {OPEN}->openingSignature({signature}{SCENARIO})Ljava/lang/String;")

    source = method(source, f"restoreScenario({SCENARIO})V", restore_opening)
    source = method(source, f"capture({SCENARIO})V", lambda body: cut(
        body, "    .line 286\n", "    :cond_1f\n", f"""    .line 286
    invoke-static {{v0}}, {OPEN}->surveyForCapture({GAME}){SURVEY}
    move-result-object v2

"""))

    source = method(source, f"savedKey({GAME})Ljava/lang/String;", lambda body: once(
        body, f"""    invoke-static {{p0}}, {RESOURCE}->data({GAME}){MAP}

    move-result-object v1

    invoke-interface {{v1}}, {MAP}->keySet(){SET}

    move-result-object v1""", f"""    invoke-static {{p0}}, {OPEN}->signedProvinces({GAME}){SET}
    move-result-object v1"""))

    for sig, values in ((f"replace({GAME}{MAP}J)Z", "p1"), (f"restoreCells({GAME}[II[I)Z", "v3")):
        def update(body):
            assignment = f"    iput-object {values}, p0, {GAME}->resourceDeposits:{MAP}"
            return once(body, assignment, f"    invoke-static {{p0, {values}}}, {OPEN}->storeEdits({GAME}{MAP})V")
        source = method(source, sig, update)

    def set_cells(body):
        body = once(body, ".registers 10", ".registers 11")
        body = once(body, f"    invoke-static {{p0}}, {RESOURCE}->data({GAME}){MAP}", f"""    move-object v6, p0
    invoke-static {{p0}}, {OPEN}->editableDeposits({GAME}){MAP}""")
        return once(body, "    .line 69\n", f"""    .line 69
    invoke-static {{v6, v4}}, {OPEN}->storeEdits({GAME}{MAP})V

""")

    return method(source, f"set({GAME}[III)Z", set_cells)


def migration_check(source):
    source = once(source, ".field deposits:Ljava/util/Map;",
                  ".field base399s6:Ljava/util/Map;\n\n.field overrides399s6:Ljava/util/Map;\n\n.field deposits:Ljava/util/Map;")
    position = "    .line 302\n"
    return once(source, position, f"""    iput-object v9, v0, {CHECK}->base399s6:{MAP}
    iput-object v10, v0, {CHECK}->overrides399s6:{MAP}

""" + position)


def migration(source):
    return method(source, f"restore({GAME})Z", lambda body: cut(
        body, "    .line 44\n", "    .line 51\n", f"""    .line 44
    :cond_1b
    iget-object v2, v0, {CHECK}->base399s6:{MAP}
    iget-object v3, v0, {CHECK}->overrides399s6:{MAP}
    invoke-static {{p0, v2, v3}}, {OPEN}->install({GAME}{MAP}{MAP})V
    const/4 v0, 0x0
    iput-object v0, p0, {GAME}->resourceMapSignature:Ljava/lang/String;
    iput-boolean v1, p0, {GAME}->resourceRestorePending:Z
    iput-boolean v1, p0, {GAME}->resourceReviewRequired:Z

"""))


def apply(smali_root: Path):
    root = Path(smali_root) / PKG
    transformations = {
        "Game": game_opening,
        "IndustryRules": opening_slots,
        "ResourceDeposits": deposits,
        "ResourceMigration399s": migration,
        "ResourceMigration399s$Check": migration_check,
    }
    patches = {}
    for name, transform in transformations.items():
        path = root / f"{name}.smali"
        patches[path] = transform(path.read_text(encoding="utf-8"))
    for path, content in patches.items():
        path.write_text(content, encoding="utf-8")
