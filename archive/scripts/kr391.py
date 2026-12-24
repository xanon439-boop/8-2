#!/usr/bin/env python3
"""将固定 KR 国策和共享分支转换为三天制 AoC2 国策，并生成逐节点对照。"""
import argparse
from collections import defaultdict
import hashlib
import json
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools/kr"))
import pdx
from kr391_rules import (AFTER, CHOICES, EARLIEST, MAJORS, NAMES, THEMES, TITLES,
                         gate, rewards)

COMMIT = "d21f1c7c091f080e9e0f7d39f7173a384ba0e0db"
COUNTS = dict(zip(("ger", "fra", "eng", "can", "aus", "rus", "usa", "jap", "jap_subject"),
                  (440, 120, 86, 104, 127, 450, 189, 157, 83)))
LOCALISATION = re.compile(r'^[ \t]*([^\s:#]+):\d*[ \t]+"(.*)"[ \t]*(?:#.*)?$', re.M)
EFFECT_NAMES = {"pp":"政治点数", "warSupport":"战争支持", "happiness":"稳定度", "tension":"全球紧张度",
                "civilFactories":"民用工厂", "militaryFactories":"军用工厂", "dockyards":"船坞", "manpowerPct":"核心人力百分比",
                "supply":"补给装备", "infantryGear":"步兵装备"}


def line_numbers(text):
    # 只匹配国策存储块的首个顶层 id，后续事件的 id 不会进入索引。
    pattern = r"(?m)^[ \t]*(?:focus|shared_focus)[ \t]*=[ \t]*\{[ \t]*(?:#[^\n]*)?\n(?:[ \t]*(?:#[^\n]*)?\n)*[ \t]*id[ \t]*=[ \t]*([^\s{}#]+)"
    return {m[1]: text.count("\n", 0, m.start()) + 1 for m in re.finditer(pattern, text)}


def predicates(node, field):
    return [pdx.all_(g, "focus") for g in pdx.all_(node, field)]


def unique(values):
    return list(dict.fromkeys(values))


def condition_text(expr):
    if not expr: return ""
    op, *args = expr
    if op in ("all", "any"):
        return "（" + (" 且 " if op == "all" else " 或 ").join(condition_text(a) for a in args) + "）"
    if op == "not": return "未满足" + condition_text(args[0])
    if op in ("done","route","notRoute"):
        prefix = {"done":"完成", "route":"选择路线", "notRoute":"未选择路线"}[op]
        return prefix + " " + TITLES.get(args[0], args[0])
    if op == "date":
        d = str(args[1]); return "日期 " + args[0] + " " + d[:4] + "/" + d[4:6] + "/" + d[6:]
    if op == "war": return "本国处于战争" if args[0] else "本国处于和平"
    if op == "subject": return "本国为附庸" if args[0] else "本国独立"
    if op == "always": return "条件满足" if args[0] else "条件不满足"
    if op == "exists": return NAMES[args[0]] + "仍存在"
    if op == "ideology":
        labels=dict(zip("极工激社自贸保威家国",("极权主义","工团主义","激进社会主义","社会民主主义","社会自由主义","市场自由主义","社会保守主义","威权民主主义","家长制独裁","国家民粹主义")))
        return "国策执政路线属于" + "／".join(labels[c] for c in args[0])
    if op == "warWith": return "与" + NAMES[args[0]] + "交战"
    if op == "foreignWar": return NAMES[args[0]] + ("处于战争" if args[1] else "处于和平")
    if op == "foreignDone": return NAMES[args[0]] + "完成 " + TITLES.get(args[1],args[1])
    if op == "stat":
        labels={"factories.civilian":"民用工厂","factories.military":"军用工厂","navy.dockyards":"船坞",
                "manpower.available":"可用人力","world.tension":"世界紧张度","support.base":"战争支持","happiness":"稳定度"}
        return f"{labels[args[0]]} {args[1]} {args[2]:g}"
    raise ValueError(op)


def output_tree(key, records, texts):
    ids = {pdx.get(n,"id") for n, _, _ in records}
    by_id = {pdx.get(n,"id"): n for n, _, _ in records}
    coords = {}
    def xy(k, visiting):
        if k in coords: return coords[k]
        if k in visiting: raise ValueError("相对坐标成环：" + k)
        n = by_id[k]; ref = pdx.get(n,"relative_position_id")
        x,y = xy(ref,visiting | {k}) if ref else (0,0)
        coords[k] = x + int(pdx.get(n,"x",0)), y + int(pdx.get(n,"y",0))
        return coords[k]
    for ident in by_id: xy(ident,set())
    min_x = min(x for x,y in coords.values()); min_y = min(y for x,y in coords.values())
    out, audit = [], []
    for n, file, lines in records:
        ident = pdx.get(n,"id"); tag = key[:3].upper()
        source_name = texts[ident]
        name = TITLES.get(ident,source_name)
        # 原作的运行期本地化标签在 AoC2 不会展开，以真实国策 ID 的可读英文名兜底。
        if re.search(r"\[[^\]]+\]|\$[^$]+\$", name):
            name = ident.split("_",1)[1].replace("_"," ").title()
        name = re.sub(r"§.", "", name).replace(r'\"','"')
        raw = predicates(n,"prerequisite"); groups = raw
        exclusive = unique(x for g in predicates(n,"mutually_exclusive") for x in g if x != ident)
        if ident == "RUS_steel_divisions":
            # 两套互斥学说原本同时必需。在两个学说各自的后继节点中择一。
            groups = [unique(x for g in raw for x in g)]
        declared_exclusive = list(exclusive)
        for family in CHOICES:
            if ident in family: exclusive = unique(exclusive + [f for f in family if f != ident and f in ids])
        if not all(v in ids for g in groups for v in g) or not all(v in ids for v in exclusive):
            raise ValueError("外部依赖未展开：" + ident)
        cost = int(pdx.get(n,"cost")); days = cost * 7
        expr, unknown = gate(n, ids, tag)
        eff, stats, equivalent, theme, other = rewards(n, ident, unknown, ids)
        x,y = coords[ident]
        node = dict(id=ident,name=name,krDays=days,turns=max(1,(days+5)//6),col=x-min_x,row=y-min_y,
                    image=THEMES[theme][3])
        must = [a[0] for a in groups if len(a) == 1]; either = [a for a in groups if len(a)>1]
        if must: node["prereq"]=must
        if either: node["prereqAny"]=either
        if exclusive: node["mutuallyExclusive"]=exclusive
        if eff: node["effects"]=eff
        if stats: node["statEffects"]=stats
        if expr:
            node["krGate"] = expr
            node["krGateText"] = condition_text(expr)
        if equivalent: node["resultText"] = equivalent + "。"
        if not (eff or stats): raise ValueError("缺少可结算奖励：" + ident)
        out.append(node)
        audit.append(dict(id=ident,originalName=source_name,gameName=name,file=file,line=lines[ident],
                          krCost=cost,days=days,threeDayTurns=(days+2)//3,baseXY=[x,y],
                          originalPrerequisite=raw,originalExclusion=[v for g in predicates(n,"mutually_exclusive") for v in g],
                          gamePrerequisite=groups,gameExclusion=exclusive,gameCondition=condition_text(expr),
                          gameEffects=eff,gameStatEffects=stats,equivalent=equivalent,
                          replacedConditions=unknown,replacedActions=other,
                          originalDynamicOffset=bool(pdx.get(n,"offset")),originalBypass=bool(pdx.get(n,"bypass"))))
    return out, audit


def generate(upstream, template, dest, audit_dir):
    focus_dir = upstream/"common/national_focus"; loc_dir = upstream/"localisation/english/KR_country_specific"
    texts = {}
    for f in sorted(loc_dir.glob("*.yml")):
        texts.update(LOCALISATION.findall(f.read_text(encoding="utf-8-sig")))
    shared, trees, children = {}, {}, defaultdict(list)
    for f in sorted(focus_dir.glob("*.txt")):
        text=f.read_text(encoding="utf-8-sig"); tree=pdx.parse(text); lines=line_numbers(text)
        rel=f.relative_to(upstream).as_posix()
        for n in pdx.all_(tree,"shared_focus"):
            ident=pdx.get(n,"id"); shared[ident]=(n,rel,lines)
            for group in predicates(n,"prerequisite"):
                for parent in group: children[parent].append(ident)
        if f.name[:3] not in MAJORS: continue
        t=pdx.get(tree,"focus_tree"); key = "jap_subject" if pdx.get(t,"id")=="japan_subject_focus" else f.name[:3].lower()
        trees[key]=(pdx.get(t,"id"),[(n,rel,lines) for n in pdx.all_(t,"focus")],pdx.all_(t,"shared_focus"))
    audit_dir.mkdir(parents=True,exist_ok=True)
    alltrees = {}
    for key, (tree_id, records, roots) in trees.items():
        seen=set()
        def include(ident):
            if ident not in seen:
                seen.add(ident); records.append(shared[ident])
                for c in children[ident]: include(c)
        for root in roots: include(root)
        rows, audit = output_tree(key,records,texts)
        if len(rows) != COUNTS[key] or len({n["id"] for n in rows}) != len(rows):
            raise ValueError("国家节点数量或 ID 不一致：" + key)
        alltrees[key]=rows
        (audit_dir/(key+".json")).write_text(json.dumps(dict(tree=tree_id,sharedRoots=roots,nodes=audit),
                ensure_ascii=False,indent=2)+"\n",encoding="utf-8")
    if alltrees.keys() != COUNTS.keys(): raise ValueError("国家国策不全")
    s = template.read_text(encoding="utf-8")
    end = re.search(r'\}\s*\}\s*$',s)
    if not end: raise ValueError("通用树未闭合")
    additions = ",\n".join("    "+json.dumps(k)+": [\n      "+",\n      ".join(
            json.dumps(n,ensure_ascii=False,separators=(",", ":")) for n in rows)+"\n    ]"
            for k, rows in alltrees.items())
    s = s[:end.start()].rstrip() + ",\n" + additions + "\n  }\n}\n"
    s = s.replace("// v321：KR 1.7.1，提交 d21f1c7。仅替换 any 通用树。",
                  "// KR 1.7.1，提交 d21f1c7。八个主要国家使用专属树，日本另有附庸树。")
    s = s.replace("// 按国家标签组织的国策树。", "// 国别节点 krDays 为原版工期天数，三个游戏日结算一次，0 表示立即结算。")
    dest.parent.mkdir(parents=True,exist_ok=True); dest.write_text(s,encoding="utf-8")
    manifest = {f.relative_to(upstream).as_posix():hashlib.sha256(f.read_bytes()).hexdigest()
                for f in sorted(upstream.rglob("*")) if f.is_file()}
    (audit_dir/"upstream-sha256.json").write_text(json.dumps({"commit":COMMIT,"files":manifest},indent=2)+"\n")


if __name__ == "__main__":
    cli=argparse.ArgumentParser(description=__doc__)
    for k in ("upstream","template","dest","audit_dir"): cli.add_argument(k,type=Path)
    args=cli.parse_args(); generate(args.upstream,args.template,args.dest,args.audit_dir)
