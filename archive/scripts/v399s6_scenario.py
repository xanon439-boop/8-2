"""剧情到期后，从所选作者剧本交付原生事件。"""

SOURCES = ("src/v399s4/authority/ScenarioFlowRules399s.java",)


def apply(smali_root):
    # Source overlay; the existing runtime call sites already enter this class.
    pass
