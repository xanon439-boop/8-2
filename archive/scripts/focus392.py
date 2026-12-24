"""Load the localized presentation and render bundled focus atlases."""
from pathlib import Path
import re

from patch388 import P, cut, method, once, public_in_package

NODE = P + "FocusTrees$Node;"
PRESENTATION = P + "FocusPresentation392;->"
SPRITE = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"


def edit(root, name, signature, transform):
    path = root / (name + ".smali")
    text = path.read_text(encoding="utf-8")
    path.write_text(method(text, signature, transform), encoding="utf-8")


def draw_atlas(body):
    anchor = "    .registers 15\n"
    return once(body, anchor, anchor + f"""
    invoke-static {{p0, p1, p2, p3, p4}}, {PRESENTATION}draw({SPRITE}Ljava/lang/String;III)Z

    move-result v0

    if-eqz v0, :ordinary_icon392

    return-void

    :ordinary_icon392
""")


def political_summary(body):
    start = "    new-instance v1, Ljava/lang/StringBuilder;\n\n    const-string v2, \"PP +\""
    end = "    invoke-interface {v0, v1}, Ljava/util/List;->add(Ljava/lang/Object;)Z\n\n    .line 539\n"
    return cut(body, start, end,
               f"    invoke-static {{v1}}, {PRESENTATION}politicalEffect(I)Ljava/lang/String;\n"
               "    move-result-object v1\n\n")


def recovery_names(body):
    # Only replace direct display of IDs, never the keys used by completed sets and receipts.
    code = (rf"    iget-object (v\d+), (p\d+), {re.escape(NODE)}->id:Ljava/lang/String;\n\n"
            r"(?=    invoke-virtual \{v\d+|    invoke-virtual \{p\d+)")
    def replace_display(match):
        register, node = match.groups()
        line = body[match.end():].splitlines()[0]
        if f", {register}}}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)" not in line:
            return match[0]
        return (f"    invoke-static {{{node}}}, {PRESENTATION}displayName({NODE})Ljava/lang/String;\n\n"
                f"    move-result-object {register}\n\n")
    body = re.sub(code, replace_display, body)
    for builder in ("p1", "v3"):
        append = f"    invoke-virtual {{{builder}, v1}}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;"
        start = body.index(r'" \u00b7 \u5956\u52b1 "' if builder == "p1" else
                           r'" \u00b7 \u5df2\u5f52\u6863 AI \u7684\u4e2d\u65ad\u5956\u52b1 "')
        point = body.index(append, start)
        label = f"    invoke-static {{p2, v1}}, {PRESENTATION}actionText({NODE}Ljava/lang/String;)Ljava/lang/String;\n\n"
        body = body[:point] + label + "    move-result-object v1\n\n" + body[point:]
    return body


def historical_names(body):
    for builder in ("v0", "v1"):
        anchor = f"    invoke-virtual {{{builder}, v4}}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;"
        temp = "v1" if builder == "v0" else "v3"
        body = once(body, anchor, f"    invoke-static {{p0, v4}}, {PRESENTATION}historyName(ILjava/lang/String;)Ljava/lang/String;\n\n"
                    f"    move-result-object {temp}\n\n"
                    f"    invoke-virtual {{{builder}, {temp}}}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;")
    anchor = "    invoke-virtual {v0, v6}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;"
    return once(body, anchor, f"    invoke-static {{p0, v4, v6}}, {PRESENTATION}historyReward(ILjava/lang/String;Ljava/lang/String;)Ljava/lang/String;\n\n"
                "    move-result-object v1\n\n"
                "    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;")


def patch(root: Path):
    edit(root, "FocusTrees", f"drawIcon({SPRITE}Ljava/lang/String;III)V", draw_atlas)
    read = f"    invoke-static {{v6, v5}}, {P}KrFocus391;->read({NODE}Ljava/util/Map;)V\n"
    edit(root, "FocusTrees", "loadFromJson(Ljava/lang/String;)V", lambda b: once(
        b, read, read + f"\n    invoke-static {{v6}}, {PRESENTATION}apply({NODE})V\n"))
    reload = f"    invoke-static {{}}, {P}FocusTrees;->ensureLoaded()V\n"
    edit(root, "FocusTrees", "reload()V", lambda b: once(b, reload, f"    invoke-static {{}}, {PRESENTATION}reload()V\n\n" + reload))
    edit(root, "AoCGame", "dispose()V", lambda b: once(
        b, f"    invoke-static {{}}, {P}Map382;->dispose()V\n",
        f"    invoke-static {{}}, {P}Map382;->dispose()V\n\n    invoke-static {{}}, {PRESENTATION}dispose()V\n"))
    edit(root, "FocusTrees", f"effectsSummary({NODE})Ljava/lang/String;", political_summary)
    edit(root, "FocusRewards", f"snapshot({NODE})Ljava/lang/String;", lambda b: once(
        b, f"    iget-object v1, v0, {NODE}->name:Ljava/lang/String;",
        f"    invoke-static {{v0}}, {PRESENTATION}receiptName({NODE})Ljava/lang/String;\n\n    move-result-object v1"))
    edit(root, "FocusRewards", f"restore({NODE}Ljava/lang/String;){NODE}", lambda b: once(
        b, f"    iput-object p0, v0, {NODE}->name:Ljava/lang/String;\n",
        f"    iput-object p0, v0, {NODE}->name:Ljava/lang/String;\n\n"
        f"    invoke-static {{v0}}, {PRESENTATION}restoreTitle({NODE})V\n"))
    edit(root, "FocusRewards", f"complete(I{P}FocusTrees$CountryState;{NODE})Z", recovery_names)
    edit(root, "FocusRewards", "reviewLegacy(ILjava/lang/Runnable;)V", historical_names)
    rewards = root / "FocusRewards.smali"
    rewards.write_text(public_in_package(rewards.read_text(encoding="utf-8"), ["rewardLabel"]), encoding="utf-8")
    edit(root, "FocusRewards", f"reviewKeys(I{P}Game;{P}IndustryRules$Country;{NODE}ILjava/util/List;Ljava/util/Set;Ljava/lang/Runnable;)V",
         lambda b: once(b, "    move-result-object v2\n\n    invoke-virtual {v3, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)",
                        f"    move-result-object v2\n\n    invoke-static {{v2}}, {PRESENTATION}rewardText(Ljava/lang/String;)Ljava/lang/String;\n\n"
                        "    move-result-object v2\n\n    invoke-virtual {v3, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)"))
