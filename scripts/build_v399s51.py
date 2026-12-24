#!/usr/bin/env python3
"""v399s51: shorten RTS waits, preserve turn controls and gate legacy HUD elements."""
from pathlib import Path
import re
from tempfile import TemporaryDirectory

import build_v399s50 as old
from build_v399s50 import ENGINE, P, PKG, method_patch, predicate, prev, sources

version = "v399s51"
BATCH = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"
HOSTS = ("RTS", "Game_Action", "Menu_InGame") + tuple(
    "Menu_InGame$" + str(i) for i in (2, 3, 5, 6, 9, 10, 14, 15, 16)
)


def ensure(body, before, after, marker):
    if marker not in body:
        if body.count(before) != 1:
            raise ValueError(marker)
        body = body.replace(before, after)
    if body.count(after) != 1 or body.count(marker) != after.count(marker):
        raise ValueError(marker)
    return body


def patch_delays(body):
    for label, field, values in (
        ("3e", "MOVEUNITS", (1, 1750, 1250, 1000, 1000, 750, 500)),
        ("50", "REPORT", (1, 2250, 2000, 1750, 1650, 1500, 500)),
        ("62", "LOADAI", (1, 750, 500, 1, 1, 1, 1)),
    ):
        binding = (f"    fill-array-data v1, :array_{label}\n\n"
                   f"    sput-object v1, {P}RTS;->TIME_REQUIRED_TO_ACTION_{field}:[I")
        if body.count(binding) != 1 or body.count(f":array_{label}") != 2:
            raise ValueError(field)
        header = f"    :array_{label}\n    .array-data 4\n"
        before = header + "".join(f"        {v:#x}\n" for v in values) + "    .end array-data"
        after = header + "        0x1\n" * 7 + "    .end array-data"
        body = ensure(body, before, after, after)
    return body


def patch_turn(body):
    if not body.startswith("    .registers 4\n"):
        raise ValueError("nextTurn registers")
    block = (f"    sget-object v0, {P}CFG;->gameAction:{P}Game_Action;\n\n"
             f"    invoke-virtual {{v0}}, {P}Game_Action;->hideAllViews()V")
    begin = f"    invoke-static {{}}, {ENGINE}->beginTurnHideGuard()V"
    end = f"    invoke-static {{}}, {ENGINE}->endTurnHideGuard()V"
    # Cleanup stays outside the protected range. The handler never rejoins.
    guarded = (f"{begin}\n    :hide_start51\n{block}\n    :hide_end51\n"
               "    .catchall {:hide_start51 .. :hide_end51} :hide_error51\n"
               f"{end}\n    goto :hide_done51\n\n"
               f"    :hide_error51\n    move-exception v0\n{end}\n    throw v0\n\n"
               "    :hide_done51")
    body = ensure(body, block, guarded, begin)
    if body.count(end) != 2 or body.count(block) != 1:
        raise ValueError("turn hide cleanup")
    return body


def patch_province(body):
    manager = f"    sget-object v0, {P}CFG;->menuManager:{P}MenuManager;"
    call = f"    invoke-virtual {{v0, v1}}, {P}MenuManager;->setVisible_InGame_"
    prefix = (f"    .registers 3\n\n{manager}\n\n    const/4 v1, 0x0\n\n"
              f"{call}ActionInfo(Z)V\n\n")
    block = f"{manager}\n\n{call}ProvinceAction(Z)V"
    keep = predicate("keepProvinceActionVisible")
    guarded = (f"{keep}\n    move-result v0\n    if-nez v0, :keep_pa51\n\n"
               f"{block}\n\n    :keep_pa51")
    # v1 remains zero and the next sget overwrites v0 on both paths.
    resume = f"\n\n{manager}\n"
    return ensure(body, prefix + block + resume, prefix + guarded + resume, keep)


def guard_entry(text, signature, params, visible=False):
    def insert(body):
        registers, sep, rest = body.partition("\n")
        match = re.fullmatch(r"    \.registers (\d+)", registers)
        if not match or int(match[1]) <= params:
            raise ValueError(signature)
        label = ":visible_legacy51" if visible else ":draw_legacy51"
        stop = "    const/4 v0, 0x0\n    return v0" if visible else "    return-void"
        hide = predicate("hideLegacyTurnClock")
        guard = (f"{hide}\n    move-result v0\n    if-eqz v0, {label}\n"
                 f"{stop}\n\n    {label}\n")
        if hide not in rest and label not in rest:
            rest = guard + rest
        if not rest.startswith(guard) or rest.count(hide) != 1 or rest.count(label) != 2:
            raise ValueError(signature)
        return registers + sep + rest

    return method_patch(text, signature, insert)


def patch_visibility(text, index):
    signature = "protected getVisible()Z"
    if not re.search(r"^\.method .* getVisible\(\)Z$", text, re.M):
        parent, = re.findall(r"^\.super (\S+)$", text, re.M)
        expected = "Button_Rank" if index == 3 else "Text"
        if index == 16 or parent != f"{P}{expected};":
            raise ValueError(f"Unexpected visibility or superclass for control {index}")
        text = (text.rstrip() + f"\n\n.method {signature}\n    .registers 2\n\n"
                f"    invoke-super {{p0}}, {parent}->getVisible()Z\n"
                "    move-result v0\n    return v0\n.end method\n")
    return guard_entry(text, signature, 1, visible=True)


def patch(host, text):
    if host == "RTS":
        return method_patch(text, "static constructor <clinit>()V", patch_delays)
    if host == "Game_Action":
        text = method_patch(text, "public nextTurn()V", patch_turn)
        return method_patch(text, "public hideAllProvinceActionViews()V", patch_province)
    if host == "Menu_InGame":
        for name in ("draw_Speed", "draw_Time"):
            text = guard_entry(text, f"protected static final {name}({BATCH}IIII)V", 5)
        return text
    if host not in HOSTS:
        raise ValueError(host)
    index = int(host.split("$")[1])
    if index in (14, 15):
        text = guard_entry(text, f"protected draw({BATCH}IIZZ)V", 6)
    return patch_visibility(text, index)


def overlay(smali):
    old.overlay(smali)
    for host in HOSTS:
        path = smali / PKG / (host + ".smali")
        after = patch(host, path.read_text(encoding="utf-8"))
        if patch(host, after) != after:
            raise ValueError(host)
        path.write_text(after, encoding="utf-8")


if __name__ == "__main__":
    with TemporaryDirectory(prefix=version + "-") as d:
        prev.old.prev.prev.old.s34.build(
            version, list(sources(Path(d))), overlay, __doc__, prev.old.prev.api,
        )
