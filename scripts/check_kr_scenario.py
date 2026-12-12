#!/usr/bin/env python3
"""检查实际发行的 Earth 剧本分片、可编辑目录和可选 APK 的语言包。"""
import argparse
import difflib
import hashlib
import uuid
from collections import Counter
import json
import math
from pathlib import Path, PurePosixPath
import re
import struct
import sys
from zipfile import BadZipFile, ZipFile

ROOT = Path(__file__).resolve().parents[1]
SHARED = "assets/frontline/"
ROSTERS = {"generals": "generals", "advisors": "advisors", "admirals": "admirals",
           "parties": "parties", "politicalRules": "political_rules"}
POLITICS_SECTIONS = ("defaults", "families", "parties", "countries", "advisors", "focusParties")
PARTY_SLOTS = {"civic", "labor", "national", "independent"}
JAVA_TRIM = "".join(map(chr, range(33)))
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


def action_references(value):
    if isinstance(value, list):
        if len(value) == 2 and value[0] == "nativeEvent" and isinstance(value[1], str):
            yield value[1]
        for item in value:
            yield from action_references(item)
    elif isinstance(value, dict):
        for item in value.values():
            yield from action_references(item)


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


def check_definitions(report, rows, path, focus=False, local_atlas=True):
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
            if "krDays" in r:
                days = r["krDays"]
                report.check(type(days) in (int, float) and 0 <= days <= 2147483647 and days == int(days),
                             site + "/krDays", "国策天数必须是 0 至 2147483647 的整数")
            image = r.get("image", "")
            if image.startswith("focus392/"):
                name, number = image.split("#")
                report.check((not local_atlas or (ROOT / "assets/frontline" / name).is_file()) and 0 <= int(number) < 64,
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


def check_research_file(report, data, path):
    """匹配 Research.install 读取的剧本项目范围。允许没有科研的剧本。"""
    if not isinstance(data, dict):
        report.check(False, path, "科研根节点必须是对象")
        return

    def project_id(value):
        return isinstance(value, str) and re.fullmatch("[A-Za-z0-9_-]{1,48}", value) is not None

    reactors = data.get("legacyReactorProjects", [])
    prior_ids = data.get("legacyResearchPrerequisites", {})
    report.check(isinstance(reactors, list) and all(project_id(k) for k in reactors),
                 path + "/legacyReactorProjects", "旧科研编号数组不合法")
    report.check(isinstance(prior_ids, dict) and all(project_id(k) and project_id(v) for k, v in prior_ids.items()),
                 path + "/legacyResearchPrerequisites", "旧科研前置表的编号不合法")
    rows = data.get("projects") if data else []
    if not isinstance(rows, list) or len(rows) > 300:
        report.check(False, path, "projects 必须是至多 300 项的数组")
        return
    report.counts["scenario_research"] = len(rows)
    ship = {"ship_bb", "ship_cl", "ship_dd", "ship_ss"}
    effects = ship | {"rifle", "support", "armor", "motor", "industry", "build", "dock", "fleet",
                      "recovery", "field", "science", "shore", "reactor", "plan"}
    bounds = {"turns": (1, 1000), "year": (-5000, 9999), "bonus": (1, 25), "col": (0, 30), "row": (0, 62)}
    projects, occupied, labels = {}, set(), {}
    for index, row in enumerate(rows):
        site = path + "/projects/" + str(index)
        if not isinstance(row, dict):
            report.check(False, site, "项目必须为对象")
            continue
        key = row.get("id")
        if not isinstance(key, str) or not re.fullmatch("[a-zA-Z0-9_-]{1,48}", key.strip()):
            report.check(False, site + "/id", "无效科研标识")
            continue
        key = key.strip()
        site += "/" + key
        report.check(key not in projects, site, "重复科研标识")
        for field in ("name", "category", "effect"):
            report.check(isinstance(row.get(field), str) and bool(row[field].strip()), site + "/" + field, "需要非空文本")
        group = row.get("categoryId", "")
        if "categoryId" in row:
            report.check(isinstance(group, str) and bool(re.fullmatch("[a-zA-Z0-9_-]+", group.strip())),
                         site + "/categoryId", "无效科研分组标识")
        label = str(row.get("category", "")).strip()
        branch = str(group).strip() or ("label", label)
        report.check(labels.setdefault(branch, label) == label, site, "同一科研分组有多个名称")
        kind = str(row.get("effect", "")).strip()
        report.check(kind in effects, site + "/effect", "未知科研效果 " + kind)
        for field, (lo, hi) in bounds.items():
            n = row.get(field)
            report.check(type(n) in (int, float) and lo <= n <= hi and n == int(n),
                         site + "/" + field, "需要 %d 至 %d 的整数" % (lo, hi))
        coords = (row.get("row"), row.get("col"))
        if not all(type(n) in (int, float) for n in coords):
            continue
        report.check((branch, coords) not in occupied, site, "同分组科研坐标重叠")
        occupied.add((branch, coords))
        projects[key] = (site, kind, coords, row.get("prereq", []))
    for site, kind, coords, deps in projects.values():
        if not isinstance(deps, list) or not all(isinstance(d, str) for d in deps):
            report.check(False, site + "/prereq", "前置科研必须为标识数组")
            continue
        for dep in deps:
            if dep not in projects:
                report.check(False, site + "/prereq", "前置科研不存在 " + dep)
                continue
            _, other_kind, other_coords, _ = projects[dep]
            prior = other_coords[0] < coords[0]
            if kind in ship:
                prior = other_kind == kind and other_coords < coords
            report.check(prior, site + "/prereq", "前置科研位置或种类不符 " + dep)


def check_focus_rules(report, data, research, rules, path):
    # 固定属性由同版 EventData.SPECS 导出。动态项目和分组取自实际要发布的剧本。
    specs = {}
    for line in (ROOT / 'scripts/event_stats.tsv').read_text(encoding='utf-8').splitlines():
        key, writable, integer, bound = line.split('\t')
        specs[key] = (writable == '1', integer == '1', float(bound))
    for row in research.get('projects', []):
        ident = row['id']
        group = row.get('categoryId', '').strip()
        if not group:
            raw = row['category'].strip().encode('utf-8')
            group = 'group_' + str(uuid.UUID(bytes=hashlib.md5(raw).digest(), version=3))
        specs['tech.' + ident] = (True, True, 1)
        specs['studying.' + ident] = (False, True, 1)
        for alias in (group, ident):
            specs['research.boost_' + alias] = (True, False, 1000)
            specs['rate.research_' + alias] = (True, False, 200)

    def expression(raw, site, condition):
        fields = raw.split()
        if len(fields) != 3:
            report.check(False, site, '需要属性、操作、数值')
            return
        key, op, text = fields
        try:
            number = float(text)
        except ValueError:
            report.check(False, site, '数值无效 ' + text)
            return
        ops = ('>=', '<=', '==', '!=', '>', '<') if condition else ('set', 'add', 'percent')
        report.check(op in ops and math.isfinite(number) and '_' not in text, site, '无效操作或数值 ' + raw)
        if key.startswith(('party.', 'krx.')):
            # 这些键由政党表和扩展脚本定义，不能按静态属性表判为未知。
            return
        if key not in specs:
            report.check(False, site, '目标剧本没有该属性 ' + key)
            return
        writable, integer, bound = specs[key]
        if condition:
            return
        report.check(writable, site, '只读属性 ' + key)
        report.check(not integer or op == 'percent' or number.is_integer(), site, '需要整数 ' + raw)
        if op == 'set':
            minimum = 1 if key == 'research.slots' else 0
            report.check(minimum <= number <= bound, site, '超出范围 ' + raw)
        elif op == 'percent':
            report.check(math.isfinite((1 + number/100) * bound), site, '运算溢出 ' + raw)

    def gate(value, site, ids):
        if not isinstance(value, list) or not value:
            return
        if value[0] in ('done', 'route', 'notRoute'):
            report.check(len(value) == 2 and isinstance(value[1], str) and value[1] in ids,
                         site, '条件引用不存在的国策 ' + str(value[1:]))
        elif value[0] in ('all', 'any', 'not'):
            for sub in value[1:]:
                gate(sub, site, ids)

    trees = {name.strip(JAVA_TRIM).lower(): rows for name, rows in data['trees'].items()}
    old = {r['id'] for r in data.get('legacyFocuses', [])}
    for ident in old.union(row['id'] for rows in trees.values() for row in rows):
        specs['focus.done.' + ident] = (False, True, 1)
    for name, rows in trees.items():
        ids = old.union(r['id'] for r in rows)
        for prev in list(rules.get('previousFocusTrees', {}).get(name, [])) + ['__v146_generic', '__v147_generic']:
            ids.update(r['id'] for r in trees.get(prev, []))
        for row in rows:
            site = path + '/' + name + '/' + row['id']
            for key in ('krGate', 'completionGate', 'bypassWhen'):
                gate(row.get(key), site + '/' + key, ids)
            for key in ('statEffects', 'statConditions'):
                content = row.get(key, [])
                if isinstance(content, str):
                    content = [content] if content.strip() else []
                if not isinstance(content, list) or not all(isinstance(v, str) for v in content):
                    report.check(False, site, '需要表达式列表或字符串 ' + key)
                    continue
                for part in content:
                    for statement in part.split(';'):
                        expression(statement, site + '/' + key, key == 'statConditions')


def check_focus_decisions(report, trees, rules, events, tags, path):
    """只对原生事件产生的决定键应用下标规则。自定义决定由对应脚本管理。"""
    native = {e.fields["sEventTag"]: e.fields for e in events if e.fields["sEventTag"]}
    suffixes = {s.upper() for s in rules.get("ideologySuffixes", []) if isinstance(s, str)}
    aliases = rules.get("canonicalTags", {})

    def canonical(tag):
        exact = tag.upper()
        stem, _, suffix = exact.rpartition("_")
        code = stem if stem and suffix and suffix in suffixes else exact
        return aliases.get(exact, aliases.get(code, code)).upper()

    countries = {canonical(t) for t in tags}
    for alias, candidates in rules.get("countryAliases", {}).items():
        if any(canonical(entry["tag"]) in countries for entry in candidates):
            countries.add(alias)

    def visit(value, site, owner):
        if isinstance(value, dict):
            for k, expr in value.items():
                visit(expr, site + "/" + k, owner)
        elif isinstance(value, list):
            if value and value[0] in ("decision", "eventTaken"):
                if len(value) not in (2, 3) or not all(isinstance(k, str) and k for k in value[1:]):
                    report.check(False, site, "决定条件需要键名和可选的国家标签")
                    return
                key = value[1]
                target = canonical(value[2]) if len(value) == 3 else owner
                if len(value) == 3:
                    report.check(target in countries, site, "条件引用的国家不存在 " + value[2])
                if value[0] == "decision":
                    event, _, index = key.rpartition("_")
                    if event not in native:
                        # 自定义决定允许独立于原生事件。近似原生键提示作者复核。
                        close = difflib.get_close_matches(event, native, n=1, cutoff=0.91)
                        if close and index.isdecimal():
                            report.check(False, site, "决定未绑定原生事件，疑似拼写错误 " + key +
                                         "，请核对 " + close[0], "Warning/P1")
                        return
                    report.check(index in {str(i) for i in range(len(items(native[event]["lDecisions"])))},
                                 site, "原生事件不存在这个选项 " + key)
                else:
                    event = key
                    if event not in native:
                        report.check(False, site, "找不到事件 " + key)
                        return
                slot = native[event]["iCivID_Recipient"]
                if target in countries and 0 < slot <= len(tags):
                    recipient = canonical(tags[slot - 1])
                    possible = {target} | {canonical(a["tag"]) for a in rules.get("countryAliases", {}).get(target, [])}
                    report.check(recipient in possible, site, "事件接收国与选项条件不符 " + key)
            else:
                for expr in value:
                    visit(expr, site, owner)

    for tree, nodes in trees.items():
        for node in nodes:
            visit(node, path + "/" + tree + "/" + node["id"], canonical(tree))


def check_focus_file(report, data, path, local_atlas=True):
    if not isinstance(data, dict) or not isinstance(data.get("trees"), dict):
        raise ValueError(path + " 的 trees 必须为国策树对象")
    trees = data["trees"]
    original = {}
    for tag, rows in trees.items():
        key = tag.strip(JAVA_TRIM).lower()
        first = original.setdefault(key, tag)
        report.check(first == tag, path + "/trees", "重复 ID %r 与 %r 归一化为 %r" % (first, tag, key))
        if not isinstance(rows, list):
            raise ValueError(path + "/" + tag + " 必须为国策列表")
        check_definitions(report, rows, path + "/" + tag, True, local_atlas)
    if "legacyFocuses" in data:
        archived = data["legacyFocuses"]
        if isinstance(archived, list):
            check_definitions(report, archived, path + "/legacyFocuses", True, local_atlas)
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


def catalog_document(raw, name):
    document = json_data(raw, comments=True)
    if not isinstance(document, dict):
        raise ValueError("根节点必须为对象")
    if name == "political_rules":
        for key in POLITICS_SECTIONS:
            if not isinstance(document.get(key), dict):
                raise ValueError(key + " 应为对象")
        for key in ("parties", "families"):
            if any(not isinstance(row, dict) for row in document[key].values()):
                raise ValueError(key + " 必须是以 ID 索引的对象")
    else:
        rows = document.get(name)
        if not isinstance(rows, list) or any(not isinstance(row, dict) or
                not isinstance(row.get("id"), str) or not row["id"] for row in rows):
            raise ValueError(name + " 必须是带文本 ID 的目录列表")
        if name == "parties":
            for key in ("defaults", "countries"):
                if key in document and not isinstance(document[key], dict):
                    raise ValueError(key + " 应为对象")
            if any(not isinstance(row, dict) for row in document.get("countries", {}).values()):
                raise ValueError("countries 中的国家档须为对象")
            if len(rows) > 2048:
                raise ValueError("政党数量超过 2048")
            ids = set()
            for row in rows:
                tag, label, slot, color = (value.strip(JAVA_TRIM) if isinstance(value, str) else ""
                                           for value in (row["id"], row.get("name"), row.get("slot"), row.get("color")))
                if tag in ids or not re.fullmatch(r"[a-z0-9_-]{1,48}", tag):
                    raise ValueError("政党 ID 重复或无效 · " + tag)
                ids.add(tag)
                if not 1 <= len(label.encode("utf-16-le", errors="surrogatepass")) // 2 <= 64 or slot not in PARTY_SLOTS:
                    raise ValueError("政党槽位或名称无效 · " + tag)
                if not re.fullmatch(r"#[0-9a-fA-F]{6}", color):
                    raise ValueError("政党颜色无效 · " + tag)
    return document


def check_party_links(report, parties, politics, path):
    known = {row["id"].strip(JAVA_TRIM) for row in parties["parties"]}
    for party in parties.get("defaults", {}).values():
        report.check(isinstance(party, str) and party.strip(JAVA_TRIM) in known,
                     path + "/parties.json/defaults", "未定义政党 " + str(party))
    for tag, row in parties.get("countries", {}).items():
        opening = row.get("krOpening", {})
        if not isinstance(opening, dict) or any(not isinstance(opening.get(key, {}), dict) for key in ("shares", "previous")):
            report.check(False, path + "/parties.json/countries/" + tag, "开局政党的预设和分布应为对象")
            continue
        references = set(opening.get("shares", {})) | set(opening.get("previous", {}))
        references.update(str(opening[key]) for key in ("incumbent", "previousIncumbent") if key in opening)
        for party in sorted(references - known):
            report.check(False, path + "/parties.json/countries/" + tag, "未定义政党 " + party)
    if politics is None:
        return
    for party, policy in politics["parties"].items():
        site = path + "/political_rules.json/parties/" + party
        report.check(party in known, site, "未定义政党 " + party)
        if "family" in policy:
            report.check(policy["family"] in politics["families"], site, "未定义政治派系 " + str(policy["family"]))


def check_release_dependencies(report, path, flavor):
    with ZipFile(path) as archive:
        names = archive.namelist()
        unique(report, names, str(path))
        paths = set(names)

        def asset(name):
            loose = name.removeprefix("assets/")
            if flavor == "studio" and loose in paths:
                report.check(name not in paths, name, "共享资料同时使用两种 ZIP 路径")
                return loose
            return name

        info = sorted(n for n in paths if n.endswith("_INFO.json"))
        requirements = {}
        nodes = []
        if flavor == "runtime":
            requirements = {key: True for key in ROSTERS}
            report.check(not info, str(path), "运行时覆盖包含有剧本主目录")
        else:
            if len(info) != 1:
                raise ValueError("发行包必须含一个剧本的 _INFO.json")
            stem = info[0].removesuffix("_INFO.json")
            rules = json_data(archive.read(stem + "_RULES.json"))
            requirements = rules.get("catalogs", {})
            focuses = json_data(archive.read(stem + "_FOCUSES.json"), comments=True)
            nodes = [node for rows in focuses["trees"].values() for node in rows]
        report.check(("classes.dex" in paths) == (flavor != "studio"), str(path), "发行包类型与 DEX 成员不符")
        available = {}
        for key, name in ROSTERS.items():
            declaration = requirements.get(key)
            member = asset(SHARED + name + ".json")
            if flavor == "studio" and key not in ("parties", "politicalRules"):
                continue
            if declaration is False:
                continue
            if declaration is not None and declaration is not True and not isinstance(declaration, dict):
                report.check(False, member, "目录声明应为布尔值或内联对象")
                continue
            if isinstance(declaration, dict):
                available[name] = catalog_document(json.dumps(declaration).encode("utf-8"), name)
            elif member in paths:
                available[name] = catalog_document(archive.read(member), name)
            elif declaration is True:
                report.check(False, member, "发行包缺少剧本已声明的共享目录")
            if name in available and name != "political_rules":
                unique(report, (row["id"] for row in available[name][name]), member)
        if "parties" in available:
            check_party_links(report, available["parties"], available.get("political_rules"), SHARED.rstrip("/"))

        atlas_catalog = asset(SHARED + "focus392/catalog.json")
        atlased = {node["id"]: node["image"] for node in nodes if node.get("image", "").startswith("focus392/")}
        if atlased or flavor == "runtime":
            if atlas_catalog not in paths:
                report.check(False, atlas_catalog, "缺少国策图集目录")
                return
            catalog = json_data(archive.read(atlas_catalog))
            if flavor == "runtime":
                atlased = {key: row["image"] for key, row in catalog.items()}
            for key, image in atlased.items():
                report.check(catalog.get(key, {}).get("image") == image, atlas_catalog + "/" + key, "图集目录和国策图像不符")
            for image in sorted(set(atlased.values())):
                page, sep, tile = image.partition("#")
                member = asset(SHARED + page)
                report.check(bool(sep) and tile.isdecimal() and int(tile) < 64, member, "国策图格无效")
                report.check(member in paths and archive.read(member).startswith(b"\x89PNG\r\n\x1a\n"),
                             member, "发行包缺少国策图集 PNG 或格式无效")


IDEA_KEYS = ("stability", "support", "construction", "output", "goods", "supply", "training", "surrender",
             "attack", "defense", "research")


def check_ideas(report, ideas, path):
    """CONTENT.json 的 ideas 段：{id: [名称, {数值键: 有限数值, 可选 group: 字符串}]}，供 Kr398g.spirit 读取。"""
    report.check(isinstance(ideas, dict), path, "ideas 必须是对象")
    if not isinstance(ideas, dict):
        return
    for ident, entry in ideas.items():
        where = path + "/" + str(ident)
        ok = isinstance(entry, list) and len(entry) == 2 and isinstance(entry[0], str) and entry[0].strip() \
            and isinstance(entry[1], dict)
        report.check(ok, where, "条目必须是 [名称, 数值表]")
        if not ok:
            continue
        for key, value in entry[1].items():
            if key == "group":
                report.check(isinstance(value, str) and value.strip() != "", where + "/group", "group 必须是非空字符串")
            else:
                report.check(key in IDEA_KEYS and type(value) in (int, float) and math.isfinite(value),
                             where + "/" + str(key), "数值键未知或不是有限数值")


def walk_objects(value, suffix, found, seen):
    """递归收集类名以 suffix 结尾的序列化对象。"""
    if id(value) in seen:
        return
    seen.add(id(value))
    if isinstance(value, Obj):
        if value.cls.endswith(suffix):
            found.append(value)
        for child in list(value.fields.values()) + list(value.extra):
            walk_objects(child, suffix, found, seen)
    elif isinstance(value, (list, tuple)):
        for child in value:
            walk_objects(child, suffix, found, seen)


def check_spirit_removals(report, base, definitions):
    """事件“移除民族精神”的目标（名称或 tag:标签）必须在该国开局精神或本剧本的添加结果里出现过，否则警告。"""
    known = {}
    for setup in items(base["initialCountrySetup"]):
        if setup is None or setup.fields.get("spirits") is None:
            continue
        for spirit in items(setup.fields["spirits"]):
            known.setdefault(spirit.fields["iCivID"], set()).update((spirit.fields["sName"], spirit.fields["sTag"]))
    adds, removes = [], []
    for event in definitions:
        walk_objects(event, "Event_Outcome_AddNationalSpirit", adds, set())
        walk_objects(event, "Event_Outcome_RemoveNationalSpirit", removes, set())
    for spirit in adds:
        known.setdefault(spirit.fields["iCivID"], set()).update((spirit.fields["sName"], spirit.fields["sTag"]))
    for outcome in removes:
        civ, name = outcome.fields["iCivID"], (outcome.fields["sName"] or "")
        target = name[4:].strip() if name.startswith("tag:") else name
        report.check(target in known.get(civ, ()), "events/移除民族精神",
                     "国家槽 %s 的删除目标 %r 不在该国开局精神或本剧本添加结果里" % (civ, name), "Warning/P1")
    report.counts["spirit_removals"] = len(removes)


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


def check_scenario(report, objects, docs, tag, local_atlas=True):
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
    check_spirit_removals(report, base, definitions)
    available_events = {event.fields["sEventTag"] for event in definitions}
    for key in (tag + "_RULES.json", tag + "_FOCUSES.json"):
        for event in sorted(set(action_references(docs.get(key))) - available_events):
            report.check(False, key, "找不到所引用的原生事件 " + event)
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
    if tag + "_RESEARCH.json" in docs:
        path = tag + "_RESEARCH.json"
        check_research_file(report, docs[path], path)
    marker = docs.get(tag + "_CONTENT.json", {})
    if "focuses" in marker:
        report.check(type(marker["focuses"]) is bool, tag + "_CONTENT.json/focuses", "国策声明必须是布尔值")
        if marker["focuses"] is True:
            report.check(tag + "_FOCUSES.json" in docs, tag + "_CONTENT.json/focuses", "声明的国策文件缺失")
    if "ideas" in marker:
        check_ideas(report, marker["ideas"], tag + "_CONTENT.json/ideas")
    if tag + "_FOCUSES.json" in docs:
        path = tag + "_FOCUSES.json"
        report.counts["scenario_focus_nodes"] = check_focus_file(report, docs[path], path, local_atlas)
        check_focus_rules(report, docs[path], docs.get(tag + "_RESEARCH.json", {}),
                          docs.get(tag + "_RULES.json", {}), path)
        check_focus_decisions(report, docs[path]["trees"], docs.get(tag + "_RULES.json", {}), definitions, tags, path)


def check(report, archive, apk, *, local_assets=False):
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
        check_scenario(report, objects, docs, tag, local_assets)
    except parse_errors as e:
        report.check(False, tag, "无法校验剧本的相关字段：" + str(e))
    if local_assets:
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


def release_layout(path):
    with ZipFile(path) as archive:
        names = archive.namelist()
    if "classes.dex" in names:
        return "game" if any(name.endswith("_INFO.json") for name in names) else "runtime"
    if any(name.startswith((SHARED, "frontline/")) and not name.endswith("/") for name in names):
        return "studio"
    return None


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("scenario", type=Path)
    parser.add_argument("--apk", type=Path, help="核对实际 APK 中的 libGDX Bundle")
    parser.add_argument("--release-dependencies", choices=("game", "studio", "runtime"),
                        help="核对实际发行 ZIP 的共享目录、引用和图集")
    parser.add_argument("--repo-assets", action="store_true", help="另行核对当前源码仓库中的资源文件")
    args = parser.parse_args()
    report = Report()
    try:
        layout = args.release_dependencies or release_layout(args.scenario)
        if layout != "runtime":
            check(report, args.scenario, args.apk, local_assets=args.repo_assets)
        if layout:
            check_release_dependencies(report, args.scenario, layout)
        elif not args.repo_assets:
            report.unverified.append("此剧本 ZIP 不含共享资料，外置名册或国策图集未验证")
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
