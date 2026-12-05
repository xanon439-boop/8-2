#!/usr/bin/env python3
"""v399s6f 贸易修复静态核对：反汇编候选 DEX 与 release/v399s6e/classes.dex 对比，
核对 TradeDeskData400.limit 转发形态、CampaignTrade$Market.chooseContract 精确改动、
全基线类 .field 不变、TradeLimit400s6f 无字段及字库覆盖。"""

import os
import re
import subprocess
import sys
import tempfile
from collections import Counter
from pathlib import Path

PKG = "Lage/of/civilizations2/jakowski/lukasz/"
LIMIT_SIG = (
    f"limit({PKG}CampaignTrade$Desk;{PKG}CampaignTrade$Market;"
    f"{PKG}TradeDeskData400$Seller;I[I)V"
)
CHOOSE_SIG = (
    f"chooseContract(IIILjava/util/List;Ljava/util/List;II"
    f"{PKG}CampaignTrade$Market$ContractPlan;)V"
)
LIMIT_CALL = f"invoke-static/range {{p0 .. p4}}, {PKG}TradeLimit400s6f;->{LIMIT_SIG}"
SCORE_CALL = f"{PKG}TradeScore400s6f;->score(DI)D"
OLD_SCORE_CALL = f"{PKG}SubjectTrade399s;->score"


def methods(text):
    pattern = r"^\.method (?:[^\s(]+ )*([\w$<>]+\([^\n]*)\n.*?^\.end method"
    return {m.group(1): m.group(0) for m in re.finditer(pattern, text, re.M | re.S)}


def fields(text):
    return Counter(
        re.sub(r"^\.field (?:(?:private|public|protected) )?", ".field ", m.group(0).strip())
        for m in re.finditer(r"^\.field [^\n]*", text, re.M)
    )


def decode(text):
    return re.sub(r"\\u([0-9a-fA-F]{4})", lambda m: chr(int(m.group(1), 16)), text)


def cjk(c):
    o = ord(c)
    return 0x2000 <= o <= 0x2BFF or 0x3000 <= o <= 0x9FFF or 0xFF00 <= o <= 0xFFEF


def norm_method(text):
    lines = []
    for line in text.splitlines():
        s = line.strip()
        if not s or s.startswith(".line "):
            continue
        lines.append(re.sub(r":(\w+?)_[0-9a-f]+\b", r":\1", s))
    return "\n".join(lines)


def check_font(root, repo):
    lang = (root / "LanguageManager.smali").read_text(encoding="utf-8")
    found = re.findall(r'const-string v0, "(\\u4eba\\u529b\\u5de5\\u5382[^"]*)"', lang)
    assert len(found) == 1, "找不到字库字符串"
    have = set(decode(found[0]))
    need = set()
    src = repo / "src/v399s6f-trade/TradeLimit400s6f.java"
    for literal in re.findall(r'"(?:[^"\\\n]|\\.)*"', src.read_text(encoding="utf-8")):
        for c in literal:
            if cjk(c):
                need.add(c)
    missing = need - have
    assert not missing, "字库缺字：" + "".join(sorted(missing))
    print(f"字库核对通过：{len(need)} 个汉字和符号全部在字库中")


def main():
    if not __debug__:
        raise SystemExit("静态核对需要启用 Python 断言")
    dex = Path(sys.argv[1]).resolve()
    tools = Path(sys.argv[2]) if len(sys.argv) > 2 else Path(os.getenv("AOC2_TOOLCHAIN", "/workspace/aoc2-toolchain"))
    jars = tools / "jars"
    repo = Path(__file__).resolve().parents[3]
    prev_dex = repo / "release/v399s6e/classes.dex"
    java_home = os.environ.get("JAVA_HOME")
    java = str(Path(java_home) / "bin/java") if java_home else "java"

    with tempfile.TemporaryDirectory(prefix="aoc2-v399s6f-trade-check-") as work:
        out = {}
        for tag, path in (("new", dex), ("prev", prev_dex)):
            target = Path(work) / tag
            subprocess.run(
                [java, "-cp", str(jars / "*"), "com.android.tools.smali.baksmali.Main", "disassemble",
                 "--jobs", "4", str(path), "-o", str(target)],
                check=True,
                stdout=subprocess.DEVNULL,
            )
            out[tag] = target / "age/of/civilizations2/jakowski/lukasz"
        root, prev = out["new"], out["prev"]

        # 1. TradeDeskData400.limit 转发形态
        td_new = methods((root / "TradeDeskData400.smali").read_text(encoding="utf-8"))
        td_prev = methods((prev / "TradeDeskData400.smali").read_text(encoding="utf-8"))
        assert LIMIT_SIG in td_new and LIMIT_SIG in td_prev, "找不到 TradeDeskData400.limit"
        assert td_new[LIMIT_SIG].splitlines()[0] == td_prev[LIMIT_SIG].splitlines()[0], "TradeDeskData400.limit 方法头被改动"
        body_lines = [
            l.strip() for l in td_new[LIMIT_SIG].splitlines()[1:-1]
            if l.strip() and not l.strip().startswith((".line ", ".param ", ".end param"))
        ]
        assert body_lines == [".registers 5", LIMIT_CALL, "return-void"], f"TradeDeskData400.limit 方法体不符：{body_lines}"

        # 2. CampaignTrade$Market.chooseContract 改动核对
        mk_new = methods((root / "CampaignTrade$Market.smali").read_text(encoding="utf-8"))
        mk_prev = methods((prev / "CampaignTrade$Market.smali").read_text(encoding="utf-8"))
        assert CHOOSE_SIG in mk_new and CHOOSE_SIG in mk_prev, "找不到 CampaignTrade$Market.chooseContract"
        ch_new = mk_new[CHOOSE_SIG]
        ch_prev = mk_prev[CHOOSE_SIG]

        assert ch_new.count(SCORE_CALL) == 1, f"chooseContract 应含 1 处 {SCORE_CALL}，实际 {ch_new.count(SCORE_CALL)}"
        assert OLD_SCORE_CALL not in ch_new, f"chooseContract 不应再调用 {OLD_SCORE_CALL}"
        assert not re.search(r"int-to-double v2, v12\s+div-double/2addr v0, v2", ch_new), \
            "chooseContract 仍残留 int-to-double v2, v12 / div-double/2addr v0, v2"
        assert not re.search(r"if-nez v12, :\w+\s+return-void", ch_new), \
            "chooseContract 仍残留 if-nez v12 后紧跟 return-void"

        # 去掉 .line、归一化标签名后，对 prev 做同样两处替换应与 new 完全一致
        # 注：删除 if-nez v12, :cond 后该标签再无跳转引用，baksmali 不会输出它。
        expected_prev = re.sub(
            r"if-nez v12, (:\w+)\nreturn-void\n\1\n",
            "",
            norm_method(ch_prev),
            count=1,
        )
        expected_prev, n_div = re.subn(
            r"sub-double/2addr v0, v2\nint-to-double v2, v12\ndiv-double/2addr v0, v2\n",
            f"sub-double/2addr v0, v2\ninvoke-static {{v0, v1, v12}}, {SCORE_CALL}\nmove-result-wide v0\n",
            expected_prev,
            count=1,
        )
        assert n_div == 1, "基线 chooseContract 未匹配到预期的除法段"
        assert norm_method(ch_new) == expected_prev, "chooseContract 除预期的两处改动外与 v399s6e 不一致"

        # 3. TradeLimit400s6f 没有 .field
        tl_path = root / "TradeLimit400s6f.smali"
        assert tl_path.exists(), "找不到 TradeLimit400s6f.smali"
        tl_fields = fields(tl_path.read_text(encoding="utf-8"))
        assert not tl_fields, f"TradeLimit400s6f 不应有任何 .field：{dict(tl_fields)}"

        # 4. 全部基线类 .field 集合与 v399s6e 一致
        compared = 0
        for path in sorted(prev.glob("*.smali")):
            now = root / path.name
            assert now.exists(), f"基线类 {path.stem} 消失"
            a, b = fields(path.read_text(encoding="utf-8")), fields(now.read_text(encoding="utf-8"))
            assert a == b, f"{path.stem} 的 .field 集合与 v399s6e 不同：删 {dict(a - b)} 增 {dict(b - a)}"
            compared += 1
        print(f".field 集合核对通过：基线 {compared} 个类的字段与 v399s6e 完全一致")

        check_font(root, repo)

    print("PASS: v399s6f 贸易修复静态核对通过")


if __name__ == "__main__":
    main()
