"""Replace the single city draw call, preserving the solar, rail and combat layers."""
from hashlib import sha256

from v399s28_org import P, PKG, _call, _normalize

TARGETS = {"Light397": "9bf97a6476b285ef9fb581cbfbbde35fde29631478e444064e7d2c6189b47fb4"}
HOOK, ATLAS = "UrbanGlow399s28", "UrbanAtlas399s28"
BATCH = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"
PROTO = f"({BATCH}Lcom/badlogic/gdx/graphics/Texture;FFFIF)V"
CITIES = ("Light397", "cities", "()V")
LIGHTS = ("Light397", "lights", f"({BATCH}FIFFFF)V")
PREPARE = (HOOK, "prepare", "([F[F[FI[D[D)V")
DRAW = (HOOK, "draw", PROTO)
ORIGINAL = ("CityLights399a", "draw", PROTO)
CALLS = {
    CITIES: {PREPARE: 1},
    LIGHTS: {DRAW: 1},
    PREPARE: {(ATLAS, "size", "(II)F"): 1},
    DRAW: {ORIGINAL: 1, ("MapStyle399s17", "cityDrawFade", "(FIF)F"): 1},
}
# v0, v1 and v2 carry the cache keys. v3..v8 are dead at the last join.
LIGHT = P + "Light397;->"
MARK = f"    :cond_1e4\n    sput-object v0, {LIGHT}citiesFor:Ljava/lang/Object;\n"
INSERT = (f"    sget-object v3, {LIGHT}cx:[F\n    sget-object v4, {LIGHT}cy:[F\n"
          f"    sget-object v5, {LIGHT}cSize:[F\n    sget v6, {LIGHT}cn:I\n"
          f"    sget-object v7, {LIGHT}latitudeFit:[D\n    sget-object v8, {LIGHT}EARTH_Y:[D\n"
          + _call(PREPARE, "v3 .. v8", True))
EDITS = [
    (MARK, MARK.replace("    sput-object", INSERT + "    sput-object")),
    (_call(ORIGINAL, "v18 .. v24", True), _call(DRAW, "v18 .. v24", True)),
]


def _change(source, reverse):
    for old, new in EDITS:
        if reverse:
            old, new = new, old
        if source.count(old) != 1:
            raise ValueError("Unrecognized city cache or light draw")
        source = source.replace(old, new)
    return source


def restore(name, source):
    text, newline = _normalize(source)
    old = _change(text, True)
    if sha256(old.encode()).hexdigest() != TARGETS[name]:
        raise ValueError("Unexpected city light baseline")
    return old.replace("\n", newline)


def patch_all(smali):
    path = smali / PKG / "Light397.smali"
    text, newline = _normalize(path.read_bytes().decode())
    if sha256(text.encode()).hexdigest() != TARGETS["Light397"]:
        restore("Light397", text)
        return
    new = _change(text, False)
    if restore("Light397", new) != text:
        raise ValueError("Non-reversible city light patch")
    path.write_bytes(new.replace("\n", newline).encode())
