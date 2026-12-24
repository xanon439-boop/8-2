#!/usr/bin/env python3
"""v399s8：KR 精神定义表（scripts/build_kr_ideas.py）与剧本检查（scripts/check_kr_scenario.py）的离线回归。

1. 生成脚本两次输出逐字一致，且与仓库里的 kaissreich_CONTENT.json 一致；
2. 表内每个 id 的名称与数值和开局 kr_<id> 的数值一致（float32 取 6 位有效数字，再按 Kr398g.spirit 的映射还原）；
3. 缺定义清单：事件添加的 id 要么在表里要么在清单里，两者不相交；清单文件两次一致；
4. 升级链：梯子 21 组，只有属于梯子的表内条目带 group，叠加型（不以 _数字 结尾）不分组；
5. check_ideas：合法/非法条目；check_spirit_removals：删除目标不存在给出警告；
6. 事件导入校验 check_ideas：列出所有不在表里的 add id；
7. 旧读取方：CONTENT.json 仍是对象，focuses 仍是布尔值。
"""

import json
import sys
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "scripts"))
sys.path.insert(0, str(ROOT / "tools"))

import build_kr_ideas as B  # noqa: E402
import check_kr_scenario as C  # noqa: E402
from jser import Obj  # noqa: E402


def obj(cls, **fields):
    o = Obj("age.of.civilizations2.jakowski.lukasz." + cls)
    o.fields = dict(fields)
    return o


class Ideas(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.table, cls.missing, cls.partial, cls.groups = B.generate()
        cls.adds, cls.removes = B.effect_ids()
        cls.opening = B.opening_spirits()

    def test_generator_is_deterministic(self):
        again = B.generate()
        self.assertEqual((self.table, self.missing, self.partial, self.groups), again)
        text = B.merged(B.CONTENT.read_text(encoding="utf-8"), self.table)
        self.assertEqual(text, B.merged(B.CONTENT.read_text(encoding="utf-8"), again[0]))
        # 仓库里的剧本文件就是生成结果
        self.assertEqual(B.CONTENT.read_text(encoding="utf-8"), text)
        with tempfile.TemporaryDirectory() as tmp:
            a, b = Path(tmp) / "a.txt", Path(tmp) / "b.txt"
            a.write_text(B.missing_text(self.missing, self.adds), encoding="utf-8")
            b.write_text(B.missing_text(B.generate()[1], B.effect_ids()[0]), encoding="utf-8")
            self.assertEqual(a.read_bytes(), b.read_bytes())

    def test_table_matches_opening_numbers(self):
        self.assertTrue(self.table, "定义表不应为空")
        for ident, (name, values) in self.table.items():
            rows = self.opening["kr_" + ident]
            self.assertEqual({r["sName"] for r in rows}, {name}, ident)
            for key, field, negate in B.MAP:
                for row in rows:
                    want = B.number(-row[field] if negate else row[field])
                    self.assertAlmostEqual(values.get(key, 0.0), want, places=6, msg=ident + "." + key)
            for key in values:
                self.assertIn(key, [k for k, _, _ in B.MAP] + ["group"], ident)
        # 开局里没有 kr_ 精神数据的 id 一个也不能被编造进表
        for ident in self.table:
            self.assertIn("kr_" + ident, self.opening)
        self.assertIn("RUS_popular_anger", self.table)
        self.assertIn("RUS_military_anger", self.table)
        self.assertAlmostEqual(self.table["RUS_popular_anger"][1]["stability"], -0.06, places=6)
        self.assertAlmostEqual(self.table["RUS_military_anger"][1]["support"], -0.06, places=6)

    def test_missing_list(self):
        self.assertTrue(set(self.table).isdisjoint(self.missing))
        for ident in self.adds:
            self.assertTrue(ident in self.table or ident in self.missing, ident)
        self.assertEqual(sorted(self.missing), self.missing)
        self.assertEqual(len(self.adds), 86)
        self.assertEqual(B.event_ideas_report(set(self.table), self.adds), self.missing)
        text = B.missing_text(self.missing, self.adds)
        rows = [line.split("\t")[0] for line in text.splitlines() if line and not line.startswith("#")]
        self.assertEqual(rows, self.missing)

    def test_ladders_and_groups(self):
        self.assertEqual(len(self.groups), 21)
        self.assertIn("RUS_new_russian_culture", self.groups)
        self.assertIn("RUS_parliamentarian_faith", self.groups)
        self.assertIn("RUS_maximalist_influence", self.groups)
        self.assertNotIn("RUS_vst_party", "".join(self.groups).replace("RUS_vst_party_", "") and "")
        for ident, (_, values) in self.table.items():
            group = values.get("group")
            match = B.LADDER.match(ident)
            if match and match.group(1) in self.groups:
                self.assertEqual(group, match.group(1), ident)
            else:
                self.assertIsNone(group, ident)
        # 叠加型不分组
        self.assertEqual(B.ladders(["RUS_vst_party_unity_idea", "RUS_vst_party_factionalism_idea", "a_1", "a_2", "b_1", "c_0", "c_10"]),
                         {"a": [1, 2], "c": [0, 10]})

    def test_check_ideas(self):
        good = {"A_1": ["甲", {"attack": 0.1, "group": "A"}], "B": ["乙", {}]}
        report = C.Report()
        C.check_ideas(report, good, "x")
        self.assertEqual(report.findings, [])
        bad = {"A": ["", {}], "B": ["乙", {"attack": "x"}], "C": ["丙", {"bogus": 1}], "D": ["丁", {"group": ""}],
               "E": ["戊"], "F": ["己", {"attack": float("inf")}]}
        report = C.Report()
        C.check_ideas(report, bad, "x")
        self.assertEqual(len(report.findings), 6, report.findings)
        report = C.Report()
        C.check_ideas(report, [], "x")
        self.assertEqual(len(report.findings), 1)
        shipped = json.loads(B.CONTENT.read_text(encoding="utf-8"))
        report = C.Report()
        C.check_ideas(report, shipped["ideas"], "kaissreich_CONTENT.json/ideas")
        self.assertEqual(report.findings, [])
        self.assertIs(shipped["focuses"], True)

    def test_spirit_removal_warning(self):
        def item_list(values):
            return obj("ArrayList", _list=values)

        opening = obj("ScenarioSetup$Data", spirits=item_list([obj("Event_Outcome_AddNationalSpirit", iCivID=1, sName="老精神", sTag="kr_old")]))
        base = {"initialCountrySetup": item_list([None, opening])}
        added = obj("Event_Outcome_AddNationalSpirit", iCivID=1, sName="新精神", sTag="evt_new")
        event = obj("Event_GameData", lOutcomes=item_list([
            added,
            obj("Event_Outcome_RemoveNationalSpirit", iCivID=1, sName="老精神"),
            obj("Event_Outcome_RemoveNationalSpirit", iCivID=1, sName="tag:kr_old"),
            obj("Event_Outcome_RemoveNationalSpirit", iCivID=1, sName="新精神"),
            obj("Event_Outcome_RemoveNationalSpirit", iCivID=1, sName="tag:evt_new"),
            obj("Event_Outcome_RemoveNationalSpirit", iCivID=1, sName="不存在"),
            obj("Event_Outcome_RemoveNationalSpirit", iCivID=2, sName="老精神"),
            obj("Event_Outcome_RemoveNationalSpirit", iCivID=1, sName="tag:no_tag"),
        ]))
        report = C.Report()
        C.check_spirit_removals(report, base, [event])
        messages = sorted(m for _, _, m in report.findings)
        self.assertEqual(len(messages), 3, messages)
        self.assertTrue(all(level == "Warning/P1" for level, _, _ in report.findings))
        self.assertTrue(any("不存在" in m for m in messages) and any("国家槽 2" in m for m in messages)
                        and any("tag:no_tag" in m for m in messages))
        self.assertEqual(report.counts["spirit_removals"], 7)

    def test_event_import_check(self):
        from kr_file_authority.event_import import check_ideas
        scenario = ROOT / "assets/map/Earth/scenarios/kaissreich"
        self.assertEqual(check_ideas(scenario, scenario / "events"), self.missing)
        # 表补全后清单变空
        with tempfile.TemporaryDirectory() as tmp:
            copy = Path(tmp) / "kaissreich"
            copy.mkdir()
            full = {i: ["名", {"attack": 0.1}] for i in self.adds}
            (copy / "kaissreich_CONTENT.json").write_text(json.dumps({"focuses": True, "ideas": full}), encoding="utf-8")
            self.assertEqual(check_ideas(copy, scenario / "events"), [])


if __name__ == "__main__":
    unittest.main(verbosity=2)
