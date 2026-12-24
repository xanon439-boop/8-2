"""Load the selected research and optional HD map verification manifests from assets."""

import re

from patch388 import P, once
from .edit import body, edit, insert_first


SOURCES = ["src/v399s4/extra/ScenarioResearch399s.java", "src/v399s4/extra/MapFiles385.java"]
RESEARCH = P + "ScenarioResearch399s;->"
STATE = P + "Research$State;"
STRING = "Ljava/lang/String;"
FILES = "Lcom/badlogic/gdx/Files;"
MAP_FILES = P + "MapFiles385;"
LIST = "Ljava/util/List;"


def remove_reactor_exception(source):
    start = source.index('    const-string v8, "reactor_engineering"\n')
    end = source.index('    const-string v8, "row"\n', start)
    source = source[:start] + "    const/16 v9, 0x3e\n\n" + source[end:]
    return once(source, """    invoke-interface {p0}, Ljava/util/List;->isEmpty()Z

    move-result v2

    if-nez v2, :cond_2a3

""", "")


def generic_group(source):
    start = source.index("    .line 67\n")
    end = source.index("    new-instance v0, Ljava/lang/StringBuilder;\n", start)
    return source[:start] + source[end:]


def delegate(name, registers, arguments="", result="V"):
    instructions = f"    invoke-static {{{registers}}}, {RESEARCH}{name}({arguments}){result}\n"
    return body(instructions + ("    return-void" if result == "V" else "    move-result v0\n    return v0"),
                0 if result == "V" else 1)


def check_map_manifest(source):
    source = once(source, "    .registers 15\n\n", f"""    .registers 16

    invoke-static {{p0}}, {MAP_FILES}->load({FILES}){MAP_FILES}

    move-result-object v14

    if-nez v14, :read_map_files

    sget-object v0, {MAP_FILES}->MANIFEST:{STRING}

    return-object v0

    :read_map_files
""")
    pattern = r"sget-object (v\d+), " + re.escape(MAP_FILES) + r"->((?:FILES|LENGTH|CRC):\[\S+)"
    source, references = re.subn(pattern, rf"iget-object \1, v14, {MAP_FILES}->\2", source)
    if references != 6:
        raise ValueError("HD 资源校验表的引用数量与发行基线不符")
    return source


def migrate_prerequisites(source):
    start = source.index("    :goto_85\n")
    end = source.index("    .line 37\n    :cond_127\n", start)
    return source[:start] + f"""    :goto_85
    invoke-static {{p0, v10, v2, v0}}, {RESEARCH}migratePrerequisites({LIST}{LIST}Ljava/util/Set;Ljava/util/Map;){LIST}

    move-result-object p0

    return-object p0

""" + source[end:]


def apply(root):
    edit(root, "MapSet385", "check(" + FILES + ")" + STRING, check_map_manifest)
    edit(root, "Research", "install(Ljava/util/List;)V", remove_reactor_exception)
    edit(root, "Research", "legacyGroup(" + STRING + ")" + STRING, generic_group)
    edit(root, "GuardResearch398n", "extend(" + LIST + ")" + LIST, migrate_prerequisites)
    edit(root, "Research", "bonus(" + STATE + "I)D",
         insert_first(f"\n    invoke-static {{p0}}, {RESEARCH}beforeBonus({STATE})V\n"))
    state = root / "Research$State.smali"
    source = state.read_text(encoding="utf-8")
    anchor = ".field transient bonuses:[D\n"
    state.write_text(once(source, anchor, anchor + "\n.field transient catalog399s:I\n"), encoding="utf-8")

    authority = root / "CatalogFilesAuthority.smali"
    source = authority.read_text(encoding="utf-8")
    authority.write_text(once(source, ".field private static researchFiles:Lcom/badlogic/gdx/Files;\n", "")
                         + f"""

.method static clearLegacyResearch()V
    .registers 1

    sget-object v0, {P}CatalogFilesAuthority;->legacyProjects:Ljava/util/Set;

    invoke-interface {{v0}}, Ljava/util/Set;->clear()V

    return-void
.end method
""", encoding="utf-8")
    edit(root, "CatalogFilesAuthority", "research()V", delegate("load", ""))
    edit(root, "CatalogFilesAuthority", "resetResearch()V", delegate("reset", ""))
    edit(root, "CatalogFilesAuthority", "missingLegacy(Ljava/lang/Object;)Z",
         delegate("missingLegacy", "p0", "Ljava/lang/Object;", "Z"))
    edit(root, "CatalogFilesAuthority", "reactorUnlocked(" + STATE + ")Z",
         delegate("reactorUnlocked", "p0", STATE, "Z"))
    edit(root, "CatalogFilesAuthority", "openResearch()Z", lambda source: once(source,
         r'"\u79d1\u7814\u76ee\u5f55\u4e0d\u53ef\u7528\uff0c\u8bf7\u68c0\u67e5 research.json"',
         '"当前剧本未配置科研项目"'))

    reactor = root / "ReactorResearch.smali"
    source = reactor.read_text(encoding="utf-8")
    source = once(source, r'.field private static final NAME:Ljava/lang/String; = "\u6838\u53cd\u5e94\u5806\u5de5\u7a0b"' + "\n", "")
    source = once(source, '.field static final PROJECT:Ljava/lang/String; = "reactor_engineering"\n', "")
    source = once(source, r'"\u8bf7\u5728\u79d1\u7814\u4e2d\u5b8c\u6210\u300c\u6838\u53cd\u5e94\u5806\u5de5\u7a0b\u300d"',
                  '"请先完成具有反应堆建设解锁效果的科研"')
    source = once(source, r'"\u300c\u6838\u53cd\u5e94\u5806\u5de5\u7a0b"', '"反应堆建设研究 · "')
    source = once(source, r'"\u300d\u5df2\u5b8c\u6210"', '"已解锁"')
    source = once(source, r'"\u300d\u672a\u5b8c\u6210"', '"未解锁"')
    reactor.write_text(source, encoding="utf-8")
