#!/usr/bin/env python3
"""从原始 gpt.zip 生成三天制配置，保留未修改文件的字节与各国覆盖值。"""
import argparse
import json
from pathlib import Path
import re
from zipfile import ZipFile


FILES = ("admirals", "advisors", "focuses", "formation_rules", "generals", "growth_rules",
         "kr_resources", "opening_navy", "opening_resource_regions", "parties",
         "political_rules", "research")
EDITED = ("focuses", "generals", "growth_rules", "political_rules", "research")


def substitute(text, old, new, count=1):
    if text.count(old) != count:
        raise ValueError("配置基线不匹配：" + old)
    return text.replace(old, new)


def convert(name, text):
    if name == "generals":
        return substitute(text, '    // 每回合每名将领最多获得的经验。\n    "maxPerTurn": 12,',
                          '    // 每个三天回合内，每名将领最多获得的战斗经验。\n'
                          '    "turnDays": 3,\n    "maxPerTurn": 6,')
    if name == "political_rules":
        text = substitute(text, '  "defaults": {', '  "defaults": {\n'
                          '    // 以下政治行动冷却每回合按三个游戏日计算。\n    "cooldownUnitDays": 3,')
        for action, old in (("campaign", 10), ("ban", 20), ("referendum", 20), ("civilWar", 30)):
            text = substitute(text, f'"{action}Cooldown": {old},', f'"{action}Cooldown": {old * 2},')
        text = substitute(text, "按顾问编号设置任命后的每回合政党支持率变化。",
                          "按顾问编号设置任命后的每日政党支持率变化，按本回合实际经过的天数结算。")
        text = substitute(text, "每回合给当前执政党", "每个游戏日给当前执政党")
        return substitute(text, "每回合给此阵营", "每个游戏日给此阵营", 4)
    if name == "growth_rules":
        text = substitute(text, "建厂速度，相对钢铁雄心4（v306 起）。1.0 = 和钢铁雄心4一样：每座可用民工每天 5 点施工量，",
                          "民用和军用工厂的施工速度倍率，默认 1.0。")
        text = substitute(text, "电脑每项工程派 15 座民工；民用工厂 10800、军用工厂 7200、船坞 6400。",
                          "以 15 座有效民工满员、没有额外修正为例，每三天结算一次施工量。")
        return substitute(text, "15 座民工满员建一座民用工厂约 24 回合（144 天），军用工厂约 16 回合。",
                          "建一座民用工厂需要 48 回合（144 天），军用工厂需要 32 回合（96 天）。")
    if name == "research":
        return substitute(text, "turns 为基础研究回合数。", "turns 为基础科研工作量，每单位相当于六天。"
                          "标准速度下每个三天回合完成半个单位，工期另受年份和研究速度修正。")
    if name == "focuses":
        text = substitute(text, "// 国策树。旧版树用于存档兼容。", "// turns 是每六天一个单位的基础工作量，"
                          "每个三天回合累积三天。\n// 国策树。旧版树用于存档兼容。")
        return substitute(text, "完成国策所需的基础回合数。",
                          "完成国策所需的六天工作量单位，每单位需要两个三天回合。", 70)
    return text


def generate(archive, output):
    output.mkdir(parents=True, exist_ok=True)
    with ZipFile(archive) as source:
        if sorted(source.namelist()) != sorted(name + ".json" for name in FILES):
            raise ValueError("需要本次提供的十二份 JSON 配置")
        for name in FILES:
            data = source.read(name + ".json")
            if name in EDITED:
                data = convert(name, data.decode("utf-8")).encode("utf-8")
            json.loads(re.sub(r"(?m)^\s*//[^\n]*", "", data.decode("utf-8-sig")))
            (output / (name + ".json")).write_bytes(data)


if __name__ == "__main__":
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("archive", type=Path)
    cli.add_argument("output", type=Path)
    args = cli.parse_args()
    generate(args.archive, args.output)
