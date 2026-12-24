#!/usr/bin/env python3
"""v399s6j 旧回归包装：对候选 DEX 依次运行 law、army、board、editor、trade6f 五个旧回归，旧文件一字不改。

做法：
1. 原样调用旧 run.sh（JVM 探针照常运行；run.sh 带 set -e，探针失败会先于静态核对退出）；
2. run.sh 通过则该项 PASS；
3. 失败时，只有同时满足以下条件才容忍：日志里的失败是旧 check_dex.py 的 AssertionError “基线类 X 消失”，
   且 X 是 data/v399s6j_dead_classes.txt 里某个描述符去掉包路径和分号后的类名。
   规则是按类名整体精确匹配：内部类（如 X$1、X$Search）在清单里各占一行，必须各自列出，
   不因外部类在清单里就自动放过其内部类，也不按前缀匹配。
4. 容忍时，在内存里把旧 check_dex 的这一条断言改成“清单内的类缺失则跳过，其余照常断言”再完整重跑
   （旧文件本身不动），重跑必须整体通过才算 PASS；其余任何失败都是 FAIL。

用法：legacy_checks.py 候选DEX    需设置 DEX2JAR_LIB、AOC2_TOOLCHAIN、JAVA_HOME。总退出码：全部 PASS 为 0，否则 1。
"""
import os
import re
import subprocess
import sys
import tempfile
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
CHECKS = (
    ("law", "tests/v399s6b/law"),
    ("army", "tests/v399s6b/army"),
    ("board", "tests/v399s6e/board"),
    ("editor", "tests/v399s6g/editor"),
    ("trade6f", "tests/v399s6f/trade"),
)
PATTERN = re.compile(r'^( *)assert now\.exists\(\), f"基线类 \{path\.stem\} 消失"\n', re.M)
MISSING = re.compile(r"AssertionError: 基线类 (\S+) 消失\s*$", re.M)


def dead_names():
    path = REPO / "data/v399s6j_dead_classes.txt"
    return {line.split("\t")[-1].strip().rsplit("/", 1)[-1][:-1] for line in path.read_text(encoding="utf-8").splitlines() if line.strip()}


def tolerant_check(directory, dex, dead):
    script = REPO / directory / "check_dex.py"
    src = script.read_text(encoding="utf-8")
    assert PATTERN.search(src), f"{script} 里找不到“基线类消失”断言，无法容忍"
    src = PATTERN.sub(lambda m: f"{m.group(1)}if not now.exists() and path.stem in DEAD:\n{m.group(1)}    continue\n"
                                f"{m.group(1)}assert now.exists(), f\"基线类 {{path.stem}} 消失\"\n", src, count=1)
    with tempfile.TemporaryDirectory(prefix="aoc2-v399s6j-legacy-") as tmp:
        patched = Path(tmp) / "check_dex_tolerant.py"
        patched.write_text(src, encoding="utf-8")
        # __file__ 仍指向旧文件，旧脚本据此定位仓库根目录；改写后的源码只存在于临时目录。
        runner = ("import sys\nsys.argv=%r\ng={'__name__':'__main__','__file__':%r,'DEAD':set(%r)}\n"
                  "exec(compile(open(%r,encoding='utf-8').read(), %r, 'exec'), g)\n"
                  % ([str(script), str(dex), os.environ.get("AOC2_TOOLCHAIN", "/workspace/aoc2-toolchain")],
                     str(script), sorted(dead), str(patched), str(script)))
        return subprocess.run([sys.executable, "-B", "-c", runner], capture_output=True, text=True)


def main():
    if len(sys.argv) != 2:
        raise SystemExit(__doc__)
    dex = Path(sys.argv[1]).resolve()
    dead = dead_names()
    results = []
    for name, directory in CHECKS:
        run = subprocess.run(["bash", str(REPO / directory / "run.sh"), str(dex)], capture_output=True, text=True)
        out = run.stdout + run.stderr
        if run.returncode == 0:
            results.append((name, "PASS", "原回归直接通过"))
            continue
        missing = MISSING.findall(out)
        if "check_dex.py" in out and len(missing) == 1 and missing[0] in dead:
            again = tolerant_check(directory, dex, dead)
            if again.returncode == 0:
                results.append((name, "PASS", f"JVM 探针通过；静态核对仅因清单内的类 {missing[0]} 消失而失败，容忍后整体通过"))
            else:
                results.append((name, "FAIL", "容忍清单内的类后静态核对仍失败：" + (again.stdout + again.stderr).strip().splitlines()[-1]))
        else:
            tail = out.strip().splitlines()[-1] if out.strip() else ""
            results.append((name, "FAIL", f"{tail}（失败不属于清单内的“基线类消失”）"))
    for name, status, note in results:
        print(f"{status} {name}：{note}")
    bad = [n for n, s, _ in results if s != "PASS"]
    print(f"总计：{len(results) - len(bad)}/{len(results)} 通过，退出码 {1 if bad else 0}")
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main())
