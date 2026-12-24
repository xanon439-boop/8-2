"""Land warfare hooks for the v399s9 smali tree."""
import re
from pathlib import Path

SOURCES = ["src/v399s14-warfare/LandWarfare399s14.java"]
PKG = "age/of/civilizations2/jakowski/lukasz"
P = "L" + PKG + "/"
LAND = P + "LandWarfare399s14;->"
LIST = "Ljava/util/List;"
STATE = P + "DivisionModel$State;"
TEMPLATE = P + "DivisionModel$Template;"


def replace_ops(body, installed, old, new):
    ops = new if installed else old
    gap = r"(?:[ \t]+#.*)?\n(?:[ \t]*\n)*    "
    pattern = r"(?m)^    " + gap.join(map(re.escape, ops)) + r"(?:[ \t]+#.*)?$"
    hits = list(re.finditer(pattern, body))
    if len(hits) != 1:
        raise ValueError("Unexpected instruction context: " + ops[0])
    if installed:
        return body
    block = "\n".join("    " + op for op in new)
    return body[:hits[0].start()] + block + body[hits[0].end():]


def terrain(body, installed):
    scale = [f"invoke-static {{p0}}, {LAND}scaleTerrainWidth(I)I", "move-result p0"]
    if len(re.findall(r"(?m)^    return\b", body)) != 3:
        raise ValueError("Unexpected terrain exits")
    # The original return is inside the monitor catchall. A throwing call
    # after monitor-exit there would release the same monitor twice.
    cache = ["invoke-virtual {p0}, Ljava/lang/Integer;->intValue()I",
             "move-result p0", "monitor-exit v0"]
    body = replace_ops(body, installed, [*cache, "return p0", ":cond_38"],
                       [*cache, "goto :s14_cached", ":cond_38"])
    name = [f"invoke-static {{p0}}, {P}CombatWidth;->defaultTerrain(Ljava/lang/String;)I",
            "move-result p0"]
    body = replace_ops(body, installed, [*name, "return p0"], [*name, *scale, "return p0"])
    end = [":try_end_46", ".catchall {:try_start_45 .. :try_end_46} :catchall_44", "throw p0"]
    fallback = [":cond_47", ":goto_47", "const/16 p0, 0x50"]
    return replace_ops(body, installed, [*end, *fallback, "return p0"],
                       [*end, ":s14_cached", *scale, "return p0", *fallback, *scale, "return p0"])


def defense(body, installed):
    if body.count(".catch") != int(installed):
        raise ValueError("Unexpected exception handlers in defense")
    hit = f"{P}Daily398t$Hit;->apply({LIST}ID)V"
    before = [f"invoke-virtual {{v6, v10, v9, v4, v5}}, {hit}",
              f"invoke-static {{v12, v13, v2, v3}}, {P}Daily398t;->ratio(DD)D",
              "move-result-wide v4"]
    target = f"invoke-virtual {{v14, v11, v9, v4, v5}}, {hit}"
    # v15 was zero for power(defenders). Restore it on both exits.
    mark = f"invoke-static {{v15}}, {LAND}markDefenderHit(Z)V"
    clear = ["const/4 v15, 0x0", mark]
    return replace_ops(body, installed, [*before, target],
                       [*before, "const/4 v15, 0x1", mark, ":s14_start", target, ":s14_end",
                        ".catchall {:s14_start .. :s14_end} :s14_cleanup",
                        *clear, "goto :s14_done", ":s14_cleanup", "move-exception v4",
                        *clear, "throw v4", ":s14_done"])


def casualties(body, installed):
    division = P + "DivisionModel$Division;"
    before = [":goto_c3", f"iget-object v0, v9, {P}DivisionCombat$Force;->d:{division}",
              "move/from16 v1, p3"]
    pressure = f"invoke-static {{v0, v14, v15, v1}}, {P}FormationTraits;->battlePressure({division}DI)V"
    return replace_ops(body, installed, [*before, pressure],
                       [*before, f"invoke-static {{v14, v15}}, {LAND}scaleCurrentOrgPressure(D)D",
                        "move-result-wide v14", pressure])


def template(body, installed):
    state = [f"invoke-static {{v1}}, {P}DivisionRuntime;->state(I){STATE}", "move-result-object v3"]
    body = replace_ops(body, installed, state,
                       [*state, f"invoke-static {{v1, v3}}, {LAND}ensureAiWideTemplates(I{STATE})V"])
    factories = [f"invoke-static {{v1, v7}}, {P}IndustryRules;->factories(IZ)D",
                 "move-result-wide v10"]
    if not re.search(re.escape(factories[0]) + r"\s+" + re.escape(factories[1]) + r"\b", body):
        raise ValueError("Unexpected military factory registers")
    gate = ["cmpg-double v6, v10, v22", "if-ltz v6, :cond_5a"]
    limit = [f"invoke-static {{v1, v5}}, {P}DivisionAi;->armorLimit(II)I", "move-result v6"]
    check = "if-ge v9, v6, :cond_5a"
    body = replace_ops(body, installed, [*gate, *limit, check],
                       [f"invoke-static {{}}, {LAND}isDynamicArmorEnabled()Z", "move-result v6",
                        "if-nez v6, :s14_armor_limit", *gate, ":s14_armor_limit",
                        *limit, f"invoke-static {{v1, v5, v10, v11, v6}}, {LAND}dynamicArmorLimit(IIDI)I",
                        "move-result v6", check])
    # v1:v2 now holds the score. Reload civId into the comparison scratch
    # register and reuse the finished multiplier pair for the bonus.
    compare = ["cmpl-double v6, v1, v13", "if-lez v6, :cond_14b"]
    return replace_ops(body, installed, [":cond_138", *compare],
                       [":cond_138", f"invoke-static {{v0}}, {LAND}shouldSkipDisabledAiTemplate({TEMPLATE})Z",
                        "move-result v6", "if-nez v6, :cond_14b", "move/from16 v6, p0",
                        f"invoke-static {{v6, v0}}, {LAND}templateWidthScoreBonus(I{TEMPLATE})D",
                        "move-result-wide v16", "add-double v1, v1, v16", *compare])


def method(text, signature, registers, calls, edit):
    header = r"(?m)^\.method (?:\w+ )*static (?:\w+ )*" + re.escape(signature) + r"$"
    matches = list(re.finditer(header, text))
    if len(matches) != 1:
        raise ValueError("Expected one static method: " + signature)
    start = matches[0].end() + 1
    end = text.index(".end method", start)
    body = text[start:end]
    size = re.match(r"    \.registers (\d+)\n", body)
    # template uses v24:v25 plus two parameter words in the original code.
    if not size:
        raise ValueError("Missing registers: " + signature)
    count = int(size[1])
    if registers is None:
        if not 28 <= count <= 65535:
            raise ValueError("Unexpected template register count")
    elif count != registers:
        raise ValueError("Unexpected registers: " + signature)
    installed = LAND in body
    if body.count(LAND) != (calls if installed else 0):
        raise ValueError("Partial or duplicate hooks: " + signature)
    updated = edit(body, installed)
    labels = re.findall(r"(?m)^    (:s14_\w+)", updated)
    if len(labels) != len(set(labels)) or updated.count(":s14_") != 2 * len(labels):
        raise ValueError("Unexpected s14 labels: " + signature)
    return text[:start] + updated + text[end:]


def apply(smali_dir: str):
    root = Path(smali_dir) / PKG
    changes = {}

    def hook(name, signature, registers, calls, edit):
        path = root / (name + ".smali")
        original = path.read_text(encoding="utf-8")
        updated = method(original, signature, registers, calls, edit)
        if method(updated, signature, registers, calls, edit) != updated:
            raise ValueError("Non-idempotent patch: " + name)
        changes[path] = original, updated

    hook("CombatWidth", "terrain(I)I", 4, 3, terrain)
    hook("Daily398t", f"defense({LIST}IIIDDDD)V", 30, 3, defense)
    hook("DivisionCombat", f"turnlogBody_casualties({LIST}IIIDDDDZ)V", 33, 1, casualties)
    hook("DivisionAi", f"template(II){TEMPLATE}", None, 5, template)

    for path, (old, new) in changes.items():
        if old != new:
            path.write_text(new, encoding="utf-8", newline="\n")