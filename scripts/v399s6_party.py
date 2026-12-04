"""Preserve saved politics and key presentation caches by the effective catalogue."""

from pathlib import Path

from patch388 import P, PKG, once
from v399s4.edit import body, edit


SOURCES = ("src/v399s6/party/PartyModels399s6.java",)
HELPER = P + "PartyModels399s6;->"
CIV = P + "Civilization;"
STATE = P + "PartyPolitics$State;"
SETUP = P + "ScenarioSetup$Data;"
PIE = P + "PartyChart$Pie;"
TEXTURE = "Lcom/badlogic/gdx/graphics/Texture;"
PIXMAP = "Lcom/badlogic/gdx/graphics/Pixmap;"
BATCH = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"


def section(source, first, last, replacement):
    if source.count(first) != 1 or source.count(last) != 1:
        raise ValueError("找不到唯一的政党方法修改位置")
    start = source.index(first)
    end = source.index(last, start)
    return source[:start] + replacement + source[end:]


def catalog_slots(source):
    return section(source, '    const-string v2, "national_bloc"', f'    iput-object v2, v0, {P}PartyPolitics$Catalog;->defaults:[Ljava/lang/String;',
                   """    const/4 v2, 0x4

    new-array v2, v2, [Ljava/lang/String;

""")


def provided_opening(source):
    source = section(source, "    .line 270\n", "    .line 275\n", f"""    invoke-interface {{v9}}, Ljava/util/List;->isEmpty()Z

    move-result v3

    if-eqz v3, :cond_88

    const/4 v3, 0x0

    new-array v4, v3, [Ljava/lang/String;

    new-array v5, v3, [I

    new-instance v1, {STATE}

    invoke-direct {{v1, v4, v5}}, {STATE}-><init>([Ljava/lang/String;[I)V

    return-object v1

""")
    return section(source, "    .line 261\n", "    .line 268\n", f"""    :cond_bd
    aget-object v6, v4, v3

    invoke-static {{v0, v6}}, {P}PartyPolitics;->permitted({CIV}Ljava/lang/String;)Z

    move-result v6

    if-eqz v6, :cond_105

""")


def office_read(source):
    return section(source, "    .line 306\n", "    .line 308\n", f"""    :cond_f
    invoke-static {{p0}}, {HELPER}hasParties({STATE})Z

    move-result v0

    if-nez v0, :choose_office

    const/4 v0, -0x1

    return v0

    :choose_office
    invoke-static {{p0}}, {P}PartyPolitics;->winner({STATE})I

    move-result v0

""")


def explicit_migration(source):
    return once(source, f"    invoke-static {{p0}}, {P}PartyPolitics;->incumbent({STATE})I",
                f"    invoke-static {{p0}}, {HELPER}setRecoveredOffice({STATE})V")


def preserve_draft(source):
    return once(source, f"""    :cond_26
    invoke-static {{v1, v2}}, {P}PartyPolitics;->sanitize({CIV}{STATE}){STATE}

    move-result-object v2

""", """    :cond_26
""")


def draft_office(source):
    return section(source, "    .line 65\n", f"    iput-object p1, p0, {P}PartyScenario$Draft;->incumbent:Ljava/lang/String;", f"""    invoke-static {{p3}}, {HELPER}savedOffice({STATE})Ljava/lang/String;

    move-result-object p1

""")



def empty_party_condition(source):
    source = once(source, f"""    move-result-object v0

    iget-boolean v0, v0, {STATE}->electionsPaused:Z""", f"""    move-result-object v0

    if-eqz v0, :cond_39c

    iget-boolean v0, v0, {STATE}->electionsPaused:Z""")
    source = once(source, """    .line 270
    const/4 v0, 0x0

    :goto_3f0""", """    .line 270
    const/4 v0, 0x0

    if-eqz v4, :party_share_total

    :goto_3f0""")
    return once(source, """    .line 274
    int-to-double v0, v0""", """    :party_share_total
    .line 274
    int-to-double v0, v0""")


def bookmark_cache(source):
    source = once(source, """    if-ne v2, v1, :cond_17

    return-void""", f"""    if-ne v2, v1, :cond_17

    invoke-static {{p0}}, {HELPER}bookmarkCurrent(I)Z

    move-result v2

    if-eqz v2, :cond_17

    return-void""")
    return once(source, f"    invoke-static {{}}, {P}Pick368;->buildParties()V",
                f"""    invoke-static {{v3}}, {HELPER}rememberBookmark({CIV})V

    invoke-static {{}}, {P}Pick368;->buildParties()V""")


def pie_texture(source):
    source = once(source, "    .registers 13", f"""    .registers 14

    array-length v0, p2

    invoke-static {{p1, v0}}, {HELPER}colors({STATE}I)[I

    move-result-object v10""")
    source = section(source, "    .line 539\n", "    .line 541\n",
                     "    move-object v3, v10\n\n")
    source = section(source, "    .line 540\n", "    :cond_bc\n", "")
    source = once(source, f"    invoke-direct {{v3, p2, p1, v2, v1}}, {PIE}-><init>([I[Ljava/lang/String;{TEXTURE}{PIXMAP})V",
                  f"""    invoke-direct {{v3, p2, p1, v2, v1}}, {PIE}-><init>([I[Ljava/lang/String;{TEXTURE}{PIXMAP})V

    iput-object v10, v3, {PIE}->colors399s6:[I""")
    marker = "    .line 535\n"
    return once(source, marker, f"""    iget-object v3, v2, {PIE}->colors399s6:[I

    invoke-static {{v3, v10}}, Ljava/util/Arrays;->equals([I[I)Z

    move-result v3

    if-nez v3, :party_colors_match

    invoke-virtual {{p0}}, {BATCH}->flush()V

    sget-object v3, {P}PartyChart;->pies:Ljava/util/List;

    invoke-interface {{v3, v1}}, Ljava/util/List;->remove(I)Ljava/lang/Object;

    iget-object v3, v2, {PIE}->texture:{TEXTURE}

    invoke-virtual {{v3}}, {TEXTURE}->dispose()V

    iget-object v3, v2, {PIE}->pixels:{PIXMAP}

    invoke-virtual {{v3}}, {PIXMAP}->dispose()V

    goto/16 :goto_2

    :party_colors_match
{marker}""")


def apply(smali_root):
    root = Path(smali_root) / PKG
    edit(root, "PartyPolitics$Catalog", "<init>(Ljava/util/Map;)V", catalog_slots)
    edit(root, "PartyPolitics", f"opening({CIV}){STATE}", provided_opening)
    edit(root, "PartyPolitics", f"state(I){STATE}", body(f"""
    invoke-static {{p0}}, {HELPER}read(I){STATE}
    move-result-object p0
    return-object p0
"""))
    edit(root, "PartyPolitics", f"incumbent({STATE})I", office_read)
    edit(root, "PartyPolitics", f"sanitize({CIV}{STATE}){STATE}", explicit_migration)
    edit(root, "PartyPolitics", f"displayName({STATE}I)Ljava/lang/String;", body(f"""
    invoke-static {{p0, p1}}, {HELPER}displayName({STATE}I)Ljava/lang/String;
    move-result-object p0
    return-object p0
"""))
    focus_tag = "(ILjava/lang/String;)Ljava/lang/String;"
    edit(root, "PartyGovernment", "focusTreeTag" + focus_tag, body(f"""
    invoke-static {{p0, p1}}, {HELPER}focusTree{focus_tag}
    move-result-object p0
    return-object p0
"""))
    edit(root, "CivilConflictIdentity281", "focusTag" + focus_tag, body(f"""
    invoke-static {{p0, p1}}, {HELPER}focusIdentity{focus_tag}
    move-result-object p0
    return-object p0
"""))
    edit(root, "CivilConflictIdentity281", f"tag({CIV})Ljava/lang/String;", lambda source: once(source,
         f"    iput-object v1, p0, {P}PartyGovernment$Ledger;->countryIdentityTag281:Ljava/lang/String;\n\n", ""))
    edit(root, "PartyScenario", f"apply({SETUP}{CIV})V", body(f"""
    invoke-static {{p0, p1}}, {HELPER}applyOpening({SETUP}{CIV})V
    return-void
"""))
    panel = P + "ScenarioSetup$Panel;"
    edit(root, "PartyScenario", f"begin({panel})V", preserve_draft)
    edit(root, "PartyScenario$Draft", f"<init>({P}Game;{CIV}{STATE})V", draft_office)
    edit(root, "Party360", f"elections({CIV})Z", body(f"""
    invoke-static {{p0}}, {P}PartyPolitics;->existing({CIV}){STATE}
    move-result-object p0
    invoke-static {{p0}}, {HELPER}hasParties({STATE})Z
    move-result p0
    return p0
"""))
    edit(root, "Checks398n", "inspect(IIILjava/lang/String;Ljava/util/List;)I", empty_party_condition)
    edit(root, "Pick368", "cache(I)V", bookmark_cache)
    pie = root / "PartyChart$Pie.smali"
    code = pie.read_text(encoding="utf-8")
    pie.write_text(once(code, "# instance fields\n", "# instance fields\n.field colors399s6:[I\n"), encoding="utf-8")
    edit(root, "PartyChart", f"texture({BATCH}{STATE}[I){TEXTURE}", pie_texture)
