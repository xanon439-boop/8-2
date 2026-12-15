"""Reconnect the existing map editor to the visible army desk, after v399s19_orders."""
import hashlib
import json
from pathlib import Path
import re

PKG = "age/of/civilizations2/jakowski/lukasz"
P = "L" + PKG + "/"
INPUT = P + "LineInput399s19;->"
DESK = P + "ArmyDesk;->"
BAR = P + "Army378;->"
TOUCH = P + "Army378Input;->"
PLAN = P + "BattlePlans$Plan;"
STRING = "Ljava/lang/String;"
BOTTOM = BAR + "strokeBottom399s19()I"


def _one(text, before, after):
    if text.count(before) != 1:
        raise ValueError(f"Expected a single {before!r}")
    return text.replace(before, after)


def _method(text, name):
    found = list(re.finditer(r"(?ms)^\.method [^\n]* " + re.escape(name) + r"\(.*?^\.end method$", text))
    if len(found) != 1:
        raise ValueError(f"Expected a single {name} method")
    return found[0].group()


def _strip(source):
    # The desk's slotcount, slotlabel and slottap keep the same insertion
    # point for disband. The floating bar still swaps it for Details.
    for name, proto, args, ret in (
        ("count", "()I", "", "move-result v0\n    return v0"),
        ("label", "(I)" + STRING, "p0", "move-result-object p0\n    return-object p0"),
        ("tap", "(I)V", "p0", "return-void"),
    ):
        method = _method(source, name)
        new = f""".method static {name}{proto}
    .registers 1
    invoke-static {{{args}}}, {INPUT}{name}{proto}
    {ret}
.end method"""
        source = _one(source, method, new)
    finish = _method(source, "finishStroke")
    return _one(source, finish, _one(finish, DESK + "commit()V", INPUT + "commitStroke()V"))


def _bar(source):
    # toolY is deliberately negative while the legacy toolbar is hidden.
    # Use the top of the actual occupied area for map gestures only.
    source += f"""
.method static strokeBottom399s19()I
    .registers 1
    invoke-static {{}}, {DESK}toolY()I
    move-result v0
    if-gez v0, :done
    sget v0, {BAR}detailBottom:I
    :done
    return v0
.end method
"""
    prepare = _method(source, "prepareDesk")
    # Keep v3 (bottom) alive for one extra wrapping attempt. layout() uses
    # the same arrays for rendering, input and the obstacle lists.
    old = f"""    invoke-static {{v3, v1, v4}}, {BAR}layout(III)Z

    move-result v3"""
    new = f"""    invoke-static {{v3, v1, v4}}, {BAR}layout(III)Z

    move-result v4
    if-nez v4, :cond_df

    const/4 v4, 0x3
{old}"""
    updated = _one(prepare, old, new)
    # Insufficient space for a caption must not discard a viable toolbar.
    start = updated.index("    .line 173\n")
    updated = updated[:start] + updated[updated.index("    :cond_11a\n", start):]
    source = _one(source, prepare, updated)

    lit = _method(source, "lit")
    source = _one(source, lit, _one(lit, "    :cond_13\n", f"""    :cond_13
    sget v2, {BAR}extra:I
    if-eqz v2, :normal_lit_399s19
    invoke-static {{p0}}, {INPUT}primary(I)Z
    move-result v0
    return v0

    :normal_lit_399s19
"""))
    tip = _method(source, "tip")
    return _one(source, tip, _one(tip, "    .registers 1\n", f"""    .registers 1
    invoke-static {{}}, {INPUT}hint(){STRING}
    move-result-object v0
    if-eqz v0, :normal_tip_399s19
    return-object v0
    :normal_tip_399s19
"""))


def _touch(source):
    # Same army and same caption can identify different lines. Mirror the
    # existing panel stamp and clear the reference in release() with v0 = null.
    field = ".field private static label:" + STRING
    source = _one(source, field, field + "\n\n.field private static line399s19:" + PLAN)
    save = f"    sput p0, {TOUCH}mode:I"
    source = _one(source, save, save + f"""
    sget-object p0, {DESK}line:{PLAN}
    sput-object p0, {TOUCH}line399s19:{PLAN}""")
    compare = f"    sget v0, {TOUCH}mode:I"
    source = _one(source, compare, f"""    sget-object v0, {TOUCH}line399s19:{PLAN}
    sget-object v1, {DESK}line:{PLAN}
    if-ne v0, v1, :cond_3e

{compare}""")
    clear = f"    sput-object v0, {TOUCH}game:Ljava/lang/Object;"
    return _one(source, clear, clear + f"\n    sput-object v0, {TOUCH}line399s19:{PLAN}")


def _boundary(source, name="handleDown"):
    method = _method(source, name)
    return _one(source, method, _one(method, DESK + "toolY()I", BOTTOM))


def _desk(source):
    source = _boundary(source, "move")
    action = _method(source, "action")
    source = _one(source, action, _one(action, "    const-string v2, " + json.dumps("取消"),
        f"    invoke-static {{}}, {INPUT}cancelLabel(){STRING}\n    move-result-object v2"))

    down = _method(source, "down")
    # For a draw, consume empty space between buttons in the occupied band.
    # -6 is inert in move/up, unlike -2 (draw) and -4 (pan).
    start = f"    sget-boolean p2, {DESK}pan:Z"
    new = _one(down, start, f"""    invoke-static {{}}, {BOTTOM}
    move-result p2
    if-lt p1, p2, :map_down_399s19
    const/4 p2, -0x6
    sput p2, {DESK}held:I
    goto/16 :goto_1a8

    :map_down_399s19
{start}""")
    for marker in (f"    sput v0, {DESK}held:I",
                   f"    const/4 p2, -0x2\n\n    sput p2, {DESK}held:I"):
        new = _one(new, marker, marker + f"\n    invoke-static {{p0}}, {INPUT}beginGesture(I)V")
    source = _one(source, down, new)

    move = _method(source, "move")
    sample = f"    invoke-static {{p0, p1}}, {P}SeaBattle;->stroke(II)V"
    source = _one(source, move, _one(move, sample, f"""    if-ltz p0, :cond_fb
    invoke-static {{}}, {DESK}w()I
    move-result p2
    if-ge p0, p2, :cond_fb
{sample}"""))

    up = _method(source, "up")
    # v0 = zero, v2 = true, v1 and v3 dead here. Validate before the final
    # sample. cancelTouch needs held == -2 to restore before and previousFoe.
    return _one(source, up, _one(up, "    :cond_3c\n", f"""    :cond_3c
    invoke-static {{}}, {INPUT}validGesture()Z
    move-result v1
    if-eqz v1, :cancel_399s19
    const/4 v1, -0x2
    if-ne p2, v1, :finish_399s19
    if-ltz p0, :cancel_399s19
    invoke-static {{}}, {DESK}w()I
    move-result v3
    if-ge p0, v3, :cancel_399s19
    invoke-static {{}}, {DESK}h()I
    move-result v3
    if-lt p1, v3, :cancel_399s19
    invoke-static {{}}, {BOTTOM}
    move-result v3
    if-lt p1, v3, :finish_399s19

    :cancel_399s19
    invoke-static {{}}, {DESK}cancelTouch()V
    return v2

    :finish_399s19
"""))


# Hash complete inputs after the order menu patch. This also guards the
# otherwise untouched action-key translation, commit order and undo branches.
TARGETS = {
    "SlotStrip": (_strip,
        "267ab704261651feeba68b6b94f1f223bc2d669f0610f52d39e989828fefb7c5",
        "210234ab2ff203a8914345eccc65310e21c13c9810fd8e21c215ce1b5b9a8ede"),
    "Army378": (_bar,
        "27c918f223fe30a0c38c586b860ccc987fd4e044580c1cd034465d72536ce0ba",
        "a024f3f9d078601f60229c41bf52879fd4cc1e8fa83ed367423dd8135a492fc7"),
    "Army378Input": (_touch,
        "9df9947de1966143f4fdc3e21a755247185c720112eb20dfbdd77401ce1d65db",
        "0c6be8de6b2132039682438142e6f5fff90e5d817ab05fa30fd60be89938abd3"),
    "ArmyDesk": (_desk,
        "f1e06d3dcae32d177a13f36d825833388b499600ccd09b6384ec386c8456d37e",
        "8d65e8724cfd02526a2b76c5d7ec480c97f2d81aa9a53b16ff75edbfe6cafd3b"),
    "LineDesk397u": (_boundary,
        "757e43430bdeccbd93f18581c5a6b15452842d1f9d8d562227f289bd194d15f7",
        "2075d083a4873dc8220d9227d9432bc127016e593b7f79b3ddace589c966b5ba"),
}


def _digest(text):
    return hashlib.sha256(text.encode("utf-8")).hexdigest()


def patch_all(smali: Path) -> None:
    root = smali / PKG
    if not root.is_dir():
        root = smali
    staged = {}
    for owner, (patch, before, after) in TARGETS.items():
        path = root / (owner + ".smali")
        raw = path.read_bytes().decode("utf-8")
        text = raw.replace("\r\n", "\n")
        checksum = _digest(text)
        if checksum == after:
            continue
        if checksum != before:
            raise ValueError(f"Unexpected {owner} layout before line input patch")
        updated = patch(text)
        if _digest(updated) != after:
            raise ValueError(f"{owner} line input patch mismatch")
        staged[path] = updated.replace("\n", "\r\n") if "\r\n" in raw else updated
    if staged and len(staged) != len(TARGETS):
        raise ValueError("Incomplete line input patch")
    for path, text in staged.items():
        path.write_bytes(text.encode("utf-8"))
