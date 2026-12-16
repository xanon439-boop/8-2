"""Install AI regrouping hooks against the exact s26 battle and order paths."""
from hashlib import sha256
from pathlib import Path

PKG = "age/of/civilizations2/jakowski/lukasz"
P = "L" + PKG + "/"
HOOK = "OffensiveGuard399s27"
TARGETS = {
    "DivisionCombat": "47a5573793e79667b53fc0a338f0ebfb190e575b713cc876f7d03cabdff08778",
    "DivisionModel": "cc66e26678b11991b272951d9f0304eb824685233486e81418b095615a1fb5fa",
    "DivisionRuntime": "50c5164e46972a394d9235e62dedd9adeb34a73e706499939a2f1d3445098a01",
    "TurnRecovery": "41a2834042f69ad2d40c466a114206df40180edfec6a03d29f9bec5c1d5c6600",
}
LIST = "Ljava/util/List;"
STATE = P + "DivisionModel$State;"
RESOURCES = P + "DivisionModel$Resources;"
GUARD = f"({STATE}{LIST}II{RESOURCES})V"
RESOLVE = ("DivisionCombat", "turnlogBody_resolve", f"({LIST}I)V")
ORDER = ("DivisionModel", "order", f"({STATE}Ljava/util/Collection;I{RESOURCES}){P}DivisionModel$Order;")
RESET = ("DivisionRuntime", "resetSession", "()V")
RECOVERY = ("TurnRecovery", "turnlogBody_resolveAnimated", f"({LIST}I)V")
CALLS = {
    RESOLVE: {(HOOK, "repulsed", f"({LIST})V"): 1},
    ORDER: {(HOOK, "guard", GUARD): 1},
    RESET: {(HOOK, "reset", "()V"): 1},
    RECOVERY: {(HOOK, "commit", "()V"): 1, (HOOK, "discard", "()V"): 2},
}

H = f"{P}{HOOK};->"
ARGS = "{p0, p1, v2, p2, p3}"
EDITS = {
    # v28 indicates defenders. This fallthrough is reached only if no order
    # was held for another turn. v4 is the same attack result passed to report.
    # v10 is the attacker list used by Daily398t.attackHistory below.
    RESOLVE: (
        (f"""    invoke-static {{v6}}, {P}Rules397k;->ongoing({LIST})Z

    move-result v6

    if-nez v6, :cond_99b
""", f"""
    if-nez v4, :s27_result
    invoke-static {{v10}}, {H}repulsed({LIST})V
    :s27_result
"""),
    ),
    ORDER: (
        (f"    invoke-static {ARGS}, {P}ArmyStock399s20;->guard{GUARD}\n",
         f"    invoke-static {ARGS}, {H}guard{GUARD}\n"),
    ),
    RESET: (
        (f"    invoke-static {{}}, {P}Ai318;->resetSession()V\n",
         f"    invoke-static {{}}, {H}reset()V\n"),
    ),
    # Every resolved attack is committed once or discarded on error before
    # checkpoint restoration. Leave move-exception first in each handler.
    RECOVERY: (
        (f"""    invoke-virtual {{v4}}, {P}CombatCheckpoint;->finishStats()V
    :try_end_67
    .catch Ljava/lang/RuntimeException; {{:try_start_52 .. :try_end_67}} :catch_6d
    .catchall {{:try_start_52 .. :try_end_67}} :catchall_6a
""", f"\n    invoke-static {{}}, {H}commit()V\n"),
        ("    :catchall_6a\n    move-exception p0\n", f"    invoke-static {{}}, {H}discard()V\n"),
        ("    :catch_6d\n    move-exception v6\n", f"    invoke-static {{}}, {H}discard()V\n"),
    ),
}


def _transform(name, source, reverse):
    if name not in TARGETS:
        raise ValueError(f"Unknown AI class {name}")
    for (owner, method, proto), edits in EDITS.items():
        if name != owner:
            continue
        header = f" {method}{proto}\n"
        if source.count(header) != 1:
            raise ValueError(f"Missing or ambiguous AI method {name}.{method}")
        head, _, rest = source.partition(header)
        body, end, tail = rest.partition(".end method")
        for anchor, block in edits:
            old, new = anchor, anchor + block
            if reverse:
                old, new = new, old
            if body.count(old) != 1:
                raise ValueError(f"Missing or ambiguous AI anchor in {name}.{method}")
            body = body.replace(old, new)
        source = head + header + body + end + tail
    return source


def _normalize(raw):
    source = raw.replace("\r\n", "\n")
    newline = "\r\n" if "\r\n" in raw else "\n"
    if "\r" in source or source.replace("\n", newline) != raw:
        raise ValueError("Inconsistent AI smali line endings")
    return source, newline


def restore(name: str, source: str) -> str:
    source, newline = _normalize(source)
    original = _transform(name, source, True)
    if sha256(original.encode()).hexdigest() != TARGETS[name]:
        raise ValueError(f"Unexpected s26 AI baseline in {name}")
    return original.replace("\n", newline)


def patch_all(smali: Path) -> None:
    root = smali / PKG if (smali / PKG).is_dir() else smali
    staged = {}
    for name, expected in TARGETS.items():
        path = root / (name + ".smali")
        source, newline = _normalize(path.read_bytes().decode("utf-8"))
        if sha256(source.encode()).hexdigest() != expected:
            restore(name, source)
            continue
        updated = _transform(name, source, False)
        restore(name, updated)
        staged[path] = updated.replace("\n", newline).encode("utf-8")
    if staged and len(staged) != len(TARGETS):
        raise ValueError("Partial AI installation")
    for path, data in staged.items():
        path.write_bytes(data)
