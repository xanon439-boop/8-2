#!/usr/bin/env python3
"""Build the read-only v399s22 country chart on the existing spectator hooks."""
import re

import build_v399s21 as s21
from v399s10_startup import P, PKG

base = s21.previous.base
OVERVIEW = "Spectator399s21"
CHART = "CountryChart399s22"
DATA = "CountryData399s22"
VISUAL = (OVERVIEW, CHART, DATA)
COUNTRY = P + DATA + ";"
ENTRY_POINTS = (
    (OVERVIEW, "fill", "(Ljava/util/List;IIII)Z"),
    (DATA, "read", "(I)" + COUNTRY),
    (CHART, "build", "(" + COUNTRY + "IIII)Ljava/util/List;"),
)


def check_chart(smali):
    """Require the real menu entry to call both new static implementations."""
    for owner, name, proto in ENTRY_POINTS:
        text = (smali / PKG / (owner + ".smali")).read_text(encoding="utf-8")
        if not re.search(r"(?m)^\.class .* " + re.escape(P + owner + ";") + "$", text):
            raise ValueError(f"Unexpected chart class declaration: {owner}")
        signature = name + proto
        implementations = []
        for block in text.split("\n.method ")[1:]:
            header, _, body = block.partition("\n")
            *flags, method = header.split()
            if method == signature and "static" in flags and not {"private", "abstract", "native"}.intersection(flags):
                implementations.append(body.partition(".end method")[0])
        if len(implementations) != 1:
            raise ValueError(f"Missing accessible static {owner}.{signature}")
        if owner == OVERVIEW:
            fill = implementations[0]
        else:
            target = P + owner + ";->" + signature
            if not re.search(r"(?m)^[ \t]*invoke-static(?:/range)? +\{[^}\n]*\}, +"
                             + re.escape(target) + "$", fill):
                raise ValueError(f"Missing spectator fill call to {target}")


def post_overlay(smali):
    s21.post_overlay(smali)
    check_chart(smali)


def main():
    src = base.ROOT / "src"
    sources = sorted((src / "v399s19-gameplay").glob("*.java"))
    sources.extend(sorted(src / "v399s20-gameplay" / (owner + ".java") for _, owner in s21.COMBAT))
    sources.extend(sorted(src / "v399s22-visual" / (owner + ".java") for owner in VISUAL))
    base.main(version="v399s22", extra_sources=sources, post_overlay=post_overlay, description=__doc__)


if __name__ == "__main__":
    main()
