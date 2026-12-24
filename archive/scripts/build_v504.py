#!/usr/bin/env python3
"""v504: render Earth relief with a directional normal-map shader."""
import re
from pathlib import Path
from tempfile import TemporaryDirectory

import build_v502
import build_v503

version = "v504"
base = build_v503.base


def sources(folder):
    yield from build_v503.sources(folder)
    yield Path(__file__).resolve().parents[1] / "src/v504-hoi4map/Hoi4MapEngine504.java"


def redirect(text):
    for signature, args in (("draw(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;)V", "p0"),
                            ("dispose()V", "")):
        pattern = (r"(?ms)^(\.method static " + re.escape(signature)
                   + r")(\r?\n)(?:(?!^\.method ).)*?^\.end method(?=\r?$)")
        call = f"    invoke-static {{{args}}}, {base.P}Hoi4MapEngine504;->{signature}"
        text, count = re.subn(pattern, lambda m: m[2].join((
            m[1], "    .locals 0", call, "    return-void", ".end method")), text)
        if count != 1:
            raise ValueError(f"Expected one static Relief394.{signature}, found {count}")
    return text


def overlay(work_dir):
    build_v503.overlay(work_dir)
    path = Path(work_dir) / base.PKG / "Relief394.smali"
    original = path.read_bytes()
    patched = redirect(original.decode("utf-8")).encode("utf-8")
    if patched != original:
        path.write_bytes(patched)
    build_v502.verify_smali_integrity(work_dir)


if __name__ == "__main__":
    with TemporaryDirectory(prefix=version + "-") as d:
        base.prev.old.prev.prev.old.s34.build(
            version, list(sources(Path(d))), overlay, __doc__, base.prev.old.prev.api,
        )
