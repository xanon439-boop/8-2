"""Replace only the wartime assault preparation in BattlePlans.aiCore."""
from pathlib import Path
import re

PKG = "age/of/civilizations2/jakowski/lukasz"
P = "L" + PKG + "/"
ARGS = "(ILjava/util/List;)"
SET = "Ljava/util/Set;"
HOOK = P + "AiFront399s19;->"


def _call(method):
    return f"    invoke-static {{p0, v2}}, {P}{method}{ARGS}"


PREPARE = _call("Ai318;->prepare") + "V"
ATTACK = _call("AiLandEnhancer399s11;->attack") + "I"
ASSIGN = _call("AiGarrisons;->assign") + SET
OLD = "\n\n".join((PREPARE, ATTACK, ASSIGN))
NEW = _call("AiFront399s19;->prepareAttack") + SET
FILL = _call("AiLineCoverage290;->fill") + "Z"
BEFORE = "\n".join(("    :cond_44", _call("Army333;->turn") + "V", "", FILL))
AFTER = ("    move-result-object v3\n\n"
         f"    invoke-static {{p0, v2, v3}}, {P}FrontlineAi;->prepare(ILjava/util/List;{SET})V")


def patch(source: str) -> str:
    methods = list(re.finditer(r"(?ms)^\.method [^\n]* aiCore\(I\)V\n.*?^\.end method$", source))
    if len(methods) != 1:
        raise ValueError("Expected one BattlePlans.aiCore(I)V")
    match = methods[0]
    body = match.group()
    if not body.startswith(".method static aiCore(I)V\n    .registers 9\n"):
        raise ValueError("Unexpected BattlePlans.aiCore registers or modifiers")
    installed = HOOK in body
    block = NEW if installed else OLD
    context = "\n\n".join((BEFORE, block, AFTER))
    if (source.count(HOOK) != int(installed) or body.count(context) != 1
            or body.count("    if-eqz v3, :cond_44\n\n" + PREPARE) != 1
            or body.count("Army333;->turn(") != 1
            or body.count("FrontlineAi;->prepare(") != 1
            or body.count("AiLineCoverage290;->fill(") != 1
            or body.count("Ai318;->prepare(") != (1 if installed else 2)
            or body.count("AiLandEnhancer399s11;->attack(") != int(not installed)
            or body.count("AiGarrisons;->assign(") != int(not installed)):
        raise ValueError("Missing, partial or duplicate BattlePlans.aiCore wartime hook")
    if installed:
        return source
    return source[:match.start()] + body.replace(OLD, NEW) + source[match.end():]


def patch_all(smali: Path) -> None:
    root = smali / PKG
    path = (root if root.is_dir() else smali) / "BattlePlans.smali"
    raw = path.read_bytes().decode("utf-8")
    source = raw.replace("\r\n", "\n")
    updated = patch(source)
    if updated != source:
        newline = "\r\n" if "\r\n" in raw else "\n"
        path.write_bytes(updated.replace("\n", newline).encode("utf-8"))
