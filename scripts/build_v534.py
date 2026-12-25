#!/usr/bin/env python3
"""v534: prune dead midnight AoC2 loops, AI ideology/colonize/tribal remnants, and hot-path logcat flushes."""
import argparse
import hashlib
import re
from pathlib import Path
from tempfile import TemporaryDirectory

import build_v533 as prev

version = "v534"
P = prev.P
base = prev.base
method = prev.method
unique = prev.unique
edit = prev.edit

LOG_DESC = "Lcom/badlogic/gdx/Application;->log(Ljava/lang/String;Ljava/lang/String;)V"
LOG_RE = re.compile(
    r"^    invoke-interface(?:/range)? \{[^}\n]+\}, " + re.escape(LOG_DESC) + r"$",
    re.M,
)


def sources(root):
    return prev.sources(root)


def strip_logs(text, tag, min_expected):
    marker = "    nop  # v534 log"
    if marker in text:
        if LOG_DESC in text:
            raise ValueError(f"{tag}: residual Application->log after v534 strip")
        return text
    patched, count = LOG_RE.subn(marker, text)
    if count < min_expected:
        raise ValueError(f"{tag}: expected >= {min_expected} Application->log calls, found {count}")
    if LOG_DESC in patched:
        raise ValueError(f"{tag}: unhandled Application->log variant remained")
    return patched


def short_circuit_void(text, sig):
    body = method(text, sig)
    head = unique(r"^\.method " + re.escape(sig) + r"\n    \.registers (\d+)$", body, sig)
    marker = f"    return-void  # v534 retired {sig}"
    if marker in body:
        return text
    return edit(text, sig, head[0], head[0] + "\n" + marker)


def patch_turn_new_turn(text):
    sig = "protected static doAction()V"
    retire = (
        ("runFestivals", rf"    invoke-virtual \{{v\d+\}}, {re.escape(P)}Civilization;->runFestivals\(\)V"),
        ("runInvests_Development", rf"    invoke-virtual \{{v\d+\}}, {re.escape(P)}Civilization;->runInvests_Development\(\)V"),
        ("runInvests", rf"    invoke-virtual \{{v\d+\}}, {re.escape(P)}Civilization;->runInvests\(\)V"),
        ("runAssimilates", rf"    invoke-virtual \{{v\d+\}}, {re.escape(P)}Civilization;->runAssimilates\(\)V"),
        ("updateInflationPeakValue", rf"    invoke-virtual \{{v\d+\}}, {re.escape(P)}Game_NextTurnUpdate;->updateInflationPeakValue\(\)V"),
        ("updateGoldenAge", rf"    invoke-static \{{\}}, {re.escape(P)}DiplomacyManager;->updateGoldenAge\(\)V"),
        ("sendUncivilizedMessages", rf"    invoke-static \{{\}}, {re.escape(P)}DiplomacyManager;->sendUncivilizedMessages\(\)V"),
        ("sendLowHappiness", rf"    invoke-static \{{\}}, {re.escape(P)}DiplomacyManager;->sendLowHappiness\(\)V"),
        ("updateHRE_Elections", rf"    invoke-virtual \{{v\d+\}}, {re.escape(P)}Game_Action;->updateHRE_Elections\(\)V"),
    )
    for label, pattern in retire:
        marker = f"    nop  # v534 retired {label}"
        body = method(text, sig)
        if re.search(r"^" + re.escape(marker) + r"$", body, re.M):
            continue
        match = unique("^" + pattern + "$", body, f"Turn_NewTurn.{label}")
        text = edit(text, sig, match[0], marker)

    body = method(text, sig)
    for required in (
        f"{P}PBBridge;->onTurn()V",
        f"{P}PartyElections;->advance()V",
        f"{P}Game_Calendar;->updateDateNextTurn()V",
        f"{P}EventsManager;->checkEvents()V",
        f"{P}Game_Action;->updateIsSupplied()V",
        f"{P}SaveManager;->trySaveGame()V",
        f"{P}Game_Action;->checkGameEnd()V",
    ):
        if required not in body:
            raise ValueError(f"Turn_NewTurn.doAction missing required call {required}")
    return strip_logs(text, "Turn_NewTurn", 25)


def patch_ai_style(text):
    text = short_circuit_void(text, "protected final changeTypeOfIdeology(I)V")
    text = short_circuit_void(text, "protected final colonizeProvinces(I)V")
    return text


def patch_ai_tribal(text):
    sig = "protected turnOrders(I)V"
    body = method(text, sig)
    head = unique(r"^\.method " + re.escape(sig) + r"\n    \.registers (\d+)$", body, sig)
    registers = int(head[1])
    if not 2 <= registers <= 16:
        raise ValueError(f"AI_Style_Tribal.{sig}: expected 2..16 registers, got {registers}")
    replacement = (
        f"\n    invoke-super {{p0, p1}}, {P}AI_Style;->turnOrders(I)V  # v534 skip tribal migration"
        "\n    return-void"
    )
    if "# v534 skip tribal migration" in body:
        return text
    return edit(text, sig, head[0], head[0] + replacement)


def patch_ai_citystate(text):
    return short_circuit_void(text, "protected final shouldChangeTypeOfGoverment(I)V")


def overlay(work_dir):
    prev.overlay(work_dir)
    root = Path(work_dir) / base.PKG
    targets = (
        ("Turn_NewTurn", patch_turn_new_turn),
        ("AI_Style", patch_ai_style),
        ("AI_Style_Tribal", patch_ai_tribal),
        ("AI_Style_CityState", patch_ai_citystate),
        ("Game_Action", lambda t: strip_logs(t, "Game_Action", 200)),
        ("Game_Action_CR", lambda t: strip_logs(t, "Game_Action_CR", 100)),
        ("AI", lambda t: strip_logs(t, "AI", 15)),
        ("MessageBox_GameData", lambda t: strip_logs(t, "MessageBox_GameData", 3)),
    )
    changes = {}
    for name, patch in targets:
        path = root / (name + ".smali")
        raw = path.read_bytes().decode("utf-8")
        nl = "\r\n" if "\r\n" in raw else "\n"
        original = raw.replace(nl, "\n")
        patched = patch(original)
        if patch(patched) != patched:
            raise ValueError(f"{name}: non-idempotent v534 patch")
        if patched != original:
            changes[path] = patched.replace("\n", nl).encode("utf-8")
    for path, data in changes.items():
        path.write_bytes(data)


patch_smali_tree = overlay


def main():
    parser = argparse.ArgumentParser(add_help=False)
    parser.add_argument(
        "--output",
        type=Path,
        default=Path(__file__).resolve().parents[1] / "release" / version / "classes.dex",
    )
    args, _ = parser.parse_known_args()
    dex = args.output.resolve()
    sums = dex.with_name("SHA256SUMS.txt")
    if dex == sums:
        parser.error("DEX output conflicts with SHA256SUMS.txt")
    with TemporaryDirectory(prefix=version + "-") as d:
        base.prev.old.prev.prev.old.s34.build(
            version, list(sources(Path(d))), overlay, __doc__, base.prev.old.prev.api,
        )
    digest = hashlib.sha256(dex.read_bytes()).hexdigest()
    sums.write_bytes(f"{digest}  {dex.name}\n".encode("utf-8"))


if __name__ == "__main__":
    main()
