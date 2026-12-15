"""Add front-line menu entries without changing the order executor or touch hit tests."""
import hashlib
import json
import re
from pathlib import Path

PKG = "age/of/civilizations2/jakowski/lukasz"
P = "L" + PKG + "/"
PLAN = P + "BattlePlans$Plan;"
STATE = P + "DivisionModel$State;"
READOUT = P + "PlanReadout399s19;->"
CONTEXT = "LandPlanTouch273$Context"
CHOOSE = "LandPlanTouch273$ChooseFrontAction"
DESK = "LineDesk397u"


def _action(label, action):
    return f"""    const-string v2, {json.dumps(label)}

    const/4 v3, 0x{action}

    invoke-static {{p2, v1, v2, v3}}, {P}LandPlanTouch273;->access$1(Ljava/util/List;Ljava/util/List;Ljava/lang/String;I)V

"""


def _open(body):
    # v6 is free from the creation of the paired lists through the last add.
    roster = _action("分配部队与设置", 5)
    early = f"""    invoke-static {{p1}}, {READOUT}rosterFirst({PLAN})Z

    move-result v6

    if-eqz v6, :orders_normal_399s19

{roster}    :orders_normal_399s19
"""
    body = body.replace("    .line 384", early + "    .line 384")
    # Inside the existing non-marshal branch, immediately after action 4.
    late = f"""    invoke-static {{p1}}, {READOUT}canAppend({PLAN})Z

    move-result v2

    if-eqz v2, :orders_roster_399s19

{_action("追加进攻阶段", 6)}    :orders_roster_399s19
    if-nez v6, :cond_a7

{roster}"""
    body = body[:body.index("    .line 395")] + late + body[body.index("    .line 396"):]
    # Preserve the original choice of status in v2. Build the title only once.
    title = f"""    :goto_d7
    iget-object v3, p0, {P}{CONTEXT};->state:{STATE}

    invoke-static {{p1, v3, v2}}, {READOUT}title({PLAN}{STATE}Ljava/lang/String;)Ljava/lang/String;

    move-result-object v2

"""
    return body[:body.index("    :goto_d7")] + title + body[body.index("    .line 404"):]


def _choose(body):
    # Recheck after valid/bind, then reuse select + start + redraw. Other actions
    # keep v0 = 2, including the original edit-goals branch.
    switch = "    packed-switch p1, :pswitch_data_bc"
    return body.replace(switch, f"""    const/4 v2, 0x6

    if-ne p1, v2, :orders_switch_399s19

    iget-object v2, p0, {P}{CHOOSE};->plan:{PLAN}

    invoke-static {{v2}}, {READOUT}canAppend({PLAN})Z

    move-result v2

    if-eqz v2, :cond_ba

    const/4 v0, 0x4

    goto :pswitch_51

    :orders_switch_399s19
{switch}""")


def _toggle(body):
    # Keep the plan in v0 while the original goals check consumes p0.
    body = body.replace("    :cond_7\n", "    :cond_7\n    move-object v0, p0\n\n")
    return body.replace("    :cond_12\n", f"""    :cond_12
    iget-object v0, v0, {PLAN}->units:Ljava/util/List;

    invoke-interface {{v0}}, Ljava/util/List;->isEmpty()Z

    move-result v0

    if-eqz v0, :orders_start_399s19

    const-string p0, {json.dumps("分配部队")}

    return-object p0

    :orders_start_399s19
""")


def _up(body):
    # Use the same panel-aware roster as the main toolbar. Native up() checked v3.
    start = body.index("    const-string p0,", body.index("    :cond_ee"))
    return body[:start] + (
        f"    invoke-static {{v3}}, {P}LineInput399s19;->roster({PLAN})V\n\n"
    ) + body[body.index("    return v4", start):]


# Lock branch labels, register layouts and call sites on both installation and replay.
TARGETS = (
    (CONTEXT, "open", _open,
     "952a6aa9f3e85ccda4af6a553c0bb89f5645d6465be22f6b693b89b13da87beb",
     "41d28017f91ac40d44c4fb0b9e2b19c2e1473dc08e3b8bbdf20b9a03d3827388"),
    (CHOOSE, "choose", _choose,
     "78c5d36e0198af3e0123e7e70581c0161cd9072c11ce937392408175db9bb180",
     "c545618e33406e13fff4cd877e9770933a8365401afc2f1aef25e5031ec37a14"),
    (DESK, "toggle", _toggle,
     "a61b782567e041583f4683d76ed6fdf39d1cea3e6a3e81bb9d433982919eb418",
     "fd35bd231d996bfc95d80bcba4e74d50ce416f7d396c57e2099949def5ad997a"),
    (DESK, "up", _up,
     "0313f7484cf8903c70d7da2f7a7d7113bb1cf21d51aee6ae7c3ec2e52141a8d0",
     "ca7ee0449d145652b5ebcf00404ab76ce30f8a34d4cac7453c9fcd79f9eff5b2"),
)


def _digest(body):
    return hashlib.sha256(body.encode("utf-8")).hexdigest()


def _method(source, name):
    matches = list(re.finditer(r"(?ms)^\.method [^\n]*\b" + name + r"\(.*?^\.end method$", source))
    if len(matches) != 1:
        raise ValueError(f"Expected one {name} method")
    return matches[0]


def patch_all(smali: Path) -> None:
    root = smali / PKG
    if not root.is_dir():
        root = smali
    staged = {}
    count = 0
    for owner, name, transform, before, after in TARGETS:
        path = root / (owner + ".smali")
        raw = staged[path] if path in staged else path.read_bytes().decode("utf-8")
        source = raw.replace("\r\n", "\n")
        match = _method(source, name)
        if source.count(READOUT) != match.group().count(READOUT):
            raise ValueError(f"Unexpected readout outside {owner}.{name}")
        digest = _digest(match.group())
        if digest == after:
            continue
        if digest != before:
            raise ValueError(f"{owner}.{name} layout or hooks changed")
        body = transform(match.group())
        if _digest(body) != after:
            raise ValueError(f"{owner}.{name} patch mismatch")
        updated = source[:match.start()] + body + source[match.end():]
        staged[path] = updated.replace("\n", "\r\n") if "\r\n" in raw else updated
        count += 1
    if count and count != len(TARGETS):
        raise ValueError("Incomplete v399s19 order hooks")
    for path, raw in staged.items():
        path.write_bytes(raw.encode("utf-8"))
