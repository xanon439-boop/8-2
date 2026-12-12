"""逐项断言多模块回放的结果，不以探针未抛异常代替验收。"""
from pathlib import Path
import sys


def check(root):
    tests = [
        ("art", "raw=215 percent=21.5% rendered=21.5% filled=65/300", "raw=1000 percent=100% rendered=100%"),
        ("diplomacy", "20→15", "15→10"),
        ("diplomacy", "缺口未知，按钮可用=false，两国正在交战", "没有对方的精确情报"),
        ("diplomacy", "实际转出=0.0，剩余选择=5", "实际转出=0.5，剩余选择=4", "2.5 件装备，未送达 4.5 件"),
        ("diplomacy", "志愿军首次点召回：实际业务调用=[]", "确认后：已召回 1 个师"),
        ("reload-art", "internal map/Earth/scenarios/test/test_C", "local map/Earth/scenarios/test/test_C", "owner=Colony second=Occupy shares=0.7/0.3"),
        ("scenario-art", "after undo owner=1 serialized _C records=1 civ=1 type=CoreArea share=0.7 civ=2 type=Colony share=0.3"),
        ("scenario-art", "undo=true still changed=0", "dual stroke fill undo redo OK 3000", "whole stroke eviction and redo branch OK"),
        ("scenario-art", "new scenario B redo=false overwritten provinces=0", "B after undo owner=3 serialized _C records=0"),
        ("scenario-art", "batch exact serialized bytes, order, types and turn IDs OK", "original empty records preserved OK"),
        ("dip-art", "room=0.0 senderBefore=100 senderArrayAfter=100.0", "room=0.5 senderBefore=100 senderArrayAfter=99.5"),
        ("dip-art", "receiverRoom=0.0 senderLoss=0.0 receiverGain=0.0 lastCaptured=0.0", "receiverRoom=0.5 senderLoss=0.5 receiverGain=0.5 lastCaptured=0.5"),
        ("dip-art", "originalExpiry=200 afterTreaty={2=200} saved={2=200}", "originalExpiry=1000000 afterTreaty={2=1000000}"),
        ("trade-art", "gap=30 expectedLots=4 menu=[按缺口预订 4 批", "gap=60 expectedLots=8 menu=[按缺口预订 8 批", "confirm=每回合预订 8 批", "120 comparisons to purchaseGap"),
        ("layout-art", "PartyPanel399s9 n=20", "SpiritPanel399s9 n=20", "clickable=true selectedAfterTap=19"),
        ("spirit", "mirror=null KR.idea=1.0", "turns=5 support=", "mirror=1.0 KR.idea=1.0", "2 turns later count=0", "mirror=1.0 KR.idea=0.0"),
        ("art", *[panel + "Panel399s9 Android BACK down=true up=true modalStillOpen=false visible=false" for panel in ("Spirit","Party","Intel")]),
        ("art", "PartyPanel399s9 dragOwnerAfterCancel=-1 nextDown=0", "SpiritPanel399s9 dragOwnerAfterCancel=-1 nextDown=0", "PauseProbe"),
        ("shortcuts", "parties=false -> openConscriptionLaw", "parties=true -> openConscriptionLaw", "PASS MenuManager.openConscriptionLaw"),
        ("shortcuts", "fixture=0 clickable=false", "暂无政党数据", "fixture=3 clickable=true"),
        ("shortcuts", "他国精确情报", "本国实时统计数据", "估算误差", "暂无可靠情报"),
        ("art", "key=111 down=true up=true detailOpen=false", "key=131 down=false up=false detailOpen=true"),
        ("laws", "cool=冷却还剩 12 回合", "cool=冷却还剩 23 回合", "cool=冷却还剩 1 回合", "cool=无冷却", "PASS LawRuleProbe"),
        ("diplomacy", "显示=已选 2200000000 件，可赠送=true，可清零=true"),
        ("layout-art", "inactive=true", "title=生效 0/1 duration=暂未生效"),
        ("spirit", "截至 1936 年 after New Year count=0", "剩余 9999 回合", "永久生效"),
        ("layout-art", "维护 -12.0%", "9bce82ff, 9bce82ff, f48472ff, f48472ff"),
        ("trade-art", "limit=本单已暂停 text=实到 16", "limit=本单已暂停 text=实到 24", "limit=null text=实到 16"),
        ("trade-art", "target=16 deficit=16 factories=0", "现：民工用尽", "target=0 deficit=0", "现：缺口已满"),
        ("army", "进攻 +23.8% 防御 +15%", "进攻 +26.4% 防御 +15%", "防御 +2%"),
        ("army", "请先卸任集团军群元帅 row.usable=false op.enabled=false", "PASS PP + marshal cache, exact price and reappointment"),
        ("art", "badge=3/7天", "badge=6/7天", "badge=33/35天", "badge=42/42天", "badge=1/12回合"),
        ("art", "release outside order=0 PASS", "release outside order=1 PASS", "after modal close contacts=0", "next single finger DOWN contacts=1"),
    ]
    for index, (log, *patterns) in enumerate(tests):
        number = "P1-%02d" % (index + 1) if index < 16 else "P2-%02d" % (index - 15)
        output = (root / (log + ".log")).read_text(encoding="utf-8")
        missing = [p for p in patterns if p not in output]
        if missing or not output.rstrip().endswith("EXIT 0"):
            raise AssertionError((number, log, missing))
        print("PASS", number, log)
    if len(tests) != 33:
        raise AssertionError("incomplete checklist")


if __name__ == "__main__":
    check(Path(sys.argv[1]))
