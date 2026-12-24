"""将八国执行条件、国策索引和未编组消息接入 v390 的实际页面与结算入口。"""
from pathlib import Path

from fuel391 import edit, replace, PKG

NODE = PKG + "FocusTrees$Node;"
KR = PKG + "KrFocus391;"
INDEX = PKG + "KrFocus391$Index;"
FREE = PKG + "Unassigned391;"


def before(body, anchor, instructions):
    return replace(body, anchor, instructions + "\n\n" + anchor)


def load(body):
    anchor = "    check-cast v1, Ljava/util/Map;\n\n    .line 148"
    body = replace(body, anchor, "    check-cast v1, Ljava/util/Map;\n\n"
                   f"    invoke-static {{v1}}, {KR}->supplement(Ljava/util/Map;)V\n\n    .line 148")
    anchor = f"    invoke-static {{v4}}, {PKG}FocusTrees;->layoutNodes(Ljava/util/List;)V"
    body = replace(body, anchor, anchor + f"\n\n    invoke-static {{v4}}, {KR}->register(Ljava/util/List;)V")
    anchor = f"    invoke-static {{v6, v5}}, {PKG}CampaignRules;->load({NODE}Ljava/util/Map;)V"
    return before(body, anchor, f"    invoke-static {{v6, v5}}, {KR}->read({NODE}Ljava/util/Map;)V")


def indexed(body, anchor, arguments, method, ret):
    code = f"""    invoke-static {{p0}}, {KR}->index(Ljava/util/List;){INDEX}

    move-result-object v0

    if-eqz v0, :original391

    invoke-virtual {{v0, {arguments}}}, {INDEX}->{method}

    move-result{ret} v0

    return{ret} v0

    :original391"""
    return before(body, anchor, code)


def patch(root: Path):
    node = root/"FocusTrees$Node.smali"
    node.write_text(replace(node.read_text(), ".field resultText:Ljava/lang/String;",
                            ".field resultText:Ljava/lang/String;\n\n.field krGate391:Ljava/util/List;\n\n"
                            ".field krGateText391:Ljava/lang/String;"))
    edit(root/"FocusTrees.smali", "loadFromJson(Ljava/lang/String;)V", load)
    edit(root/"FocusTrees.smali", "findNode(Ljava/util/List;Ljava/lang/String;)" + NODE,
         lambda b: indexed(b, "    const/4 v0, 0x0", "p1", "find(Ljava/lang/String;)"+NODE, "-object"))
    edit(root/"CampaignCatalog.smali", "conflict(Ljava/util/List;Ljava/util/Set;"+NODE+")Z",
         lambda b: indexed(b, f"    invoke-static {{p0, p2}}, {PKG}FocusStatus;->invalidExclusion(Ljava/util/List;{NODE})Z",
                           "p1, p2", "conflict(Ljava/util/Set;"+NODE+")Z", ""))
    edit(root/"FocusStatus.smali", "invalidExclusion(Ljava/util/List;"+NODE+")Z",
         lambda b: indexed(b, f"    iget-object v0, p1, {NODE}->mutuallyExclusive:Ljava/util/List;",
                           "p1", "invalid("+NODE+")Z", ""))
    edit(root/"CampaignRules.smali", "start(I"+NODE+")Z", lambda b: before(b,
         f"    iget-object v0, p1, {NODE}->statWhen:Ljava/lang/String;", f"""    invoke-static {{p0, p1}}, {KR}->allowed(I{NODE})Z

    move-result v0

    if-nez v0, :otherRules391

    return v0

    :otherRules391"""))
    edit(root/"CampaignRules.smali", "summary("+NODE+"Ljava/util/List;)V",
         lambda b: before(b, "    .line 58",
                          f"    invoke-static {{p0, p1}}, {KR}->describe({NODE}Ljava/util/List;)V"))
    alert = root/"Alert352.smali"
    alert.write_text(replace(alert.read_text(), ".field private static sampled:J", ".field static volatile sampled:J"))
    edit(alert, "collect(I)Ljava/util/List;", lambda b: before(b, "    :try_start_7",
         f"""    :try_unassigned391
    invoke-static {{v1, p0}}, {FREE}->add(Ljava/util/Map;I)V
    :end_unassigned391
    .catch Ljava/lang/RuntimeException; {{:try_unassigned391 .. :end_unassigned391}} :unassigned_done391

    :unassigned_done391"""))
    edit(root/"ArmySlots.smali", "changed("+PKG+"DivisionModel$State;)V",
         lambda b: before(b, "    return-void", f"    invoke-static {{}}, {FREE}->dirty()V"))
    edit(root/"Hoi4Hud.smali", "invalidateAlerts()V",
         lambda b: before(b, "    return-void", f"    invoke-static {{}}, {FREE}->dirty()V"))
