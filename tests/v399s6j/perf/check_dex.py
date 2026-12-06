#!/usr/bin/env python3
"""v399s6j 静态核对：反汇编候选 DEX，确认
1. data/v399s6j_dead_classes.txt 里的 161 个冗余 app 类在 DEX 里一个都不存在；
2. 没有任何存活类的 L…; 描述符或 const-string 类名仍指向这些已删类（无悬空引用）；
3. 被删类都不在 data/v399s6j_classes2_refs.txt 里（classes2.dex 不依赖它们），classes2 引用表里的类仍全部在 DEX 里；
4. 全部已有类的 .field 集合与 release/v399s6i 逐项一致（不新增、不改任何字段，缓存状态只在新类 Perf400s6j），相对 v399s6i 只多出 Perf400s6j 及其内部类；
5. 缓存和节流的挂钩存在：DipView400 的 fit/wrap 走缓存，Perf400s6j.stats/info，LawDesk400.detailOf/effectInlineOf，
   Army400.lockCount，ArmyDesk400.ensureFresh 的 250ms 节流，Board400 刷新间隔 3000ms。
用法：check_dex.py 候选DEX 工具包目录"""

import os
import re
import subprocess
import sys
import tempfile
from pathlib import Path

PKG = "Lage/of/civilizations2/jakowski/lukasz/"
OVERRIDDEN = ("DipView400", "DipDesk400", "LawDesk400", "LawView400", "ArmyDesk400", "ArmyData400", "Army400",
              "Board400", "AssignBar400")
DESC = re.compile(r"L[A-Za-z0-9_$/]+;")
STRING = re.compile(r'const-string(?:/jumbo)? [vp]\d+, "((?:[^"\\]|\\.)*)"')
NAME = re.compile(r"[A-Za-z_$][\w$]*(?:[./][A-Za-z_$][\w$]*)+")


def read_list(path):
    return [line.split("\t")[-1].strip() for line in path.read_text(encoding="utf-8").splitlines() if line.strip()]


def main():
    repo = Path(__file__).resolve().parents[3]
    dex = Path(sys.argv[1]).resolve()
    tools = Path(sys.argv[2])
    jdk = os.environ.get("JAVA_HOME")
    java = str(Path(jdk) / "bin/java") if jdk else "java"
    dead = read_list(repo / "data/v399s6j_dead_classes.txt")
    refs = read_list(repo / "data/v399s6j_classes2_refs.txt")
    assert len(dead) == 161 and len(set(dead)) == 161, f"清单应有 161 个不同的类：{len(dead)}"
    assert not (set(dead) & set(refs)), "被删类不应出现在 classes2 引用表里"
    with tempfile.TemporaryDirectory(prefix="aoc2-v399s6j-") as tmp:
        out = Path(tmp) / "smali"
        subprocess.run([java, "-cp", str(tools / "jars/*"), "com.android.tools.smali.baksmali.Main", "disassemble",
                        "--jobs", "4", str(dex), "-o", str(out)], check=True, stdout=subprocess.DEVNULL,
                       stderr=subprocess.DEVNULL)
        present = {"L" + str(p.relative_to(out))[:-6] + ";" for p in out.rglob("*.smali")}
        # 1. 已删类不存在
        alive = sorted(set(dead) & present)
        assert not alive, "已删类仍在 DEX 里：" + "、".join(alive[:10])
        print(f"已删类核对通过：{len(dead)} 个类在 DEX 里都不存在")
        # 2. 无悬空引用（描述符与 const-string）
        dead_set = set(dead)
        dotted = {d[1:-1].replace("/", ".") for d in dead} | {d[1:-1] for d in dead}
        bad = []
        for path in out.rglob("*.smali"):
            text = path.read_text(encoding="utf-8", errors="replace")
            for d in set(DESC.findall(text)) & dead_set:
                bad.append(f"{path.relative_to(out)} 引用 {d}")
            for lit in STRING.findall(text):
                for name in NAME.findall(lit):
                    if name in dotted:
                        bad.append(f"{path.relative_to(out)} 的 const-string 含 {name}")
        assert not bad, "存在悬空引用：" + "；".join(bad[:10])
        print("悬空引用核对通过：存活类没有任何 L…; 描述符或 const-string 指向已删类")
        # 3. classes2 引用表里的类都还在
        gone = [r for r in refs if r not in present]
        assert not gone, "classes2 引用的类缺失：" + "、".join(gone)
        print(f"classes2 依赖核对通过：{len(refs)} 个被 classes2.dex 引用的类全部保留")
        # 4. 覆盖类存在，且已有类的 .field 集合与 v399s6i 发行版逐项一致（缓存状态都在新类 Perf400s6j 里）
        base_dex = repo / "release/v399s6i/classes.dex"
        base = Path(tmp) / "base"
        subprocess.run([java, "-cp", str(tools / "jars/*"), "com.android.tools.smali.baksmali.Main", "disassemble",
                        "--jobs", "4", str(base_dex), "-o", str(base)], check=True, stdout=subprocess.DEVNULL,
                       stderr=subprocess.DEVNULL)

        def fields(path):
            return sorted(re.sub(r"^\.field (?:(?:private|public|protected) )?", ".field ", m.group(0).strip())
                          for m in re.finditer(r"^\.field [^\n]*", path.read_text(encoding="utf-8"), re.M))

        compared = 0
        for path in sorted(base.rglob("*.smali")):
            desc = "L" + str(path.relative_to(base))[:-6] + ";"
            if desc in dead_set:
                continue
            now = out / path.relative_to(base)
            assert now.is_file(), f"v399s6i 的类 {desc} 在候选里消失（不在删除清单内）"
            assert fields(path) == fields(now), f"{desc} 的 .field 集合与 v399s6i 不同（不允许新增或改动任何已有类的字段）"
            compared += 1
        print(f".field 集合核对通过：{compared} 个已有类的字段与 v399s6i 逐项一致，删除清单之外没有类消失")
        extra = sorted(present - {"L" + str(p.relative_to(base))[:-6] + ";" for p in base.rglob("*.smali")})
        assert extra and all(d == PKG + "Perf400s6j;" or d.startswith(PKG + "Perf400s6j$") for d in extra), \
            f"候选相对 v399s6i 只应新增 Perf400s6j 及其内部类：{extra}"
        root = out / PKG[1:]
        perf = (root / "Perf400s6j.smali").read_text(encoding="utf-8")
        assert "Ljava/io/Serializable;" not in perf, "Perf400s6j 不应可序列化"
        for name in OVERRIDDEN:
            assert "Ljava/io/Serializable;" not in (root / f"{name}.smali").read_text(encoding="utf-8"), f"{name} 不应可序列化"
        print("覆盖类核对通过：9 个类均不可序列化，新增的类只有 Perf400s6j 及其内部类（LRU 匿名子类）")
        # 5. 挂钩
        def body(name):
            return (root / f"{name}.smali").read_text(encoding="utf-8")

        view = body("DipView400")
        assert "fitRaw(" in view and "wrapRaw(" in view, "DipView400 缺 fitRaw/wrapRaw"
        assert (PKG + "Perf400s6j;->fit(") in view and (PKG + "Perf400s6j;->wrap(") in view, "DipView400 的 fit/wrap 没有走缓存"
        assert (PKG + "Perf400s6j;->stats()") in view and (PKG + "Perf400s6j;->info()") in view, "DipView400 头部没有走缓存"
        assert (PKG + "DipData400;->points(I)") not in view and (PKG + "DipData400;->info(II)") not in view, \
            "DipView400 不应再直接调 points/info"
        assert (PKG + "Perf400s6j;->dipSeq") in body("DipDesk400"), "DipDesk400 重建时应使缓存作废"
        assert "LinkedHashMap" in perf and "0x3e8L" in perf, "Perf400s6j 缺 LRU 缓存或 1000ms 兜底"
        law = body("LawDesk400")
        assert "detailOf(" in law and "effectInlineOf(" in law and (PKG + "Perf400s6j;->lawDetails") in law, "LawDesk400 缺详情缓存"
        assert (PKG + "LawDesk400;->detailOf(I)") in body("LawView400"), "LawView400 没有取缓存详情"
        assert "lockCount(" in body("Army400") and (PKG + "Army400;->lockCount(") in body("ArmyData400"), "缺 lockCount"
        army = body("ArmyDesk400")
        assert (PKG + "Perf400s6j;->armyFreshAt") in army and "quickSame(" in army, "ArmyDesk400 缺 ensureFresh 节流"
        assert "0xfaL" in perf, "军队节流间隔应为 250ms"
        board = body("Board400")
        assert re.search(r"const-wide/16 v\d+, 0xbb8\n", board), "Board400.ensureFresh 的刷新间隔应为 3000ms（0xbb8）"
        assert "0xbb8L" in perf, "Perf400s6j.BOARD_REFRESH_MS 应为 3000ms"
        print("缓存与节流挂钩核对通过")
    print("v399s6j 静态核对通过")


if __name__ == "__main__":
    main()
