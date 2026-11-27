"""接入分国有效将领、只读经验摘要和本国玩家 KR 将领的单一成长路径。"""
import re
import sys
from pathlib import Path

package = "age/of/civilizations2/jakowski/lukasz"
prefix = "L" + package + "/"
folder = Path(sys.argv[1]) / package
pending = {}


def edit(file, method, edits):
    path = folder / (file + ".smali")
    s = pending.get(path, path.read_text(encoding="utf-8"))
    pattern = re.compile(r"^\.method [^\n]*? " + re.escape(method) + r"\([^\n]*\n.*?^\.end method", re.M | re.S)
    matches = list(pattern.finditer(s))
    if len(matches) != 1:
        raise ValueError(f"{file}.{method} 匹配 {len(matches)} 次")
    m = matches[0]
    body = m.group()
    for old, new in edits:
        old, new = old.replace("L/", prefix), new.replace("L/", prefix)
        if body.count(old) != 1:
            raise ValueError(f"{file}.{method} 预期唯一匹配：{old}")
        body = body.replace(old, new)
    pending[path] = s[:m.start()] + body + s[m.end():]


get = "L/Generals;->get(Ljava/lang/String;)L/Generals$General;"
general = "L/Gen378;->general(ILjava/lang/String;)L/Generals$General;"
planid = "p0, L/BattlePlans$Plan;->generalId:Ljava/lang/String;"
assigned = "invoke-static {p0}, L/KrGrowth378a;->assigned(L/BattlePlans$Plan;)Ljava/lang/String;"
field = "L/BattlePlans$Plan;->generalId:Ljava/lang/String;"
edit("CommandStrength376a", "resolve", [
    ("invoke-static {v9}, " + get, "invoke-static {v0, v9}, " + general),
])
edits = [(".registers 12", ".registers 13\n\n    move v9, p0")]
for owner in ("p0, L/Command375$Group;->marshal", "p2, L/Command375$Cmd;->id"):
    lead = "iget-object p0, " + owner + ":Ljava/lang/String;\n\n    invoke-static "
    edits.append((lead + "{p0}, " + get, lead + "{v9, p0}, " + general))
edit("CommandStrength376a", "marshal", edits)
edit("Generals", "summary", [
    ("iget-object p0, " + planid, assigned + "\n    move-result-object p0"),
    ("invoke-static {p0}, " + get, "invoke-static {p0}, L/KrGrowth378a;->selectedGeneral(Ljava/lang/String;)L/Generals$General;"),
])

# record(create=true) 在 combat 和 estimate 中同时用于选择旧的经验倍率。托管将领两处都走基础战力。
country = "invoke-static {p0}, L/IndustryRules;->country(I)L/IndustryRules$Country;"
edit("GeneralXp292", "record", [(country, """if-eqz p2, :xp_read_only
    invoke-static {p0, p1}, L/Gen378;->managed(ILjava/lang/String;)Z
    move-result v1
    if-eqz v1, :xp_legacy
    return-object v0
    :xp_read_only
    invoke-static {p0}, L/KrGrowth378a;->existing(I)L/IndustryRules$Country;
    move-result-object p0
    goto :xp_have_country
    :xp_legacy
    """ + country), ("move-result-object p0\n\n    if-nez p0, :cond_11", "move-result-object p0\n    :xp_have_country\n\n    if-nez p0, :cond_11")])
extra = "invoke-static {v1, v2, v0}, L/KrGrowth378a;->summary(ILjava/lang/String;Ljava/lang/String;)Ljava/lang/String;\n    move-result-object v3\n    if-eqz v3, :xp_legacy_summary\n    return-object v3\n    :xp_legacy_summary\n\n    "
edits = [("iget-object " + reg + ", " + planid, assigned + "\n    move-result-object " + reg) for reg in ("v1", "v2", "v4", "p0")]
edits.append(("const/4 v3, 0x0\n\n    invoke-static {v1, v2, v3}", extra + "const/4 v3, 0x0\n\n    invoke-static {v1, v2, v3}"))
edit("GeneralXp292", "summary", edits)
for path, new in pending.items():
    tmp = path.with_suffix(".legacy.tmp")
    tmp.write_text(new, encoding="utf-8")
    tmp.replace(path)
