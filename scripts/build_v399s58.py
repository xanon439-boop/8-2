#!/usr/bin/env python3
"""v399s58: preserve midnight HUD controls and hide legacy map controls."""
import re
from pathlib import Path
from tempfile import TemporaryDirectory

import build_v399s51 as s51
import build_v399s57
from build_v399s55 import patch_ready
from build_v399s56 import BATCH, MENU, method_patch, patch_roster, require_hook
from build_v399s57 import P, PKG, prev, sources

version = "v399s58"
HOSTS = ("ArmyDesk", "Alert352", "Alert397x") + tuple(
    f"Menu_InGame${i}" for i in (5, 6, 7, 9, 10)
)
READY = s51.predicate("isHudDisplayReady")
MAP = f"invoke-static {{}}, {P}FormationDockUi;->mapAvailable()Z"


def patch_dock(body):
    # The s9 base delegates readiness to the method already patched by s55.
    if "->inputReady()Z" not in body and READY not in body:
        return require_hook(body, MAP)
    return patch_ready(body)


def patch_orders(body):
    target = f"    .registers 1\n{READY}\n    move-result v0\n    return v0"
    if body == target:
        return body
    if body.count("->getActiveTurnState()") != 1 or body.count("->INPUT_ORDERS:") != 1:
        raise ValueError("Unexpected Alert352.orders anchors")
    action = f"sget-object v1, {P}CFG;->gameAction:{P}Game_Action;"
    states = f"{P}Game_Action$TurnStates;"
    expected = [
        ".registers 3",
        "const/4 v0, 0x0",
        ":try_start_1",
        action,
        "if-eqz v1, :cond_10",
        action,
        f"invoke-virtual {{v1}}, {P}Game_Action;->getActiveTurnState(){states}",
        "move-result-object v1",
        f"sget-object v2, {states}->INPUT_ORDERS:{states}",
        ":try_end_d",
        ".catch Ljava/lang/RuntimeException; {:try_start_1 .. :try_end_d} :catch_10",
        "if-ne v1, v2, :cond_10",
        "const/4 v0, 0x1",
        ":catch_10",
        ":cond_10",
        "return v0",
    ]
    lines = (line.strip() for line in body.splitlines())
    actual = [line for line in lines if line and not re.fullmatch(r"\.line\s+[0-9]+", line)]
    if actual != expected:
        raise ValueError("Unexpected Alert352.orders body")
    return target


def restore_visible(body):
    header, sep, rest = body.partition("\n")
    guard = (s51.predicate("hideLegacyTurnClock") + "\n    move-result v0\n"
             "    if-eqz v0, :visible_legacy51\n    const/4 v0, 0x0\n"
             "    return v0\n\n    :visible_legacy51\n")
    if rest.startswith(guard):
        rest = rest[len(guard):]
    if ":visible_legacy51" in rest:
        raise ValueError("Incomplete s51 visibility guard")
    return header + sep + rest


def reserve_local(body):
    # Six parameter words including this. The cached wrappers use only p aliases.
    if body.startswith("    .registers 6\n"):
        if re.search(r"\bv\d+\b", body):
            raise ValueError("Unexpected draw parameter aliases")
        return body.replace(".registers 6", ".registers 7", 1)
    return body


def patch(host, text):
    if host == "ArmyDesk":
        return method_patch(text, "static dock()Z", patch_dock)
    if host == "Alert352":
        text = method_patch(text, "static orders()Z", patch_orders)
        return method_patch(text, f"static update({MENU})V", patch_roster)
    if host == "Alert397x":
        return method_patch(text, "static context(Ljava/lang/Object;I)Z", patch_roster)
    if host in ("Menu_InGame$9", "Menu_InGame$10"):
        text = method_patch(text, "protected getVisible()Z", restore_visible)
        if text.count("hideLegacyTurnClock") != 0:
            raise ValueError(host)
        return text
    if host == "Menu_InGame$7":
        return s51.patch_visibility(text, 7)
    if host in ("Menu_InGame$5", "Menu_InGame$6"):
        for access in ("protected", "public"):
            signature = f"{access} draw({BATCH}IIZZ)V"
            if f".method {signature}\n" in text:
                text = method_patch(text, signature, reserve_local)
                return s51.guard_entry(text, signature, 6)
        return text
    raise ValueError(host)


def overlay(smali):
    build_v399s57.overlay(smali)
    root = smali / PKG
    changes = {}
    for host in HOSTS:
        path = root / (host + ".smali")
        text = path.read_text(encoding="utf-8")
        after = patch(host, text)
        if host == "ArmyDesk" and MAP in after:
            dock = (root / "FormationDockUi.smali").read_text(encoding="utf-8")
            method_patch(dock, "static mapAvailable()Z",
                         lambda body: require_hook(body, READY.strip()))
        if patch(host, after) != after:
            raise ValueError("Non-idempotent s58 patch: " + host)
        if after != text:
            changes[path] = after
    for path, after in changes.items():
        path.write_text(after, encoding="utf-8")


if __name__ == "__main__":
    with TemporaryDirectory(prefix=version + "-") as d:
        prev.old.prev.prev.old.s34.build(
            version, list(sources(Path(d))), overlay, __doc__, prev.old.prev.api,
        )
