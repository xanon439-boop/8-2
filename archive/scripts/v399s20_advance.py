"""Allow a prepared, covered player attack through the existing BattlePlans paths."""
import hashlib
from pathlib import Path
import re

PKG = "age/of/civilizations2/jakowski/lukasz"
P = "L" + PKG + "/"
HOOK = P + "PlayerAdvance399s20;->"
DIVISION = P + "DivisionModel$Division;"
COVER = f"{HOOK}covered(I{DIVISION}ILjava/util/Map;Ljava/util/Map;)Z"
NEEDED = f"{HOOK}needed(I{DIVISION}ILjava/util/Map;Ljava/util/List;)Z"
MARCH = f"{HOOK}canMarch(I{DIVISION}ILjava/util/List;)Z"
DIGESTS = {
    "executeCore": "d67ae1f287774515c4c04f07276f92d942af71692ad039f168dd2e5134dd9767",
    "coordinated": "3c684a9bb21ce092ab4e1b952d233ea9036299614169024454a515e60d66d31f",
}

# v32 is Advance397t.priority and v15 is the List<Long> of new IDs. v6
# already contains any queued forces. Keep v2:v3 (the stance odds) intact.
ROUTE = f"""    if-eqz v32, :native_route_399s20

    invoke-static {{v0, v1, v5, v15}}, {HOOK}route(IIILjava/util/List;)I

    move-result v8

    if-ltz v8, :cond_41a

    if-gtz v8, :goto_3f9

    :native_route_399s20
"""

# Enter only after the native odds check and only when a threatened post
# (v21 false) would have no remaining units (v25). Keep native issue and
# its rejection path unchanged for all other orders.
PAIRED = f"""    if-eqz v32, :native_issue_399s20

    if-nez v21, :native_issue_399s20

    if-nez v25, :native_issue_399s20

    invoke-static {{v0, v1, v5, v15, v4}}, {HOOK}paired(IIILjava/util/List;Ljava/util/Map;)Z

    move-result v6

    if-nez v6, :cond_3e2

    invoke-static {{}}, {P}CampaignReadout;->rejected()V

    goto/16 :goto_3f9

    :native_issue_399s20
"""

# v8 is the remaining garrison. v20 holds the post counts and v6 the
# selected forces before including the last division.
SINGLE_COVER = f"""    if-eqz v32, :guard_399s20

    move-object/from16 v9, v20

    invoke-static {{v0, v2, v1, v9, v6}}, {NEEDED}

    move-result v9

    if-nez v9, :goto_4a0

    :guard_399s20
"""

SINGLE_MARCH = f"""    if-eqz v32, :join_399s20

    invoke-static {{v0, v2, v1, v6}}, {MARCH}

    move-result v9

    if-nez v9, :join_399s20

    invoke-static {{}}, {P}CampaignReadout;->supply()V

    goto/16 :goto_4c7

    :join_399s20
"""

# In coordinated p0 is v15. State is saved in v13, v3 is scratch and
# p4 holds standing counts. v7 maps each origin to its pending ID list.
JOINT_COVER = f"""    move-object/from16 v3, p4

    invoke-static {{p0, v12, v1, v3, v7}}, {COVER}

    move-result v3

    if-eqz v3, :joint_guard_399s20

    invoke-static {{p0, v1, v4, v7}}, {HOOK}jointEnough(IILjava/util/List;Ljava/util/Map;)Z

    move-result v3

    if-eqz v3, :goto_14d

    :joint_guard_399s20
"""

JOINT_MARCH = f"""    invoke-static {{p0, v12, v1, v4}}, {MARCH}

    move-result v2

    if-eqz v2, :cond_192

"""

# Still inside the native rollback handler. v7 false means that all attack
# orders are now in v4. A failed replacement throws before recordOrder.
SECURE = f"""    if-nez v7, :more_origins_399s20

    invoke-static {{p0, v1, v2, v4, v5}}, {HOOK}secure(IILjava/util/Map;Ljava/util/List;{P}DivisionRuntime$World;)V

    :more_origins_399s20
"""

# Each insertion goes between the exact left and right instructions.
INSERTIONS = {
    "executeCore": (
        ("    invoke-interface {v15}, Ljava/util/List;->isEmpty()Z\n\n    move-result v8\n\n",
         ROUTE, "    if-nez v8, :cond_41a"),
        ("    :cond_3d7\n", PAIRED, f"    invoke-static {{v0, v1, v5, v15}}, {P}BattlePlans;->issue("),
        ("    :cond_499\n", SINGLE_COVER, f"    invoke-static {{}}, {P}CampaignReadout;->guard()V"),
        ("    :cond_4b0\n", SINGLE_MARCH, f"    new-instance v9, {P}DivisionCombat$Force;"),
    ),
    "coordinated": (
        ("    move-result v7\n", SECURE, "    :try_end_52"),
        ("    :cond_149\n", JOINT_COVER, "    move/from16 p2, v6"),
        ("    move-result v2\n\n    if-eqz v2, :cond_192\n\n", JOINT_MARCH,
         "    invoke-static {v6}, Ljava/lang/Integer;->valueOf(I)Ljava/lang/Integer;"),
    ),
}


def _method(source, name):
    matches = list(re.finditer(r"(?ms)^\.method [^\n]* " + name + r"\(.*?^\.end method$", source))
    if len(matches) != 1:
        raise ValueError(f"Expected one BattlePlans.{name} method")
    return matches[0].group()


def patch_all(smali: Path) -> None:
    root = smali / PKG
    path = (root if root.is_dir() else smali) / "BattlePlans.smali"
    raw = path.read_bytes().decode("utf-8")
    source = raw.replace("\r\n", "\n")
    if not source.startswith(f".class final {P}BattlePlans;\n"):
        raise ValueError("Unexpected BattlePlans class")
    installed = HOOK in source
    result = source
    for name, items in INSERTIONS.items():
        body = original = _method(source, name)
        for _, hook, _ in items:
            original = original.replace(hook, "", 1)
        if hashlib.sha256(original.encode()).hexdigest() != DIGESTS[name]:
            raise ValueError(f"BattlePlans.{name} layout changed")
        updated = original
        for left, hook, right in items:
            if updated.count(left + right) != 1:
                raise ValueError(f"Missing or ambiguous anchor in BattlePlans.{name}")
            updated = updated.replace(left + right, left + hook + right, 1)
        if body != (updated if installed else original):
            raise ValueError(f"Incomplete or displaced hook in BattlePlans.{name}")
        result = result.replace(body, updated, 1)
    if result.count(HOOK) != sum(hook.count(HOOK) for items in INSERTIONS.values() for _, hook, _ in items):
        raise ValueError("Unexpected player advance hook")
    if not installed:
        path.write_bytes((result.replace("\n", "\r\n") if "\r\n" in raw else result).encode("utf-8"))
