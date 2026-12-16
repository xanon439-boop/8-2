"""Keep the active player's line moving through unopposed land."""
from hashlib import sha256
from pathlib import Path

PKG = "age/of/civilizations2/jakowski/lukasz"
P = "L" + PKG + "/"
HOOK = "PlayerMomentum399s31"
H = P + HOOK + ";"
EXECUTE = f"(I{P}BattlePlans$Plan;Z)V"
DIVISION = P + "DivisionModel$Division;"
FOLLOW = f"(III{DIVISION})Z"
ALLOW = "(IIILjava/util/List;)Z"
BEGIN = "(ILjava/util/Set;Ljava/util/Map;)V"

PLAN = P + "BattlePlans$Plan;"
GUARD = f"(I{PLAN}{P}DivisionModel$State;)V"
ACTIVE = f"({PLAN})Ljava/util/List;"
KEEP = f"({PLAN}Ljava/util/List;)V"

TARGETS = {
    "CampaignOps": "c24ba06fa75ebac8a71ba7e7238a48dbab77107808aee2b58b44ce79757976a5",
    "Advance399s19": "ba6e1ece00ee8e34cb72b46ea2cb237df7136fbf8fe8a8385e98f9d7d9360ab7",
    "PlanOrders": "11f22d0144f13ad0d19dcf57d76fc7b9cefe50371a8fc60f32598afcf5332346",
    "BattlePlans": "62c13ab91b6757abd9a2af9b80b905551e47946c85a4aaffaada1fdc6deb966d",
    "Pace399s20": "314ccfccbb5e1539be24e787fa5fe8efddb96a49f547d4316e280bc3da5229eb",
}
PATCHED = {
    "CampaignOps": "91139c4954c517d90114041fac8b45337bb8fd38539bccf7b9837956923fe7cb",
    "Advance399s19": "28bae5d93aa397df86da174b597f25ae7ef8a365565c78599df5860c5479fcbc",
    "PlanOrders": "20f1b8d934aeee75d52ff4923dd43dc1d400bfd2ccff9b0e8cbb79aa915fe461",
    "BattlePlans": "7c7e61a45a50d029c3b476d924ad9cbf6b21ec84c386f60a2921896f793f682b",
    "Pace399s20": "ce498fd1a8de83f4c8f57a0d24698df2619991c3e97a54a5c45e814d78e97abd",
}
CALLS = {
    ("CampaignOps", "active", ACTIVE): {(HOOK, "keep", KEEP): 1},
    ("Advance399s19", "guard", GUARD): {(HOOK, "guard", GUARD): 1},
    ("PlanOrders", "execute", EXECUTE): {(HOOK, "execute", EXECUTE): 1},
    ("BattlePlans", "executeCore", EXECUTE): {
        (HOOK, "begin", BEGIN): 1,
        (HOOK, "organization", "(IIID)D"): 1,
        (HOOK, "preview", ALLOW): 1,
    },
    ("Pace399s20", "allow", ALLOW): {(HOOK, "follow", FOLLOW): 1},
}

CORE = f"    invoke-static {{p0, p1, p2}}, {P}BattlePlans;->executeCore{EXECUTE}"
WRAP = f"    invoke-static {{p0, p1, p2}}, {H}->execute{EXECUTE}"
WAVE = """    :cond_29b

    if-eqz v32, :native_front_399s25
"""
START = WAVE + f"""
    invoke-static {{v0, v3, v10}}, {H}->begin{BEGIN}
"""
STANCE = """    :goto_381
    if-eqz p2, :cond_38b
"""
OPENING = f"""    :goto_381
    if-nez p2, :ai_stance_399s31

    move/from16 v2, v32

    if-eqz v2, :cond_38b

    invoke-static {{v0, v1, v5, v8, v9}}, {H}->organization(IIID)D

    move-result-wide v8

    goto :cond_38b

    :ai_stance_399s31
"""
# The rejected route is reconsidered only if exactly the later paired()
# conditions hold. v8 must be zero for the native odds and issue checks.
ROUTE = """    if-ltz v8, :cond_41a

    if-gtz v8, :goto_3f9
"""
PREVIEW = f"""    if-gez v8, :route_399s31

    if-nez v21, :cond_41a

    if-nez v25, :cond_41a

    invoke-static {{v0, v1, v5, v15}}, {H}->preview{ALLOW}

    move-result v8

    if-eqz v8, :cond_41a

    const/4 v8, 0x0

    :route_399s31
    if-gtz v8, :goto_3f9
"""
# Preserve p0 (country) through the ordinary support check. v3 is dead
# after the loop, v2 is the lone division and v0 still holds true.
SUPPORT = f"    invoke-static {{p0, p2, v2, v1}}, {P}Pace399s20;->supported(II{DIVISION}{P}DivisionModel$State;)Z\n"
PAUSE = SUPPORT + """
    move-result p0

    if-eqz p0, :cond_54
"""
FOLLOW_UP = SUPPORT + f"""
    move-result v3

    if-nez v3, :goto_55

    invoke-static {{p0, p1, p2, v2}}, {H}->follow{FOLLOW}

    move-result v3

    if-eqz v3, :cond_54
"""

REINFORCE = f"    invoke-static {{p0, p1, p2}}, {P}PlanOrders;->reinforce{GUARD}"
PROTECT = f"    invoke-static {{p0, p1, p2}}, {H}->guard{GUARD}"
# v0 is now a copy of the units. p0 still holds the plan until paused() returns.
COPY = "    invoke-direct {v0, v1}, Ljava/util/ArrayList;-><init>(Ljava/util/Collection;)V\n"
PAUSED = f"    invoke-static {{p0}}, {P}CampaignOps;->paused({PLAN})Ljava/util/Set;"
ACTIVE_COPY = COPY + "\n" + PAUSED
PROTECTED_COPY = COPY + f"\n    invoke-static {{p0, v0}}, {H}->keep{KEEP}\n\n" + PAUSED

EDITS = {
    "CampaignOps": ((ACTIVE_COPY, PROTECTED_COPY),),
    "Advance399s19": ((REINFORCE, PROTECT),),
    "PlanOrders": ((CORE, WRAP),),
    "BattlePlans": ((WAVE, START), (STANCE, OPENING), (ROUTE, PREVIEW)),
    "Pace399s20": ((PAUSE, FOLLOW_UP),),
}


def _normalize(source):
    newline = "\r\n" if "\r\n" in source else "\n"
    lf = source.replace("\r\n", "\n")
    if "\r" in lf or lf.replace("\n", newline) != source:
        raise ValueError("Mixed line endings in player overlay")
    return lf, newline


def _change(owner, source, reverse):
    for old, new in EDITS[owner]:
        if reverse:
            old, new = new, old
        if source.count(old) != 1:
            raise ValueError(f"Unexpected player anchor in {owner}")
        source = source.replace(old, new)
    expected = TARGETS if reverse else PATCHED
    if sha256(source.encode()).hexdigest() != expected[owner]:
        raise ValueError(f"Unexpected player result in {owner}")
    return source


def restore(owner: str, source: str) -> str:
    lf, newline = _normalize(source)
    if owner not in PATCHED or sha256(lf.encode()).hexdigest() != PATCHED[owner]:
        raise ValueError(f"Unexpected player patch in {owner}")
    return _change(owner, lf, True).replace("\n", newline)


def patch_all(smali: Path) -> None:
    root = smali / PKG if (smali / PKG).is_dir() else smali
    staged = {}
    for owner, digest in TARGETS.items():
        path = root / (owner + ".smali")
        source, newline = _normalize(path.read_bytes().decode())
        if sha256(source.encode()).hexdigest() != digest:
            restore(owner, source)
            continue
        updated = _change(owner, source, False)
        if restore(owner, updated) != source:
            raise ValueError(f"Non-reversible player patch in {owner}")
        staged[path] = updated.replace("\n", newline).encode()
    if staged and len(staged) != len(TARGETS):
        raise ValueError("Partial player installation")
    for path, data in staged.items():
        path.write_bytes(data)
