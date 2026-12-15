"""Keep native menus and populate the empty decisions list in spectator mode."""
from hashlib import sha256
from pathlib import Path

import v399s20_spectator as previous

PKG, P, MODE = previous.PKG, previous.P, previous.MODE
HOOK = P + "Spectator399s21;->"
MESSAGES = "Menu_InGame_Messages"
ORIGINAL = {
    "MenuManager": previous.ORIGINAL["MenuManager"],
    "NoMoney291": "a1bae1d519944cccf19a418f8bbc0577df148df7a3cc3c412a6a7c7cdf839afa",
    "Panel307": "d38fa366929d0488ba3636210b60b77c31b85f48c1b026bc7b25724824d82bd5",
    "Decide358": "d4575f1ab099c6ab4e57b39106c5f3fdf3bdf6aba2c101d597925330dafe44d6",
    "Menu_InGame": previous.ORIGINAL["Menu_InGame"],
    MESSAGES: previous.ORIGINAL[MESSAGES],
}


def list_guard(menu, result):
    return (f"    sget-boolean {result}, {MODE}\n\n    if-eqz {result}, :s21_native\n\n"
            f"    invoke-static {{{menu}}}, {HOOK}isList({P}SliderMenu;)Z\n\n"
            f"    move-result {result}\n\n    if-eqz {result}, :s21_native\n\n"
            "    return-void\n\n    :s21_native\n")


def edits():
    # Only the read-only country rows bypass legacy relayout and extra cards.
    # sync copies p0 (v21) into v0 before PopExport320.maybe(). Keep that call.
    yield ("NoMoney291", f"static ui({P}SliderMenu;)V", 7,
           "    .line 32\n    :cond_3\n", list_guard("p0", "v0"))
    yield ("Panel307", f"static sync({P}SliderMenu;)V", 22,
           "    if-eqz v0, :cond_200\n\n", list_guard("v0", "v2"))

    # actionUp has already run native scroll handling. p0=v6, v0=false
    # on this path, so the player branch still passes false to captureResult.
    yield ("MenuManager", "protected final actionUp(II)Z", 9,
           "    :catch_4d6\n    :cond_4d6\n",
           f"    sget-boolean v0, {MODE}\n\n    if-eqz v0, :s21_capture\n\n"
           f"    invoke-static {{p0}}, {HOOK}ownsRelease({P}MenuManager;)Z\n\n"
           "    move-result v0\n\n    :s21_capture\n")

    # p0 aliases v20. v6 is overwritten on the original no-country path.
    yield ("Decide358", "private static build(I)Ljava/util/List;", 21,
           "    if-gtz v12, :cond_43\n\n",
           f"    sget-boolean v6, {MODE}\n\n    if-eqz v6, :s21_empty\n\n"
           f"    sget v6, {P}Decide358;->panelH:I\n\n"
           f"    invoke-static {{v2, v3, v11, v4, v6}}, {HOOK}fill(Ljava/util/List;IIII)Z\n\n"
           "    move-result v6\n\n    if-eqz v6, :s21_empty\n\n"
           "    return-object v2\n\n    :s21_empty\n")

    # v0 is dead on fallthrough. Both paths take the native RTS and menu logic.
    flag = "protected static final clickFlagAction()V"
    yield ("Menu_InGame", flag, 4, "    if-nez v0, :cond_56\n\n",
           f"    sget-boolean v0, {MODE}\n\n    if-nez v0, :s21_rts\n\n")
    yield ("Menu_InGame", flag, 4,
           f"    invoke-virtual {{v0, v1, v2, v3}}, {P}Game_NextTurnUpdate;->updateSpendingsOfCiv(IJ)V\n\n",
           "    :s21_rts\n")

    for owner, signature, registers, anchor, code in previous.edits():
        if owner == MESSAGES:
            yield owner, signature, registers, anchor, code.replace(previous.HOOK, HOOK)


def transform(sources):
    result = dict(sources)
    applied = set()
    for owner, signature, registers, anchor, code in edits():
        text = result[owner]
        head = f".method {signature}\n    .registers {registers}\n\n"
        if text.count(head) != 1:
            raise ValueError(f"Spectator method drift: {owner}.{signature}")
        start = text.index(head) + len(head)
        end = text.index(".end method", start)
        if anchor:
            if text.count(anchor, start, end) != 1:
                raise ValueError(f"Spectator anchor drift: {owner}.{signature}")
            start = text.index(anchor, start, end) + len(anchor)
        patched = text.startswith(code, start)
        applied.add(patched)
        if patched:
            result[owner] = text[:start] + text[start + len(code):]
        else:
            result[owner] = text[:start] + code + text[start:]
    if len(applied) != 1:
        raise ValueError("Partial spectator patch")
    original = result if True in applied else sources
    for owner, digest in ORIGINAL.items():
        if sha256(original[owner].encode("utf-8")).hexdigest() != digest:
            raise ValueError("Unexpected spectator input: " + owner)
    return sources if True in applied else result


def patch_all(smali: Path) -> None:
    root = smali / PKG if (smali / PKG).is_dir() else smali
    paths = {name: root / (name + ".smali") for name in ORIGINAL}
    raw = {name: path.read_bytes().decode("utf-8") for name, path in paths.items()}
    sources = {name: text.replace("\r\n", "\n") for name, text in raw.items()}
    updated = transform(sources)
    for name, text in updated.items():
        if text != sources[name]:
            newline = "\r\n" if "\r\n" in raw[name] else "\n"
            paths[name].write_bytes(text.replace("\n", newline).encode("utf-8"))
