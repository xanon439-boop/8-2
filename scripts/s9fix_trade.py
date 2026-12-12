"""P1-14 高级贸易订量与确认共用扣除法定预留后的缺口。"""

P = "Lage/of/civilizations2/jakowski/lukasz/"


def apply(root):
    path = root / "CampaignTrade$Desk.smali"
    text = path.read_text(encoding="utf-8")
    for signature, first, after, extra in (
        ("private quantity", 2140, 2142, ""),
        ("edit", 2123, 2126, "    const-wide/16 p1, 0x0\n\n"),
    ):
        method = text.index(f".method {signature}(ILjava/lang/String;Ljava/lang/Runnable;)V")
        end = text.index(".end method", method)
        start = text.index(f"    .line {first}\n", method, end)
        stop = text.index(f"    .line {after}\n", start, end)
        old = text[start:stop]
        if old.count("->domestic:[I") != 1 or old.count("->queued(ILjava/lang/String;)I") != 1:
            raise ValueError(f"CampaignTrade$Desk.{signature} 订量公式与基线不符")
        # quantity 的 v13 在后面的用量说明里仍会读取，保留它的初始化。
        text = (text[:start] + f"    .line {first}\n"
                f"    invoke-static/range {{p0 .. p2}}, {P}TradeLimit400s6f;->gap({P}CampaignTrade$Desk;ILjava/lang/String;)J\n\n"
                "    move-result-wide v0\n\n" + extra + text[stop:])

    # 同一卖方的预计到货可能包含自动补单，只扣其已启用的手动批数，且不超过实际可交付量。
    start = text.index(".method queued(ILjava/lang/String;)I")
    end = text.index(".end method", start)
    body = text[start:end]
    for old, new in (
        ("    .registers 10", "    .registers 11"),
        ("    invoke-static {v4}, Ljava/lang/Integer;->valueOf(I)Ljava/lang/Integer;",
         """    const/16 v7, 0x270f
    invoke-static {v5, v7}, Ljava/lang/Math;->min(II)I
    move-result v7
    mul-int/lit8 v7, v7, 0x8

    invoke-static {v4}, Ljava/lang/Integer;->valueOf(I)Ljava/lang/Integer;"""),
        ("    add-int/2addr v2, v3", """    invoke-static {v3, v7}, Ljava/lang/Math;->min(II)I
    move-result v3
    add-int/2addr v2, v3"""),
    ):
        if body.count(old) != 1:
            raise ValueError(f"CampaignTrade$Desk.queued 指令与基线不符 {old}")
        body = body.replace(old, new)
    path.write_text(text[:start] + body + text[end:], encoding="utf-8")
