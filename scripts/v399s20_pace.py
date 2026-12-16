"""Gate automatic land orders and skip empty AI candidates before booking them."""
import hashlib
from pathlib import Path
import re

PKG = "age/of/civilizations2/jakowski/lukasz"
P = "L" + PKG + "/"
HOOK = P + "Pace399s20;->"
ARGS = "(IIILjava/util/List;)Ljava/util/List;"

# p0-p3 map to v5-v8. Reuse the list returned by the native readiness filter.
ISSUE = f"""    invoke-static {{p0, p1, p2, p3}}, {P}PlanOrders;->forIssue{ARGS}

    move-result-object p3

"""
FILTER = f"""    invoke-static {{p0, p1, p2, p3}}, {HOOK}filter{ARGS}

    move-result-object p3

"""

# v1 (comparison result) is dead. v34 holds the target ID, v8 the division,
# v0 the country. Keep both halves of the s13 score intact in v2:v3.
BEST = """    cmpl-double v1, v2, v19
    if-lez v1, :cond_212

"""
SKIP = f"""    move/from16 v1, v34
    invoke-static {{v0, v1, v8}}, {HOOK}candidate(II{P}DivisionModel$Division;)Z
    move-result v1
    if-eqz v1, :cond_212

"""

# Every successful rail step updates v4.province and then lastAdvanceTurn.
# The next iteration may end the route, so do not wait for the final stop.
RAIL = f"""    sget v8, {P}Game_Calendar;->TURN_ID:I

    iput v8, v4, {P}DivisionModel$Division;->lastAdvanceTurn:I

"""
RECORD = f"""    invoke-static {{v4}}, {HOOK}railStep({P}DivisionModel$Division;)V

"""

TARGETS = (
    ("BattlePlans", "issue", "c4923510c90476a86c58f31054987ea56ab942e6a831776e0aa4a66d643cd546",
     ISSUE, FILTER),
    ("AiAssault288", "attack", "a9c4bffa885389933aa976dbdc9a3037b673ef6f9a5f1cecbb1e342545a9ef2b",
     BEST, SKIP),
    ("Rail398t", "advance", "296ead03b0477c9d4f8632891dc5b461dce0469f0217f0a9ec691b5612deb9c0",
     RAIL, RECORD),
)

# s23 changes the score call before BEST. Accept only its fully installed
# attack method, never an s23 method from which the pace hook was removed.
S23_ATTACK = "51e2d8d55ae870a9d5905f190c2ce2b0b1d23a6c8137c02537ff95ef42bf64cf"


def patch_all(smali: Path) -> None:
    root = smali / PKG
    if not root.is_dir():
        root = smali
    staged = {}
    for owner, name, digest, anchor, hook in TARGETS:
        path = root / (owner + ".smali")
        raw = path.read_bytes().decode("utf-8")
        source = raw.replace("\r\n", "\n")
        matches = list(re.finditer(r"(?ms)^\.method [^\n]* " + name + r"\(.*?^\.end method$", source))
        if len(matches) != 1:
            raise ValueError(f"Expected one {owner}.{name}")
        match = matches[0]
        body = match.group()
        original = body.replace(hook, "", 1)
        replay = (owner == "AiAssault288" and name == "attack" and anchor + hook in body
                  and hashlib.sha256(body.encode()).hexdigest() == S23_ATTACK)
        if original.count(anchor) != 1 or (not replay and hashlib.sha256(original.encode()).hexdigest() != digest):
            raise ValueError(f"{owner}.{name} layout changed")
        updated = original.replace(anchor, anchor + hook)
        if body not in (original, updated) or source.count(HOOK) != int(body == updated):
            raise ValueError(f"Unexpected hook at {owner}.{name}")
        if body == original:
            result = source[:match.start()] + updated + source[match.end():]
            staged[path] = result.replace("\n", "\r\n") if "\r\n" in raw else result
    if staged and len(staged) != len(TARGETS):
        raise ValueError("Incomplete v399s20 pace hooks")
    for path, result in staged.items():
        path.write_bytes(result.encode("utf-8"))
