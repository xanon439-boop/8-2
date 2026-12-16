"""Install vacancy allocation before the assault roster and scope its two native filters."""
from hashlib import sha256
from pathlib import Path

from v399s10_startup import P, PKG

TARGETS = {
    "AiFront399s19": "1c912a876dc95ffbd5ce011579c9a50c5a21006ce1b0e2ef54a1c7b87d4eb662",
    "CampaignOps": "e13970bc0f66ac740727c87b52d08900489d3fbb251b85e5fe8be3a10de31b92",
    "Pace399s20": "45cfa480cff724178bab22941b505b9d27142488a6cc4eaecd036f0acfb43777",
}
LIST, SET = "Ljava/util/List;", "Ljava/util/Set;"
COMMIT, VACANCY = "AiCommit399s28", "AiVacancy399s28"
ARGS = f"(III{LIST})"
AI = ("AiFront399s19", "prepareAttack", f"(I{LIST}){SET}")
ORDER = ("CampaignOps", "aiOrder", ARGS + LIST)
PACE = ("Pace399s20", "filter", ARGS + LIST)
CLAIM = (VACANCY, "claim", f"(I{LIST}{SET})V")
FILTER = (COMMIT, "filter", ARGS + LIST)
ALLOW = (COMMIT, "allow", ARGS + "Z")
CALLS = {AI: {CLAIM: 1}, ORDER: {FILTER: 1}, PACE: {ALLOW: 1}}
# p1 is still the army list here. v1 holds assigned IDs including the
# side guards, garrisons, relief, evacuation and all previously issued orders.
RELIEF = f"    invoke-static {{p0, p1, v1, v0}}, {P}AllyRelief399s19;->send(I{LIST}{SET}{LIST})V\n"
BEFORE = "    invoke-static {p0, p1, p2, p3}, " + P
EDITS = {
    AI: (RELIEF, RELIEF + f"\n    invoke-static {{p0, p1, v1}}, {P}{VACANCY};->claim(I{LIST}{SET})V\n"),
    ORDER: (BEFORE + f"AiAssault288;->filter{ARGS}{LIST}", BEFORE + f"{COMMIT};->filter{ARGS}{LIST}"),
    PACE: (BEFORE + f"Pace399s20;->allow{ARGS}Z", BEFORE + f"{COMMIT};->allow{ARGS}Z"),
}


def _change(name, source, reverse):
    for (owner, method, proto), (old, new) in EDITS.items():
        if owner != name:
            continue
        header = f" {method}{proto}\n"
        head, _, rest = source.partition(header)
        body, end, tail = rest.partition(".end method")
        if reverse:
            old, new = new, old
        if not end or source.count(header) != 1 or body.count(old) != 1:
            raise ValueError(f"Unexpected vacancy anchor in {name}.{method}")
        return head + header + body.replace(old, new) + end + tail
    raise ValueError(f"Unknown vacancy class {name}")


def _lines(raw):
    newline = "\r\n" if "\r\n" in raw else "\n"
    source = raw.replace("\r\n", "\n")
    if "\r" in source or source.replace("\n", newline) != raw:
        raise ValueError("Mixed line endings in vacancy overlay")
    return source, newline


def restore(name, source):
    source, newline = _lines(source)
    old = _change(name, source, True)
    if sha256(old.encode()).hexdigest() != TARGETS[name]:
        raise ValueError(f"Unexpected s27 vacancy baseline in {name}")
    return old.replace("\n", newline)


def patch_all(smali: Path):
    root = smali / PKG if (smali / PKG).is_dir() else smali
    staged = {}
    for name, digest in TARGETS.items():
        path = root / (name + ".smali")
        source, newline = _lines(path.read_bytes().decode("utf-8"))
        if sha256(source.encode()).hexdigest() != digest:
            restore(name, source)
            continue
        result = _change(name, source, False)
        if restore(name, result) != source:
            raise ValueError(f"Nonreversible patch in {name}")
        staged[path] = result.replace("\n", newline).encode()
    if staged and len(staged) != len(TARGETS):
        raise ValueError("Incomplete vacancy installation")
    for path, data in staged.items():
        path.write_bytes(data)
