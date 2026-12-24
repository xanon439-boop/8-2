"""Project real smali methods into a small, executable JVM fixture."""

import re
import sys
from pathlib import Path

PKG = "age/of/civilizations2/jakowski/lukasz"
P = f"L{PKG}/"


def method(text, signature):
    match = re.search(r"^\.method [^\n]* " + re.escape(signature) + r"\n.*?^\.end method$",
                      text, re.M | re.S)
    if not match:
        raise ValueError(signature)
    return match[0]


def read(root, owner):
    return (root / PKG / f"{owner}.smali").read_text(encoding="utf-8")


def write(root, owner, contents):
    path = root / PKG / f"{owner}.smali"
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(f".class {P}{owner};\n.super Ljava/lang/Object;\n\n"
                    + "\n\n".join(contents) + "\n", encoding="utf-8")


def delegate(signature, registers, args, result):
    return f""".method static {signature}
    .registers {registers}
    invoke-static {{{args}}}, {P}WarState;->{signature}
{result}
.end method"""


def baseline_queue(source):
    block = method(source, "doAction()V")
    shape = f"    iget v2, v2, {P}CivPlans;->iWarPreparationsSize:I"
    start = block.rindex("    sget-object v2, ", 0, block.index(shape))
    ending = re.search(r"(?m)^    goto(?:/16)? :goto_[0-9a-f]+\n\n"
                       r"    (?P<done>:cond_[0-9a-f]+)\n    :try_start_[0-9a-f]+\n", block[start:])
    if not ending:
        raise ValueError("Missing original queue exit")
    instructions = block[start:start + ending.start("done") - 4]
    original_try = re.search(
        r"(?m)^    \.catch Ljava/lang/Exception; \{(?P<start>:try_start_[0-9a-f]+) "
        r"\.\. (?P<end>:try_end_[0-9a-f]+)\} (?P<handler>:catch_[0-9a-f]+)\n"
        r"    \.catchall \{(?P=start) \.\. (?P=end)\} (?P<handler_all>:catchall_[0-9a-f]+)$",
        instructions,
    )
    if not original_try or f"{P}Game;->declareWar(IIZ)V" not in instructions:
        raise ValueError("Missing original protected declaration")
    return f""".method static tick(I)V
    .registers 10

    move v1, p0

    {original_try['start']}
{instructions}
    {ending['done']}
    return-void

    {original_try['handler']}
    move-exception v0
    throw v0

    {original_try['handler_all']}
    move-exception v0
    throw v0
.end method"""


def patched_queue(source):
    signature = f"expirePlayerWarPreparations({P}Game;I)V"
    block = method(source, "doAction()V")
    assert block.count(f"invoke-static {{v2, v3}}, {P}Turn_NewTurn;->{signature}") == 1
    assert f"{P}Game;->declareWar(IIZ)V" not in block
    return [method(source, signature), f""".method static tick(I)V
    .registers 2
    sget-object v0, {P}CFG;->game:{P}Game;
    invoke-static {{v0, p0}}, {P}Turn_NewTurn;->{signature}
    return-void
.end method"""]


target, output = map(Path, sys.argv[1:3])
baseline = sys.argv[3] == "baseline"
source = read(target, "Turn_NewTurn")
write(output, "Turn_NewTurn", [baseline_queue(source)] if baseline else patched_queue(source))
write(output, "War313", [method(read(target, "War313"), "banned(II)Z")])
bool_result = "    move-result v0\n    return v0"
write(output, "WarDiplomacyRules", [
    method(read(target, "WarDiplomacyRules"), f"declareWithClaim({P}Game;IIZ)Z"),
    delegate("isWarBannedByYear()Z", 1, "", bool_result),
    delegate("isBypassingClaim()Z", 1, "", bool_result),
    delegate("hasValidClaim(II)Z", 3, "p0, p1", bool_result),
    delegate("consumeClaim(II)V", 2, "p0, p1", "    return-void"),
])
