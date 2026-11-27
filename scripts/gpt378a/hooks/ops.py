#!/usr/bin/env python3
"""Keep the explicitly selected units across the native army-card selection."""
import sys
from pathlib import Path

PKG = "age/of/civilizations2/jakowski/lukasz"
L = "L" + PKG + "/"
OPS = L + "Army378Ops;"
SEL = L + "Army378Ops$Selection;"
STATE = L + "DivisionModel$State;"
root = Path(sys.argv[1]) / PKG


def edit(name, signature, replacements):
    path = root / (name + ".smali")
    text = path.read_text(encoding="utf-8")
    header = ".method " + signature + "\n"
    if text.count(header) != 1:
        raise ValueError(f"{name}: could not locate {signature}")
    begin = text.index(header)
    end = text.index(".end method", begin)
    body = text[begin:end]
    for old, new in replacements:
        if body.count(old) != 1:
            raise ValueError(f"{signature}: expected exactly one {old!r}")
        body = body.replace(old, new)
    path.write_text(text[:begin] + body + text[end:], encoding="utf-8")


# Hold the map selection in a local register while the native menu opens and clears it.
op = "    invoke-static {}, " + L + "BattlePlans;->openFromProvinceAction()V"
edit("FormationDockUi", "private static openGroup(J)V", [
    ("    .registers 3\n", "    .registers 4\n"),
    (op, f"    invoke-static {{}}, {OPS}->fromMap(){SEL}\n    move-result-object v1\n\n" + op),
    ("    return-void", f"    invoke-static {{v1, p0, p1}}, {OPS}->bind({SEL}J)V\n\n    return-void"),
])

# SlotStrip first gives an in-progress order allocation priority. Capture only the regular tap.
pick = "    invoke-static {p0, p1}, " + L + "ArmyDesk;->pickArmy(J)V"
edit("SlotStrip", "static select(J)V", [(pick,
    f"    invoke-static {{}}, {OPS}->fromDesk(){SEL}\n    move-result-object v1\n\n"
    + pick + f"\n\n    invoke-static {{v1, p0, p1}}, {OPS}->bind({SEL}J)V")])

edit("FieldTouch", "static clear()V", [("    .registers 2\n",
    f"    .registers 2\n\n    invoke-static {{}}, {OPS}->clear()V\n")])
# Only the branch that found units publishes a new box; an empty box retains the previous selection.
box = "    return-void\n\n    :cond_94"
edit("FieldTouch", "static box()V", [(box, f"    invoke-static {{}}, {OPS}->boxed()V\n\n" + box)])

# Existing allocation keeps its checks, plan snapshots, undo handling, cap and order cleanup.
locked = f"    invoke-static {{v1}}, {L}FieldTouch;->locked({STATE})Ljava/util/Set;"
edit("ArmyAllocation", f"apply(J{L}BattlePlans$Plan;)V", [(locked,
    f"    invoke-static {{v1}}, {OPS}->transferLocks({STATE})Ljava/util/Set;")])
