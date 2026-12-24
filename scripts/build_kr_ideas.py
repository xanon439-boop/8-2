#!/usr/bin/env python3
"""生成 KR 脚本事件用的民族精神定义表（kaissreich_CONTENT.json 的 "ideas" 段），输出确定、可重复。

背景：KR 脚本事件效果 ["idea", id, 天数] 由 Kr398g.spirit 在定义表里按 id 查数值；发行包里没有这张表，
所以事件加精神全部静默无效。本脚本只写“有可靠数据”的条目：
  - 可由开局 Event_Outcome_AddNationalSpirit（标签 kr_<id>）直接映射的 id，用其现有数值（float32 取 6 位有效数字）；
  - 其余事件引用的 id 找不到可靠修饰数据，不编造，列入“缺定义”清单，不收录进表。
条目格式（沿用 Kr398g.spirit 读取的 [名称, 数值表]）：
  "<id>": ["中文名", {"stability":..,"support":..,"construction":..,"output":..,"goods":..,"supply":..,
                       "training":..,"surrender":..,"attack":..,"defense":..,"research":..,["group": "<基名>"]}]
映射（与 Kr398g.spirit 相反）：systemStability->stability，systemWarSupport->support，systemFactorySpeed->construction，
systemMilitaryOutput->output，systemConsumerGoods->goods，systemSupplyUse->supply，systemTrainingSpeed->training（取负），
systemCapitulationLimit->surrender，fModifier_AttackBonus->attack，fModifier_DefenseBonus->defense，fModifier_Research->research。
开局精神还带有 DEX 表无法表达的字段（statAura/statEffects/statWhen、其余 fModifier、systemExportShare）时，条目照收，
但写进“部分缺失”清单提示。升级链（P4）：事件里同一基名（去掉末尾 _数字）出现不同等级的 id 视为梯子，
表内属于梯子的条目加 "group": 基名；叠加型（id 不以 _数字 结尾，如 RUS_vst_party_*_idea）不分组。

用法：
  build_kr_ideas.py --write            把 "ideas" 段写入 kaissreich_CONTENT.json（保留已有的 focuses 等键）
  build_kr_ideas.py --check            核对 CONTENT.json 里的 ideas 与本脚本生成结果一致（不一致退出 1）
  build_kr_ideas.py --missing 文件     另把缺定义清单写入该文件
事件导入校验：event_ideas_report(...) 供 scripts/kr_file_authority/event_import.py 调用：事件里所有 add 的 id 必须在表里，否则列出。
"""

import argparse
from collections import defaultdict
import json
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[1]
SCENARIO = ROOT / "assets/map/Earth/scenarios/kaissreich"
CONTENT = SCENARIO / "kaissreich_CONTENT.json"
ARCHIVES = SCENARIO / "events"
ARCHIVE_FILES = ("kaissreich_KR399f.json", "kaissreich_KR399g.json")
LADDER = re.compile(r"^(.*)_(\d+)$")

# 表内键 -> (CivBonus_GameData 字段, 是否取负)
MAP = (
    ("stability", "systemStability", False),
    ("support", "systemWarSupport", False),
    ("construction", "systemFactorySpeed", False),
    ("output", "systemMilitaryOutput", False),
    ("goods", "systemConsumerGoods", False),
    ("supply", "systemSupplyUse", False),
    ("training", "systemTrainingSpeed", True),
    ("surrender", "systemCapitulationLimit", False),
    ("attack", "fModifier_AttackBonus", False),
    ("defense", "fModifier_DefenseBonus", False),
    ("research", "fModifier_Research", False),
)
MAPPED = {field for _, field, _ in MAP}
# DEX 表无法表达的数值字段
UNMAPPED = ("fModifier_EconomyGrowth", "fModifier_IncomeProduction", "fModifier_IncomeTaxation",
            "fModifier_MilitaryUpkeep", "fModifier_MovementPoints", "fModifier_PopGrowth", "systemExportShare",
            "statAura", "statEffects", "statWhen")


def number(value):
    """float32 存储值取 6 位有效数字；-0 归零。"""
    result = float("%.6g" % value)
    return 0.0 if result == 0 else result


def opening_spirits(scenario=SCENARIO):
    """开局 AddNationalSpirit 的 {标签: [字段表, ...]}（按对象图出现顺序，确定）。"""
    sys.path.insert(0, str(ROOT / "tools"))
    import jser
    root = jser.load(str(scenario / scenario.name))
    seen, found = set(), defaultdict(list)

    def walk(o):
        if id(o) in seen:
            return
        seen.add(id(o))
        if isinstance(o, jser.Obj):
            if o.cls.endswith("Event_Outcome_AddNationalSpirit"):
                fields = {k: jser.val(v) for k, v in o.fields.items()}
                found[fields["sTag"]].append(fields)
            for v in o.fields.values():
                walk(v)
            for v in o.extra:
                walk(v)
        elif isinstance(o, (list, tuple)):
            for v in o:
                walk(v)

    walk(root)
    return found


def effect_ids(archives=ARCHIVES):
    """KR399f/g 里所有脚本事件效果引用的 idea / remove id：返回 (add 次数表, remove 次数表)。"""
    adds, removes = defaultdict(int), defaultdict(int)

    def walk(effects):
        for item in effects:
            if not (isinstance(item, list) and item):
                continue
            if item[0] == "idea":
                adds[item[1]] += 1
            elif item[0] == "remove":
                removes[item[1]] += 1
            elif item[0] == "branch":
                for part in item[1]:
                    walk(part[1])
            elif item[0] == "foreign":
                walk(item[2])

    for name in ARCHIVE_FILES:
        path = Path(archives) / name
        if not path.is_file():
            continue
        data = json.loads(path.read_text(encoding="utf-8"))
        for event in data[0]:
            walk(event[1])
            if name.endswith("KR399g.json"):
                walk(event[2])
    return dict(adds), dict(removes)


def ladders(ids):
    """基名 -> 等级集合；至少两个不同等级才算梯子。"""
    levels = defaultdict(set)
    for ident in ids:
        match = LADDER.match(ident)
        if match:
            levels[match.group(1)].add(int(match.group(2)))
    return {base: sorted(v) for base, v in levels.items() if len(v) > 1}


def generate(scenario=SCENARIO, archives=ARCHIVES):
    """返回 (定义表 {id: [名称, 数值表]}, 缺定义 id 列表, 部分缺失 {id: [字段]}, 梯子表)。"""
    opening = opening_spirits(scenario)
    adds, removes = effect_ids(archives)
    referenced = sorted(set(adds) | set(removes))
    groups = ladders(referenced)
    table, partial, conflict = {}, {}, []
    for ident in referenced:
        rows = opening.get("kr_" + ident)
        if not rows:
            continue
        values = [{key: number(-row[field] if neg else row[field]) for key, field, neg in MAP} for row in rows]
        names = {row["sName"] for row in rows}
        if any(v != values[0] for v in values) or len(names) != 1:
            conflict.append(ident)
            continue
        entry = {key: value for key, value in values[0].items() if value != 0}
        match = LADDER.match(ident)
        if match and match.group(1) in groups:
            entry["group"] = match.group(1)
        table[ident] = [rows[0]["sName"], entry]
        extra = sorted({f for row in rows for f in UNMAPPED if row.get(f) not in (0, 0.0, None, "")})
        if extra:
            partial[ident] = extra
    missing = sorted(i for i in adds if i not in table) + [i for i in conflict if i not in adds]
    return table, sorted(set(missing)), partial, groups


def render(table):
    """CONTENT.json 的 ideas 段文本：一条一行，id 按字母序，键顺序固定。"""
    lines = []
    for ident in sorted(table):
        name, values = table[ident]
        body = ", ".join(json.dumps(k, ensure_ascii=False) + ": " + (
            json.dumps(v, ensure_ascii=False) if isinstance(v, str) else repr(v)) for k, v in values.items())
        lines.append("    %s: [%s, {%s}]" % (json.dumps(ident), json.dumps(name, ensure_ascii=False), body))
    return "{\n" + ",\n".join(lines) + "\n  }" if lines else "{}"


def merged(existing_text, table):
    """保留 CONTENT.json 里除 ideas 外的键（顺序不变），把 ideas 放到最后。"""
    base = json.loads(existing_text) if existing_text.strip() else {}
    keys = [k for k in base if k != "ideas"]
    parts = ["  %s: %s" % (json.dumps(k), json.dumps(base[k], ensure_ascii=False)) for k in keys]
    parts.append('  "ideas": ' + render(table))
    return "{\n" + ",\n".join(parts) + "\n}\n"


def event_ideas_report(table_ids, adds):
    """事件导入校验：事件里所有 add 的 id 必须在定义表中，返回缺少的 id 列表（已排序）。"""
    return sorted(i for i in adds if i not in table_ids)


def missing_text(missing, adds):
    lines = ["# KR 事件添加（idea）引用、但仓库与归档里找不到可靠修饰数据的民族精神 id（未收录进定义表，不编造数值）",
             "# 格式：id<TAB>事件添加次数", ""]
    lines += ["%s\t%d" % (i, adds.get(i, 0)) for i in missing]
    return "\n".join(lines) + "\n"


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--scenario", type=Path, default=SCENARIO)
    parser.add_argument("--archives", type=Path, default=ARCHIVES)
    parser.add_argument("--output", type=Path, help="CONTENT.json 路径，默认 <剧本>/<tag>_CONTENT.json")
    parser.add_argument("--write", action="store_true")
    parser.add_argument("--check", action="store_true")
    parser.add_argument("--missing", type=Path, help="把缺定义清单写入该文件")
    args = parser.parse_args()
    output = args.output or args.scenario / (args.scenario.name + "_CONTENT.json")
    table, missing, partial, groups = generate(args.scenario, args.archives)
    adds, _ = effect_ids(args.archives)
    text = merged(output.read_text(encoding="utf-8") if output.is_file() else "", table)
    if args.missing:
        args.missing.parent.mkdir(parents=True, exist_ok=True)
        args.missing.write_text(missing_text(missing, adds), encoding="utf-8")
    print("收录 %d 条，缺定义 %d 条，部分缺失 %d 条，梯子 %d 组" % (len(table), len(missing), len(partial), len(groups)))
    for ident, fields in sorted(partial.items()):
        print("部分缺失 %s：%s" % (ident, "、".join(fields)))
    if args.write:
        output.write_text(text, encoding="utf-8")
    if args.check and output.read_text(encoding="utf-8") != text:
        print("%s 的 ideas 与生成结果不一致，请运行 --write" % output, file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
