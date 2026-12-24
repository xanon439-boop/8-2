"""Recognize workbench geometry versions that preserve every province ID."""

from patch388 import P, method, once

GAME = P + "Game;"
HELPER = P + "ScenarioStudioMapLayout;"
GEOMETRY = P + "ResourceDeposits;"
SURVEY = P + "ResourceDeposits$Survey;"
SCENARIO = P + "Scenario_GameData;"
STRING = "Ljava/lang/String;"
MATCH = f"{HELPER}->keepsProvinceIds({GAME}{STRING}{STRING})Z"


def scenario_shape(body):
    old = f"""    invoke-static {{p0}}, {GEOMETRY}->stableGeometry({GAME}){STRING}

    move-result-object p0

    invoke-virtual {{p1, p0}}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z"""
    return once(body, old, f"""    invoke-static {{p0}}, {GEOMETRY}->stableGeometry({GAME}){STRING}

    move-result-object v0

    invoke-static {{p0, p1, v0}}, {MATCH}""")


def resource_shape(body):
    old = "    invoke-virtual/range {p3 .. p4}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z"
    body = once(body, old, f"""    move-object/from16 v12, p3

    move-object/from16 v13, p4

    invoke-static {{v1, v12, v13}}, {MATCH}""")
    if "v17" in body:
        raise ValueError("资源地图兼容需要单独的审核签名寄存器")
    body = once(body, "    .registers 25", "    .registers 26")
    place = "    :goto_27"
    body = once(body, place, place + f"""
    iget-object v12, v5, {SURVEY}->shape:{STRING}

    move-object/from16 v13, p4

    invoke-static {{v1, v12, v13}}, {MATCH}

    move-result v17
""")
    return once(body, f"""    iget-object v13, v5, {SURVEY}->shape:{STRING}

    move-object/from16 v15, p4

    .line 269
    invoke-virtual {{v15, v13}}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z

    move-result v13

    if-nez v13, :cond_e2""", "    if-nez v17, :cond_e2")


def scenario_tanks(body):
    if "v9" in body:
        raise ValueError("剧本油罐地图兼容需要单独的审核签名寄存器")
    body = once(body, "    .registers 10", "    .registers 11")
    body = once(body, "    :cond_b", f"""    :cond_b
    invoke-static {{v0, p0}}, {HELPER}->changedScenarioGeometry({GAME}{SCENARIO})Z

    move-result v9
""")
    return once(body, "    if-eqz p0, :cond_7e", """    if-nez v9, :cond_7e

    if-eqz p0, :cond_7e""")


def apply(root):
    for class_name, signature, patch in (
            ("ScenarioMapFiles", f"matchesLayout({GAME}{STRING})Z", scenario_shape),
            ("ResourceMigration399s$Check", f"classify({GAME}{STRING}{STRING}{STRING}ZLjava/util/Map;{SURVEY})V",
             resource_shape),
            ("FuelStorage", f"restoreScenario({SCENARIO})V", scenario_tanks)):
        path = root / (class_name + ".smali")
        source = path.read_text(encoding="utf-8")
        path.write_text(method(source, signature, patch), encoding="utf-8")
