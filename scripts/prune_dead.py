#!/usr/bin/env python3
"""v399s6j：在最终 smali 汇编前删除冗余（完全不可达）的 app 类，并核对没有悬空引用。

输入
- data/v399s6j_dead_classes.txt：待删类清单，每行 “行数<TAB>字节<TAB>类描述符”（基于 v399s6i 的可达性分析）；
- data/v399s6j_classes2_refs.txt：classes2.dex 引用到的 classes.dex 类描述符（固定输入，一行一个）。

prune(smali_dir) 的步骤
1. 清单里任何一个类若出现在 classes2 引用表里，报错退出；
2. 被删类若实现 Serializable/Externalizable（直接声明，或经 smali 树内的父类/接口传递），报错退出
   （旧存档按类名反序列化，删掉可序列化类会破坏存档兼容）；
3. 删除对应 .smali 文件（清单里没有对应文件也报错，说明清单与基线不符）；
4. 对剩余全部 smali 扫描所有 L…; 描述符与 const-string 里的类名（点号、斜杠、描述符三种写法），
   只要存活类仍引用已删类就报错退出。

make_refs(classes2_smali_dir, smali_dir, out) 用于一次性生成 classes2 引用表：
  python3 -B scripts/prune_dead.py make-refs <baksmali 出的 classes2 目录> <classes.dex 的 smali 目录> data/v399s6j_classes2_refs.txt
"""

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DEAD = ROOT / "data/v399s6j_dead_classes.txt"
REFS = ROOT / "data/v399s6j_classes2_refs.txt"

DESC = re.compile(r"L[A-Za-z0-9_$/]+;")
STRING = re.compile(r'const-string(?:/jumbo)? [vp]\d+, "((?:[^"\\]|\\.)*)"')
NAME = re.compile(r"[A-Za-z_$][\w$]*(?:[./][A-Za-z_$][\w$]*)+")
IMPLEMENTS = re.compile(r"^\.implements (L[^;]+;)", re.M)
SUPER = re.compile(r"^\.super (L[^;]+;)", re.M)
SERIAL = {"Ljava/io/Serializable;", "Ljava/io/Externalizable;"}


def read_list(path):
    names = []
    for line in path.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if not line or line.startswith("#"):
            continue
        names.append(line.split("\t")[-1])
    return names


def smali_path(root, desc):
    return root / (desc[1:-1] + ".smali")


def make_refs(classes2_dir, smali_dir, out):
    """classes2 里出现、且在 classes.dex 的 smali 树里有定义的类描述符。"""
    classes2_dir = Path(classes2_dir)
    smali_dir = Path(smali_dir)
    own = {"L" + str(p.relative_to(classes2_dir))[:-6] + ";" for p in classes2_dir.rglob("*.smali")}
    seen = set()
    for p in classes2_dir.rglob("*.smali"):
        seen.update(DESC.findall(p.read_text(encoding="utf-8", errors="replace")))
    refs = sorted(d for d in seen - own if smali_path(smali_dir, d).is_file())
    Path(out).write_text("\n".join(refs) + "\n", encoding="utf-8")
    return refs


def serializable(desc, smali_dir, memo):
    if desc in memo:
        return memo[desc]
    memo[desc] = False
    if desc in SERIAL:
        memo[desc] = True
        return True
    path = smali_path(smali_dir, desc)
    if not path.is_file():
        return False
    text = path.read_text(encoding="utf-8", errors="replace")
    parents = IMPLEMENTS.findall(text) + SUPER.findall(text)
    memo[desc] = any(serializable(p, smali_dir, memo) for p in parents)
    return memo[desc]


def prune(smali_dir, dead_file=DEAD, refs_file=REFS):
    smali_dir = Path(smali_dir)
    dead = read_list(Path(dead_file))
    dead_set = set(dead)
    errors = []

    refs = set(read_list(Path(refs_file)))
    for d in sorted(dead_set & refs):
        errors.append(f"{d} 被 classes2.dex 引用，不能删除")

    memo = {}
    for d in dead:
        if serializable(d, smali_dir, memo):
            errors.append(f"{d} 实现 Serializable，删除会破坏旧存档兼容")
    if errors:
        raise SystemExit("prune_dead 失败：\n  " + "\n  ".join(errors))

    removed = 0
    for d in dead:
        path = smali_path(smali_dir, d)
        if not path.is_file():
            errors.append(f"{d} 在 smali 树里不存在（清单与基线不符）")
            continue
        path.unlink()
        removed += 1
    if errors:
        raise SystemExit("prune_dead 失败：\n  " + "\n  ".join(errors))

    dotted = {d[1:-1].replace("/", ".") for d in dead_set}
    slashed = {d[1:-1] for d in dead_set}
    for path in sorted(smali_dir.rglob("*.smali")):
        text = path.read_text(encoding="utf-8", errors="replace")
        for d in set(DESC.findall(text)) & dead_set:
            errors.append(f"{path.relative_to(smali_dir)} 仍引用已删类 {d}")
        for lit in STRING.findall(text):
            for name in NAME.findall(lit):
                if name in dotted or name in slashed:
                    errors.append(f"{path.relative_to(smali_dir)} 的 const-string 仍写着已删类名 {name}")
        if len(errors) > 50:
            break
    if errors:
        raise SystemExit("prune_dead 失败（存活类仍引用已删类）：\n  " + "\n  ".join(errors[:50]))
    print(f"prune_dead：已删除 {removed} 个冗余类，无悬空引用")
    return removed


if __name__ == "__main__":
    if len(sys.argv) == 5 and sys.argv[1] == "make-refs":
        found = make_refs(sys.argv[2], sys.argv[3], sys.argv[4])
        print(f"classes2 引用到 {len(found)} 个 classes.dex 类")
    elif len(sys.argv) == 3 and sys.argv[1] == "prune":
        prune(sys.argv[2])
    else:
        raise SystemExit(__doc__)
