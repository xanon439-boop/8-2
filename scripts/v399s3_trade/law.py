"""把贸易法的政治点、资格与加成接到实际的回合结算。"""

from patch388 import P, method, once
from .market import replace_body

LAW = P + "Law341;"
RULE = P + "TradeLaw399s;->"
CIV = P + "Civilization;"
GAME = P + "Game;"


def laws(text):
    text = once(text, ".field static final COOLDOWN:I = 0xa", ".field static final COOLDOWN:I = 0x0")
    def factors(body):
        # 只替换贸易法数组，后面的占领法仍用原表。
        old = ("        0x0\n        0x3fa999999999999aL    # 0.05\n"
               "        -0x4056666666666666L    # -0.05\n        -0x4046666666666666L    # -0.1")
        new = ("        0x3fb999999999999aL    # 0.1\n        0x3fc3333333333333L    # 0.15\n"
               "        0x3fa999999999999aL    # 0.05\n        0x0")
        body = once(body, old, new)
        return once(body, "        0x0\n        0x3fa999999999999aL    # 0.05\n"
                    "        -0x405b851eb851eb85L    # -0.04\n        -0x4056666666666666L    # -0.05",
                    "        0x3fa999999999999aL    # 0.05\n        0x3fb999999999999aL    # 0.1\n"
                    "        0x3f847ae147ae147bL    # 0.01\n        0x0")
    text = method(text, "<clinit>()V", factors)
    old = f"    invoke-static {{p0}}, {P}EventData;->civ(I){CIV}"
    text = method(text, "exportShareFor(II)D", lambda b: once(b, old,
        f"    sget-object v0, {P}CFG;->game:{GAME}\n\n    invoke-virtual {{v0, p0}}, {GAME}->getCiv(I){CIV}"))
    text = replace_body(text, "cooldown(I)I", "    .registers 1\n\n    const/4 p0, 0x0\n\n    return p0")
    text = replace_body(text, "setTrade(II)V",
        f"    .registers 2\n\n    invoke-static {{p0, p1}}, {RULE}enact(II)Z\n\n    return-void")
    def ai(body):
        # 选法条件只在颁布时检查，已经实行的法案不随载入或停战被免费改写。
        start = body.index("    .line 149\n")
        end = body.index("    .line 155\n", start)
        body = body[:start] + "    goto/16 :goto_113\n\n" + body[end:]
        start = body.index("    iget v9, v8, " + P + "IndustryRules$Country;->tradeLaw341:I")
        end = body.index("    :cond_7d\n", start)
        return body[:start] + f"    invoke-static {{v4, v6}}, {LAW}->setTrade(II)V\n\n" + body[end:]
    text = method(text, f"ai({GAME})V", ai)
    return replace_body(text, "tradeMenu(ILjava/lang/Runnable;)V", f"""    .registers 6

    invoke-static {{p0}}, {RULE}rows(I)Ljava/util/List;
    move-result-object v0

    new-instance v1, {P}Law341$1;
    invoke-direct {{v1, p0, p1}}, {P}Law341$1;-><init>(ILjava/lang/Runnable;)V

    const-string v2, "贸易法"
    invoke-static {{v2, v0, v1, p1}}, {P}OrderMenu;->show(Ljava/lang/String;Ljava/util/List;{P}OrderMenu$Pick;Ljava/lang/Runnable;)V
    return-void""")


def picker(text):
    for field in ("val$cd", "val$cur"):
        text = once(text, ".field final synthetic " + field + ":I\n\n", "")
    text = replace_body(text, "<init>(IIILjava/lang/Runnable;)V", f"""    .registers 3

    invoke-direct {{p0}}, Ljava/lang/Object;-><init>()V
    iput p1, p0, {P}Law341$1;->val$civ:I
    iput-object p2, p0, {P}Law341$1;->val$back:Ljava/lang/Runnable;
    return-void""")
    text = once(text, "constructor <init>(IIILjava/lang/Runnable;)V", "constructor <init>(ILjava/lang/Runnable;)V")
    return replace_body(text, "choose(I)V", f"""    .registers 4

    iget v0, p0, {P}Law341$1;->val$civ:I
    iget-object v1, p0, {P}Law341$1;->val$back:Ljava/lang/Runnable;
    invoke-static {{v0, p1, v1}}, {RULE}choose(IILjava/lang/Runnable;)V
    return-void""")


def multiply_output(text, signature, registers, result):
    def change(body):
        # p0 在军工计算末段会被重用，故在入口捕获当期法案倍率。
        body = once(body, f"    .registers {registers}\n",
            f"    .registers {registers + 2}\n\n    invoke-static {{p0}}, {LAW}->factoryBonus(I)D\n"
            f"    move-result-wide v{registers - 1}\n")
        return once(body, f"    return-wide {result}\n",
            f"    mul-double/2addr {result}, v{registers - 1}\n    return-wide {result}\n")
    return method(text, signature, change)


def occupation(text):
    return method(text, f"factory({P}IndustryRules$Site;I)D", lambda b: once(b,
        f"    invoke-static {{p1}}, {LAW}->factoryBonus(I)D\n\n    move-result-wide v0",
        "    const-wide/high16 v0, 0x3ff0000000000000L    # 1.0"))


def embargo(text):
    text = once(text, ".field static final EMBARGO_PP:I = 0x19", ".field static final EMBARGO_PP:I = 0x32")

    def ai(body):
        # spare 接受界面点数，PoliticalPower.spend 接受以 0.1 点计的整数。
        body = once(body, "const/16 v0, 0x19", "const/16 v0, 0x32")
        return once(body, "const/16 p0, 0xfa", "const/16 p0, 0x1f4")

    def row(body):
        body = once(body, "const/16 v1, 0xfa", "const/16 v1, 0x1f4")
        if body.count("25") != 3:
            raise ValueError("禁运提示的三处费用与原版不符")
        return body.replace("25", "50")

    text = method(text, f"aiEmbargo({GAME}I{P}IndustryRules$Country;)Z", ai)
    return method(text, f"embargoRow({P}Dip345$Builder;II)V", row)


def apply(root):
    patches = {"Law341": laws, "Law341$1": picker, "Occ340": occupation,
               "Dip345": embargo, "Dip345$10": lambda s: method(s, "run()V", lambda b: once(
                   b, "const/16 v2, 0xfa", "const/16 v2, 0x1f4")),
               "Equipment": lambda s: multiply_output(s, "productionFactor(I)D", 13, "v1"),
               "IndustryRules": lambda s: multiply_output(s, "factorySpeed(I)D", 8, "v0"),
               "ProductionDesk": lambda s: multiply_output(s, "output(I)D", 7, "v0")}
    for name, patch in patches.items():
        path = root / (name + ".smali")
        path.write_text(patch(path.read_text(encoding="utf-8")), encoding="utf-8")
