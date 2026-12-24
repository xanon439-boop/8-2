"""Route only the filtered wartime AI wave through coordinated planning."""
from hashlib import sha256
from pathlib import Path
import re

PKG = "age/of/civilizations2/jakowski/lukasz"
OWNER = "AiFront399s19"
SIG = "prepareAttack(ILjava/util/List;)Ljava/util/Set;"
ORIGINAL_SHA256 = "f700ff1a3665407de3280edbfc84a1508069cbe7bded152f79eb98ac05912d75"
OLD = f"    invoke-static {{p0, v3}}, L{PKG}/AiAssault288;->attack(ILjava/util/List;)I"
NEW = OLD.replace("AiAssault288", "AiBreakthrough399s20")


def patch(source: str) -> str:
    methods = list(re.finditer(r"(?ms)^\.method [^\n]* " + re.escape(SIG)
                               + r"\n.*?^\.end method$", source))
    if len(methods) != 1 or not source.startswith(f".class public final L{PKG}/{OWNER};\n"):
        raise ValueError("Expected one AiFront399s19.prepareAttack")
    m = methods[0]
    body = m.group()
    installed = NEW in body
    original = body.replace(NEW, OLD)
    if (source.count("AiBreakthrough399s20;->attack(") != int(installed)
            or source.count("AiAssault288;->attack(") != int(not installed)
            or original.count(OLD) != 1
            or sha256(original.encode("utf-8")).hexdigest() != ORIGINAL_SHA256):
        raise ValueError("Unexpected AI preparation method or duplicate assault hook")
    if installed:
        return source
    return source[:m.start()] + body.replace(OLD, NEW) + source[m.end():]


def patch_all(smali: Path) -> None:
    root = smali / PKG
    path = (root if root.is_dir() else smali) / (OWNER + ".smali")
    raw = path.read_bytes().decode("utf-8")
    source = raw.replace("\r\n", "\n")
    updated = patch(source)
    if updated != source:
        newline = "\r\n" if "\r\n" in raw else "\n"
        path.write_bytes(updated.replace("\n", newline).encode("utf-8"))
