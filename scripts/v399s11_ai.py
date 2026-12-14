"""Thin AI hooks for the v399s9 smali tree."""
import re

SOURCES = [
    "src/v399s11-ai/AiWarfareConfig399s11.java",
    "src/v399s11-ai/AiNavalEnhancer399s11.java",
    "src/v399s11-ai/AiLandEnhancer399s11.java",
]
PKG = "age/of/civilizations2/jakowski/lukasz"
P = "L" + PKG + "/"
NAVAL = P + "AiNavalEnhancer399s11;->"
LAND = P + "AiLandEnhancer399s11;->"
STATE = P + "NavalRules$SavedState;"
DIV = P + "DivisionModel$Division;"
LIST = "Ljava/util/List;"
MAP = "Ljava/util/Map;"


def patch(text, signature, registers, old, new, before=(), after=()):
    header = r"(?m)^\.method [^\n]* " + re.escape(signature) + r"$"
    matches = list(re.finditer(header, text))
    if len(matches) != 1:
        raise ValueError("Expected one method: " + signature)
    start = matches[0].end() + 1
    end = text.index(".end method", start)
    lines = text[start:end].splitlines(keepends=True)
    if not lines or lines[0].strip() != f".registers {registers}":
        raise ValueError("Unexpected register layout: " + signature)

    # Ignore blank lines, source positions and trailing literal comments.
    ops = []
    for i, line in enumerate(lines[1:], 1):
        op = re.sub(r"[ \t]+#.*$", "", line.strip())
        if op and not op.startswith((".line ", "#", ".param ", ".end param", ".prologue")):
            ops.append((i, op))
    code = [op for _, op in ops]
    installed = any(NAVAL in op or LAND in op for op in code)
    if old is None:
        if installed:
            if code != list(new):
                raise ValueError("Partial forwarding method: " + signature)
            return text
        if signature.endswith(")J"):
            valid = (code[:1] == [f"invoke-virtual {{p0}}, {P}Province;->getLevelOfPort()I"]
                     and any(op.startswith("return-wide ") for op in code))
        else:
            valid = "const-wide/high16 v0, 0x3fe0000000000000L" in code and code[-1] == "return p0"
        if not valid:
            raise ValueError("Unexpected forwarding body: " + signature)
        left, right = ops[0][0], len(lines)
    else:
        block = new if installed else old
        pattern = (*before, *block, *after)
        hits = [i for i in range(len(code) - len(pattern) + 1)
                if all((item.fullmatch(code[i+j]) if hasattr(item, "fullmatch")
                        else item == code[i+j]) for j, item in enumerate(pattern))]
        if len(hits) != 1:
            raise ValueError("Unexpected instruction context: " + signature)
        pos = hits[0] + len(before)
        if installed:
            if sum(op.count("Enhancer399s11;->") for op in code) != 1:
                raise ValueError("Duplicate hook: " + signature)
            return text
        left = ops[pos][0]
        right = ops[pos + len(old) - 1][0] + 1 if old else left
    lines[left:right] = ["    " + op + "\n" for op in new]
    return text[:start] + "".join(lines) + text[end:]


def apply(root):
    root = root / PKG
    changes = {}

    def hook(name, *args, **kwargs):
        path = root / (name + ".smali")
        if path not in changes:
            original = path.read_text(encoding="utf-8")
            changes[path] = original, original
        original, current = changes[path]
        changes[path] = original, patch(current, *args, **kwargs)

    hook("NavalRules", "landingControl(II)D", 4,
         ("const/4 v0, 0x1", f"invoke-static {{p0, p1, v0}}, {P}NavalRules;->fleetControl(IIZ)D"),
         (f"invoke-static {{p0, p1}}, {NAVAL}landingControl(II)D",),
         after=("move-result-wide v0", "return-wide v0"))
    hook("NavalRules", "canInvade(III)Z", 7,
         ("move-result-wide p0", f"invoke-static {{p0, p1}}, {P}NavalSupply;->hasLandingControl(D)Z"),
         ("move-result-wide v0", f"invoke-static {{p0, v0, v1}}, {NAVAL}hasLandingControlForCiv(ID)Z"),
         before=(f"invoke-static {{p0, p1}}, {P}NavalRules;->landingControl(II)D",),
         after=("move-result p0", "return p0"))
    hook("NavalSupply", "hasLandingControl(D)Z", 5, None,
         (f"invoke-static {{p0, p1}}, {NAVAL}hasLandingControl(D)Z", "move-result v0", "return v0"))
    hook("MaritimePlans", f"reason(I{P}BattlePlans$Plan;Z)Ljava/lang/String;", 9,
         ("const-wide/high16 v4, 0x3fe0000000000000L",),
         (f"invoke-static {{p0}}, {NAVAL}minLandingControlForCiv(I)D", "move-result-wide v4"),
         before=(f"invoke-static {{p0, v0}}, {P}NavalRules;->landingControl(II)D", "move-result-wide v2"))
    hook("AiCoastalSortie", f"dispatch(I{STATE}Z)V", 14, (),
         (f"invoke-static {{p0, p1, v0, p2}}, {NAVAL}dispatchCoastalSorties(I{STATE}{LIST}Z)V",
          "return-void"),
         before=(re.compile(r"if-nez v2, :\w+"),),
         after=(f"new-instance v1, {P}AiCoastalSortie$$ExternalSyntheticLambda3;",))

    score = f"beachScore({P}Province;IJJ)J"
    hook("ArmyAutomation", score, 14, None,
         (f"invoke-static/range {{p0 .. p5}}, {NAVAL}{score}", "move-result-wide v0", "return-wide v0"))
    hook("ArmyAutomation", "landingTurn0(II)V", 11,
         ("div-int/lit8 v3, v3, 0x3c", "const/4 v5, 0x3",
          "invoke-static {v5, v3}, Ljava/lang/Math;->min(II)I", "move-result v3",
          "add-int/lit8 v3, v3, 0x2"),
         (f"invoke-static {{v3}}, {NAVAL}maxLandingPlans(I)I", "move-result v3"),
         before=(f"iget v3, v3, {STATE}->transports:I",))
    reach = f"reachBeach(II{LIST}J{MAP}I{MAP}{MAP}Ljava/util/Set;){P}BattlePlans$Plan;"
    hook("ArmyAutomation", reach, 34,
         ("const/4 v9, 0x1", re.compile(r"if-ne v5, v9, :\w+"), "const/4 v5, 0x3",
          re.compile(r"goto :\w+"), re.compile(r":\w+"), "const/4 v5, 0x2",
          re.compile(r":\w+"), "int-to-long v8, v5", "mul-long v8, v8, v22"),
         ("move-wide/from16 v8, v22", f"invoke-static {{v5, v8, v9}}, {NAVAL}beachRequiredStrength(IJ)J",
          "move-result-wide v8"),
         before=("invoke-interface/range {p2 .. p2}, Ljava/util/List;->size()I", "move-result v5"),
         after=("cmp-long v5, v8, p3",))

    attack = f"attack(I{LIST})I"
    hook("BattlePlans", "aiCore(I)V", 9,
         (f"invoke-static {{p0, v2}}, {P}AiAssault288;->{attack}",),
         (f"invoke-static {{p0, v2}}, {LAND}{attack}",))
    target = P + "AiAssault288$Target;"
    scoring = ("const-wide v2, 0x3fbeb851eb851eb8L", "mul-double/2addr v0, v2",
               "sub-double/2addr p1, v0", f"iget v0, p0, {target}->id:I",
               f"invoke-static {{v0}}, {P}Ai318;->bonus(I)D", "move-result-wide v0",
               "add-double/2addr p1, v0")
    hook("AiAssault288$Target", "<init>(II)V", 10, scoring,
         ("move-wide v5, v3", *scoring, f"iget v0, p0, {target}->id:I",
          f"invoke-static {{v0, p1, p2, v5, v6}}, {LAND}adjustTargetScore(IDD)D", "move-result-wide p1"),
         before=("invoke-static {v3, v4}, Ljava/lang/Math;->log1p(D)D", "move-result-wide v0"),
         after=(f"iput-wide p1, p0, {target}->score:D",))
    hook("AiAssault288", attack, 35, ("div-double/2addr v5, v11",),
         (f"invoke-static {{v5, v6, v11, v12}}, {LAND}bookedPenalty(DD)D", "move-result-wide v5"),
         before=("int-to-double v11, v1",), after=("sub-double/2addr v2, v5",))
    hook("AiEncirclement", f"singleExit(I{DIV}{LIST})Z", 15, (),
         (f"invoke-static {{p0, p1, p2, v6, v7}}, {LAND}singleExitMultiplier(I{DIV}ID)D",
          "move-result-wide v6"),
         after=(f"invoke-static {{p0, p1, v0}}, {P}AiEncirclement;->defenders(I{DIV}{P}Province;)D",))

    for path, (old, new) in changes.items():
        if new != old:
            path.write_text(new, encoding="utf-8", newline="\n")