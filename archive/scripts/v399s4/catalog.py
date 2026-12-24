"""Remove authored defaults and migrations from executable bytecode."""
import re
from patch388 import P, once
from .edit import body, edit

SOURCES = [
    "src/v399s4/catalog/CreatorCatalog399s.java",
    "src/v399s3-file-authority/opening/ScenarioOpeningFiles.java",
    "src/v399s3-owner-recovery/OwnerRecovery399s.java",
    "src/v399s3-file-authority/mapdata/ResourceMigration399s.java",
    "src/v399s3-editor-interop/exchange/ScenarioStudioImport.java",
    "src/v399s3-editor-interop/exchange/ScenarioStudioData.java",
]
LEG = P + "CreatorCatalog399s;->"
STR = "Ljava/lang/String;"
MAP = "Ljava/util/Map;"
LIST = "Ljava/util/List;"
NODE = P + "FocusTrees$Node;"
STATE = P + "DivisionModel$State;"
BATCH = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"


def lookup(s, literal, name, result=STR):
    p = r'    const-string (\w+), "' + re.escape(literal) + '"'
    updated, count = re.subn(p, lambda m: f"    invoke-static {{}}, {LEG}{name}(){result}\n    move-result-object {m[1]}", s)
    if count != 1:
        raise ValueError("找不到单一旧配置项 " + literal)
    return updated


def table(s, field, accessor, result):
    return re.sub(r"    sget-object (\w+), [^\n]+;->" + re.escape(field) + ":" + re.escape(result),
                  lambda m: f"    invoke-static {{}}, {LEG}{accessor}(){result}\n    move-result-object {m[1]}", s)


def apply(root):
    # 这一版的旧矿区生成器三个类仅互相引用，归属和资源现由正式文件加载器读取。
    for name in ("Kr322", "Kr322$1", "Kr322$Dep"):
        (root / (name + ".smali")).unlink()

    calendar = root / "Calendar398k.smali"
    text = calendar.read_text()
    retired = re.compile(r"^\.method [^\n]+ known\(Ljava/lang/String;Z\)Z\n.*?^\.end method\n", re.M | re.S)
    text, count = retired.subn("", text)
    if count != 1:
        raise ValueError("旧版无调用的事件摘要方法没有唯一匹配")
    calendar.write_text(text)
    edit(root, "Focus321", "<clinit>()V", body("    return-void"))
    f = root / "Focus321.smali"
    s = f.read_text()
    s = re.sub(r'^\.field [^\n]+ MIGRATION:.*?^\.end field\n', '', s, count=1, flags=re.M | re.S)
    f.write_text(s)
    def migrate(s):
        s = lookup(s, "kr_generic_army_effort", "marker")
        s = lookup(s, "gen_", "prefix")
        return table(s, "MIGRATION", "migrations", MAP)
    edit(root, "Focus321", "generic(I"+LIST+")"+LIST, migrate)
    def empty_fields(s):
        start = s.index("    new-instance v0, Ljava/util/HashSet;")
        return s.splitlines()[0] + "\n    .locals 1\n" + s[start:]
    edit(root, "GenericFocusRules", "<clinit>()V", empty_fields)
    edit(root, "GenericFocusRules", "aiValue(I"+NODE+")D", body("    const-wide/16 v0, 0\n    return-wide v0", 2))
    edit(root, "GenericFocusRules", "generic(I"+LIST+")"+LIST, lambda s: lookup(s, "__v146_generic", "legacyTree"))
    def milestones(s):
        s = table(s, "MILESTONES", "milestones", "[" + STR)
        return once(s,'    const-string v4, "gen_"','    const-string v4, ""')
    edit(root, "GenericFocusRules", "migrate("+LIST+P+"FocusTrees$CountryState;)V", milestones)
    p = root / "GenericFocusRules.smali"
    s = p.read_text()
    s = re.sub(r'^\.field [^\n]+ (?:LEGACY|MILESTONES):[^\n]+\n', '', s, flags=re.M)
    p.write_text(s)
    def icons(s):
        start = s.index("    .line 1103")
        end = s.index("    .line 1113", start)
        return s[:start]+f"    invoke-static {{p1}}, {LEG}icon({STR}){STR}\n    move-result-object p1\n\n"+s[end:]
    edit(root, "FocusTrees", "drawTechIcon("+BATCH+STR+"III)V", icons)
    edit(root, "Ui394", "mainMenu("+BATCH+")V", lambda s: lookup(s,r"1936 \u00b7 \u94a2\u94c1\u5e74\u4ee3", "menuTitle"))
    edit(root, "Research321", "legacy()V", body(f"    invoke-static {{}}, {LEG}research()V\n    return-void"))
    edit(root, "GuardResearch398n", "legacyAuto("+STR+MAP+")Z", body(
        f"    invoke-static {{p0, p1}}, {LEG}legacyAuto({STR}{MAP})Z\n    move-result v0\n    return v0", 1))
    # This generated group is an editor name-space for projects whose descriptions come from author data.
    edit(root, "GuardResearch398n", "extend("+LIST+")"+LIST, lambda s: once(s, '"kr_focus_tech"', '"focusResearch"'))
    edit(root, "FocusRewards", "recoverNavalWidth(I)V", body(f"    invoke-static {{p0}}, {LEG}recoverNaval(I)V\n    return-void"))
    f = root / "FocusRewards.smali"
    f.write_text(re.sub(r'^\.method private static (reviewedNaval|matchingEffect)\(', r'.method static \1(', f.read_text(), flags=re.M))
    edit(root, "IndustrialPlan291", "turnsToWar()I", body(f"""    invoke-static {{}}, {P}IndustrialPlan291;->turnDays()I
    move-result v0
    invoke-static {{}}, {P}IndustrialPlan291;->monthDays()[I
    move-result-object v1
    const/4 v2, 0
    invoke-static {{v0, v1, v2}}, {LEG}planning(I[IZ)I
    move-result v0
    return v0""", 3))
    edit(root, "PlanMath292", "programTurns(I[I)I", body(f"""    const/4 v0, 1
    invoke-static {{p0, p1, v0}}, {LEG}planning(I[IZ)I
    move-result v0
    return v0""", 1))
    f = root / "PlanMath292.smali"
    f.write_text(re.sub(r'^\.field [^\n]+ (?:PROGRAM_START_YEAR|WAR_YEAR):I = .*?\n', '', f.read_text(),flags=re.M))
    edit(root, "DivisionModel", "defaults("+STATE+")V", body(f"    invoke-static {{p0}}, {LEG}defaults({STATE})V\n    return-void"))
    call=f"    invoke-static {{v0}}, {P}DivisionModel;->defaults({STATE})V"
    edit(root, "DivisionRuntime", "state(I)"+STATE, lambda s: once(s,"    :cond_21\n"+call, call+"\n\n    :cond_21"))
    edit(root, "DivisionModel", "migrate("+STATE+"IIIDD)V", lambda s: once(s,
        f"    invoke-static/range {{p0 .. p0}}, {P}DivisionModel;->defaults({STATE})V",
        f"    invoke-virtual/range {{p0 .. p0}}, {STATE}->ensureLists()V"))
