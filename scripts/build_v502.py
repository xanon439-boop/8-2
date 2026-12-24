#!/usr/bin/env python3
"""v502: validate province actions, core references and UI labels before assembly."""
import re
from pathlib import Path
from tempfile import TemporaryDirectory

import build_v501 as prev

version = "v502"
sources = prev.sources
base = prev.prev
CORE = {p.stem for p in (*base.EXTRA, *prev.EXTRA)} | {"Hoi4TickEngine400"}
UI = tuple(name for name in base.UI if name.endswith("400"))
CLASS = re.compile(r"^\.class[ \t]+[^\n]*?\b(L[^;\s]+;)", re.MULTILINE)
CTOR = re.compile(r"^[ \t]*\.method[ \t]+[^\n]*?<init>\([^)]*\)V.*?^[ \t]*\.end method",
                  re.MULTILINE | re.DOTALL)
ACTION_LIST = re.compile(r"^[ \t]*new-instance\s+(v7),\s*Ljava/util/ArrayList;", re.MULTILINE)
ADD = re.compile(r"^[ \t]*invoke-virtual(?:/range)?\s+\{\s*(v\d+)\s*(?:,|\.\.)[^}]*\},\s*"
                 r"Ljava/util/ArrayList;->add\(Ljava/lang/Object;\)Z", re.MULTILINE)
DECL = re.compile(r"^[ \t]*\.(?:method|field)[ \t]+((?:[\w-]+[ \t]+)*)([^\s=]+[:(][^\s=]+)",
                  re.MULTILINE)
PARENT = re.compile(r"^[ \t]*\.(super|implements)\s+(L[^;\s]+;)", re.MULTILINE)
TYPE = r"\[*(?:L[^;\s]+;|[ZBCSIFJDV])"
REF = re.compile(
    r'"(?:\\.|[^"\\\n])*"|#[^\n]*|(' + re.escape(base.P)
    + r"(?:" + "|".join(sorted(CORE)) + r")(?:\$[^;\s]+)?;)->"
    + rf"([^\s:(]+(?:\((?:{TYPE})*\){TYPE}|:{TYPE}))"
)


def verify_smali_integrity(smali_dir):
    root = Path(smali_dir)
    folder = root / base.PKG
    menu = folder / "Menu_InGame_ProvinceAction.smali"
    constructors = CTOR.findall(menu.read_text(encoding="utf-8"))
    if not constructors:
        raise ValueError(f"{menu}: missing <init>")
    for body in constructors:
        allocation = ACTION_LIST.search(body)
        if not allocation:
            raise ValueError(f"{menu}: missing action list allocation in v7")
        count = ADD.findall(body, allocation.end()).count(allocation[1])
        if count < 7:
            raise ValueError(f"{menu}: {body.splitlines()[0]} has {count} adds, expected >= 7")

    # Resolve forward references and inherited members after scanning all callers.
    classes = {}
    callers = {}
    for path in root.rglob("*.smali"):
        text = path.read_text(encoding="utf-8")
        if path.parent == folder and path.stem.split("$")[0] in UI:
            for match in base.STRING.finditer(text):
                if base.label(match) != match[0]:
                    raise ValueError(f"{path}: visible 回合 in {match[0].strip()}")
        declaration = CLASS.search(text)
        if not declaration:
            raise ValueError(f"{path}: missing .class")
        owner = declaration[1]
        members = {(sig, "static" in flags.split()) for flags, sig in DECL.findall(text)}
        classes[owner] = members, PARENT.findall(text)
        if base.P in text:
            for match in REF.finditer(text):
                if match[1]:
                    line = text.rfind("\n", 0, match.start()) + 1
                    opcode = text[line:match.start()].strip().split(None, 1)
                    op = opcode[0] if opcode else ""
                    static = None
                    if op.startswith(("invoke-static", "sget", "sput")):
                        static = True
                    elif op.startswith(("invoke-virtual", "invoke-direct", "invoke-super",
                                        "invoke-interface", "iget", "iput")):
                        static = False
                    callers.setdefault((*match.groups(), static), path)

    for name in sorted(CORE):
        if base.P + name + ";" not in classes:
            raise ValueError(f"Missing core class: {name}")

    for (owner, member, static), caller in callers.items():
        pending = [owner]
        seen = set()
        external = False
        while pending:
            current = pending.pop()
            if current in seen or current not in classes:
                continue
            seen.add(current)
            members, parents = classes[current]
            if (member, True) in members or (member, False) in members:
                if static is not None and (member, static) not in members:
                    raise ValueError(f"{caller}: staticness mismatch {owner}->{member}")
                break
            if member == "<init>()V" and static is False and ("super", "Ljava/lang/Object;") in parents: break
            if not member.startswith("<"):
                for kind, parent in parents:
                    if kind == "super" and static is False and "(" in member and not parent.startswith(base.P) and (parent != "Ljava/lang/Object;" or member in {"toString()Ljava/lang/String;", "equals(Ljava/lang/Object;)Z", "hashCode()I", "getClass()Ljava/lang/Class;", "notify()V", "notifyAll()V", "wait()V", "wait(J)V", "wait(JI)V", "clone()Ljava/lang/Object;", "finalize()V"}):
                        external = True
                    pending.append(parent)
        else:
            if not external:
                raise ValueError(f"{caller}: unresolved {owner}->{member}")


def overlay(work_dir):
    prev.overlay(work_dir)
    verify_smali_integrity(work_dir)


if __name__ == "__main__":
    with TemporaryDirectory(prefix=version + "-") as d:
        base.prev.old.prev.prev.old.s34.build(
            version, list(sources(Path(d))), overlay, __doc__, base.prev.old.prev.api,
        )
