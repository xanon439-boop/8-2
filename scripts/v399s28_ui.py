"""Distinguish organization spent on the march from the political point income."""
from hashlib import sha256
import json

from v399s28_org import PKG, _normalize

# LandMarch already contains the s28 pending-route check.
TARGETS = {
    "LanguageManager": "69b0a06394d8d41eade2ef01677e20234c3e3f81f9f9f49fa281a4f80d57c06e",
    "LandMarch": "83ea51f5aab5d683e75f9477b16d8b02e33fdb6edfd990c4f51508d962e74dfa",
    "DivisionUi$Panel": "ff64211e36ce7595300007dd7b130bc0c154705b7976407178bfeb4a2b34b4ce",
    "PoliticalPower": "b72de05243863edce40046d617aa11eb5a9606c147b07c03e58280f23ca79edc",
    "SpiritRules": "2ae0bd3351e2b090921c00fdf0740c4e6beabebab7c15e46af63daa34fa4882d",
    "SpiritHover400s7": "0f49ad01c94e50ddda46bb65e2d507eb0a0c31c4d8c8babae597b4f167e4ddf7",
}


def _string(reg, value):
    return f"    const-string {reg}, {json.dumps(value)}\n"


def _label(reg, old, new):
    return _string(reg, old), "    # v399s28\n" + _string(reg, new)


# This exact key feeds the terrain tooltip and map editors. Other MovementPoints
# keys are aliases for political power and must keep their existing meanings.
KEY = _string("v0", "MovementPoints")
NOTICE = "\n组织度须高于20%，每省基础消耗4点"
CHANGES = {
    "LanguageManager": [(KEY, _string("v0", "MovementCostModifier") + """
    invoke-virtual {v0, p1}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v0
    if-eqz v0, :v399s28_political
""" + _string("v0", "行军组织度消耗") + """    return-object v0

    :v399s28_political
""" + KEY)],
    "LandMarch": [
        _label("v11", " 师可调动", " 师可调动" + NOTICE),
        _label("v9", " 师", " 师可调动" + NOTICE),
        _label("v0", "无法调动 · 无可用路线或师团暂不可行军", "无法调动，请检查路线和师团状态。组织度须高于20%"),
    ],
    "DivisionUi$Panel": [_label("v4", "按实际行程消耗军需", "行军耗军需和组织度")],
    "PoliticalPower": [_label("v0", "（移动与招募师团不消耗 PP）", "（行军和招募不耗 PP，行军耗组织度）")],
    "SpiritRules": [_label("v5", "移动", "政治点")],
    "SpiritHover400s7": [_label("v1", "移动", "政治点")],
}


def _edit(name, source, reverse):
    for old, new in CHANGES[name]:
        if reverse:
            old, new = new, old
        if source.count(old) != 1:
            raise ValueError(f"Unexpected label in {name}")
        source = source.replace(old, new)
    return source


def restore(name, source):
    text, newline = _normalize(source)
    base = _edit(name, text, True)
    if sha256(base.encode()).hexdigest() != TARGETS[name]:
        raise ValueError(f"Unexpected movement UI baseline in {name}")
    return base.replace("\n", newline)


def patch_all(smali):
    pending = {}
    for name, digest in TARGETS.items():
        path = smali / PKG / (name + ".smali")
        text, newline = _normalize(path.read_bytes().decode())
        if sha256(text.encode()).hexdigest() != digest:
            restore(name, text)
            continue
        result = _edit(name, text, False)
        if restore(name, result) != text:
            raise ValueError(f"Non-reversible label patch in {name}")
        pending[path] = result.replace("\n", newline).encode()
    if pending and len(pending) != len(TARGETS):
        raise ValueError("Partial movement label installation")
    for path, data in pending.items():
        path.write_bytes(data)
