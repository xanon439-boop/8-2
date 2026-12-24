#!/usr/bin/env python3
"""v399s46: suppress legacy HUD controls and advance the calendar daily."""
import re
from pathlib import Path
from tempfile import TemporaryDirectory

import build_v399s45 as old
from build_v399s43 import BATCH, P, PKG, SRC, patch_host

version = "v399s46"
prev = old.prev
MENU = P + "SliderMenu;"
ELEMENT = P + "MenuElement;"
DRAW = f"protected draw({BATCH}IIZ)V"
HOSTS = ("EndTurn325", "Menu_InGame_ProvinceInfo", "ProvinceResources279",
         "ProvinceResources279$ResourceButton", "Menu_InGame", "Menu_InGame$8",
         "Outline340", "Game_Calendar")


def sources(tmp):
    yield from old.sources(tmp)
    for directory in sorted(SRC.glob(version + "-*")):
        yield from sorted(directory.rglob("*.java"))


def entry(text, method, count, code, extra=0):
    header = f".method {method}\n    .registers "
    original = header + f"{count}\n"
    patched = header + f"{count + extra}\n" + code
    if text.count(header) != 1:
        raise ValueError(f"Expected one method: {method}")
    if patched in text:
        return text
    if extra and original in text:
        # Expanding the frame shifts raw vN aliases of the five parameters.
        body = text.split(original, 1)[1].split(".end method", 1)[0]
        if re.search(r"\bv[0-4]\b", body):
            raise ValueError(f"Unsafe parameter alias in {method}")
    return old.replace_once(text, original, patched)


def guard(text, method, count, flag, extra=0, action=None):
    if action is None:
        action = ("    const/4 v0, 0x0\n    return v0\n"
                  if method.endswith(")Z") else "    return-void\n")
    return entry(text, method, count, old.check(flag, "v0")
                 + "    if-eqz v0, :hud46_native\n" + action
                 + "    :hud46_native\n", extra)


def visibility(index):
    return f"""    const/16 v1, {index:#x}
    invoke-virtual {{v0, v1}}, {MENU}->getMenuElement(I){ELEMENT}
    move-result-object v2
    invoke-virtual {{v2, v3}}, {ELEMENT}->setVisible(Z)V
"""


def daily(text):
    # 0x3 indexes the age in the date list. Override only the day count.
    for name in ("updateDateNextTurn", "forwardDays", "backwardsDays"):
        methods = list(re.finditer(r"(?ms)^\.method [^\n]* " + name +
                                   r"\(.*?^\.end method", text))
        if len(methods) != 1:
            raise ValueError(name)
        m = methods[0]
        body = m.group()
        getter = (f"{P}Tempo390;->backwardDays({P}Game_Ages;II)I"
                  if name == "backwardsDays" else f"{P}Game_Ages;->getAge_TurnDays(I)I")
        calls = list(re.finditer(re.escape(getter) + r"\s+move-result (v[0-7])\b", body))
        if len(calls) != 1:
            raise ValueError(f"Unexpected day count in {name}")
        call = calls[0]
        override = f"\n    const/4 {call[1]}, 0x1"
        if body.startswith(override + "\n", call.end()):
            continue
        body = body[:call.end()] + override + body[call.end():]
        text = text[:m.start()] + body + text[m.end():]
    return text


def patch(host, text):
    if host == "EndTurn325":
        # s43 already returns before :try_start_2. Validate its exact prologue.
        return patch_host(text, host)
    if host == "Menu_InGame_ProvinceInfo":
        hide = "    move-object/from16 v0, p0\n    const/4 v3, 0x0\n" + visibility(0)
        text = guard(text, DRAW, 23, "TurnButton", action=hide)
        return guard(text, "protected static final clickEndTurn()V", 2, "TurnButton")
    if host == "Menu_InGame$8":
        return guard(text, "protected getVisible()Z", 2, "TurnButton")
    if host == "Menu_InGame":
        # Leave 10/11 to s45's save-before-hide sync. Slot 12 reads RTS
        # directly, so never snapshot its suppressed getter or mutate its bit.
        speed_sync = (
            "    const/16 v2, 0xc\n"
            f"    invoke-virtual {{p0, v2}}, {MENU}->getMenuElement(I){ELEMENT}\n"
            "    move-result-object v3\n"
            f"    invoke-static {{v3, v2, v4}}, {P}HudRoot399s43;->syncLegacyDate({ELEMENT}IZ)V\n")
        text = old.replace_once(text, speed_sync, "    # hud46: slot 12 uses getVisible\n")
        code = (old.check("TurnButton", "v3") + "    xor-int/lit8 v3, v3, 0x1\n"
                + "    move-object/from16 v0, p0\n"
                + visibility(8))
        return entry(text, DRAW, 20, code)
    if host == "ProvinceResources279$ResourceButton":
        return guard(text, "protected getVisible()Z", 2, "ResourceBox")
    if host == "ProvinceResources279":
        # All five original draw registers are parameters.
        text = guard(text, f"static draw({MENU}{BATCH}III)V", 5, "ResourceBox", 1)
        text = guard(text, f"static click({MENU}I)Z", 8, "ResourceBox")
        code = old.check("ResourceBox", "v0") + f"""    invoke-virtual {{p0}}, {MENU}->getMenuElementsSize()I
    move-result v1
    :hud46_find
    add-int/lit8 v1, v1, -0x1
    if-ltz v1, :hud46_done
    invoke-virtual {{p0, v1}}, {MENU}->getMenuElement(I){ELEMENT}
    move-result-object v2
    instance-of v3, v2, {P}ProvinceResources279$ResourceButton;
    if-eqz v3, :hud46_find
    xor-int/lit8 v3, v0, 0x1
    invoke-virtual {{v2, v3}}, {ELEMENT}->setVisible(Z)V
    :hud46_done
    if-eqz v0, :hud46_native
    return-void
    :hud46_native
"""
        return entry(text, f"static layout({MENU})V", 9, code)
    if host == "Outline340":
        text = guard(text, f"static draw({BATCH})V", 10, "TurnButton")
        return guard(text, "static press(II)Z", 5, "TurnButton")
    if host == "Game_Calendar":
        return daily(text)
    raise ValueError(host)


def overlay(smali):
    old.overlay(smali)
    for host in HOSTS:
        path = smali / PKG / (host + ".smali")
        before = path.read_text(encoding="utf-8")
        after = patch(host, before)
        if patch(host, after) != after:
            raise ValueError(f"Non-idempotent patch: {host}")
        if before != after:
            path.write_text(after, encoding="utf-8")


if __name__ == "__main__":
    with TemporaryDirectory(prefix=version + "-") as d:
        prev.old.prev.prev.old.s34.build(
            version, list(sources(Path(d))), overlay, __doc__, prev.old.prev.api,
        )
