"""Scope KR script tension writes by the gameplay entry that executes them."""
from pathlib import Path
import re

PACKAGE = Path("age/of/civilizations2/jakowski/lukasz")
APP = f"L{PACKAGE.as_posix()}/"
SOURCE = APP + "KrTensionSource;"
SCRIPT = "(ILjava/util/List;Ljava/lang/String;)V"
DECISION = f"({APP}Event_Decision;)V"
WRITE = "(Ljava/lang/String;ID)V"
RULE = "(ILjava/lang/String;)V"


def wrapped(name, signature, incoming, origin, call):
    return f"""
.method static {name}{signature}
    .registers {incoming + 2}

    const/4 v0, {origin}
    invoke-static {{v0}}, {SOURCE}->enter(I)Ljava/lang/Integer;
    move-result-object v0

    :try_start
    invoke-static {{{", ".join(f"p{i}" for i in range(incoming))}}}, {call}
    :try_end
    .catchall {{:try_start .. :try_end}} :failed

    invoke-static {{v0}}, {SOURCE}->leave(Ljava/lang/Integer;)V
    return-void

    :failed
    move-exception v1
    invoke-static {{v0}}, {SOURCE}->leave(Ljava/lang/Integer;)V
    throw v1
.end method
"""


# Origin is independent of the interpreter's existing action ID and actor.
HELPER = r"""
.class final @SOURCE@
.super Ljava/lang/Object;

.field private static final scope:Ljava/lang/ThreadLocal;

.method static constructor <clinit>()V
    .registers 1
    new-instance v0, Ljava/lang/ThreadLocal;
    invoke-direct {v0}, Ljava/lang/ThreadLocal;-><init>()V
    sput-object v0, @SOURCE@->scope:Ljava/lang/ThreadLocal;
    return-void
.end method

.method private static enter(I)Ljava/lang/Integer;
    .registers 3

    sget-object v0, @SOURCE@->scope:Ljava/lang/ThreadLocal;
    invoke-virtual {v0}, Ljava/lang/ThreadLocal;->get()Ljava/lang/Object;
    move-result-object v1
    check-cast v1, Ljava/lang/Integer;

    invoke-static {p0}, Ljava/lang/Integer;->valueOf(I)Ljava/lang/Integer;
    move-result-object p0
    invoke-virtual {v0, p0}, Ljava/lang/ThreadLocal;->set(Ljava/lang/Object;)V
    return-object v1
.end method

.method private static leave(Ljava/lang/Integer;)V
    .registers 2

    sget-object v0, @SOURCE@->scope:Ljava/lang/ThreadLocal;
    if-nez p0, :restore

    invoke-virtual {v0}, Ljava/lang/ThreadLocal;->remove()V
    return-void

    :restore
    invoke-virtual {v0, p0}, Ljava/lang/ThreadLocal;->set(Ljava/lang/Object;)V
    return-void
.end method

.method private static origin()I
    .registers 1

    sget-object v0, @SOURCE@->scope:Ljava/lang/ThreadLocal;
    invoke-virtual {v0}, Ljava/lang/ThreadLocal;->get()Ljava/lang/Object;
    move-result-object v0
    if-nez v0, :scoped

    const/4 v0, 0x0
    return v0

    :scoped
    check-cast v0, Ljava/lang/Integer;
    invoke-virtual {v0}, Ljava/lang/Integer;->intValue()I
    move-result v0
    return v0
.end method

.method static restrictIncrease()Z
    .registers 2

    invoke-static {}, @SOURCE@->origin()I
    move-result v0
    const/4 v1, 0x1
    if-eq v0, v1, :allowed

    const/4 v1, 0x2
    if-eq v0, v1, :allowed

    const/4 v0, 0x1
    return v0

    :allowed
    const/4 v0, 0x0
    return v0
.end method

.method static label()Ljava/lang/String;
    .registers 2

    invoke-static {}, @SOURCE@->origin()I
    move-result v0
    const/4 v1, 0x3
    if-ne v0, v1, :not_project

    const-string v0, "项目脚本紧张度 · "
    return-object v0

    :not_project
    const/4 v1, 0x2
    if-ne v0, v1, :event

    const-string v0, "国策脚本紧张度 · "
    return-object v0

    :event
    const-string v0, "剧本紧张度 · "
    return-object v0
.end method
""".lstrip().replace("@SOURCE@", SOURCE)

HELPER += "".join([
    wrapped("runProject", SCRIPT, 3, "0x3", APP + "Kr398g;->run" + SCRIPT),
    wrapped("runEvent", SCRIPT, 3, "0x1", APP + "Kr398g;->run" + SCRIPT),
    wrapped("writeEvent", WRITE, 4, "0x1", APP + "Kr398g;->write" + WRITE),
    wrapped("decision", DECISION, 1, "0x1", APP + "Flow399g;->decision" + DECISION),
    wrapped("focusReward", RULE, 2, "0x2", APP + "CampaignRules;->apply" + RULE),
])


def method(source, signature, action):
    pattern = re.compile(rf"^\.method [^\n]* {re.escape(signature)}\n.*?^\.end method$", re.M | re.S)
    matches = list(pattern.finditer(source))
    if len(matches) != 1:
        raise ValueError(f"Expected a unique {signature}, found {len(matches)}")
    match = matches[0]
    return source[:match.start()] + action(match.group()) + source[match.end():]


def swap(before, after, count=1):
    def action(source):
        if source.count(before) != count:
            raise ValueError(f"Expected {count} instances of {before}")
        return source.replace(before, after)
    return action


def patch(tree):
    directory = Path(tree) / PACKAGE
    helper = directory / "KrTensionSource.smali"
    if helper.exists():
        raise ValueError("KrTensionSource already exists")
    edits = {}

    def replace(owner, signature, transform):
        path = directory / f"{owner}.smali"
        source = edits.get(path)
        if source is None:
            source = path.read_text(encoding="utf-8")
        edits[path] = method(source, signature, transform)

    project = swap(APP + "Kr398g;->run" + SCRIPT, SOURCE + "->runProject" + SCRIPT, 2)
    replace("Kr398g", "launch(ILjava/lang/String;Ljava/util/List;)V", project)
    replace("Projects398k", f"tick(I{APP}Kr398g$State;)V",
            swap(APP + "Kr398g;->run" + SCRIPT, SOURCE + "->runProject" + SCRIPT))

    event = swap(APP + "Kr398g;->run" + SCRIPT, SOURCE + "->runEvent" + SCRIPT, 2)
    replace("KrCalendar398i", f"allow({APP}Event_GameData;)Z",
            lambda text: swap(APP + "Kr398g;->write" + WRITE, SOURCE + "->writeEvent" + WRITE)(event(text)))
    replace("KrCalendar398i", "nativeAllow()Z", event)
    replace("Event_Decision", "executeDecision()V",
            swap(APP + "Flow399g;->decision" + DECISION, SOURCE + "->decision" + DECISION))

    replace("Research", "focusReward" + RULE,
            swap(APP + "CampaignRules;->apply" + RULE, SOURCE + "->focusReward" + RULE))
    replace("CampaignRules", "apply" + RULE, swap(
        "    const/4 v0, 0x0",
        f"    invoke-static {{}}, {SOURCE}->restrictIncrease()Z\n\n    move-result v0",
    ))
    replace("TensionBalance", "scriptOperation(Ljava/lang/String;DIZ)Z", swap(
        r'    const-string p3, "\u5267\u672c\u7d27\u5f20\u5ea6 \u00b7 "',
        f"    invoke-static {{}}, {SOURCE}->label()Ljava/lang/String;\n\n    move-result-object p3",
    ))
    for path, text in edits.items():
        path.write_text(text, encoding="utf-8")
    helper.write_text(HELPER, encoding="utf-8")


if __name__ == "__main__":
    import sys
    patch(sys.argv[1])
