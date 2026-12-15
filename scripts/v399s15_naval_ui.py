"""Guarded naval UI and shore support hooks for v399s15."""
import re
from pathlib import Path

PKG = "age/of/civilizations2/jakowski/lukasz"
P = "L" + PKG + "/"
NAVAL = P + "NavalOverhaul399s15;->"
LINE = P + "NavalEngagement$FleetLine;"
STRING = "Ljava/lang/String;"
BATCH = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"
FLEET = P + "NavalRules$Fleet;"
MAP = P + "SeaMap;"
RESULT = P + "CampaignTrade$Result;"


def insert(body, before, hook, after):
    call, = [op.split(NAVAL)[1] for op in hook if NAVAL in op]
    count = body.count(NAVAL + call.split("(")[0] + "(")
    if count > 1:
        raise ValueError("Duplicate hook: " + call)
    gap = r"(?:[ \t]+#.*)?\n(?:[ \t]*(?:\.line \d+)?\n)*    "
    left = gap.join(map(re.escape, before + (hook if count else [])))
    right = gap.join(map(re.escape, after))
    hits = list(re.finditer(r"(?m)^    " + left + gap + "(" + right + r")(?:[ \t]+#.*)?$", body))
    if len(hits) != 1:
        raise ValueError("Unexpected instruction context: " + call)
    if count:
        return body
    pos = hits[0].start(1)
    return body[:pos] + "".join(op + "\n    " for op in hook) + body[pos:]


def bombardment(body):
    if len(re.findall(r"(?m)^    return-wide ", body)) != 1:
        raise ValueError("Expected a shared bombardment return")
    return insert(body, [":cond_6", "const-wide/16 v0, 0x0", ":goto_8"],
                  [f"invoke-static {{v0, v1}}, {NAVAL}enhanceShoreBombardment(D)D",
                   "move-result-wide v0"], ["return-wide v0"])


def own(body):
    return insert(body, [f"invoke-virtual {{p3}}, Ljava/lang/StringBuilder;->toString(){STRING}",
                         "move-result-object p3"],
                  [f"invoke-static {{p3, p1}}, {NAVAL}enhanceFleetOwnLabel({STRING}{LINE}){STRING}",
                   "move-result-object p3"],
                  ["new-instance v1, Ljava/lang/StringBuilder;"])


def command(body):
    # v15..v19 already hold batch and the exact hit rectangle. Only the
    # legacy renderer needs the old organization and status in v20..v22.
    legacy = f"invoke-static/range {{v1 .. v14}}, {P}Fleet397;->legacy({BATCH}IIIILjava/util/Set;IIDDIZ)V"
    ops = body.splitlines()
    previous = -1
    for op in ("move-object/from16 v15, p1", f"invoke-static {{v11, v12, v13, v14}}, {P}FleetBadges;->inside(IIII)Z",
               f"iget v6, v0, {MAP}->civ:I", "move/from16 p2, v6",
               "move/from16 v16, v11", "move/from16 v17, v12", legacy,
               "aput p3, v1, v2", "aput v16, v1, v2", "aput v17, v1, v2",
               "add-int v11, v16, v18", "add-int v12, v17, v19"):
        line = "    " + op
        if ops.count(line) != 1 or ops.index(line) <= previous:
            raise ValueError("Unexpected command register source: " + op)
        previous = ops.index(line)
    return insert(body, ["move/from16 v18, v13", "move/from16 v13, v22",
                         "move/from16 v19, v14", "move/from16 v14, v23",
                         ":try_start_b3", legacy],
                  ["move/from16 v20, p2", "move/from16 v21, p3",
                   "move-object/from16 v22, p4",
                   f"invoke-static/range {{v15 .. v22}}, {NAVAL}drawBadgeOverlay({BATCH}IIIIII{FLEET})V"],
                  [":try_end_b6", ".catchall {:try_start_b3 .. :try_end_b6} :catchall_113",
                   "nop", "move/from16 v4, v24"])


def capture(body):
    return insert(body, [".registers 6"],
                  [f"invoke-static {{p0, p1}}, {NAVAL}rememberTradeResult(I{RESULT})V"],
                  [f"invoke-static {{p0}}, {P}Law341;->factoryBonus(I)D"])


def rate(body):
    # Both v0 exits return zero. The last iget reads Result from p0 (v8).
    if re.findall(r"(?m)^    return-wide (\w+)", body) != ["v0", "v2", "v0"]:
        raise ValueError("Unexpected convoy rate returns")
    return insert(body, [f"iget-wide v6, p0, {RESULT}->convoyOutputBonus:D",
                         "add-double/2addr v6, v4",
                         "invoke-static {v0, v1, v6, v7}, Ljava/lang/Math;->max(DD)D",
                         "move-result-wide v0", "mul-double v2, v2, v0"],
                  [f"invoke-static {{p0, v2, v3}}, {NAVAL}adjustConvoyTradeRate({RESULT}D)D",
                   "move-result-wide v2"], ["return-wide v2"])


def method(text, signature, registers, edit):
    headers = list(re.finditer(r"(?m)^\.method " + re.escape(signature) + r"\n", text))
    if len(headers) != 1:
        raise ValueError("Expected one method: " + signature)
    start = headers[0].end()
    end = text.index(".end method", start)
    body = text[start:end]
    if not body.startswith(f"    .registers {registers}\n") or ".method " in body:
        raise ValueError("Unexpected register layout: " + signature)
    labels = re.findall(r"(?m)^\s*(:\w+)", body)
    targets = re.findall(r"(?m)^\s*(?:if-|goto)[^\n#]*? (:\w+)", body)
    if len(labels) != len(set(labels)) or set(targets).difference(labels):
        raise ValueError("Invalid branch labels: " + signature)
    return text[:start] + edit(body) + text[end:]


HOOKS = {
    "ShoreSupport399s": [("static bombardment(II)D", 16, bombardment)],
    "NavalPanel398k": [(f"own({LINE}I{STRING}I)V", 14, own)],
    "FleetBadges": [(f"static command({MAP}{BATCH}FI{FLEET}{P}SeaMap$Voyage;)V", 34, command)],
    "ConvoyTrade399s": [(f"static capture(I{RESULT})V", 6, capture),
                        (f"static rate({RESULT})D", 9, rate)],
}


def apply(smali_dir: str):
    root = Path(smali_dir) / PKG
    pending = {}
    for name, specs in HOOKS.items():
        path = root / (name + ".smali")
        original = path.read_text(encoding="utf-8")
        patched = original
        for spec in specs:
            patched = method(patched, *spec)
            if method(patched, *spec) != patched:
                raise ValueError("Non-idempotent naval UI patch: " + name)
        if original != patched:
            pending[path] = patched
    for path, text in pending.items():
        path.write_text(text, encoding="utf-8")