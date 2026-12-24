from pathlib import Path
import re


PKG = "Lage/of/civilizations2/jakowski/lukasz/"
CLOCK = PKG + "FocusClock391;"
NODE = PKG + "FocusTrees$Node;"
STATE = PKG + "FocusTrees$CountryState;"
FOCUS = PKG + "FocusTrees;"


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


def load_days(body):
    anchor = '    :cond_ef\n    const-string v7, "col"\n'
    return replace(body, anchor, f"""    :cond_ef
    invoke-static {{v6, v5}}, {CLOCK}->readDays({NODE}Ljava/util/Map;)V

    const-string v7, "col"
""")


def select_tree(body):
    anchor = f"    invoke-static {{v4, p0}}, {PKG}PartyGovernment;->focusTreeTag(ILjava/lang/String;)Ljava/lang/String;\n"
    return replace(body, anchor, f"""    invoke-static {{v4, p0}}, {CLOCK}->select(ILjava/lang/String;)Ljava/util/List;

    move-result-object v1

    if-eqz v1, :focusclock_original

    return-object v1

    :focusclock_original
""" + anchor)


def advance(body):
    anchor = f"""    iget v6, v2, {STATE}->progress:I

    iget v7, v3, {NODE}->turns:I

    if-lt v6, v7, :cond_e9
"""
    return replace(body, anchor, f"""    invoke-static {{v1, v2, v3}}, {CLOCK}->reached(I{STATE}{NODE})Z

    move-result v6

    if-eqz v6, :cond_e9
""")


def start(body):
    body = replace(body, "start(ILjava/lang/String;)Z", "startUnlocked391(ILjava/lang/String;)Z")
    body = replace(body, "    .registers 4\n", "    .registers 5\n")
    anchor = f"    iget-object p1, p1, {NODE}->id:Ljava/lang/String;\n"
    body = replace(body, anchor, "    move-object v2, p1\n\n" + anchor)
    anchor = f"    invoke-static {{p0, p1}}, {PKG}Tempo390;->resumeFocus(ILjava/lang/String;)V\n"
    body = replace(body, anchor, anchor + f"\n    invoke-static {{p0, v0, v2}}, {CLOCK}->immediate(I{STATE}{NODE})V\n")
    return f""".method static start(ILjava/lang/String;)Z
    .registers 3

    invoke-static {{p0, p1}}, {CLOCK}->start(ILjava/lang/String;)Z

    move-result v0

    return v0
.end method

""" + body


def panel(body):
    start = body.index(f"    iget v7, v5, {NODE}->turns:I\n")
    end = body.index("    invoke-virtual {v4}, Ljava/lang/StringBuilder;->toString()", start)
    body = body[:start] + f"""    invoke-static {{v5}}, {CLOCK}->durationLabel({NODE})Ljava/lang/String;

    move-result-object v7

    const/4 v8, 0x0

    invoke-virtual {{v4, v7}}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object v4

""" + body[end:]
    return display_turns(body, 2)


def display_turns(body, count):
    old = (rf"    iget (v\d+), (v\d+), {re.escape(NODE)}->turns:I\n\n"
           rf"    invoke-static \{{\1\}}, {re.escape(PKG)}Tempo390;->doubleTurns\(I\)I\n\n"
           r"    move-result \1\n")
    body, hits = re.subn(old, lambda m: f"    invoke-static {{{m[2]}}}, {CLOCK}->displayTurns({NODE})I\n\n"
                       f"    move-result {m[1]}\n", body)
    if hits != count:
        raise ValueError(f"Expected {count} duration labels, found {hits}")
    return body


def announce(body):
    start = body.index("    new-instance v0, Ljava/lang/StringBuilder;")
    end = body.index("    .line 830\n", start)
    listener = PKG + "FocusTrees$Panel$9;"
    return body[:start] + f"""    iget-object v0, p0, {listener}->this$1:{PKG}FocusTrees$Panel;

    iget v0, v0, {PKG}FocusTrees$Panel;->cid:I

    iget-object v1, p0, {listener}->val$selFinal:{NODE}

    invoke-static {{v0, v1}}, {CLOCK}->announceStart(I{NODE})V

""" + body[end:]


def ai_deadline(body):
    start = body.index(f"    iget v15, v0, {NODE}->turns:I\n")
    end = body.index("    .line 425\n", start)
    return body[:start] + f"""    invoke-static {{v0}}, {CLOCK}->days({NODE})I

    move-result v13

""" + body[end:]


def legacy_exclusions(body, node_argument):
    # Validate legacy cards against their source tree without adding its other nodes to the menu.
    anchor = "    .end annotation\n"
    return replace(body, anchor, anchor + f"""
    iget-object v0, {node_argument}, {NODE}->legacyTree391:Ljava/util/List;

    if-eqz v0, :regular_focus_exclusions

    move-object p0, v0

    :regular_focus_exclusions
""")


def patch(root: Path):
    node = root / "FocusTrees$Node.smali"
    anchor = ".field turns:I\n"
    node.write_text(replace(node.read_text(), anchor, anchor + "\n.field krDays391:I\n"
                            "\n.field legacyTree391:Ljava/util/List;\n"))
    anchor = f"    iput v1, p0, {NODE}->col:I\n"
    edit(node, "<init>()V", lambda b: replace(b, anchor, anchor + f"\n    iput v1, p0, {NODE}->krDays391:I\n"))

    edit(root / "FocusStatus.smali", f"invalidExclusion(Ljava/util/List;{NODE})Z",
         lambda b: legacy_exclusions(b, "p1"))
    edit(root / "CampaignCatalog.smali", f"conflict(Ljava/util/List;Ljava/util/Set;{NODE})Z",
         lambda b: legacy_exclusions(b, "p2"))

    focus = root / "FocusTrees.smali"
    edit(focus, "loadFromJson(Ljava/lang/String;)V", load_days)
    edit(focus, "treeFor(I)Ljava/util/List;", select_tree)
    edit(focus, "advanceAll()V", advance)
    edit(focus, "start(ILjava/lang/String;)Z", start)
    edit(focus, "deliverNotice253()V",
         lambda b: replace(b, f"    invoke-static {{v3, v2}}, {FOCUS}->findNode(Ljava/util/List;Ljava/lang/String;){NODE}\n",
                           f"    invoke-static {{v0, v3, v2}}, {CLOCK}->notice(ILjava/util/List;Ljava/lang/String;){NODE}\n"))

    edit(root / "FocusTrees$Panel.smali", "rebuild()V", panel)
    card = root / "FocusTrees$NodeCard.smali"
    sprite = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"
    edit(card, f"drawButtonBG({sprite}IIZ)V", lambda b: display_turns(b, 2))
    edit(card, f"drawText({sprite}IIZ)V", lambda b: display_turns(b, 1))
    edit(root / "FocusTrees$Panel$9.smali", "run()V", announce)
    edit(root / "PartyDrift.smali", f"preferredFocus(ILjava/util/List;){NODE}", ai_deadline)
