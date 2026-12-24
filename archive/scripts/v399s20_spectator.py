"""Route spectator inspection to the read-only panel. Keep AI events and player actions intact."""
from hashlib import sha256
from pathlib import Path

PKG = "age/of/civilizations2/jakowski/lukasz"
P = "L" + PKG + "/"
HOOK = P + "Spectator399s20;->"
MODE = P + "CFG;->SPECTATOR_MODE:Z"
# Pinned post-overlay inputs. Check the whole set before writing any files.
ORIGINAL = {
    "MenuManager": "b57b6f6bd0710a5853b735c842b0d993f6e704417d7c96545f4c5e5b02419d79",
    "Menu_InGame": "22933789a18a5125e3ef5966b1e1c498a63e113ac4db700a1b8b4ac968a285e5",
    "Menu_InGame_ProvinceInfo": "a496257840dce9a989f821c137b13deb7671a73a204044ec1518c9bd05e89f7a",
    "IntelPanel399s9": "17233a68b61be4d30446e6ca2b457c10c40c6b543cc72ab18e7548e0e30293f2",
    "CountryPanelLive399s9": "2938dde71c2807054e27d4c7dd1922ed813a05f6073cd934906cae936c8f263b",
    "FocusTrees": "bc49b83fcddb4f91ff9290551b45ea2f366b802bfc444b789e9e8c9ee35b447c",
    "Menu_InGame_Messages": "1ffadeafb1a78b75832b4e2f577681a3ce6f2c17a89e28fae3801f71ccb00af8",
}


def guard(call="", reg="v0"):
    body = ""
    if call:
        args = "p0" if "(I)" in call else ""
        body = f"    invoke-static {{{args}}}, {HOOK}{call}\n\n"
    ret = "    move-result v0\n\n    return v0" if call.endswith(")Z") else "    return-void"
    return (f"    sget-boolean {reg}, {MODE}\n\n"
            f"    if-eqz {reg}, :s20_player\n\n{body}{ret}\n\n    :s20_player\n")


def edits():
    # v0 is dead at each prologue and at the province flag's switch target.
    # The intel source-visibility check leaves v0 live (MenuManager), v1 dead.
    yield "Menu_InGame", "protected static final clickFlagAction()V", 4, "", guard("openFlag()V")
    yield ("Menu_InGame_ProvinceInfo", "protected final actionElement(I)V", 9,
           "\n    :pswitch_3c4\n", guard("openProvince()V"))
    yield ("IntelPanel399s9", f"public static open({P}SliderMenu;)V", 6,
           "\n    :cond_10\n", guard("openIntel()V", "v1"))
    yield "IntelPanel399s9", "public static openForCiv(I)Z", 6, "", guard("openForCiv(I)Z")
    yield "CountryPanelLive399s9", "public static openFocusTree(I)V", 6, "", guard("openFocus(I)V")
    yield "FocusTrees", "static open()V", 3, "", guard("openCurrentFocus()V")

    # Only the hide-CivInfo path shared by both turn engines is exempted.
    # The two view-change calls to closeAll, outside taps and Back stay intact.
    yield ("MenuManager", "protected final setVisible_InGame_CivInfo(Z)V", 4,
           "    if-nez p1, :cond_5\n\n",
           f"    sget-boolean v0, {MODE}\n\n    if-eqz v0, :s20_close_all\n\n"
           f"    invoke-static {{p0}}, {HOOK}hasSnapshot({P}MenuManager;)Z\n\n"
           "    move-result v0\n\n    if-nez v0, :cond_5\n\n    :s20_close_all\n")
    yield ("MenuManager", "protected final draw(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;II)V", 10, "",
           f"    sget-boolean v0, {MODE}\n\n    if-eqz v0, :s20_draw\n\n"
           f"    invoke-static {{p0, p2}}, {HOOK}beforeDraw({P}MenuManager;I)V\n\n    :s20_draw\n")

    # Keep the original expired peace-demand cleanup for a valid player slot.
    # The common layout overwrites v0..v5 and initializes the empty list in v6.
    owner = "Menu_InGame_Messages"
    ctor = "protected constructor <init>()V"
    yield (owner, ctor, 15, "    invoke-direct {v6}, Ljava/util/ArrayList;-><init>()V\n\n",
           f"    sget-boolean v0, {MODE}\n\n    if-eqz v0, :s20_cleanup\n\n"
           f"    invoke-static {{}}, {HOOK}hasMessageBox()Z\n\n    move-result v0\n\n"
           "    if-eqz v0, :s20_layout\n\n    :s20_cleanup\n")
    yield (owner, ctor, 15, "\n    :cond_85\n",
           f"    sget-boolean v1, {MODE}\n\n    if-nez v1, :s20_layout\n\n")
    yield (owner, ctor, 15,
           "    invoke-virtual {v3}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;\n\n"
           "    move-result-object v1\n\n"
           "    invoke-interface {v0, v2, v1}, Lcom/badlogic/gdx/Application;->log(Ljava/lang/String;Ljava/lang/String;)V\n\n",
           "    :s20_layout\n")
    yield (owner, ctor, 15, f"    invoke-virtual {{p0}}, {P}{owner};->updateLanguage()V\n\n",
           f"    sget-boolean v0, {MODE}\n\n    if-eqz v0, :s20_done\n\n    const/4 v0, 0x0\n\n"
           f"    invoke-virtual {{p0, v0}}, {P}SliderMenu;->setVisible(Z)V\n\n    :s20_done\n")
    # Also protect stale menus if spectator mode changes before a rebuild.
    yield owner, "protected final actionElement(I)V", 10, "", guard()
    yield owner, "protected draw(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;IIZ)V", 14, "", guard()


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
