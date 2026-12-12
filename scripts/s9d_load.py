"""在切换战局前检查存档的内层状态，统一回放与续存的分片编号。"""

from patch388 import P, cut, method, once
from v399s6c_army import edit

HANDLE = "Lcom/badlogic/gdx/files/FileHandle;"
READ = P + "CampaignSaveRead399s;"
CHECK = P + "CampaignLoad399s9d;"


def prepare(body):
    # v3 是原 catch 写入 lastLoadFailed 的 true，不复用该寄存器。
    body = cut(body, '    const-string v0, "_1"', '    .line 0')
    body = cut(body, '    if-nez p2, :cond_a0\n\n    .line 38', '    invoke-direct {p2, p1, v1, v0}', f"""    invoke-static {{v2, v4}}, {READ}->file(Ljava/lang/String;Z){HANDLE}
    move-result-object v1
    invoke-static {{v1, p1, p2}}, {CHECK}->split({HANDLE}Ljava/lang/String;Z)Z
    move-result v0
    new-instance p2, {READ}
""")
    point = f"    invoke-static {{v0, v1, v2}}, {P}CampaignChecks399s9b;->validate(Ljava/util/Map;Ljava/lang/String;Z)V"
    return once(body, point, point + f"""
    iget-object v4, p2, {READ}->root:{HANDLE}
    invoke-static {{v0, v1, v2, v4}}, {CHECK}->validate(Ljava/util/Map;Ljava/lang/String;Z{HANDLE})V""")


def playback(body):
    # 索引和目录由同一个方法核对。早期从 1 起的连续分片需跳过不存在的第 0 片。
    return cut(body, "    :goto_162\n", "    :goto_16e\n", f"""    :goto_162
    invoke-static {{v2}}, {CHECK}->nextFrame({HANDLE})I
    move-result v3
    if-eqz v3, :cond_207
    invoke-static {{v2}}, {CHECK}->firstFrame({HANDLE})I
    move-result v1
    move v2, v3

""")


def apply(pkg):
    edit(pkg, "CampaignSaveRead399s", lambda s: method(s, f"prepare({P}Game;IZ){READ}", prepare))
    edit(pkg, "SaveStore399s", lambda s: method(s, f"nextTimelapse({HANDLE})I",
        lambda body: cut(body, "    .line 142\n", ".end method", f"""    invoke-static {{p0}}, {CHECK}->nextFrame({HANDLE})I
    move-result p0
    return p0
""")))
    edit(pkg, "TimelapseManager", lambda s: method(s, "buildTimeline()V", playback))
