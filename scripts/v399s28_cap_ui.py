"""Show each country's usable factory efficiency in both production views."""
from hashlib import sha256
import json

from v399s28_org import P, PKG, _call, _normalize

TARGETS = {
    "Equipment": "1895a95effa5f20044727e53cd4e545af8a8032725eb2580cd9d06c526132fcc",
    "IndustryUi$Panel": "667668f8c6e61f875960438abcf04f300e5145c6aae44a756a54e79a2e619296",
    "ProductionBoard": "f82a2253203789bf90a5b92942420899e2e7923f28c5dba5728d22a9bd280902",
    "AiFactoryRepair": "6e3647865bf9ac5585f035515baa813054011c1bb2702bb098eda85091345d7a",
}
FACTORY, PANEL = P + "IndustryRules$Factory;", P + "IndustryUi$Panel;"
EFFECTIVE = ("Industry399s28", "effective", f"(I{FACTORY})D")
CAP = ("IndustryResearch399s28", "cap", "(I)D")
AVERAGE = ("Equipment", "efficiency", "(II)D")
CARD = ("ProductionLines$Card", "<init>", f"(II{P}Equipment$Need;D[[DIIII)V")
SITE = ("IndustryUi$Panel", "siteSettings", "()V")
LAND = ("ProductionBoard", "land", f"({PANEL}{P}Equipment$Need;[D[[D)V")
TITLE = ("ProductionBoard", "title", f"({PANEL}Ljava/lang/String;)Ljava/lang/String;")
REPAIR = ("AiFactoryRepair", "apply", f"(ILjava/util/List;DD{P}IndustryRules$Country;)V")
CALLS = {
    CARD: {AVERAGE: 1},
    AVERAGE: {EFFECTIVE: 1},
    SITE: {EFFECTIVE: 1},
    LAND: {EFFECTIVE: 1},
    TITLE: {CAP: 1},
    REPAIR: {EFFECTIVE: 1},
}


def _read(out, factory, civ, load=""):
    return (f"    iget-wide {out}, {factory}, {FACTORY}->efficiency:D\n",
            load + _call(EFFECTIVE, f"{civ}, {factory}") + f"    move-result-wide {out}\n")


# One cap in the bounded dashboard header, never in the narrow production
# rows. The header is built on panel rebuild, outside the per-frame draw.
OLD_TITLE = ('    move-result p0\n\n    if-eqz p0, :cond_8\n\n'
             f'    const-string p1, {json.dumps("生产与军需")}\n')
NEW_TITLE = f"""    move-result v0
    if-eqz v0, :cond_8
    iget v0, p0, {PANEL}->country:I
{_call(CAP, "v0")}    move-result-wide v0
    const-wide/high16 v2, 0x4059000000000000L    # 100.0
    mul-double/2addr v0, v2
    invoke-static {{v0, v1}}, Ljava/lang/Math;->round(D)J
    move-result-wide v0
    new-instance v2, Ljava/lang/StringBuilder;
    const-string v3, {json.dumps("生产与军需 · 装备效率上限 ")}
    invoke-direct {{v2, v3}}, Ljava/lang/StringBuilder;-><init>(Ljava/lang/String;)V
    invoke-virtual {{v2, v0, v1}}, Ljava/lang/StringBuilder;->append(J)Ljava/lang/StringBuilder;
    const-string v3, "%"
    invoke-virtual {{v2, v3}}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {{v2}}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;
    move-result-object p1
"""
EDITS = {
    # Preserve the country before p0 becomes the iterator. Both views cap
    # each factory before summing so a veteran line cannot mask a new one.
    AVERAGE: [
        ("    .registers 15\n", "    .registers 16\n    move v13, p0\n"),
        _read("v7", "v6", "v13"),
    ],
    SITE: [_read("v10", "v7", "v10", f"    iget v10, v0, {PANEL}->country:I\n")],
    LAND: [_read("v6", "v1", "v6", f"    iget v6, v14, {PANEL}->country:I\n")],
    TITLE: [("    .registers 2\n", "    .registers 6\n"), (OLD_TITLE, NEW_TITLE)],
    # p0 (v20) is still the country. Use the same effective value in the
    # existing 0.25 priority term, retaining the repair budget and costs.
    REPAIR: [_read("v4", "v14", "v4", "    move/from16 v4, p0\n")],
}


def _change(name, source, reverse):
    for (owner, method, proto), edits in EDITS.items():
        if owner != name:
            continue
        header = f" {method}{proto}\n"
        head, _, rest = source.partition(header)
        body, end, tail = rest.partition(".end method")
        for old, new in (reversed(edits) if reverse else edits):
            if reverse:
                old, new = new, old
            if not end or source.count(header) != 1 or body.count(old) != 1:
                raise ValueError(f"Unexpected efficiency read in {name}.{method}")
            body = body.replace(old, new)
        source = head + header + body + end + tail
    return source


def restore(name, source):
    text, newline = _normalize(source)
    old = _change(name, text, True)
    if sha256(old.encode()).hexdigest() != TARGETS[name]:
        raise ValueError(f"Unexpected efficiency baseline in {name}")
    return old.replace("\n", newline)


def patch_all(smali):
    root = smali / PKG if (smali / PKG).is_dir() else smali
    staged = {}
    for name, digest in TARGETS.items():
        path = root / (name + ".smali")
        text, newline = _normalize(path.read_bytes().decode("utf-8"))
        if sha256(text.encode()).hexdigest() != digest:
            restore(name, text)
            continue
        updated = _change(name, text, False)
        if restore(name, updated) != text:
            raise ValueError(f"Nonreversible efficiency patch in {name}")
        staged[path] = updated.replace("\n", newline).encode("utf-8")
    if staged and len(staged) != len(TARGETS):
        raise ValueError("Partial efficiency patch")
    for path, data in staged.items():
        path.write_bytes(data)
