"""随战局而非宿主对象切换宣称、消息和待保存请求。"""

from patch388 import P, method, once, public_in_package
from v399s6c_army import edit


def world(body):
    # 游戏复用 Game 实例。首个政治与宣称结算仍走原有的初始化及进度还原路径。
    point = f"    invoke-static {{}}, {P}Tempo390;->newWorld()V"
    return once(body, point, point + f"""
    const/4 v0, 0x0
    sput-object v0, {P}Claim359;->session:Ljava/lang/Object;
    sput-object v0, {P}Politics356;->game:Ljava/lang/Object;
    sput v0, {P}Politics356;->seen:I
    sget-object v0, {P}Politics356;->NEWS:Ljava/util/List;
    invoke-interface {{v0}}, Ljava/util/List;->clear()V
    const/high16 v0, -0x80000000
    sput v0, {P}Politics356;->majorTurn:I""")


def loaded(body):
    # 两种读档成功后才消费旧战局的待办。取消和预检失败均不会经过这里。
    point = f"    invoke-static {{p0}}, {P}ScenarioMapFiles;->rememberLoaded({P}Game;)V"
    return once(body, point, point + f"""
    const/4 v0, 0x0
    sput-boolean v0, {P}SaveManager;->saveRequest:Z
    sput v0, {P}SaveManager;->iTurnsSinceLastSave:I""")


def apply(pkg):
    edit(pkg, "Politics356", lambda s: public_in_package(s, ("game", "majorTurn")))
    edit(pkg, "Claim359", lambda s: public_in_package(s, ("session",)))
    edit(pkg, "CampaignSession", lambda s: method(s, "beforeWorldChange()V", world))
    edit(pkg, "Game", lambda s: method(method(s, "applyLegacySave399s(I)V", loaded),
                                       "applySplitSave399s(I)V", loaded))
