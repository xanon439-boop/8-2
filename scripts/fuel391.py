from pathlib import Path
import re


PKG = "Lage/of/civilizations2/jakowski/lukasz/"
COUNTRY = PKG + "IndustryRules$Country;"
USAGE = PKG + "FuelLogistics$Usage;"
READING = PKG + "FuelHud$Reading;"
FUEL = PKG + "Fuel391;"


def replace(body, old, new):
    if body.count(old) != 1:
        raise ValueError(f"Expected one occurrence of {old!r}")
    return body.replace(old, new, 1)


def edit(path, signature, transform):
    source = path.read_text()
    pattern = rf"(?m)^\.method (?:[^\n]+ )?{re.escape(signature)}\n[\s\S]*?^\.end method$"
    matches = list(re.finditer(pattern, source))
    if len(matches) != 1:
        raise ValueError(f"Expected one {signature} in {path.name}")
    match = matches[0]
    path.write_text(source[:match.start()] + transform(match[0]) + source[match.end():])


def delegate(body, instructions):
    return body.splitlines()[0] + "\n" + instructions + "\n.end method"


def add_fields(path, anchor, fields):
    path.write_text(replace(path.read_text(), anchor, anchor + "\n" + fields))


def draw(body):
    call = f"    invoke-static {{v0, v9, v6, v7, v1}}, {PKG}CampaignTrade;->refineReleasedSpace(I{COUNTRY}DI)V"
    return replace(body, call, f"    invoke-static {{v9, v1, v6, v7}}, {FUEL}->spent({COUNTRY}ID)V\n\n" + call)


def refill(body):
    body = replace(body, "    mul-double/2addr v1, v14\n", "    mul-double/2addr v1, v14\n\n    move-wide v5, v1\n")
    store = f"    iput-wide v2, v0, {COUNTRY}->stock:D\n"
    return replace(body, store, store + f"\n    move/from16 v1, p4\n\n    invoke-static {{v0, v5, v6, v1}}, {FUEL}->refilled({COUNTRY}DI)V\n")


def production(body):
    anchor = f"    iput p0, p1, {COUNTRY}->industryWorkMask:I"
    return replace(body, anchor, anchor + f"\n\n    invoke-static {{p1, v3, v0}}, {FUEL}->produced({COUNTRY}I[D)V")


def checkpoint(body):
    anchor = f"    invoke-static {{v11, v12}}, {PKG}Rifles350;->checkpoint({COUNTRY}[D)V\n"
    return replace(body, anchor, anchor + f"""
    invoke-static {{v11}}, {FUEL}->checkpoint({COUNTRY})Ljava/lang/Runnable;

    move-result-object v1

    iget-object v3, p0, {PKG}CombatCheckpoint;->undo:Ljava/util/List;

    invoke-interface {{v3, v1}}, Ljava/util/List;->add(Ljava/lang/Object;)Z
""")


def unit_checkpoint(body):
    anchor = f"    iget-object v0, p1, {PKG}DivisionModel$Division;->fuel230:{USAGE}\n"
    return replace(body, anchor, anchor + f"\n    invoke-static {{v0}}, {FUEL}->copyUsage({USAGE}){USAGE}\n\n    move-result-object v0\n")


def top(body):
    anchor = "    :goto_121\n    move-object v1, v0\n"
    return replace(body, anchor, f"""    :goto_121
    invoke-static {{v7, v0, v11}}, {FUEL}->topLabel({READING}Ljava/lang/String;I)Ljava/lang/String;

    move-result-object v1
""")


def patch(root: Path):
    add_fields(root / "IndustryRules$Country.smali", f".field fuel230:{USAGE}\n",
               f".field fuelHistory391:[{PKG}Fuel391$Period;\n\n.field volatile fuelRevision391:J\n")
    add_fields(root / "FuelHud$Reading.smali", ".field final use:D\n",
               f".field periods391:[{PKG}Fuel391$Period;\n\n.field forecast391:Z\n\n"
               ".field actualLabel391:Ljava/lang/String;\n\n.field actualMarker391:Ljava/lang/String;\n")
    edit(root / "FuelLogistics.smali", f"drawFuel(I{USAGE}DDIDD)Z", draw)
    edit(root / "FuelLogistics.smali", "productionStatus(I)Ljava/lang/String;", lambda b: delegate(b, f"""    .registers 2

    invoke-static {{p0}}, {FUEL}->productionStatus(I)Ljava/lang/String;

    move-result-object v0

    return-object v0"""))
    edit(root / "CampaignTrade.smali", f"refineReleasedSpace(I{COUNTRY}DI)V", refill)
    edit(root / "IndustrySettlement.smali", f"credit(I{COUNTRY})V", production)
    edit(root / "CombatCheckpoint.smali", "turnlogBody_capture()V", checkpoint)
    edit(root / "DivisionUndo380h.smali", f"<init>({PKG}DivisionModel$Division;)V", unit_checkpoint)
    edit(root / "FuelHud.smali", f"read(Z){READING}", lambda b: delegate(b, f"""    .registers 2

    invoke-static {{p0}}, {FUEL}->read(Z){READING}

    move-result-object v0

    return-object v0"""))
    edit(root / "FuelHud.smali", "details()V", lambda b: delegate(b, f"""    .registers 0

    invoke-static {{}}, {FUEL}->details()V

    return-void"""))
    edit(root / "Decide358.smali", f"fuel({PKG}FuelHud$Top;Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;II)V", top)
