"""保留横屏安全矩形，按实际显示比例度量手势与背景。"""

from pathlib import Path

from patch388 import P, PKG
from v399s4.edit import body, edit


SOURCE_DIR = Path(__file__).resolve().parents[1] / "src/v399s5/screen"
SOURCES = tuple(SOURCE_DIR / name for name in ("MenuSurface.java", "ScreenBackground.java"))


def apply(smali_root):
    edit(Path(smali_root) / PKG, "MapPinch385", "span(IIII)F", body(f"""
    invoke-static {{p0, p1, p2, p3}}, {P}MenuSurface;->pinchSpan(IIII)F
    move-result p0
    return p0
"""))
