"""Supply AI hooks for the v399s9 smali tree."""
import re
from pathlib import Path

SOURCES = [
    "src/v399s13-supply-ai/AiSupplyConfig399s13.java",
    "src/v399s13-supply-ai/AiSupplyPlanner399s13.java",
]
PKG = "age/of/civilizations2/jakowski/lukasz"
P = "L" + PKG + "/"
SUPPLY = P + "AiSupplyPlanner399s13;->"
LIST = "Ljava/util/List;"
SECTOR = P + "AiLineCoverage290$Sector;"
FILL = P + "AiLineCoverage290$Fill;"
MAP = "Ljava/util/Map;"


def method(text, signature, edit):
    header = r"(?m)^\.method[ \t]+(?:\S+[ \t]+)*" + signature + r"$"
    matches = list(re.finditer(header, text))
    if len(matches) != 1:
        raise ValueError("Expected one method: " + signature)
    start = matches[0].end() + 1
    end = text.index(".end method", start)
    return text[:start] + edit(text[start:end]) + text[end:]


def replace_ops(body, old, new):
    call, = [op.split(SUPPLY)[1] for op in new if SUPPLY in op]
    if body.count(SUPPLY + call) > 1:
        raise ValueError("Duplicate hook: " + call)
    installed = SUPPLY + call in body
    pattern = r"(?m)^    " + r"(?:[ \t]+#.*)?\n(?:[ \t]*\n)*    ".join(
        re.escape(op) for op in (new if installed else old)) + r"(?:[ \t]+#.*)?$"
    hits = list(re.finditer(pattern, body))
    if len(hits) != 1:
        raise ValueError("Unexpected instruction context: " + call)
    if installed:
        return body
    block = "\n".join("    " + op for op in new)
    return body[:hits[0].start()] + block + body[hits[0].end():]


def fill(body):
    country = f"{FILL}->country:I"
    sector = [f"invoke-static {{v0, v5, v13, v14, v15}}, {P}BattleAssessment;->aiSector({FILL}IID){SECTOR}",
              "move-result-object v11"]
    put = f"invoke-interface {{v6, v8, v11}}, {MAP}->put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"
    body = replace_ops(body, [f"iget v7, v0, {country}", *sector, put],
                       [f"iget v7, v0, {country}", *sector,
                        f"invoke-static {{v7, v5, v11}}, {SUPPLY}adjustSectorDepth(II{SECTOR}){SECTOR}",
                        "move-result-object v11", put])

    # Keep the original calculation for donors outside the line. On the
    # front v4 is the boxed province key and v5 dies before the size test.
    protect = f"invoke-static {{v11, v12}}, {P}BattleAssessment;->protect({LIST}{SECTOR})V"
    fallback = [f"invoke-interface {{v6, v4}}, {MAP}->containsKey(Ljava/lang/Object;)Z",
                "move-result v4", "sub-int v12, v5, v4"]
    body = replace_ops(body, [protect, *fallback, ":goto_12c"],
                       [protect, "if-eqz v12, :s13_off_line",
                        "check-cast v4, Ljava/lang/Integer;",
                        "invoke-virtual {v4}, Ljava/lang/Integer;->intValue()I", "move-result v4",
                        f"iget v5, v0, {country}",
                        f"invoke-static {{v5, v4, v12}}, {SUPPLY}minKeepDivs(II{SECTOR})I",
                        "move-result v12", "goto :goto_12c", ":s13_off_line", *fallback, ":goto_12c"])

    empty = [":goto_78", "if-nez v4, :cond_7b"]
    return replace_ops(body, [*empty, "return v9"],
                       [*empty, f"iget v4, v0, {country}", f"iget-object v6, v0, {FILL}->line:{MAP}",
                        f"invoke-static {{v4, v6}}, {SUPPLY}evacuateOverloadedFront(I{MAP})V",
                        "return v9"])


def assault(body):
    # Static attack has 33 locals plus p0/p1. Keep the original civ in v33.
    if body.startswith("    .registers 35\n") and SUPPLY not in body:
        if re.search(r"\bv(?:33|34)\b", body):
            raise ValueError("Unexpected numeric parameter alias: attack")
        body = body.replace("    .registers 35\n",
                            "    .registers 46\n    move/from16 v33, p0\n", 1)
    elif not body.startswith("    .registers 46\n    move/from16 v33, p0\n"):
        raise ValueError("Unexpected registers: attack")

    target = P + "AiAssault288$Target;"
    batch = P + "AiAssault288$Batch;"
    success = [f"iget-object v9, v2, {batch}->ids:{LIST}",
               f"invoke-static {{v0, v3, v7, v9}}, {P}Ai318;->issue(III{LIST})Z",
               "move-result v7", "if-eqz v7, :cond_10a", "add-int/lit8 v11, v11, 0x1",
               f"iget-object v2, v2, {batch}->target:{target}", f"iget v2, v2, {target}->id:I"]
    leg = f"invoke-static {{v3, v2}}, {P}AiAssault288;->leg(II)J"
    body = replace_ops(body, [*success, leg],
                       [*success, f"invoke-interface {{v9}}, {LIST}->size()I", "move-result v9",
                        f"invoke-static {{v3, v2, v9}}, {SUPPLY}recordAssaultOrder(III)V", leg])

    if not re.search(r"(?m)^    :cond_212\s+add-int/lit8 v7, v7, 0x1$", body):
        raise ValueError("Unexpected scoring loop label: attack")
    if not re.search(r"invoke-static \{v0, v3, v1\}, " + re.escape(P + "CombatWidth;->potentialWidth(III)I")
                     + r"\s+move-result v1\s+const/4 v5, 0x1\s+"
                       r"invoke-static \{v5, v1\}, Ljava/lang/Math;->max\(II\)I\s+"
                       r"move-result v1\s+aput v1, v9, v2\b", body):
        raise ValueError("Unexpected width array: attack")
    load = ["move/from16 v26, v3", f"invoke-interface {{v10, v7}}, {LIST}->get(I)Ljava/lang/Object;",
            "move-result-object v1", f"check-cast v1, {target}",
            f"iget-wide v2, v1, {target}->score:D", "move-wide/from16 v28, v5",
            f"iget-wide v5, v1, {target}->booked:D", "move-object/from16 v30, v1",
            "aget v1, v9, v7", "move-wide/from16 v31, v11", "int-to-double v11, v1"]
    penalty = [f"invoke-static {{v5, v6, v11, v12}}, {P}AiLandEnhancer399s11;->bookedPenalty(DD)D",
               "move-result-wide v5", "sub-double/2addr v2, v5"]
    compare = ["cmpl-double v1, v2, v19", "if-lez v1, :cond_212"]
    # The selected target adds v5:v6 (unit width) to booked. The scoring
    # loop saves that pair in v28:v29 and fuel in v31:v32.
    if not re.search(r"add-double/2addr v1, v5\s+iput-wide v1, v15, "
                     + re.escape(target + "->booked:D"), body):
        raise ValueError("Unexpected unit width register: attack")
    # The loop restores v3, v5:v6 and v11:v12 from v26, v28 and v31.
    # Save booked before the penalty overwrites it. v1 is dead until cmp.
    return replace_ops(body, [*load, *penalty, *compare],
                       [*load, "move-wide/from16 v38, v5", *penalty,
                        "move-object/from16 v1, v30", f"iget v1, v1, {target}->id:I",
                        "move/from16 v34, v1", "move/from16 v35, v26",
                        "move-wide/from16 v36, v28", "move-wide/from16 v40, v11",
                        "move-wide/from16 v42, v2",
                        f"invoke-static/range {{v33 .. v43}}, {SUPPLY}evaluateAssaultTarget(IIIDDDD)D",
                        "move-result-wide v2",
                        "const-wide v42, -0x10000000000000L",  # -Infinity in the spent score argument
                        "cmpg-double v1, v2, v42", "if-lez v1, :cond_212", *compare])


def recruit(body):
    # p0 becomes the count and then the loop index. Keep civId in v11.
    if body.startswith("    .registers 12\n") and SUPPLY not in body:
        if re.search(r"\bv11\b", body):
            raise ValueError("Unexpected numeric parameter alias: turn")
        body = body.replace("    .registers 12\n", "    .registers 13\n    move v11, p0\n", 1)
    elif not body.startswith("    .registers 13\n    move v11, p0\n"):
        raise ValueError("Unexpected registers: turn")
    sites = [f"invoke-static {{v0}}, {P}AiRecruit380;->sites({P}DivisionRuntime$World;)[I",
             "move-result-object v2"]
    body = replace_ops(body, sites, [*sites,
                       f"invoke-static {{v11, v2}}, {SUPPLY}expandRecruitSites(I[I)[I",
                       "move-result-object v2"])
    index = "sub-int v7, p0, v6"
    store = f"iput v7, v0, {P}DivisionModel$Recruit;->province:I"
    return replace_ops(body, [index, "array-length v8, v2", "rem-int/2addr v7, v8",
                              "aget v7, v2, v7", store],
                       [index, f"invoke-static {{v11, v2, v7}}, {SUPPLY}pickRecruitSite(I[II)I",
                        "move-result v7", store])


def retreat(body):
    return replace_ops(body, [f"invoke-interface {{v5}}, {LIST}->size()I", "move-result v12",
                              "sub-int/2addr v12, v2", "div-int v12, v3, v12"],
                       [f"invoke-static {{v3, v5, v2}}, {SUPPLY}pickRetreatShare(I{LIST}I)I",
                        "move-result v12"])


def apply(smali_dir: str):
    root = Path(smali_dir) / PKG
    changes = {}

    def hook(name, signature, edit):
        path = root / (name + ".smali")
        original = path.read_text(encoding="utf-8")
        updated = method(original, signature, edit)
        if method(updated, signature, edit) != updated:
            raise ValueError("Non-idempotent patch: " + name)
        changes[path] = original, updated

    hook("AiLineCoverage290$Fill", re.escape("run()Z"), fill)
    hook("AiAssault288", re.escape(f"attack(I{LIST})I"), assault)
    hook("AiRecruit380", re.escape("turn(I)V"), recruit)
    hook("FrontlineRules", re.escape("retreat(IIZ)I"), retreat)

    for path, (old, new) in changes.items():
        if old != new:
            path.write_text(new, encoding="utf-8", newline="\n")