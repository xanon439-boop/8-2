"""Combat and night rendering hooks for the v399s9 smali tree."""
import re

SOURCES = [
    "src/v399s12-combat/CombatNightConfig399s12.java",
    "src/v399s12-combat/NightVisual399s12.java",
    "src/v399s12-combat/BreakthroughCombat399s12.java",
]
PKG = "age/of/civilizations2/jakowski/lukasz"
P = "L" + PKG + "/"
COMBAT = P + "BreakthroughCombat399s12;->"
NIGHT = P + "NightVisual399s12;->"
SHADER = "Lcom/badlogic/gdx/graphics/glutils/ShaderProgram;"
BATCH = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"
LIST = "Ljava/util/List;"


def method(text, signature, registers, edit):
    header = r"(?m)^\.method (?:private )?static " + re.escape(signature) + r"$"
    matches = list(re.finditer(header, text))
    if len(matches) != 1:
        raise ValueError("Expected one method: " + signature)
    start = matches[0].end() + 1
    end = text.index(".end method", start)
    body = text[start:end]
    if not body.startswith(f"    .registers {registers}\n"):
        raise ValueError("Unexpected registers: " + signature)
    return text[:start] + edit(body) + text[end:]


def forward(target, args, suffix, first):
    def edit(body):
        start = body.index("\n") + 1
        if "    .annotation " in body:
            start = body.index("\n", body.index("    .end annotation")) + 1
        code = (f"    invoke-static {{{args}}}, {COMBAT}{target}\n"
                f"    move-result{suffix} v0\n    return{suffix} v0\n")
        if body[start:].strip() == code.strip():
            return body
        if COMBAT in body or first not in body[start:]:
            raise ValueError("Unexpected forwarding body: " + target)
        return body[:start] + "\n" + code
    return edit


def replace_ops(body, old, new):
    pattern = r"(?m)^    " + r"(?:[ \t]+#.*)?\n(?:[ \t]*\n)*    ".join(
        re.escape(op) for op in old) + r"(?:[ \t]+#.*)?$"
    hits = list(re.finditer(pattern, body))
    block = "\n".join("    " + op for op in new)
    if not hits and body.count(block + "\n") == 1 and body.count(new[0]) == 1:
        return body
    if len(hits) != 1 or new[0] in body:
        raise ValueError("Unexpected instruction context: " + old[0])
    return body[:hits[0].start()] + block + body[hits[0].end():]


def recruit(body):
    # static turn(I)V uses p0 = v11 until after the recruit loop.
    body = replace_ops(body, ["const/16 v6, 0x64"],
                       [f"invoke-static {{p0}}, {COMBAT}aiRecruitTurnCap(I)I", "move-result v6"])
    context = ("    invoke-interface {v5}, Ljava/util/List;->iterator()Ljava/util/Iterator;\n\n"
               "    move-result-object v5\n\n"
               f"    invoke-static {{p0}}, {COMBAT}aiRecruitTurnCap(I)I\n"
               "    move-result v6\n\n    :cond_36\n"
               "    invoke-interface {v5}, Ljava/util/Iterator;->hasNext()Z")
    if context not in body:
        raise ValueError("Unexpected recruit iterator")
    return body


def draw(body):
    sun = '    const-string v2, "u_sun"\n'
    upload = (f"    invoke-virtual/range {{v3 .. v8}}, {SHADER}"
              "->setUniformf(Ljava/lang/String;FFFF)V\n")
    hook = f"    invoke-static {{v3}}, {NIGHT}applyNightUniform({SHADER})V\n"
    if body.count(sun) != 1:
        raise ValueError("Expected one u_sun")
    start = body.index(sun)
    pos = body.index("    invoke-virtual/range ", start)
    if not body.startswith(upload, pos) or "    move-object v4, v2\n" not in body[start:pos]:
        raise ValueError("Unexpected u_sun upload")
    pos += len(upload)
    if NIGHT in body:
        if body.count(NIGHT) != 1 or not body.startswith(hook, pos):
            raise ValueError("Unexpected night uniform hook")
        return body
    return body[:pos] + hook + body[pos:]


def rebuild(body):
    for reg, value, name in [(5, "3eeb851f", "shadowAlpha"), (17, "3c656042", "moonR"),
                             (18, "3ce56042", "moonG"), (17, "3d8b4396", "moonB")]:
        body = replace_ops(body, [f"const v{reg}, 0x{value}"],
                           [f"invoke-static {{}}, {NIGHT}{name}()F", f"move-result v{reg}"])
    return body


def light(text):
    field = '.field private static final FRAG:Ljava/lang/String; = '
    frag, = [line[len(field):] for line in text.splitlines() if line.startswith(field)]
    updated = frag
    for old, new in [(r"uniform vec4 u_sun;\nvoid main()",
                      r"uniform vec4 u_sun;\nuniform vec4 u_nightStyle;\nvoid main()"),
                     ("nightAmt*0.46;", "nightAmt*u_nightStyle.w;"),
                     ("vec3(0.014,0.028,0.068)*nightAmt;", "u_nightStyle.rgb*nightAmt;")]:
        if frag.count(old) + frag.count(new) != 1:
            raise ValueError("Unexpected GLSL: " + old)
        updated = updated.replace(old, new)
    if updated.count("u_nightStyle") != 3:
        raise ValueError("Unexpected night style references")

    def inline(body):
        literal = "    const-string v2, " + frag + "\n"
        if body.count(literal) != 1:
            raise ValueError("FRAG and nightShader differ")
        return body.replace(literal, "    const-string v2, " + updated + "\n")

    text = method(text, "nightShader()" + SHADER, 6, inline)
    text = text.replace(field + frag, field + updated)
    text = method(text, f"draw({BATCH})V", 42, draw)
    text = method(text, "rebuild(IFFFF)V", 31, rebuild)
    return method(text, f"vignette({BATCH})V", 10, lambda body: replace_ops(
        body, ["const v1, 0x3e4ccccd"], [f"invoke-static {{}}, {NIGHT}vignetteAlpha()F", "move-result v1"]))


def apply(root):
    root = root / PKG
    changes = {}

    def hook(name, edit):
        path = root / (name + ".smali")
        original = path.read_text(encoding="utf-8")
        changes[path] = original, edit(original)

    def supply(text):
        for name, target in [("loss", "sharedSupplyLoss"), ("planningLoss", "planningSupplyLoss")]:
            text = method(text, name + "(I)F", 4, forward(target + "(I)F", "p0", "",
                          f"invoke-static {{p0}}, {P}FrontlineRules;->province(I){P}Province;"))
        return text

    hook("CombatSupply", supply)
    hook("CombatWidth", lambda text: method(text, "attackFactor(DD)D", 6, forward(
        "attackFactor(DD)D", "p0, p1, p2, p3", "-wide", "div-double/2addr p0, p2")))
    fill = f"({LIST}{LIST}I){LIST}"
    hook("Daily398t", lambda text: method(text, "fill" + fill, 13, forward(
        "fillFront" + fill, "p0, p1, p2", "-object", "new-instance v0, Ljava/util/ArrayList;")))
    hook("DivisionTactics", lambda text: method(text, f"shock({LIST}ID)D", 39, lambda body: replace_ops(
        body, ["const-wide/high16 v5, 0x3fd0000000000000L", "mul-double v12, v12, v5",
               "const-wide/high16 v5, 0x3fe8000000000000L", "add-double/2addr v12, v5"],
        [f"invoke-static {{v12, v13}}, {COMBAT}stabilityShockFactor(D)D", "move-result-wide v12"])))
    hook("AiRecruit380", lambda text: method(text, "turn(I)V", 12, recruit))
    hook("Light397", light)

    for path, (old, new) in changes.items():
        if old != new:
            path.write_text(new, encoding="utf-8", newline="\n")