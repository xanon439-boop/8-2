"""Use the normal declaration rules when a player's old preparation expires."""

import re
from pathlib import Path

PKG = "age/of/civilizations2/jakowski/lukasz"
P = f"L{PKG}/"

HELPER = f""".method private static expirePlayerWarPreparations({P}Game;I)V
    .registers 9

    invoke-virtual {{p0, p1}}, {P}Game;->getCiv(I){P}Civilization;

    move-result-object v0

    iget-object v0, v0, {P}Civilization;->civGameData:{P}Save_Civ_GameData;

    iget-object v0, v0, {P}Save_Civ_GameData;->civPlans:{P}CivPlans;

    iget-object v1, v0, {P}CivPlans;->warPreparations:Ljava/util/List;

    invoke-interface {{v1}}, Ljava/util/List;->size()I

    move-result v3

    iput v3, v0, {P}CivPlans;->iWarPreparationsSize:I

    if-eqz v3, :done

    # A successful declaration also removes matching rows from the live queue.
    new-instance v2, Ljava/util/ArrayList;

    invoke-direct {{v2, v1}}, Ljava/util/ArrayList;-><init>(Ljava/util/Collection;)V

    add-int/lit8 v3, v3, -0x1

    :next_preparation
    if-ltz v3, :done

    invoke-interface {{v2, v3}}, Ljava/util/List;->get(I)Ljava/lang/Object;

    move-result-object v4

    check-cast v4, {P}AI_WarPreparations;

    invoke-interface {{v1, v4}}, Ljava/util/List;->contains(Ljava/lang/Object;)Z

    move-result v5

    if-eqz v5, :advance

    iget v5, v4, {P}AI_WarPreparations;->iNumOfTurnsLeft:I

    add-int/lit8 v5, v5, -0x1

    iput v5, v4, {P}AI_WarPreparations;->iNumOfTurnsLeft:I

    if-gtz v5, :advance

    invoke-interface {{v1, v4}}, Ljava/util/List;->remove(Ljava/lang/Object;)Z

    invoke-interface {{v1}}, Ljava/util/List;->size()I

    move-result v5

    iput v5, v0, {P}CivPlans;->iWarPreparationsSize:I

    iget v6, v4, {P}AI_WarPreparations;->onCivID:I

    invoke-static {{}}, {P}WarDiplomacyRules;->isBypassingClaim()Z

    move-result v5

    if-nez v5, :advance

    invoke-static {{p1, v6}}, {P}War313;->banned(II)Z

    move-result v5

    if-nez v5, :advance

    const/4 v5, 0x0

    invoke-static {{p0, p1, v6, v5}}, {P}WarDiplomacyRules;->declareWithClaim({P}Game;IIZ)Z

    move-result v5

    if-eqz v5, :advance

    invoke-virtual {{p0, p1}}, {P}Game;->getCiv(I){P}Civilization;

    move-result-object v5

    iget-object v5, v5, {P}Civilization;->civGameData:{P}Save_Civ_GameData;

    iget-object v5, v5, {P}Save_Civ_GameData;->civilization_Diplomacy_GameData:{P}Civilization_Diplomacy_GameData;

    iget-object v5, v5, {P}Civilization_Diplomacy_GameData;->messageBox:{P}MessageBox_GameData;

    new-instance v4, {P}Message_War;

    invoke-direct {{v4, v6, p1}}, {P}Message_War;-><init>(II)V

    invoke-virtual {{v5, v4}}, {P}MessageBox_GameData;->addMessage({P}Message;)V

    :advance
    add-int/lit8 v3, v3, -0x1

    goto :next_preparation

    :done
    return-void
.end method"""

# Preserve the first player/civilization lookup. The block stops exactly before
# the post-queue capital lookup and must contain the original single raw call.
AFTER_PLAYER_CIV_ID = f"""    move-result v3

    invoke-virtual {{v2, v3}}, {P}Game;->getCiv(I){P}Civilization;

    move-result-object v2

    iget-object v2, v2, {P}Civilization;->civGameData:{P}Save_Civ_GameData;

    iget-object v2, v2, {P}Save_Civ_GameData;->civPlans:{P}CivPlans;

    iget v2, v2, {P}CivPlans;->iWarPreparationsSize:I"""

CATCH = re.compile(
    r"(?m)^    (?P<end>:try_end_[0-9a-f]+)\n"
    r"    \.catch Ljava/lang/Exception; \{(?P<start>:try_start_[0-9a-f]+) \.\. (?P=end)\} :catch_[0-9a-f]+\n"
    r"    \.catchall \{(?P=start) \.\. (?P=end)\} :catchall_[0-9a-f]+$"
)
QUEUE_END = re.compile(
    r"(?m)^    goto(?:/16)? (?P<loop>:goto_[0-9a-f]+)\n\n"
    r"(?P<after>    :cond_[0-9a-f]+\n    :try_start_[0-9a-f]+\n)"
)
LABEL = re.compile(r"(?m)^    (:[a-z0-9_]+)$")
CALL = f"""    move-result v3

    invoke-static {{v2, v3}}, {P}Turn_NewTurn;->expirePlayerWarPreparations({P}Game;I)V
"""


def patch(tree):
    path = Path(tree) / PKG / "Turn_NewTurn.smali"
    text = path.read_text(encoding="utf-8")
    method = re.search(r"^\.method [^\n]* doAction\(\)V\n.*?^\.end method$", text, re.M | re.S)
    if method is None:
        raise ValueError("Missing Turn_NewTurn.doAction()V")
    body = method[0]
    if body.count(AFTER_PLAYER_CIV_ID) != 1:
        raise ValueError("Expected one player preparation queue in Turn_NewTurn.doAction")
    start = body.index(AFTER_PLAYER_CIV_ID)
    last_instruction = QUEUE_END.search(body, start)
    if last_instruction is None:
        raise ValueError("Expected player queue's back edge and following protected block")
    end = last_instruction.start("after")
    original = body[start:end]
    catch = CATCH.search(original)
    if (catch is None
            or f"    {last_instruction['loop']}\n" not in original
            or original.count(f"{P}Game;->declareWar(IIZ)V") != 1
            or f"{P}Message_War;-><init>(II)V" not in original
            or HELPER.splitlines()[0] in text):
        raise ValueError("Unexpected player preparation queue or exception ranges")
    removed_labels = set(LABEL.findall(original)) - {catch["end"]}
    outside = body[:start] + body[end:]
    for label in removed_labels:
        if re.search(re.escape(label) + r"(?![a-z0-9_])", outside):
            raise ValueError(f"Preparation queue label is referenced outside the original block: {label}")
    body = body[:start] + CALL + catch[0] + "\n\n" + body[end:]
    updated = text[:method.start()] + body + "\n\n" + HELPER + text[method.end():]
    path.write_text(updated, encoding="utf-8")
