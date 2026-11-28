"""Route the default Earth backdrop through the independent 6× map bundle."""
from pathlib import Path

from patch388 import P, cut, method, once

BG = P + "Map_BG;"
IMAGE = P + "Image;"
MAP = P + "Map393;->"
FILE = "Lcom/badlogic/gdx/files/FileHandle;"
TEXTURE = "Lcom/badlogic/gdx/graphics/Texture;"
BATCH = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"
HD = P + "HdMap383;->"
ELEVATION = P + "TerrainElevation384;"


def edit(root, filename, signature, transform):
    path = root / (filename + ".smali")
    source = path.read_text(encoding="utf-8")
    path.write_text(method(source, signature, transform), encoding="utf-8")


def base(body):
    return once(body, "    .registers 4\n", f"""    .registers 4

    invoke-static {{p0}}, {MAP}loadBase({FILE}){TEXTURE}

    move-result-object v0

    if-eqz v0, :legacy_base393

    return-object v0

    :legacy_base393
""")


def intercept(body, anchor, call, arguments, resume, register="v0"):
    return once(body, anchor, anchor + f"""
    invoke-static {arguments}, {MAP}{call}

    move-result {register}

    if-eqz {register}, :{resume}

    return-void

    :{resume}
""")


def draws(body, name, signature, arguments):
    # drawStrip has high-numbered input registers and needs the range form.
    opcode = "invoke-static/range" if ".." in arguments else "invoke-static"
    anchor = "    .registers 40\n" if name == "drawStrip" else f"    invoke-static {{p0}}, {HD}ensureConfigured({BG})V\n"
    return once(body, anchor, anchor + f"""
    {opcode} {arguments}, {MAP}{name}{signature}Z

    move-result v0

    if-eqz v0, :legacy_draw393

    return-void

    :legacy_draw393
""")


def recognizes(body):
    anchor = f"    invoke-static {{p0}}, {HD}ensureConfigured({BG})V\n"
    return once(body, anchor, anchor + f"""
    invoke-static {{p0}}, {MAP}active({BG})Z

    move-result p0

    if-eqz p0, :legacy_recognition393

    return p0

    :legacy_recognition393
""")


def elevation(body):
    body = once(body, f"load(){ELEVATION}", f"loadFile({FILE}){ELEVATION}")
    body = once(body, "    .registers 5\n", "    .registers 6\n")
    body = cut(body, "    .line 492\n", "    invoke-virtual {v0}, " + FILE + "->exists()Z",
               "    const/4 v1, 0x0\n\n"
               "    if-nez p0, :elevation_file393\n\n"
               "    return-object v1\n\n"
               "    :elevation_file393\n    move-object v0, p0\n\n    :try_start_6\n")
    return f""".method static load(){ELEVATION}
    .registers 1

    invoke-static {{}}, {MAP}loadElevation(){ELEVATION}

    move-result-object v0

    return-object v0
.end method

""" + body


def recover_grid(body):
    # The ordinary path already calls HdMap383.replaceGrid; only the catch fallback bypasses it.
    anchor = "    .catchall {:try_start_36a .. :try_end_37a} :catchall_3d5\n"
    return once(body, anchor, anchor + f"""
    iget-object v0, v1, {BG}->gameMap:Ljava/util/List;

    iget-object v4, v1, {BG}->newGameMap:Ljava/util/List;

    invoke-static {{v1, v0, v4}}, {MAP}recoverGrid({BG}Ljava/util/List;Ljava/util/List;)V
""")


def world_overlap(body, positions):
    # Native strip renderers subtract one source pixel only from the flat right strip.
    for position in positions:
        anchor = f"    sub-int {position}, p2, {position}\n"
        body = once(body, anchor, f"""    invoke-static {{v0, {position}}}, {MAP}worldOverlap({IMAGE}I)I

    move-result {position}

""" + anchor)
    return body


def patch(root: Path):
    edit(root, "MapBase385", f"load({FILE}){TEXTURE}", base)
    edit(root, "Map_BG", "loadGameMap()V", recover_grid)
    edit(root, "Map_BG$1", f"drawMap({BATCH}II)V", lambda b: world_overlap(b, ("v3", "v1")))
    edit(root, "Map_BG$2", f"drawMap({BATCH}II)V", lambda b: world_overlap(b, ("v2",)))
    edit(root, "HdMap383", "clear()V", lambda b: once(
        b, f"    invoke-static {{}}, {P}TerrainMesh384;->dispose()V\n",
        f"    invoke-static {{}}, {MAP}clear()V\n\n    invoke-static {{}}, {P}TerrainMesh384;->dispose()V\n"))
    edit(root, "HdMap383", f"replaceGrid({BG}Ljava/util/List;Ljava/util/List;)V", lambda b: intercept(
        b, f"    invoke-static {{p0}}, {HD}dispose({BG})V\n",
        f"replaceGrid({BG}Ljava/util/List;Ljava/util/List;)Z", "{p0, p1, p2}", "legacy_grid393"))
    edit(root, "HdMap383", f"configure({BG})V", lambda b: intercept(
        b, "    :cond_1c\n", f"configure({BG})Z", "{p0}", "legacy_configure393", "v5"))
    edit(root, "HdMap383", f"drawMap({BG}{BATCH}II)V",
         lambda b: draws(b, "drawMap", f"({BG}{BATCH}II)", "{p0, p1, p2, p3}"))
    edit(root, "HdMap383", f"drawStrip({IMAGE}{BATCH}IIF)V",
         lambda b: draws(b, "drawStrip", f"({IMAGE}{BATCH}IIF)", "{p0 .. p4}"))
    edit(root, "HdMap383", f"recognizes({BG})Z", recognizes)
    edit(root, "TerrainMesh384", f"begin({BATCH}{BG})V", lambda b: once(
        b, f"    invoke-static {{}}, {P}MapSet385;->ready()Z",
        f"    invoke-static {{}}, {MAP}meshReady()Z"))
    edit(root, "TerrainElevation384", f"load(){ELEVATION}", elevation)
    edit(root, "AoCGame", "resume()V", lambda b: once(
        b, "    .registers 3\n", "    .registers 3\n\n" + f"    invoke-static {{}}, {MAP}resumed()V\n"))
