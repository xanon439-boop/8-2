"""Add two read-only, holdable front-line summaries to the native live battle panel."""
from hashlib import sha256
import json

from v399s28_org import P, PKG, _call, _normalize

HOOK, PANEL = "BattleCard399s29", "CombatPanel397q"
TILE, PAINT = PANEL + "$Tile", P + PANEL + "$Paint;"
BATCH = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"
COLOR = "Lcom/badlogic/gdx/graphics/Color;"
BUBBLE = P + "DivisionMap$CombatBubble;"
LIST = "Ljava/util/List;"
TARGETS = {
    "BattleArt397q": "91f79b7f07b1863aa7dc08f7342617ca769a879cc7459db4c8b6703ca66a6cd7",
    "CampaignOps": "15c760539ffd39d4669970b6635056ea72c111d449c12ea113496c66ed65fa26",
    PANEL: "541e5c4b4ece0e03f33a0fb5974de7d6b5ee7b3a021516fe9b13a59b64d2236a",
    TILE: "568a11bc228b6f97cffa50df8f48276e6a4ae7b1c0d34cbe6ba128bce1683835",
}
ATTACKER = ("BubbleBalance399s29", "attacker", f"({BUBBLE})D")
ADD = (HOOK, "add", f"({P}{PANEL};{LIST}{LIST}I)V")
PAINT_TILE = (HOOK, "paintTile", f"({PAINT}{BATCH}IIII)V")
TEXT = "Ljava/lang/String;"
TITLE = (HOOK, "title", f"({BUBBLE}I){TEXT}")
REPORT = (HOOK, "report", f"({BUBBLE}{TEXT}){TEXT}")
WITHDRAW = ("BubbleBalance399s29", "withdrawing", f"({BUBBLE})Z")
CALLS = {
    ("BattleArt397q", "bubble", f"({BATCH}F{BUBBLE}I)V"): {WITHDRAW: 1},
    ("CampaignOps", "battle", "(I)V"): {REPORT: 1},
    REPORT: {TITLE: 1},
    TITLE: {WITHDRAW: 1, ("BattleAssessment", "perspective", f"({BUBBLE}I)D"): 1},
    (PANEL, "layout", "()V"): {ATTACKER: 1, ADD: 1, TITLE: 1},
    (TILE, "drawButtonBG", f"({BATCH}IIZ)V"): {PAINT_TILE: 1},
    ADD: {("BattleFigures399s29", "make", f"({LIST}{LIST}IIZ){P}BattleFigures399s29;"): 2},
}


def _label(reg, old, new):
    return tuple(f"    const-string {reg}, {json.dumps(value)}\n" for value in (old, new))


# layout uses 16 registers. p0=v15, v2/v3 are selected fronts, v8 the width.
# The completed report is a separate OrderMenu and retains its historical result.
ANCHOR = "    :goto_271\n"
# The perspective and country are shared by the panel and its live report.
OLD_TITLE = f"""    invoke-static {{v0, v1}}, {P}Markers397r;->defending({P}DivisionMap$CombatBubble;I)Z

    move-result v0

    .line 118
    iget-object v1, p0, {P}CombatPanel397q;->battle:{P}BattleDesk397p;

    iget-object v1, v1, {P}BattleDesk397p;->bubble:{P}DivisionMap$CombatBubble;

    iget-object v2, p0, {P}CombatPanel397q;->battle:{P}BattleDesk397p;

    iget v2, v2, {P}BattleDesk397p;->country:I

    invoke-static {{v1, v2}}, {P}BattleAssessment;->perspective({P}DivisionMap$CombatBubble;I)D

    move-result-wide v1

    invoke-static {{v1, v2}}, Ljava/lang/Math;->round(D)J

    move-result-wide v1

    long-to-int v2, v1

    .line 119
    new-instance v1, Ljava/lang/StringBuilder;

    if-eqz v0, :cond_149

    const-string v0, "\\u9632\\u5b88\\u65b9\\u4f18\\u52bf "

    goto :goto_14b

    :cond_149
    const-string v0, "\\u8fdb\\u653b\\u65b9\\u4f18\\u52bf "

    :goto_14b
    invoke-static {{v0}}, Ljava/lang/String;->valueOf(Ljava/lang/Object;)Ljava/lang/String;

    move-result-object v0

    invoke-direct {{v1, v0}}, Ljava/lang/StringBuilder;-><init>(Ljava/lang/String;)V

    invoke-virtual {{v1, v2}}, Ljava/lang/StringBuilder;->append(I)Ljava/lang/StringBuilder;

    move-result-object v0

    const-string v1, "%"

    invoke-virtual {{v0, v1}}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object v0

    invoke-virtual {{v0}}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;

    move-result-object v0

"""
NUMBER = "    aget-object v16, v4, v0\n"
REPORT_ROW = ("    invoke-interface {v1, v2}, Ljava/util/List;->add(Ljava/lang/Object;)Z\n\n"
              "    .line 194\n")
EDITS = {
    # p2=v29 still holds the bubble. The original numeric scale, colour and
    # hit region remain unchanged while the defeated defenders are moving out.
    "BattleArt397q": ((NUMBER, NUMBER + _call(WITHDRAW, "p2 .. p2", True)
                      + "    move-result v4\n    if-eqz v4, :normal_score_s29\n"
                      + f"    const-string v16, {json.dumps('守退')}\n    :normal_score_s29\n"),),
    "CampaignOps": ((REPORT_ROW, _call(REPORT, "v0, v2")
                    + "    move-result-object v2\n" + REPORT_ROW),),
    PANEL: (
        (f"    iget-wide v4, v4, {BUBBLE}->attackerPct:D\n",
         _call(ATTACKER, "v4") + "    move-result-wide v4\n"),
        (ANCHOR, ANCHOR + _call(ADD, "p0, v2, v3, v8")),
        (OLD_TITLE, _call(TITLE, "v0, v1") + "    move-result-object v0\n\n"),
        _label("v4", " 天", " 天  ·  长按攻防看修正"),
    ),
    TILE: ((
        f"    invoke-interface/range {{v0 .. v5}}, {PAINT}->draw({BATCH}IIII)V\n\n"
        f"    sget-object p2, {COLOR}->WHITE:{COLOR}\n\n"
        f"    invoke-virtual {{p1, p2}}, {BATCH}->setColor({COLOR})V\n",
        _call(PAINT_TILE, "v0 .. v5", True)),),
}


def _change(name, source, reverse):
    for before, after in EDITS[name]:
        old, new = (after, before) if reverse else (before, after)
        if source.count(old) != 1:
            raise ValueError(f"Expected one battle panel hook in {name} at {old[:55]!r}")
        source = source.replace(old, new)
    return source


def restore(name, source):
    source, newline = _normalize(source)
    result = _change(name, source, True)
    if sha256(result.encode()).hexdigest() != TARGETS[name]:
        raise ValueError(f"Unexpected battle panel baseline in {name}")
    return result.replace("\n", newline)


def patch_all(smali):
    changes = {}
    for name, digest in TARGETS.items():
        path = smali / PKG / (name + ".smali")
        base, newline = _normalize(path.read_bytes().decode())
        if sha256(base.encode()).hexdigest() != digest:
            restore(name, base)
            continue
        new = _change(name, base, False)
        if restore(name, new) != base:
            raise ValueError(f"Nonreversible battle panel overlay in {name}")
        changes[path] = new.replace("\n", newline).encode()
    if changes and len(changes) != len(TARGETS):
        raise ValueError("Partial battle panel installation")
    for path, raw in changes.items():
        path.write_bytes(raw)
