"""Preserve the diplomacy and political points set by the scenario editor."""

from patch388 import P, method, once

CIV = P + "Civilization;"
DATA = P + "ScenarioSetup$Data;"
INDUSTRY = P + "IndustryRules$Country;"
MAIN = P + "Scenario_GameData;"
HELPER = P + "ScenarioStudioCountryOpening;"


def edit(root, name, signature, transform):
    path = root / (name + ".smali")
    source = path.read_text(encoding="utf-8")
    path.write_text(method(source, signature, transform), encoding="utf-8")


def apply(root):
    data = root / "ScenarioSetup$Data.smali"
    stability = ".field public initialStability370:Ljava/lang/Float;"
    text = data.read_text(encoding="utf-8")
    data.write_text(once(text, stability, stability + "\n\n.field initialDiplomacyPoints:Ljava/lang/Integer;"),
                    encoding="utf-8")

    opening = f"    invoke-static {{p0, p2}}, {P}IndustryRules;->apply({DATA}{CIV})V"
    edit(root, "ScenarioSetup", f"apply({MAIN}I{CIV})V", lambda body: once(
        body, opening, opening + f"\n\n    invoke-static {{p0, p2}}, {HELPER}->applyDiplomacy({DATA}{CIV})V"
    ))
    for name in ("Game_Action", "Game_Action_CR"):
        edit(root, name, "updateCivsDiplomacyPoints_StartTheGame()V", lambda body: once(
            body, f"    invoke-virtual {{v1, v2}}, {CIV}->setDiplomacyPoints(I)V",
            f"    invoke-static {{v1, v2}}, {HELPER}->startDiplomacy({CIV}I)V"
        ))

    panel = P + "IndustryUi$Panel;"
    setter = "IndustryUi$Panel$27"
    edit(root, setter, "set(D)V", lambda body: once(
        once(body, "    .registers 4", "    .registers 5"),
        f"    invoke-virtual {{v0, p1}}, {CIV}->setDiplomacyPoints(I)V",
        f"""    iget-object v1, p0, {P}{setter};->this$1:{panel}

    iget-boolean v1, v1, {panel}->editor:Z

    invoke-static {{v0, p1, v1}}, {HELPER}->editDiplomacy({CIV}IZ)V"""
    ))

    stock = f"    iget-wide v2, v1, {INDUSTRY}->stock:D"
    edit(root, "IndustryRules", f"capture({CIV}{DATA})V", lambda body: once(
        body, stock, f"""    iget v2, v1, {INDUSTRY}->politicalPointsEncoded:I

    iput v2, v0, {INDUSTRY}->politicalPointsEncoded:I

{stock}"""
    ))
