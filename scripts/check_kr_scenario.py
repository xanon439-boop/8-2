#!/usr/bin/env python3
"""检查实际发行的 Earth 剧本分片、可编辑目录和可选 APK 的语言包。"""
import argparse
from collections import Counter
import json
import math
from pathlib import Path, PurePosixPath
import re
import struct
import sys
from zipfile import BadZipFile, ZipFile

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools"))
from jser import Obj, Reader, val


class Report:
    def __init__(self):
        self.findings = []
        self.counts = {}
        self.unverified = []

    def check(self, condition, path, message, level="Error/P0"):
        if not condition:
            self.findings.append((level, path, message))


def unique_object(pairs):
    result = {}
    for k, v in pairs:
        if k in result:
            raise ValueError("重复键 " + k)
        result[k] = v
    return result


def invalid_number(value):
    raise ValueError("非有限数值 " + value)


def finite_decimal(text):
    value = float(text)
    if not math.isfinite(value):
        raise ValueError("浮点数超出有限范围 " + text)
    return value


def json_data(raw, comments=False):
    text = raw.decode("utf-8")
    if text.startswith("\ufeff"):
        raise ValueError("UTF-8 带 BOM")
    if comments:
        text = "\n".join("" if row.lstrip().startswith("//") else row for row in text.split("\n"))
    return json.loads(text, object_pairs_hook=unique_object, parse_constant=invalid_number, parse_float=finite_decimal)


def serial_data(raw):
    stream = Reader(raw)
    result = stream.read()
    if stream.o != len(raw):
        raise ValueError("对象结束后有 %d 字节" % (len(raw) - stream.o))
    return result


def items(obj):
    return [val(value) for value in obj.fields["_list"]]


def unique(report, keys, path):
    for key, count in Counter(keys).items():
        report.check(count == 1, path, "重复 ID %r × %d" % (key, count))


def nonnegative(values, size):
    return (isinstance(values, list) and len(values) == size
            and all(type(v) in (float, int) and math.isfinite(v) and v >= 0 for v in values))


def check_units(report, main, tags, provinces):
    divisions = 0
    templates = 0
    for tag, setup in zip(tags, items(main["initialCountrySetup"])):
        if setup is None:
            continue
        base = "initialCountrySetup[" + tag + "]"
        stock = setup.fields["initialEquipment"]
        if stock is not None:
            report.check(nonnegative(stock, 6), base, "初始库存应有六种非负装备")
        state = setup.fields["divisions"]
        if state is None:
            continue
        ts = [t.fields for t in items(state.fields["templates"])]
        ds = [d.fields for d in items(state.fields["divisions"])]
        templates += len(ts)
        divisions += len(ds)
        unique(report, (t["id"] for t in ts), base + ".templates")
        unique(report, (d["id"] for d in ds), base + ".divisions")
        for t in ts:
            path = base + ".templates[%d]" % t["id"]
            report.check(len(t["line"]) == 25 and all(type(x) is int and -1 <= x <= 4 for x in t["line"]),
                         path + ".line", "主战槽应为 25 格，兵种应为 -1 或当前五类之一")
            report.check(len(t["support"]) == 5 and all(type(x) is bool for x in t["support"]),
                         path + ".support", "支援槽应为五格布尔值")
        for d in ds:
            path = base + ".divisions[%d]" % d["id"]
            report.check(0 <= d["province"] < provinces, path + ".province", "驻地不属于当前地图")
            report.check(d["template"] is not None, path + ".template", "缺少编制快照")
            report.check(d["men"] >= 0 and nonnegative(d["equipment"], 6), path, "人力或六类装备无效")
    report.counts.update(divisions=divisions, templates=templates)


def check_definitions(report, rows, path, focus=False):
    ids = {row["id"] for row in rows}
    unique(report, (r["id"] for r in rows), path)
    edges = {}
    for r in rows:
        key = r["id"]
        site = path + "/" + key
        report.check(isinstance(key, str) and bool(key) and isinstance(r["name"], str) and bool(r["name"]),
                     site, "缺少 ID 或名称")
        report.check(isinstance(r["turns"], (int, float)) and r["turns"] > 0, site, "工期必须为正")
        dependencies = r.get("prereq", [])
        groups = r.get("prereqAny", [])
        all_targets = dependencies + [k for group in groups for k in group] + r.get("mutuallyExclusive", [])
        for target in all_targets:
            report.check(target in ids and target != key, site, "引用缺失或自指 " + target)
        edges[key] = (set(dependencies), [set(g) for g in groups])
        if focus:
            image = r.get("image", "")
            if image.startswith("focus392/"):
                name, number = image.split("#")
                report.check((ROOT / "assets/frontline" / name).is_file() and 0 <= int(number) < 64,
                             site + ".image", "图集或图格缺失 " + image)
    # 同一 OR 组有一个可达前置即可。互斥及日期等游玩门槛另由引擎判断。
    reached = set()
    while True:
        new = {k for k, (need, groups) in edges.items()
               if need.issubset(reached) and all(group & reached for group in groups)}
        if new == reached:
            break
        reached = new
    for key in sorted(ids - reached):
        report.check(False, path + "/" + key, "前置依赖不可达", "Warning/P1")


def check_focus_file(report, data, path):
    if not isinstance(data, dict) or not isinstance(data.get("trees"), dict):
        raise ValueError(path + " 的 trees 必须为国策树对象")
    trees = data["trees"]
    for tag, rows in trees.items():
        if not isinstance(rows, list):
            raise ValueError(path + "/" + tag + " 必须为国策列表")
        check_definitions(report, rows, path + "/" + tag, True)
    if "legacyFocuses" in data:
        archived = data["legacyFocuses"]
        if isinstance(archived, list):
            check_definitions(report, archived, path + "/legacyFocuses", True)
        else:
            report.check(False, path + "/legacyFocuses", "旧档国策必须为列表")
    return sum(len(nodes) for nodes in trees.values())


def check_configs(report, files):
    known = {"admirals": "admirals", "advisors": "advisors", "generals": "generals", "parties": "parties"}
    for name, key in known.items():
        unique(report, [r["id"] for r in files[name][key]], name + ".json/" + key)
    known_parties = {r["id"] for r in files["parties"]["parties"]}
    for key in files["political_rules"]["parties"]:
        report.check(key in known_parties, "political_rules.json/parties", "未定义政党 " + key)
    for tag, row in files["opening_navy"]["countries"].items():
        path = "opening_navy.json/" + tag
        report.check(nonnegative(row["ships"], 4), path, "舰数应为四类非负数")
        if "lines" in row:
            report.check(nonnegative(row["lines"], 4), path, "海军生产线应为四类非负数")
    for row in files["kr_resources"]["deposits"]:
        report.check(nonnegative(row["amounts"], 6), "kr_resources.json/%s" % row["state"], "资源应为六项非负数")
    check_definitions(report, files["research"]["projects"], "research.json")
    check_focus_file(report, files["focuses"], "focuses.json")


def check_events(report, definitions, civs, provinces):
    tags = [e.fields.get("sEventTag") for e in definitions]
    unique(report, (t for t in tags if t), "events/lEvents")
    for i, event in enumerate(definitions):
        d = event.fields
        path = "events/" + str(d["sEventTag"] or i)
        report.check(-1 <= d["iCivID_Recipient"] <= civs, path, "事件接收国越界")
        for key, children in (("lTriggers", "lConditions"), ("lDecisions", "lOutcomes")):
            for group in items(d[key]):
                records = items(group.fields[children])
                if children == "lConditions":
                    report.check(group.fields["triggerType"] is not None, path, "触发组缺运算类型")
                for record in records:
                    if not isinstance(record, Obj):
                        report.check(False, path, children + " 含无效对象")
                        continue
                    for field, v in record.fields.items():
                        if field in ("iProvinceID", "iProvinceID_A", "iProvinceID_B"):
                            report.check(-1 <= v < provinces, path + "/" + field, "引用省号越界")
                        if field in ("iCivID", "iCivID_A", "iCivID_B"):
                            report.check(-1 <= v <= civs, path + "/" + field, "引用国家槽越界")


def check_scenario(report, objects, docs, tag):
    base = objects[tag].fields
    tags = items(base["lCivsTags"])
    unique(report, tags, tag + ".lCivsTags")
    caps = items(base["lCivsCapitals"])
    for key in ("lCivsCapitals", "initialCountrySetup", "lTechnologyLevels", "lHappiness", "lStartingMoney"):
        report.check(len(items(base[key])) == len(tags), tag + "." + key, "数组与国家槽数量不一致")
    owners = items(objects[tag + "_PD"].fields["lProvinceOwners"])
    shape = (base["depositsMapKey"] or "").partition("|")[0]
    template = re.fullmatch(r"[^:]+:(\d+):shape-[a-f0-9]+", shape)
    if template:
        report.check(len(owners) == int(template[1]), tag + "_PD", "与本剧本地图指纹的省数不一致")
    n = len(owners)
    report.check(all(type(owner) is int and 0 <= owner <= len(tags) for owner in owners),
                 tag + "_PD", "归属超出国家槽范围")
    report.check(all(p == -1 or 0 <= p < n for p in caps), tag + ".lCivsCapitals", "首都省号越界")
    report.counts.update(country_slots=len(tags), provinces=n, active_capitals=sum(p >= 0 for p in caps))
    for p, row in base["resourceDeposits"].fields["_map"]:
        report.check(0 <= val(p) < n and nonnegative(row, 6), tag + ".resourceDeposits/" + str(val(p)),
                     "省号或六类资源无效")
    report.counts["resource_provinces"] = len(base["resourceDeposits"].fields["_map"])
    for row in items(objects[tag + "_A"].fields["lArmies"]):
        d = row.fields
        report.check(0 <= d["iProvinceID"] < n and 0 <= d["iCivID"] <= len(tags) and d["iArmy"] >= 0,
                     tag + "_A", "驻军国家、省号或兵数越界")
    for row in items(objects[tag + "_C"].fields["lProvinces"]):
        d = row.fields
        report.check(0 <= d["iProvinceID"] < n, tag + "_C", "核心省号越界")
        for core in items(d["lCores"]):
            report.check(0 <= core.fields["iCivID"] <= len(tags), tag + "_C", "核心国家槽越界")
    for key, group in objects[tag + "_D"].fields.items():
        for relation in items(group):
            d = relation.fields
            slots = items(d["lCivs"]) if "lCivs" in d else [v for k, v in d.items() if k.startswith("iCiv")]
            report.check(all(0 < slot <= len(tags) for slot in slots), tag + "_D." + key, "外交国家槽越界")
    for p in items(objects[tag + "_W"].fields["lWastelandProvincesIDs"]):
        report.check(0 <= p < n, tag + "_W", "荒地省号越界")
    rail = docs[tag + "_RAIL.json"]
    for hub in rail["hubs"]:
        report.check(0 <= hub["p"] < n and hub["l"] > 0, tag + "_RAIL/hubs", "枢纽省号或等级无效")
    for railrow in rail["rails"]:
        report.check(1 <= railrow["l"] <= 5 and len(railrow["path"]) >= 2
                     and all(0 <= p < n for p in railrow["path"]), tag + "_RAIL/rails", "铁路等级或路径无效")
    report.counts.update(hubs=len(rail["hubs"]), rails=len(rail["rails"]))
    check_units(report, base, tags, n)
    events = objects["events/" + tag + "_E"].fields
    definitions = items(events["lEvents"])
    check_events(report, definitions, len(tags), n)
    advertised = docs[tag + "_INFO.json"]["Data_Scenario_Info"][0]["iEventSize"]
    report.check(events["iEventsSize"] == len(definitions), tag + "_E", "事件计数与实际列表不同")
    report.check(advertised == len(definitions), tag + "_INFO.json/iEventSize",
                 "元数据 %d，与本文件实际 %d 条不一致" % (advertised, len(definitions)), "Warning/P1")
    report.counts["events"] = len(definitions)
    commanders = docs[tag + "_COMMANDERS.json"]
    for tagid, rows in commanders["countries"].items():
        unique(report, (row[0] for row in rows), tag + "_COMMANDERS/" + tagid)
        for row in rows:
            for trait in filter(None, row[8].split(",")):
                report.check(trait in commanders["traits"], tag + "_COMMANDERS/" + row[0], "未定义特质 " + trait)
    marker = docs.get(tag + "_CONTENT.json", {})
    if "focuses" in marker:
        report.check(type(marker["focuses"]) is bool, tag + "_CONTENT.json/focuses", "国策声明必须是布尔值")
        if marker["focuses"] is True:
            report.check(tag + "_FOCUSES.json" in docs, tag + "_CONTENT.json/focuses", "声明的国策文件缺失")
    if tag + "_FOCUSES.json" in docs:
        path = tag + "_FOCUSES.json"
        report.counts["scenario_focus_nodes"] = check_focus_file(report, docs[path], path)


def check(report, archive, apk):
    objects, docs = {}, {}
    parse_errors = (ValueError, TypeError, KeyError, IndexError, struct.error)
    with ZipFile(archive) as z:
        names = z.namelist()
        unique(report, names, str(archive))
        info, = [PurePosixPath(n) for n in names if n.endswith("_INFO.json")]
        prefix = str(info.parent) + "/"
        tag = info.name[:-len("_INFO.json")]
        for member in sorted(names):
            if not member.startswith(prefix) or member.endswith("/"):
                continue
            key = member[len(prefix):]
            data = z.read(member)
            try:
                if key.endswith(".json"):
                    # The game's focus/research reader accepts whole-line // comments.
                    docs[key] = json_data(data, key in (tag + "_FOCUSES.json", tag + "_RESEARCH.json"))
                elif data.startswith(bytes.fromhex("aced0005")):
                    objects[key] = serial_data(data)
            except parse_errors as e:
                report.check(False, member, str(e))
    expected_objects = {tag: "Scenario_GameData", tag + "_PD": "Scenario_GameData_Province2",
                        tag + "_A": "Scenario_GameData_Armies", tag + "_C": "Province_Cores_GameData",
                        tag + "_D": "Scenario_GameData_Diplomacy2", tag + "_W": "Scenario_WastelandProvinces_GameData",
                        "events/" + tag + "_E": "Events_GameData"}
    for name, cls in expected_objects.items():
        obj = objects.get(name)
        report.check(isinstance(obj, Obj) and obj.cls.rsplit(".", 1)[-1] == cls, name, "缺少有效的 " + cls)
    try:
        check_scenario(report, objects, docs, tag)
    except parse_errors as e:
        report.check(False, tag, "无法校验剧本的相关字段：" + str(e))
    configs = {}
    for p in sorted((ROOT / "assets/frontline").glob("*.json")):
        try:
            configs[p.stem] = json_data(p.read_bytes(), True)
        except parse_errors as e:
            report.check(False, p.name, str(e))
    try:
        check_configs(report, configs)
    except parse_errors as e:
        report.check(False, "frontline", "无法校验关联配置：" + str(e))
    for p in sorted((ROOT / "data/kr392").glob("*.json")):
        try:
            json_data(p.read_bytes())
        except parse_errors as e:
            report.check(False, p.name, str(e))
    if apk:
        from kr_file_authority.bundles import check_apk
        check_apk(apk, report)
    else:
        report.unverified.append("完整 APK 的原生语言包、国家注册表、字体及安卓真机显示")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("scenario", type=Path)
    parser.add_argument("--apk", type=Path, help="核对实际 APK 中的 libGDX Bundle")
    args = parser.parse_args()
    report = Report()
    try:
        check(report, args.scenario, args.apk)
    except (ValueError, KeyError, TypeError, IndexError, struct.error, OSError, BadZipFile) as e:
        report.findings.append(("Error/P0", str(args.scenario), str(e)))
    for level, path, message in sorted(report.findings):
        print(level, path, message, sep="\t")
    print(json.dumps(report.counts, sort_keys=True, ensure_ascii=False))
    for coverage in report.unverified:
        print("未验证", coverage, sep="\t")
    return int(any(level.startswith("Error") for level, _, _ in report.findings))


if __name__ == "__main__":
    raise SystemExit(main())
