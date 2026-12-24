"""Commit editor saves as one recoverable local scenario generation."""

import re
from patch388 import PKG

GAME = f"L{PKG}/"
GENERATION = GAME + "ScenarioGeneration399s;"
INDEX = GAME + "ScenarioIndex399s;"
ROWS = GAME + "ScenarioIndex399s$Rows;"
INFO = GAME + "CFG$Data_Scenario_Info;"
FILE = "Lcom/badlogic/gdx/files/FileHandle;"
BYTES = f"writeBytes({FILE}[BZ)V"
TEXT = f"writeString({FILE}Ljava/lang/String;ZLjava/lang/String;)V"


def once(text, old, new):
    if text.count(old) != 1:
        raise ValueError(f"无法定位唯一的剧本保存补丁点 {old.splitlines()[0]}")
    return text.replace(old, new, 1)


def method(text, signature, transform):
    pattern = re.compile(r"^\.method (?:[^\n]* )?" + re.escape(signature) + r"\n.*?^\.end method$", re.M | re.S)
    matches = list(pattern.finditer(text))
    if len(matches) != 1:
        raise ValueError(f"无法定位唯一的剧本方法 {signature}")
    match = matches[0]
    return text[:match.start()] + transform(match[0]) + text[match.end():]


def bodies(game_body):
    game_body = once(game_body, ".method private final saveScenarioFiles399s()V",
                     ".method final saveScenarioFiles399s()V")
    before = f"{GAME}SaveSafe;->{BYTES}"
    if game_body.count(before) != 8:
        raise ValueError("剧本主体写入分片数量改变")
    game_body = game_body.replace(before, f"{GENERATION}->{BYTES}")
    game_body = once(game_body, f"{GAME}PBBridge;->onScenarioSave()V", f"{GENERATION}->writeBuffs()V")
    body, separator, tail = game_body.partition(f"    invoke-static {{}}, {GAME}ScenarioEvents399s;->updateIndex()V")
    if not separator or f"{GAME}Game_Scenarios;->loadGame_Scenarios(Z)V" not in tail:
        raise ValueError("无法定位剧本提交后的列表刷新")
    return body + "    return-void\n.end method"


def patch_game(text):
    save = f""".method final saveScenarioResult399s()Z
    .locals 1

    invoke-static {{p0}}, {GENERATION}->save({GAME}Game;)Z

    move-result v0

    return v0
.end method"""
    text = method(text, "saveScenarioResult399s()Z", lambda original: save)
    text = method(text, "saveScenarioFiles399s()V", bodies)
    return method(text, "saveScenario_Info()V", lambda body: once(
        body, f"{GAME}SaveSafe;->{TEXT}",
        f"{GENERATION}->writeText({FILE}Ljava/lang/String;ZLjava/lang/String;)V"))


def patch_events(text):
    return method(text, "write()V", lambda body: once(body, f"{GAME}SaveSafe;->{BYTES}", f"{GENERATION}->{BYTES}"))


def patch_buffs(text):
    # The full editor save calls writeBuffs() directly, which propagates the actual error.
    # The standalone Buff editor keeps its boolean result and uses SaveSafe for its single file.
    text = once(text, ".field private static sLoadedTag:Ljava/lang/String;",
                ".field static sLoadedTag:Ljava/lang/String;")
    def write(body):
        begin = "    new-instance v4, Ljava/lang/StringBuilder;"
        end = "    :try_end_58"
        head, separator, old = body.partition(begin)
        discard, end_token, tail = old.partition(end)
        if not separator or not end_token or "->renameTo(Ljava/io/File;)Z" not in discard:
            raise ValueError("找不到单独保存 Buff 的写入")
        single = f"""    const/4 v0, 0x0

    invoke-static {{v3, v2, v0}}, {GENERATION}->writeSingleBuff({FILE}[BZ)V

    const/4 v0, 0x1

    return v0
"""
        return head + single + end_token + tail
    return method(text, "saveSelectionIdentity()Z", write)


def patch_index(text):
    anchor = f"    invoke-static {{v1}}, {INDEX}->bundledTags(Ljava/lang/String;)Ljava/util/Set;"
    text = method(text, f"read(){ROWS}", lambda body: once(body, anchor,
        f"    invoke-static {{v1}}, {GENERATION}->recover(Ljava/lang/String;)V\n\n" + anchor))
    def row(body):
        registers = re.search(r"    \.registers \d+\n", body)
        if registers is None:
            raise ValueError("找不到剧本目录条目寄存器")
        guard = f"""
    invoke-static {{p0, p1, p2}}, {GENERATION}->allowRow(Ljava/lang/String;Ljava/lang/String;Z)Z

    move-result v0

    if-nez v0, :validated_generation

    const/4 v0, 0x0

    return-object v0

    :validated_generation
"""
        return body[:registers.end()] + guard + body[registers.end():]
    text = method(text, f"row(Ljava/lang/String;Ljava/lang/String;ZZ){GAME}ScenarioIndex399s$Row;", row)
    def writer(body):
        registered = once(body,
                ".method static declared-synchronized updateIndex()V\n    .registers 5",
                ".method static declared-synchronized registerIndex(Ljava/lang/String;Ljava/lang/String;)V\n    .registers 7")
        original = f"""    invoke-static {{}}, {INDEX}->directory()Ljava/lang/String;

    move-result-object v2

    .line 100
    sget-object v3, {GAME}CFG;->CREATE_SCENARIO_GAME_DATA_TAG:Ljava/lang/String;"""
        registered = once(registered, original, "    move-object v2, p0\n\n    move-object v3, p1")
        bridge = f""".method static updateIndex()V
    .locals 2

    invoke-static {{}}, {INDEX}->directory()Ljava/lang/String;

    move-result-object v0

    sget-object v1, {GAME}CFG;->CREATE_SCENARIO_GAME_DATA_TAG:Ljava/lang/String;

    invoke-static {{v0, v1}}, {INDEX}->registerIndex(Ljava/lang/String;Ljava/lang/String;)V

    return-void
.end method"""
        return bridge + "\n\n" + registered
    text = method(text, "updateIndex()V", writer)
    def read_info(body):
        split = "    :goto_34\n"
        head, token, tail = body.partition(split)
        if not token or "Lcom/badlogic/gdx/utils/Json;->fromJson" not in tail:
            raise ValueError("无法定位元数据共享解析入口")
        call = f"""    invoke-static {{p0, p1}}, {INDEX}->readInfoFile(Ljava/lang/String;{FILE}){INFO}

    move-result-object p0

    return-object p0
.end method"""
        parser = f""".method static readInfoFile(Ljava/lang/String;{FILE}){INFO}
    .registers 6

    .annotation system Ldalvik/annotation/Throws;
        value = {{
            Ljava/io/IOException;
        }}
    .end annotation

"""
        # Keep the third original parameter register as a scratch register.
        tail = re.sub(r"\bp([012])\b", lambda reg: "v" + str(int(reg[1]) + 3), tail)
        tail = tail.replace("v3", "p0").replace("v4", "p1").replace("v5", "v3")
        return head + token + call + "\n\n" + parser + tail
    return method(text, f"readInfo(Ljava/lang/String;Ljava/lang/String;Z){INFO}", read_info)


def patch(tree):
    package = tree / PKG
    for name, transform in (("Game", patch_game), ("ScenarioEvents399s", patch_events),
                            ("PBManager", patch_buffs), ("ScenarioIndex399s", patch_index)):
        path = package / (name + ".smali")
        path.write_text(transform(path.read_text(encoding="utf-8")), encoding="utf-8")
