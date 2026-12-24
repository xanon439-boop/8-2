"""在固定发行基线上校验方法签名并产生 smali 替换。"""
import re
from patch388 import P, method, once


def edit(root, name, signature, transform):
    path = root / (name + ".smali")
    path.write_text(method(path.read_text(encoding="utf-8"), signature, transform), encoding="utf-8")


def body(instructions, locals=0):
    def replace(source):
        header = source.splitlines()[0]
        return f"{header}\n    .locals {locals}\n\n{instructions.strip(chr(10))}\n.end method"
    return replace


def insert_first(instructions):
    def transform(source):
        return re.sub(r"(\n    \.(?:registers|locals) \d+\n)", lambda m: m[0] + instructions + "\n", source, count=1)
    return transform
