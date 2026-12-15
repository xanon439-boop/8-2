"""Land counter and front colors for the v399s17 smali tree."""
import hashlib
import re
from pathlib import Path

PACKAGE = "age/of/civilizations2/jakowski/lukasz"
P = f"L{PACKAGE}/"
STYLE = P + "CounterStyle399s18;->"
BATCH = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"
COLOR = "Lcom/badlogic/gdx/graphics/Color;"
RECT = f"({BATCH}IIII{COLOR})V"
METER = f"({BATCH}IIIID{COLOR})V"


def _calls():
    # The original instructions use the same register range for all seven plates.
    # Only replace the two meter calls in draw. v6/v7 hold the original double.
    plate = "invoke-static/range {v1 .. v6}, "
    meter = "invoke-static/range {v1 .. v8}, "
    edge = "invoke-static {p0, v4, v5, v6, v7}, "
    rects = [(plate + P + "AdaptiveUi$Theme;->rect" + RECT, plate + STYLE + name + RECT)
             for name in ("shadow", "frame", "face", "divider", "rim", "rim", "stack")]
    meters = [(meter + P + "DivisionCounters;->drawMeter" + METER, meter + STYLE + name + METER)
              for name in ("organization", "equipment")]
    selection = (edge + P + f"FieldTouch;->edge({BATCH}IIII)V",
                 edge + STYLE + f"selection({BATCH}IIII)V")
    # SeaPlan has already returned for marine routes. Keep v4 a Color, v6 a boolean.
    front = ("move-object v4, v1",
             f"invoke-static {{v1, v6}}, {STYLE}front({COLOR}Z){COLOR}\n    move-result-object v4")
    return (
        ("DivisionCounters", "draw", "0bd981545a6bda5bcd31aa2fb0fdc1ea3d2e043677ed1558eedea55ca53503b8",
         rects + meters),
        ("UprightCounters", "drawSelection", "1b135491fa8682d73de3431f802152b4a0fd385f5474ab6b76eded6f8b2a6296",
         [selection]),
        ("BattlePlans", "drawPlan", "9c66c33beabd7fe7d54e6601298bae38b64a7c8dd076ed4eefc627b817abb6eb",
         [front]),
        # Guard the private PICKED/EDGE palette and the geometry mirrored by selection.
        ("DivisionCounters", "<clinit>", "d129ac1737db2bba292a14ef1eae53e65d06b11e712659e500925bbb8cf2122d", []),
        ("FieldTouch", "edge", "f25381ae39461217332c5344c08c57f92b4eb9fecb1b0b4684b31dd8d2b4696a", []),
    )


def _patch(source, owner, name, digest, calls):
    matches = list(re.finditer(rf"(?ms)^\.method [^\n]* {name}\(.*?^\.end method", source))
    if len(matches) != 1:
        raise ValueError(f"{owner}.{name}: expected one method")
    match = matches[0]
    body = original = match.group()
    if calls and source.count(STYLE) != body.count(STYLE):
        raise ValueError(f"{owner}: unexpected counter hook outside {name}")
    for old, new in calls:
        original = original.replace(new, old)
    if hashlib.sha256(original.encode("utf-8")).hexdigest() != digest:
        raise ValueError(f"{owner}.{name}: unexpected v399s17 instructions")
    patched = original
    for old, new in calls:
        if old not in patched:
            raise ValueError(f"{owner}.{name}: missing {old}")
        patched = patched.replace(old, new, 1)
    if body != original and body != patched:
        raise ValueError(f"{owner}.{name}: partial or reordered hooks")
    return source[:match.start()] + patched + source[match.end():]


def patch_all(smali_dir: Path):
    package = smali_dir / PACKAGE
    pending = {}
    for owner, name, digest, calls in _calls():
        path = package / (owner + ".smali")
        source = path.read_text(encoding="utf-8")
        patched = _patch(source, owner, name, digest, calls)
        if _patch(patched, owner, name, digest, calls) != patched:
            raise ValueError(f"{owner}.{name}: non-idempotent patch")
        if source != patched:
            pending[path] = patched
    # Validate every target before writing any file.
    for path, patched in pending.items():
        path.write_text(patched, encoding="utf-8", newline="\n")
