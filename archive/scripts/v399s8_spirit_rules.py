"""v399s8 补丁：修复事件添加/删除民族精神的 7 个问题（P1 到 P8，见 tests/v399s8）。

新增类（src/v399s8-spirit-rules，状态只放静态变量，不新增任何存档字段，已有类不新增、不删除字段）：
  SpiritOps400s8（按名/按标签删除）、KrSpirit400s8（KR 脚本事件的加/删精神）、KrIdeas400s8（剧本侧精神定义表）。
smali 补丁（每个锚点必须恰好匹配 1 次，否则抛出 ValueError）：
 1. SpiritRules.addBeforeMarket399s（P1）：
    只有 SpiritRules.pending 是 Event_Outcome_AddNationalSpirit 时才从 pending 复制 stat*/system*/规则/组；
    其它结果（或没有 pending）保留调用方已写好的值，规则按 0..3 夹取、组去空白，未设置时规则 0、组空；
 2. SpiritRules.removeName（P5）：整个方法换成 SpiritOps400s8.removeName（支持 "tag:" 前缀，找不到写日志）；
 3. Kr398g.spirit（P2、P3、P4、P6）：整个方法换成 KrSpirit400s8.apply；
 4. ScenarioContent398j.get（P2）：krContent398j 为空时先问 KrIdeas400s8.fallback()，没有再回到原来的空配置字符串；
 5. EventEditorUi$Editor.removeFields（P5）：“精确名称”的说明文字补充 tag: 写法。
不改 SpiritRules.detail、MenuManager.showNationalSpirits/showNationalSpiritDetail、Civilization.removeNationalSpirit 签名。
P7（同回合添加的计时边界）与 P8（statEffects 不乘 elapsed）经核实不需要改 DEX，见 tests/v399s8 的说明与夹具。
"""

from patch388 import P, method
from v399s6c_army import edit
from v399s7_spirit import once, replace_body

SOURCES = tuple("src/v399s8-spirit-rules/" + name for name in (
    "SpiritOps400s8.java",
    "KrSpirit400s8.java",
    "KrIdeas400s8.java",
))

RULES = P + "SpiritRules;"
ADD = P + "Event_Outcome_AddNationalSpirit;"
BONUS = P + "CivBonus_GameData;"
CIV = P + "Civilization;"
OPS = P + "SpiritOps400s8;->"
KR = P + "KrSpirit400s8;->"
IDEAS = P + "KrIdeas400s8;->"

ADD_SIG = "addBeforeMarket399s(" + CIV + BONUS + ")Z"
REMOVE_NAME_SIG = "removeName(" + CIV + "Ljava/lang/String;)V"
SPIRIT_SIG = "spirit(ILjava/lang/String;IZ)V"
CONTENT_SIG = "get()Ljava/lang/String;"
REMOVE_FIELDS_SIG = "removeFields()V"

PENDING = f"    sget-object v1, {RULES}->pending:{P}Event_Outcome;\n\n"
OLD_HINT = "\\u5fc5\\u987b\\u4e0e\\u5f85\\u79fb\\u9664\\u6c11\\u65cf\\u7cbe\\u795e\\u7684\\u540d\\u79f0\\u5b8c\\u5168\\u4e00\\u81f4"
# 必须与待移除民族精神的名称完全一致；以 tag: 开头则按标签精确删除（如 tag:kr_RUS_popular_anger）
NEW_HINT = ("\\u5fc5\\u987b\\u4e0e\\u5f85\\u79fb\\u9664\\u6c11\\u65cf\\u7cbe\\u795e\\u7684\\u540d\\u79f0\\u5b8c\\u5168\\u4e00\\u81f4"
            "\\uff1b\\u4ee5 tag: \\u5f00\\u5934\\u5219\\u6309\\u6807\\u7b7e\\u7cbe\\u786e\\u5220\\u9664"
            "\\uff08\\u5982 tag:kr_RUS_popular_anger\\uff09")


def replace_once(body, old, new, label):
    if body.count(old) != 1:
        raise ValueError(label + " 中找不到唯一的锚点")
    return body.replace(old, new, 1)


def add_before_market(source):
    def change(body):
        # 复制 stat*/system* 数值：只对原生“添加民族精神”结果执行。
        body = replace_once(
            body,
            PENDING + "    if-eqz v1, :cond_4c\n",
            PENDING + f"    instance-of v3, v1, {ADD}\n\n    if-eqz v3, :cond_4c\n",
            "SpiritRules.addBeforeMarket399s 数值复制")
        # 规则：非添加结果保留调用方设置的规则，按 0..3 夹取。
        body = replace_once(
            body,
            "    if-nez v1, :cond_62\n\n    const/4 v1, 0x0\n\n    goto :goto_6e\n",
            f"    instance-of v3, v1, {ADD}\n\n    if-nez v3, :cond_62\n\n"
            f"    iget v1, p1, {BONUS}->systemSpiritRule:I\n\n"
            "    invoke-static {v2, v1}, Ljava/lang/Math;->min(II)I\n\n    move-result v1\n\n"
            "    invoke-static {v0, v1}, Ljava/lang/Math;->max(II)I\n\n    move-result v1\n\n"
            "    goto :goto_6e\n",
            "SpiritRules.addBeforeMarket399s 规则")
        # 组：非添加结果保留调用方设置的组（去空白，空为空串）。
        body = replace_once(
            body,
            "    if-nez v1, :cond_77\n\n    const-string v1, \"\"\n\n    goto :goto_83\n",
            f"    instance-of v3, v1, {ADD}\n\n    if-nez v3, :cond_77\n\n"
            f"    iget-object v1, p1, {BONUS}->systemSpiritGroup:Ljava/lang/String;\n\n"
            f"    invoke-static {{v1}}, {RULES}->text(Ljava/lang/String;)Ljava/lang/String;\n\n"
            "    move-result-object v1\n\n"
            "    invoke-virtual {v1}, Ljava/lang/String;->trim()Ljava/lang/String;\n\n"
            "    move-result-object v1\n\n    goto :goto_83\n",
            "SpiritRules.addBeforeMarket399s 组")
        return body

    return method(source, ADD_SIG, change)


def remove_name(source):
    def change(body):
        once(body, r"invoke-static \{p0, v1\}, " + RULES + r"->remove\(", "SpiritRules.removeName")
        return replace_body(body, 2, [
            f"invoke-static {{p0, p1}}, {OPS}removeName({CIV}Ljava/lang/String;)V",
            "return-void",
        ])

    return method(source, REMOVE_NAME_SIG, change)


def kr_spirit(source):
    def change(body):
        once(body, r'const-string v2, "kr171g/"', "Kr398g.spirit")
        return replace_body(body, 4, [
            f"invoke-static {{p0, p1, p2, p3}}, {KR}apply(ILjava/lang/String;IZ)V",
            "return-void",
        ])

    return method(source, SPIRIT_SIG, change)


def content_get(source):
    def change(body):
        old = "    :cond_1e\n    const-string v0, \"{\\\"spec\\\":{},\\\"ideas\\\":{},"
        if body.count(old) != 1:
            raise ValueError("ScenarioContent398j.get 中找不到唯一的空配置锚点")
        body = body.replace(
            old,
            f"    :cond_1e\n    invoke-static {{}}, {IDEAS}fallback()Ljava/lang/String;\n\n"
            "    move-result-object v0\n\n    if-nez v0, :ideas_found_400s8\n\n"
            "    const-string v0, \"{\\\"spec\\\":{},\\\"ideas\\\":{},", 1)
        return replace_once(body, "\n\n    return-object v0\n.end method",
                            "\n\n    :ideas_found_400s8\n    return-object v0\n.end method", "ScenarioContent398j.get 返回")

    return method(source, CONTENT_SIG, change)


def remove_fields(source):
    def change(body):
        return replace_once(body, 'const-string v2, "' + OLD_HINT + '"', 'const-string v2, "' + NEW_HINT + '"',
                            "EventEditorUi$Editor.removeFields")

    return method(source, REMOVE_FIELDS_SIG, change)


def apply(tree, sources=None):
    root = tree / "age/of/civilizations2/jakowski/lukasz"
    edit(root, "SpiritRules", add_before_market)
    edit(root, "SpiritRules", remove_name)
    edit(root, "Kr398g", kr_spirit)
    edit(root, "ScenarioContent398j", content_get)
    edit(root, "EventEditorUi$Editor", remove_fields)
