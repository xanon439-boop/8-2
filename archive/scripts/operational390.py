from pathlib import Path
import re


PKG = "Lage/of/civilizations2/jakowski/lukasz/"


def replace(body, old, new):
    if body.count(old) != 1:
        raise ValueError(f"Expected one occurrence of {old!r}")
    return body.replace(old, new, 1)


def edit(path, signature, transform):
    text = path.read_text()
    pattern = rf"(?m)^\.method (?:[^\n]+ )?{re.escape(signature)}\n[\s\S]*?^\.end method$"
    matches = list(re.finditer(pattern, text))
    if len(matches) != 1:
        raise ValueError(f"Expected one {signature} in {path.name}")
    match = matches[0]
    path.write_text(text[:match.start()] + transform(match[0]) + text[match.end():])


def training(body):
    body = replace(body, "0x4014000000000000L    # 5.0", "0x4004000000000000L    # 2.5")
    return replace(body, "0x3f747ae147ae147bL    # 0.005", "0x3f647ae147ae147bL    # 0.0025")


def preparedness(body):
    # Run half the old per-turn rate, then add the existing fractional carry.
    return replace(body, "    add-int/2addr p0, v0\n", "    add-int/2addr p0, v0\n\n    div-int/lit8 p0, p0, 0x2\n")


def naval_demand(body):
    return replace(body, "    :cond_16\n    return-wide v0", """    :cond_16
    const-wide/high16 v2, 0x3fe0000000000000L    # 0.5

    mul-double/2addr v0, v2

    return-wide v0""")


def naval_replay(body):
    body = replace(body, f"    iget-object v2, v1, {PKG}NavalRules$Fleet;->ships:[I\n", f"""    invoke-static {{p1, v1}}, {PKG}SeaMap;->fleetPosition({PKG}NavalRules$SavedState;{PKG}NavalRules$Fleet;)I

    move-result v2

    invoke-static {{v2}}, {PKG}SeaMap;->sea(I)Z

    move-result v2

    if-eqz v2, :operational_departure

    invoke-static {{p1, v1}}, {PKG}FuelLogistics;->navalDemand253({PKG}NavalRules$SavedState;{PKG}NavalRules$Fleet;)D

    move-result-wide v2

    goto :operational_check

    :operational_departure
    iget-object v2, v1, {PKG}NavalRules$Fleet;->ships:[I
""")
    return replace(body, "    .line 348\n", "    :operational_check\n    .line 348\n")


def auto_refine(body):
    # Convert oil to fuel at the same rate. Scale the amounts refilled in one turn.
    for old, new in (
        ("0x4008000000000000L    # 3.0", "0x4018000000000000L    # 6.0"),
        ("0x405b000000000000L    # 108.0", "0x404b000000000000L    # 54.0"),
        ("0x4032000000000000L    # 18.0", "0x4022000000000000L    # 9.0"),
        ("0x4042000000000000L    # 36.0", "0x4032000000000000L    # 18.0"),
    ):
        body = replace(body, old, new)
    return body


def deposits(body):
    # Carry odd units across provinces. Oil uses exact stocks, while whole-unit steel
    # and rubber round alternating turns in opposite directions.
    body = replace(body, "    .registers 9", "    .registers 10")
    body = replace(body, """    aget v3, v3, v1

    int-to-long v3, v3

    aget v5, p1, v1

    int-to-long v5, v5

    add-long/2addr v3, v5

    long-to-double v3, v3""", f"""    aget v3, v3, v1

    aget v5, p1, v1

    iget v6, p0, {PKG}CampaignTrade$Result;->domesticHalfMask390:I

    ushr-int v7, v6, v1

    and-int/lit8 v7, v7, 0x1

    add-int/2addr v5, v7

    and-int/lit8 v7, v5, 0x1

    shl-int/2addr v7, v1

    const/4 v0, 0x1

    shl-int/2addr v0, v1

    not-int v0, v0

    and-int/2addr v6, v0

    or-int/2addr v6, v7

    iput v6, p0, {PKG}CampaignTrade$Result;->domesticHalfMask390:I

    const/4 v0, 0x0

    int-to-long v3, v3

    shr-int/lit8 v5, v5, 0x1

    int-to-long v5, v5

    add-long/2addr v3, v5

    long-to-double v3, v3""")
    return body


def opening_oil(body):
    return replace(body, f"    iget-wide v2, p0, {PKG}CampaignTrade$Result;->stockOilRemainder:D\n", f"""    iget-wide v2, p0, {PKG}CampaignTrade$Result;->stockOilRemainder:D

    add-double/2addr v0, v2

    iget v2, p0, {PKG}CampaignTrade$Result;->domesticHalfMask390:I

    and-int/lit8 v2, v2, 0x2

    if-eqz v2, :cond_d

    const-wide/high16 v2, 0x3fe0000000000000L    # 0.5
""")


def copy_deposits(body):
    return replace(body, f"    iput-wide v1, v0, {PKG}CampaignTrade$Result;->stockOilRemainder:D\n", f"""    iput-wide v1, v0, {PKG}CampaignTrade$Result;->stockOilRemainder:D

    iget v1, p0, {PKG}CampaignTrade$Result;->domesticHalfMask390:I

    iput v1, v0, {PKG}CampaignTrade$Result;->domesticHalfMask390:I
""")


def init_deposits(body):
    return replace(body, f"    iput p1, p0, {PKG}CampaignTrade$Result;->turn:I\n", f"""    iput p1, p0, {PKG}CampaignTrade$Result;->turn:I

    and-int/lit8 v0, p1, 0x1

    mul-int/lit8 v0, v0, 0x5

    iput v0, p0, {PKG}CampaignTrade$Result;->domesticHalfMask390:I
""")


def use_per_turn(body, receiver, output, anchor):
    return replace(body, anchor + f"    iget-wide {output}, {receiver}, {PKG}CampaignTrade$Result;->fuelPlannedUse:D\n",
                   anchor + f"    invoke-virtual {{{receiver}}}, {PKG}CampaignTrade$Result;->turnFuelUse390()D\n\n    move-result-wide {output}\n")


def lot(body, count):
    pattern = r"(?m)^(    (?:mul-int/lit8|add-int/lit8|div-int/lit8|const/16|const-wide/16) [^\n]*, )0x8$"
    result, hits = re.subn(pattern, r"\g<1>0x4", body)
    if hits != count:
        raise ValueError(f"Expected {count} shipment calculations in {body.splitlines()[0]}")
    return result


def organization(body):
    body = replace(body, "    .registers 11", "    .registers 12")
    body = replace(body, f"{PKG}CampaignRates;->recovery({PKG}DivisionModel$Resources;D)D\n\n    move-result-wide v6\n",
                   f"{PKG}CampaignRates;->recovery({PKG}DivisionModel$Resources;D)D\n\n    move-result-wide v6\n\n    const-wide/high16 v8, 0x3fe0000000000000L    # 0.5\n\n    mul-double/2addr v6, v8\n")
    # v8 remains live until the supplied branch. Its last read precedes these instructions.
    body = replace(body, "0x401e000000000000L    # 7.5", "0x400e000000000000L    # 3.75")
    return replace(body, "0x4014000000000000L    # 5.0", "0x4004000000000000L    # 2.5")


def upkeep(body):
    return replace(body, "    mul-double v3, v3, v7\n", """    mul-double v3, v3, v7

    const-wide/high16 v7, 0x3fe0000000000000L    # 0.5

    mul-double/2addr v3, v7
""")


def rally_recovery(body):
    return replace(body, """    const-wide/high16 v7, 0x4049000000000000L    # 50.0

    mul-double v3, v3, v7
""", """    const-wide/high16 v7, 0x4039000000000000L    # 25.0

    mul-double v3, v3, v7

    const-wide/high16 v7, 0x4049000000000000L    # 50.0
""")


def patch(root: Path):
    files = {
        "ArmyTraining": [(f"advance(I{PKG}DivisionModel$State;I)V", training)],
        "Planning376a": [(f"advance(I{PKG}BattlePlans$Plan;II)I", preparedness)],
        "FuelLogistics": [
            (signature, lambda b: replace(b, "0x3fd3333333333333L    # 0.3", "0x3fc3333333333333L    # 0.15"))
            for signature in (
                "activity(I)D", f"canExercise(I{PKG}DivisionModel$Division;)Z", f"exercise(I{PKG}DivisionModel$Division;)Z"
            )
        ] + [
            (f"navalDemand253({PKG}NavalRules$SavedState;{PKG}NavalRules$Fleet;)D", naval_demand),
            (f"canReplay(I{PKG}NavalRules$SavedState;I)Z", naval_replay),
        ],
        "AutoFuel": [("crudeDemand(IDDD)D", auto_refine)],
        "CampaignTrade": [
            (signature, lambda b: replace(b, "0x4032000000000000L    # 18.0", "0x4022000000000000L    # 9.0"))
            for signature in ("factoryOutput(II)D", "legacyOrAutomaticFuel(ID)D")
        ] + [
            (f"productionEstimate(I){PKG}CampaignTrade$Result;", lambda b: lot(b, 1)),
            ("fuelForecastBalance(ID)Ljava/lang/String;", lambda b: use_per_turn(b, "p0", "v0", "    :cond_9\n")),
        ],
        "CampaignTrade$Result": [
            ("<init>(I)V", init_deposits),
            ("addDeposits([I)V", deposits),
            ("opening(I)D", opening_oil),
            (f"copyForExports(){PKG}CampaignTrade$Result;", copy_deposits),
            ("potentialRefill()D", lambda b: use_per_turn(b, "p0", "v2", "    mul-double/2addr v11, v5\n\n")),
        ],
        "FuelHud": [
            (f"read(Z){PKG}FuelHud$Reading;", lambda b: use_per_turn(b, "p0", "v11", "    add-double/2addr v9, v3\n\n")),
        ],
        "CampaignTrade$Market": [
            (signature, lambda b, count=count: lot(b, count)) for signature, count in (
                ("auto(I)V", 1), ("contracts(IZ)V", 2),
                (f"lambda$10({PKG}CampaignTrade$Market$Shipment;)Z", 1),
                (f"quoteCargo0(III{PKG}TradeRoutes$Route;IIIILjava/util/Map;J){PKG}CampaignTrade$Market$Shipment;", 3),
                ("sellers0(IIZ)Ljava/util/List;", 1),
                ("lambda$14$age-of-civilizations2-jakowski-lukasz-CampaignTrade$Market(IIZLjava/lang/Integer;Ljava/lang/Integer;)I", 1),
            )
        ],
        "CampaignTrade$Desk": [
            (signature, lambda b: lot(b, 1)) for signature in (
                "quantity(ILjava/lang/String;Ljava/lang/Runnable;)V", "setQuantity(ILjava/lang/String;IILjava/lang/Runnable;)V",
                "shipping(ILjava/lang/String;Ljava/lang/Runnable;)V", "edit(ILjava/lang/String;Ljava/lang/Runnable;)V",
            )
        ],
        "DivisionModel": [
            (f"replenish({PKG}DivisionModel$State;{PKG}DivisionModel$Resources;)V", organization),
        ],
        "DivisionManeuver": [
            (f"recentRetreat({PKG}DivisionModel$Division;I)Z", lambda b: replace(b, "const-wide/16 p0, 0x3", "const-wide/16 p0, 0x6")),
            (f"recover({PKG}DivisionModel$Division;{PKG}DivisionModel$Resources;)Z", rally_recovery),
        ],
        "DivisionLogistics": [
            (f"maintain({PKG}DivisionModel$State;{PKG}DivisionRuntime$World;)V", upkeep),
        ],
        "Equipment": [
            (f"replenishRaw350({PKG}DivisionModel$Division;{PKG}DivisionModel$Resources;)V",
             lambda b: replace(b, "0x3fd0000000000000L    # 0.25", "0x3fc0000000000000L    # 0.125")),
        ],
    }
    for name, edits in files.items():
        path = root / f"{name}.smali"
        for signature, transform in edits:
            edit(path, signature, transform)

    path = root / "CampaignTrade$Result.smali"
    field = ".field stockOilRemainder:D\n"
    text = replace(path.read_text(), field, field + "\n.field domesticHalfMask390:I\n")
    # Keep the saved projected fuel-use units compatible with v389 receipts.
    path.write_text(text + f"""
.method turnFuelUse390()D
    .registers 5

    iget-wide v0, p0, {PKG}CampaignTrade$Result;->fuelPlannedUse:D

    const-wide/high16 v2, 0x3fe0000000000000L    # 0.5

    mul-double/2addr v0, v2

    return-wide v0
.end method
""")

    for name, old, new in (
        ("CampaignTrade", "LOT:I = 0x8", "LOT:I = 0x4"),
        ("ArmyTraining", "WEAR:D = 0.005", "WEAR:D = 0.0025"),
        ("FuelLogistics", "EXERCISE:D = 0.3", "EXERCISE:D = 0.15"),
        ("AutoFuel", "MINIMUM_TARGET:D = 36.0", "MINIMUM_TARGET:D = 18.0"),
        ("AutoFuel", "RESERVE_GAIN:D = 18.0", "RESERVE_GAIN:D = 9.0"),
    ):
        path = root / f"{name}.smali"
        path.write_text(replace(path.read_text(), old, new))
