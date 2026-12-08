#!/usr/bin/env python3
"""从 KR 剧本（assets/map/Earth/scenarios/kaissreich/kaissreich，Java 序列化）取真实民族精神，生成说明框回归夹具：
  kr_spirits.txt    每个精神一块（@spirit 开头，key=value 每行一个，字符串里的换行写成 \\n），字段与 CivBonus_GameData 同名；
  kr_spirits.expect 每个精神的期望说明框文案（本脚本按施工单独立实现一遍，与 Java 实现互不引用）。
真实精神全部来自剧本；剧本里没有的情形（军队维护修正、剩余回合、截止年份、未生效、来源、多行描述）用“合成”变体补上，名称带 [合成] 标记。
用法：gen_fixture.py [--check]    （--check 只核对已提交的夹具与重新生成的内容一致）"""

import struct
import sys
from decimal import ROUND_HALF_UP, Decimal
from pathlib import Path

HERE = Path(__file__).resolve().parent
REPO = HERE.parents[1]
sys.path.insert(0, str(REPO / "tools"))
import jser  # noqa: E402

SCENARIO = REPO / "assets/map/Earth/scenarios/kaissreich/kaissreich"
FLOATS = ["fModifier_PopGrowth", "fModifier_EconomyGrowth", "fModifier_IncomeTaxation", "fModifier_IncomeProduction",
          "fModifier_Research", "fModifier_MilitaryUpkeep", "fModifier_AttackBonus", "fModifier_DefenseBonus",
          "fModifier_MovementPoints", "systemConsumerGoods", "systemFactorySpeed", "systemMilitaryOutput",
          "systemSupplyUse", "systemTrainingSpeed", "systemWarSupport", "systemStability", "systemExportShare",
          "systemCapitulationLimit"]
NAMES = ["人口增长", "经济增长", "税收", "生产", "科研", "维护", "进攻", "防御", "移动", "消费品系数", "工厂建造 / 改造",
         "军工装备产出", "部队补给消耗", "训练 / 征兵速度", "战争支持度", "稳定度", "资源出口上限", "投降界限"]
POINTS = {"消费品系数", "战争支持度", "稳定度", "资源出口上限", "投降界限"}
LOWER_BETTER = {"维护", "消费品系数", "部队补给消耗"}
INTS = ["iTurnsLeft", "iEndYear"]
STRS = ["sName", "sTag", "sIconName", "sDescription", "systemSpiritSource"]


def f32(x):
    return struct.unpack("f", struct.pack("f", x))[0]


def pct(value, points):
    v = f32(f32(value) * 100.0)
    text = str(Decimal(v).quantize(Decimal("0.1"), rounding=ROUND_HALF_UP))
    if v == 0:
        text = "0.0"
    return ("+" if v > 0 else "") + text + (" 个百分点" if points else "%")


def tagged(color, text):
    return "#" + color + "/" + text + "%stop"


def expect(s):
    """施工单的版式：标题 / 描述 / 分隔 / 修饰 / 分隔 / 来源·剩余·截止·未生效。"""
    out = [tagged("D9B55A", s["sName"].strip() or "民族精神")]
    for part in s["sDescription"].strip().split("\n"):
        if part.strip():
            out.append(tagged("BFBFBF", part.strip()))
    mods = []
    for key, name in zip(FLOATS, NAMES):
        v = f32(s[key])
        if v == 0:
            continue
        good = (v < 0) if name in LOWER_BETTER else (v > 0)
        mods.append(tagged("6FCF5F" if good else "E0574A", name + " " + pct(v, name in POINTS)))
    state = []
    if s["systemSpiritSource"].strip():
        state.append(tagged("BFBFBF", "来源：" + s["systemSpiritSource"].strip()))
    if s["iTurnsLeft"] > 0:
        state.append(tagged("BFBFBF", "剩余：%d 回合" % s["iTurnsLeft"]))
    if s["iEndYear"] > 0:
        state.append(tagged("BFBFBF", "截止年份：%d" % s["iEndYear"]))
    if s["inactive"]:
        state.append(tagged("F0A030", "暂未生效"))
    sep = tagged("7A6A3E", "-" * 26)
    if mods:
        out += [sep] + mods
    if state:
        out += [sep] + state
    return "\n".join(out)


def load():
    root = jser.load(str(SCENARIO))
    seen, found = set(), []

    def walk(o):
        if id(o) in seen:
            return
        seen.add(id(o))
        if isinstance(o, jser.Obj):
            if o.cls.endswith("Event_Outcome_AddNationalSpirit"):
                f = {k: jser.val(v) for k, v in o.fields.items()}
                found.append(f)
            for v in o.fields.values():
                walk(v)
            for v in o.extra:
                walk(v)
        elif isinstance(o, (list, tuple)):
            for v in o:
                walk(v)

    walk(root)
    uniq = {}
    for f in found:
        uniq.setdefault(f["sTag"], f)
    return [uniq[t] for t in sorted(uniq)]


def record(f, synthetic=None):
    r = {k: float(f.get(k, 0.0) or 0.0) for k in FLOATS}
    for k in INTS:
        r[k] = int(f.get(k, 0) or 0)
    for k in STRS:
        r[k] = f.get(k) or ""
    r["inactive"] = False
    if synthetic:
        r.update(synthetic)
    return r


def pick(spirits):
    def nz(f):
        return [k for k in FLOATS if f.get(k)]

    chosen, used = [], set()

    def take(pred, label):
        for f in spirits:
            if f["sTag"] not in used and pred(f):
                used.add(f["sTag"])
                chosen.append(f)
                return
        raise SystemExit("剧本里找不到：" + label)

    take(lambda f: f["sTag"] == "kr_GER_march_to_april", "三月通往四月（稳定度负 + 移动负）")
    take(lambda f: f["systemConsumerGoods"] and f["systemFactorySpeed"], "消费品系数 + 工厂建造")
    take(lambda f: f["systemSupplyUse"], "部队补给消耗")
    take(lambda f: f["fModifier_Research"] or f["fModifier_PopGrowth"], "科研或人口增长")
    take(lambda f: f["fModifier_DefenseBonus"] and f["fModifier_AttackBonus"], "防御 + 进攻")
    take(lambda f: f["systemWarSupport"] and f["systemTrainingSpeed"], "战争支持度 + 训练速度")
    take(lambda f: f["systemExportShare"], "资源出口上限")
    take(lambda f: f["systemCapitulationLimit"], "投降界限")
    best = max((f for f in spirits if f["sTag"] not in used), key=lambda f: len(nz(f)))
    used.add(best["sTag"])
    chosen.append(best)
    return chosen


def build():
    spirits = load()
    rows = [(record(f), False) for f in pick(spirits)]
    base = rows[0][0]
    rows.append((record(spirits[10], {"sName": "[合成] 军队改革", "sTag": "syn_upkeep_good", "fModifier_MilitaryUpkeep": -0.08,
                                      "fModifier_AttackBonus": 0.05}), True))
    rows.append((record(spirits[11], {"sName": "[合成] 战争疲劳", "sTag": "syn_upkeep_bad", "fModifier_MilitaryUpkeep": 0.12,
                                      "systemStability": -0.05, "iTurnsLeft": 12, "iEndYear": 1942,
                                      "sDescription": "长期战争拖垮了后方。\n第二行说明。",
                                      "systemSpiritSource": "事件：总动员"}), True))
    rows.append((record(spirits[12], {"sName": "[合成] 未生效精神", "sTag": "syn_inactive", "systemSpiritInactive": 1,
                                      "inactive": True, "fModifier_Research": 0.1, "iTurnsLeft": 3}), True))
    rows.append((record(base, {"sName": "[合成] 无修饰精神", "sTag": "syn_plain", "sDescription": "只有说明文字。",
                                "systemStability": 0.0, "fModifier_MovementPoints": 0.0}), True))
    txt, exp = [], []
    for r, syn in rows:
        txt.append("@spirit")
        for k in STRS + INTS + FLOATS:
            txt.append("%s=%s" % (k, r[k].replace("\n", "\\n") if k in STRS else r[k] if k in INTS else repr(f32(r[k]))))
        txt.append("systemSpiritInactive=%s" % ("1" if r["inactive"] else "0"))
        exp.append("@spirit " + r["sTag"] + "\n" + expect(r))
    return "\n".join(txt) + "\n", "\n".join(exp) + "\n"


def main():
    txt, exp = build()
    a, b = HERE / "kr_spirits.txt", HERE / "kr_spirits.expect"
    if "--check" in sys.argv:
        ok = a.read_text(encoding="utf-8") == txt and b.read_text(encoding="utf-8") == exp
        print("夹具与剧本一致" if ok else "夹具已过期，请重新生成")
        sys.exit(0 if ok else 1)
    a.write_text(txt, encoding="utf-8")
    b.write_text(exp, encoding="utf-8")
    print("已生成", a.name, b.name)


if __name__ == "__main__":
    main()
