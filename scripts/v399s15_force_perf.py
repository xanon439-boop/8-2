"""Force production and turn performance hooks, applied after v399s14_land."""
import re
from pathlib import Path

SOURCES = ["src/v399s15-complete/AiForceProd399s15.java",
           "src/v399s15-complete/TurnPerf399s15.java"]
PKG = "age/of/civilizations2/jakowski/lukasz"
P = "L" + PKG + "/"
LAND = P + "LandWarfare399s14;->"
AI = P + "AiForceProd399s15;->"
PERF = P + "TurnPerf399s15;->"
STATE = P + "DivisionModel$State;"
TEMPLATE = P + "DivisionModel$Template;"
PATHS = P + "AiGarrisons$Paths;"


def method(text, signature, params, min_locals, sites, labels=(), exact=None, legacy_pair=None):
    header = r"(?m)^\.method (?:\w+ )*static (?:\w+ )*" + re.escape(signature) + r"$"
    hits = list(re.finditer(header, text))
    if len(hits) != 1:
        raise ValueError("Expected one static method: " + signature)
    start = hits[0].end() + 1
    end = text.index(".end method", start)
    body = text[start:end]
    size = re.match(r"    \.registers (\d+)\n", body)
    if not size or ".method " in body or body.count(".registers") != 1:
        raise ValueError("Invalid method body: " + signature)
    count = int(size[1])
    if not params + min_locals <= count <= 65535 or (exact and count != exact):
        raise ValueError("Unexpected registers: " + signature)

    lines = body.splitlines(keepends=True)
    # Keep original debug lines and comments in place. Labels are significant.
    ops, positions = [], []
    for i, line in enumerate(lines):
        op = line.partition("#")[0].strip()
        if op and not op.startswith(".line "):
            ops.append(op)
            positions.append(i)
    calls = body.count(AI) + body.count(PERF)
    expected = sum(AI in op or PERF in op for _, block, _ in sites for op in block)
    if calls not in (0, expected):
        raise ValueError("Partial or duplicate hooks: " + signature)
    if calls and legacy_pair:
        # Migrate the old s14-first pair before validating the full context.
        for i in range(len(ops) - 1):
            if (ops[i], ops[i + 1]) == legacy_pair:
                a, b = positions[i], positions[i + 1]
                lines[a], lines[b] = lines[b], lines[a]
                ops[i], ops[i + 1] = ops[i + 1], ops[i]
                break
    for label in labels:
        if ops.count(label) != 1:
            raise ValueError("Missing or duplicate label: " + label)
    owned = [op for _, block, _ in sites for op in block if op.startswith(":s15_")]
    if body.count(":s15_") != (2 * len(owned) if calls else 0):
        raise ValueError("Unexpected s15 labels: " + signature)

    edits = []
    for before, block, after in sites:
        # An empty prefix denotes entry, immediately after .registers.
        prefix = before or [ops[0]]
        context = prefix + (block if calls else []) + after
        matches = [i for i, op in enumerate(ops)
                   if op == context[0] and ops[i:i + len(context)] == context]
        if len(matches) != 1:
            raise ValueError("Unexpected instruction context: " + context[0])
        if not calls and block:
            offset = positions[matches[0] + len(prefix) - 1] + 1
            edits.append((offset, "".join("    " + op + "\n" for op in block)))
    for offset, block in sorted(edits, reverse=True):
        lines.insert(offset, block)
    return text[:start] + "".join(lines) + text[end:]


def patch(name, text):
    if name == "DivisionAi":
        # Expose the existing selector limit to the same-package Java helper.
        header = r"(?m)^\.method ((?:\w+ )*)armorLimit\(II\)I$"
        limits = re.findall(header, text)
        if len(limits) != 1 or "static" not in limits[0].split():
            raise ValueError("Expected one static DivisionAi.armorLimit(II)I")
        if "private" in limits[0].split():
            flags = limits[0].replace("private ", "")
            text = re.sub(header, ".method " + flags + "armorLimit(II)I", text)
        skip = f"shouldSkipDisabledAiTemplate({TEMPLATE})Z"
        branch = ["move-result v6", "if-nez v6, :cond_14b"]
        s14 = f"invoke-static {{v1, v3}}, {LAND}ensureAiWideTemplates(I{STATE})V"
        s15 = f"invoke-static {{v1, v3}}, {AI}ensureUpgradedAiTemplates(I{STATE})V"
        return method(text, f"template(II){TEMPLATE}", 2, 26, [
            ([f"invoke-static {{v1}}, {P}DivisionRuntime;->state(I){STATE}",
              "move-result-object v3"], [s15], [s14]),
            ([":cond_138", f"invoke-static {{v0}}, {LAND}{skip}", *branch],
             [f"invoke-static {{v0}}, {AI}{skip}", *branch],
             ["move/from16 v6, p0",
              f"invoke-static {{v6, v0}}, {LAND}templateWidthScoreBonus(I{TEMPLATE})D",
              "move-result-wide v16", "add-double v1, v1, v16",
              "cmpl-double v6, v1, v13", "if-lez v6, :cond_14b"]),
        ], (":cond_138", ":cond_14b"), legacy_pair=(s14, s15))
    if name == "EquipmentPlanning":
        signature = f"assignments(IZZ{P}Equipment$Need;)Ljava/util/Map;"
        return method(text, signature, 4, 32, [
            (["array-length v11, v4", "new-array v12, v11, [D"], [], []),
            (["move-object v14, v4", "check-cast v14, [[D", "const/4 v15, 0x0",
              ":goto_51", "if-lt v15, v11, :cond_265"],
             # p0 may exceed the four-bit invoke limit. factories overwrites v4.
             ["move/from16 v4, p0",
              f"invoke-static {{v4, v14, v12}}, {AI}injectPlannedEquipmentDemand(I[[D[D)V"],
             [f"invoke-static/range {{p0 .. p0}}, {P}Equipment;->factories(I)Ljava/util/List;",
              "move-result-object v4"]),
        ], (":goto_51", ":cond_265"))
    if name != "AiGarrisons":
        raise ValueError(name)
    text = method(text, f"paths(III){PATHS}", 3, 8, [
        ([], [f"invoke-static/range {{p0 .. p2}}, {PERF}fastPaths(III){PATHS}",
              "move-result-object v0", "if-eqz v0, :s15_bfs", "return-object v0",
              ":s15_bfs"],
         [f"new-instance v0, {PATHS}", f"invoke-direct {{v0, p2}}, {PATHS}-><init>(I)V"]),
    ], exact=11)
    return method(text, "assign(ILjava/util/List;)Ljava/util/Set;", 2, 1, [
        ([], [f"invoke-static/range {{p0 .. p0}}, {PERF}shouldSkipIdleGarrison(I)Z",
              "move-result v0", "if-eqz v0, :s15_assign",
              "new-instance v0, Ljava/util/HashSet;",
              "invoke-direct {v0}, Ljava/util/HashSet;-><init>()V",
              "return-object v0", ":s15_assign"], []),
    ])


def apply(smali_dir: str):
    root = Path(smali_dir) / PKG
    changes = {}
    for name in ("DivisionAi", "EquipmentPlanning", "AiGarrisons"):
        path = root / (name + ".smali")
        original = path.read_text(encoding="utf-8")
        updated = patch(name, original)
        if patch(name, updated) != updated:
            raise ValueError("Non-idempotent patch: " + name)
        if original != updated:
            changes[path] = updated
    for path, updated in changes.items():
        path.write_text(updated, encoding="utf-8", newline="\n")
