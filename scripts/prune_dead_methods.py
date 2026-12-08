#!/usr/bin/env python3
"""v399s6k：在最终 smali 汇编前删除从不被调用的 app 方法（.method…end method 块）。

输入
- data/v399s6k_dead_methods.txt：每行 “类描述符 方法名 签名”（# 开头为注释）；
- data/v399s6k_classes2_method_refs.txt：classes2.dex 调用 classes.dex 的方法引用 “类->名(签名)返回”。

prune(smali_dir) 的步骤
1. 清单里任一条在 smali 树里找不到对应方法即报错；
2. 删除前核对：全部 smali 中不存在 “->名(签名)” 引用（按名+签名、不论 owner，保守），classes2 引用表里也没有；
3. 被删方法的名字若出现在任何 const-string 中即报错（反射保险）；
4. 精确删除对应的 .method…end method 块；
5. 删除后再扫一遍剩余 smali，确认没有悬空引用。
"""

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DEAD = ROOT / "data/v399s6k_dead_methods.txt"
REFS = ROOT / "data/v399s6k_classes2_method_refs.txt"

METHOD = re.compile(r"^\.method [^\n]*?([^\s(]+)(\([^)\n]*\)\S+)\n.*?^\.end method\n", re.M | re.S)
STRING = re.compile(r'const-string(?:/jumbo)? [vp]\d+, "((?:[^"\\]|\\.)*)"')
TOKEN = re.compile(r"[A-Za-z_$][\w$]*")
CALL = re.compile(r"->([^\s(:]+)(\([^)\n]*\)\S+)")


def read_dead(path):
    items = []
    for line in path.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if line and not line.startswith("#"):
            cls, name, sig = line.split(" ")
            items.append((cls, name, sig))
    return items


def scan_refs(smali_dir):
    """返回全部 smali 里被引用的 (名, 签名) 与 const-string 里出现的全部字面量。"""
    called, literals = set(), set()
    for path in smali_dir.rglob("*.smali"):
        text = path.read_text(encoding="utf-8", errors="replace")
        called.update(CALL.findall(text))
        literals.update(STRING.findall(text))
    return called, literals


def prune(smali_dir, dead_file=DEAD, refs_file=REFS):
    smali_dir = Path(smali_dir)
    dead = read_dead(Path(dead_file))
    if len(set(dead)) != len(dead):
        raise SystemExit("prune_dead_methods 失败：清单有重复条目")
    keys = {(n, s) for _, n, s in dead}
    errors = []

    c2 = set()
    for line in Path(refs_file).read_text(encoding="utf-8").splitlines():
        m = CALL.search(line)
        if m and not line.startswith("#"):
            c2.add((m.group(1), m.group(2)))
    for n, s in sorted(keys & c2):
        errors.append(f"{n}{s} 被 classes2.dex 引用")

    called, literals = scan_refs(smali_dir)
    for n, s in sorted(keys & called):
        errors.append(f"{n}{s} 仍被 smali 调用")
    names = {n for n, _ in keys}
    # 按完整标识符匹配（反射按整名查找），不做子串匹配，避免 act 之类短名误报。
    for lit in literals:
        for tok in set(TOKEN.findall(lit)) & names:
            errors.append(f"方法名 {tok} 出现在 const-string {lit!r} 中")
    if errors:
        raise SystemExit("prune_dead_methods 失败：\n  " + "\n  ".join(errors[:50]))

    by_class = {}
    for cls, n, s in dead:
        by_class.setdefault(cls, set()).add((n, s))
    removed = 0
    for cls, ms in sorted(by_class.items()):
        path = smali_dir / (cls[1:-1] + ".smali")
        if not path.is_file():
            errors.append(f"{cls} 在 smali 树里不存在")
            continue
        text = path.read_text(encoding="utf-8")
        found = set()

        def drop(m):
            key = (m.group(1), m.group(2))
            if key in ms:
                found.add(key)
                return ""
            return m.group(0)

        new = METHOD.sub(drop, text)
        for n, s in sorted(ms - found):
            errors.append(f"{cls}.{n}{s} 未找到（清单与基线不符）")
        path.write_text(new, encoding="utf-8")
        removed += len(found)
    if errors:
        raise SystemExit("prune_dead_methods 失败：\n  " + "\n  ".join(errors[:50]))

    called, _ = scan_refs(smali_dir)
    left = sorted(keys & called)
    if left:
        raise SystemExit("prune_dead_methods 失败（删除后仍有引用）：\n  " + "\n  ".join(n + s for n, s in left[:50]))
    print(f"prune_dead_methods：已删除 {removed} 个死方法，无悬空引用")
    return removed


if __name__ == "__main__":
    if len(sys.argv) == 3 and sys.argv[1] == "prune":
        prune(sys.argv[2])
    else:
        raise SystemExit(__doc__)
