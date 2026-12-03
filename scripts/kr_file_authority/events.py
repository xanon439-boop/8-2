"""Keep scenario event definitions in the selected scenario's event fragment."""

from pathlib import Path

from v399s3_critical.scenario import GAME, method, once


RECOVERED_CLASSES = ("Source399f", "Source399g", "Recovered399f", "Recovered399g", "Upgrade399g")
EVENT_DATA = GAME + "Events_GameData;"
HOOKS = Path(__file__).resolve().with_name("event_tools")


def patch_editor(text):
    def edit(body):
        upgrades = (f"    invoke-static {{v0}}, {GAME}Results399f;->upgrade({EVENT_DATA})V\n\n"
                    f"    invoke-static {{v0}}, {GAME}Upgrade399g;->apply({EVENT_DATA})V\n\n")
        body = once(body, upgrades + "    return-void", "    return-void")
        return once(body, "\n" + upgrades.rstrip("\n") + "\n    :try_end_31", "    :try_end_31")

    return method(text, "editor()V", edit)


def patch_research(text):
    old = f"""    if-eqz p0, :cond_1a1

    invoke-static {{}}, {GAME}Calendar398k;->official()Z

    move-result v0

    if-nez v0, :cond_a

    goto/16 :goto_1a1
"""
    return method(text, "extend(Ljava/util/List;)Ljava/util/List;", lambda body: once(
        body, old, "    if-eqz p0, :cond_1a1\n"))


def patch_flow(text):
    def tick(body):
        start = "    .line 87\n"
        finish = "    .line 90\n"
        head, begin, rest = body.partition(start)
        old, end, tail = rest.partition(finish)
        if not begin or not end or "KrCalendar398i;->plan" not in old:
            raise ValueError("无法定位到期任务的事件计划")
        return head + f"""    invoke-static {{p0, v2, v0}}, {GAME}Flow399g;->completeMission(ILjava/lang/String;I)V

""" + end + tail

    helper = (HOOKS / "Flow399g.completeMission.smali").read_text(encoding="utf-8")
    return method(text, "tick(I)V", tick).rstrip() + "\n\n" + helper


def patch_leaders(text):
    def remember(body):
        loop = "    .line 93\n    :goto_36\n"
        _, separator, tail = body.partition(loop)
        if not separator or "->book(" not in tail:
            raise ValueError("无法定位事件党派人选的保存循环")
        return f""".method static remember(ILjava/lang/String;)V
    .registers 7

    invoke-static {{p1}}, {GAME}Leaders399h;->rememberParties(Ljava/lang/String;)Ljava/lang/String;

    move-result-object v0

    if-eqz v0, :cond_3d

""" + loop + tail

    helper = (HOOKS / "Leaders399h.rememberParties.smali").read_text(encoding="utf-8")
    return method(text, "remember(ILjava/lang/String;)V", remember).rstrip() + "\n\n" + helper


def apply(root):
    transforms = (
        ("Record399e", patch_editor),
        ("Results399f", lambda text: method(text, f"upgrade({EVENT_DATA})V", lambda _: "")),
        ("Flow399g", patch_flow),
        ("Leaders399h", patch_leaders),
        ("Calendar398k", lambda text: method(text, "official()Z", lambda _: "")),
        ("GuardResearch398n", patch_research),
    )
    patches = []
    for name, transform in transforms:
        source = root / (name + ".smali")
        patches.append((source, transform(source.read_text(encoding="utf-8"))))
    retired = [root / (name + ".smali") for name in RECOVERED_CLASSES]
    for source in retired:
        if not source.is_file():
            raise ValueError(f"缺少待迁出事件数据类 {source.name}")
    for file, contents in patches:
        file.write_text(contents, encoding="utf-8")
    for source in retired:
        source.unlink()
