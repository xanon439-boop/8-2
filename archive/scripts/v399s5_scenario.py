"""Recompile scenario exchange and drop callbacks left by earlier builds."""

from pathlib import Path

from patch388 import PKG

SOURCES = (
    "src/v399s3-editor-interop/transaction/ScenarioGeneration399s.java",
    "src/v399s3-editor-interop/exchange/ScenarioStudioImport.java",
    "src/v399s3-editor-interop/exchange/ScenarioStudioData.java",
)
OBSOLETE = ("ScenarioStudioImport$$ExternalSyntheticLambda*.smali",)


def apply(smali_root):
    package = Path(smali_root) / PKG
    importer = (package / "ScenarioStudioImport.smali").read_text(encoding="utf-8")
    legacy = [f"ScenarioStudioImport$$ExternalSyntheticLambda{index}" for index in range(6)]
    for name in legacy:
        if name + ";" in importer:
            raise ValueError("剧本导入仍引用旧回调 " + name)
    for name in legacy:
        (package / (name + ".smali")).unlink(missing_ok=True)
