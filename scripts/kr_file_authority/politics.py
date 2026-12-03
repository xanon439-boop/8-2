"""让政党名册、政治规则及文件内价格成为正式来源。"""

from patch388 import P, method, once
from kr_file_authority.catalogs import call, remove_method

AUTHORITY = P + "PoliticsFilesAuthority;->"
CIV = P + "Civilization;"
ACTION = P + "PartyDecisions$Action;"
CATALOG = P + "PartyPolitics$Catalog;"
STATE = P + "PartyPolitics$State;"
MAP = "Ljava/util/Map;"


def government(source):
    source = call(source, f"rules(){MAP}", f"invoke-static {{}}, {AUTHORITY}rules(){MAP}",
                  returns="object", registers=1)
    source = call(source, "warning()Ljava/lang/String;",
                  f"invoke-static {{}}, {AUTHORITY}rulesWarning()Ljava/lang/String;",
                  returns="object", registers=1)
    source = once(source, ".field private static final nations:", ".field static final nations:")
    for field in ("configError:Ljava/lang/String;", "configRetry:J", "parsedConfig:Ljava/lang/String;",
                  "parsedLength:J", "parsedMtime:J", "source:Lcom/badlogic/gdx/Files;"):
        source = once(source, f".field private static {field}\n\n", "")
    start = source.index(".field private static rules:")
    end = source.index("# direct methods", start)
    source = source[:start] + source[end:]

    def initialize(body):
        start = body.index("    .line 16\n")
        end = body.index("    .line 22\n", start)
        return body[:start] + body[end:]

    return method(source, "<clinit>()V", initialize)


def politics(source):
    source = call(source, f"catalog(){CATALOG}", f"invoke-static {{}}, {AUTHORITY}catalog(){CATALOG}",
                  returns="object", registers=1)
    source = call(source, "warnings()Ljava/util/List;",
                  f"invoke-static {{}}, {AUTHORITY}catalogWarnings()Ljava/util/List;",
                  returns="object", registers=1)
    for field in ("assets:Lcom/badlogic/gdx/Files;", f"cached:{CATALOG}"):
        source = once(source, f".field private static {field}\n\n", "")

    def preserve_state(body):
        anchor = f"    iget-object v0, p1, {STATE}->parties:[Ljava/lang/String;"
        start = body.index(anchor)
        return body[:start] + f"""    invoke-static {{}}, {AUTHORITY}catalogAvailable()Z

    move-result v0

    if-nez v0, :authority_catalog_ready

    return-object p1

    :authority_catalog_ready
""" + body[start:]

    return method(source, f"sanitize({CIV}{STATE}){STATE}", preserve_state)


def catalog(source):
    def initialize(body):
        start = body.index("    .line 76\n")
        end = body.index("    .line 80\n", start)
        return body[:start] + "    const/4 v3, 0x0\n\n    const/4 v4, 0x1\n\n" + body[end:]

    source = method(source, f"<init>({MAP})V", initialize)
    return remove_method(source, "add(Ljava/lang/String;Ljava/lang/String;II)V")


def decisions(source):
    call_and_result = (f"    invoke-static {{p0, p1}}, {P}Party360;->price({ACTION}I)I\n\n"
                       "    move-result p1\n\n")
    return method(source, f"basePrice({CIV})I", lambda body: once(body, call_and_result, ""))


def elections(source):
    return method(source, f"threshold({CIV})I", lambda body: once(
        body, "    const/16 v0, 0x33\n\n    const/16 v1, 0x63",
        "    const/4 v0, 0x0\n\n    const/16 v1, 0x64"))


def apply(root):
    patches = {
        "PartyGovernment": government,
        "PartyPolitics": politics,
        "PartyPolitics$Catalog": catalog,
        "PartyDecisions$Action": decisions,
        "Party360": lambda text: remove_method(text, f"price({ACTION}I)I"),
        "PartyElections": elections,
    }
    for name, patch in patches.items():
        path = root / (name + ".smali")
        path.write_text(patch(path.read_text()))
