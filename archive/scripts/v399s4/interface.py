"""手势只交给前台窗口；借原 Android 输入队列锁撤销旧视口事件。"""
from patch388 import P, once
from .edit import edit, insert_first
import re

SOURCES = ["src/v399s4/interface/" + name + ".java" for name in ("MenuSurface", "Margin358", "HudInput399s")]
HUD = P + "HudInput399s;->"
ANDROID = "Lcom/badlogic/gdx/backends/android/DefaultAndroidInput;"


def apply(root):
    edit(root, "AoCGame", "resize(II)V", lambda s: once(s,
        "    invoke-static {}, " + P + "TradeDesk400;->cancelInteraction()V\n\n    invoke-static {}, " + P + "MapPinch385;->clear()V\n\n", ""))
    for phase, (name, signature) in enumerate((("touchDown", "IIII"), ("touchDragged", "III"), ("touchUp", "IIII"))):
        edit(root, "AoCGame", f"{name}({signature})Z", insert_first(f"""
    const/4 v0, {phase}
    invoke-static {{v0, p1, p2, p3}}, {HUD}route(IIII)Z
    move-result v0
    if-eqz v0, :native_input399s
    return v0
    :native_input399s"""))
    for name in ("actionDown", "actionMove", "actionUp"):
        def capture(s):
            return re.sub(r"^(    )return (v\d+)$", lambda m:
                f"    invoke-static {{{m[2]}, p0}}, {HUD}captureResult(Z{P}MenuManager;)Z\n    move-result {m[2]}\n"+m[0], s, flags=re.M)
        edit(root, "MenuManager", name + "(II)Z", capture)
    edit(root, "MenuManager", "setVisible_InGame_MapModes(Z)V", insert_first(
        f"\n    invoke-static {{p0, p1}}, {HUD}setModes({P}MenuManager;Z)V"))
    edit(root, "FieldTouch", "permitted()Z", insert_first(f"""
    sget-object v0, {P}CFG;->menuManager:{P}MenuManager;
    invoke-static {{v0}}, {HUD}mapModes({P}MenuManager;)Z
    move-result v0
    if-eqz v0, :field_allowed399s
    const/4 v0, 0x0
    return v0
    :field_allowed399s"""))
    path = root.parents[4] / "com/badlogic/gdx/backends/android/DefaultAndroidInput.smali"
    src = path.read_text(encoding="utf-8")
    if "discardSurfacePointers()V" in src:
        raise ValueError("输入队列的基线不符")
    fields = [("realId", "I", "v1"), ("touched", "Z", "v2"), ("button", "I", "v2"),
              ("pressure", "F", "v2"), ("deltaX", "I", "v2"), ("deltaY", "I", "v2")]
    cleanup = "\n".join(f"""    iget-object v0, p0, {ANDROID}->{field}:[{kind}
    invoke-static {{v0, {reg}}}, Ljava/util/Arrays;->fill([{kind}{kind})V""" for field, kind, reg in fields)
    path.write_text(src + f"""
.method public discardSurfacePointers()V
    .locals 3
    const/4 v1, -0x1
    const/4 v2, 0x0
{cleanup}
    iget-object v0, p0, {ANDROID}->touchEvents:Ljava/util/ArrayList;
    :pending
    invoke-virtual {{v0}}, Ljava/util/ArrayList;->size()I
    move-result v1
    if-eqz v1, :done
    add-int/lit8 v1, v1, -0x1
    invoke-virtual {{v0, v1}}, Ljava/util/ArrayList;->remove(I)Ljava/lang/Object;
    move-result-object v1
    iget-object v2, p0, {ANDROID}->usedTouchEvents:Lcom/badlogic/gdx/utils/Pool;
    invoke-virtual {{v2, v1}}, Lcom/badlogic/gdx/utils/Pool;->free(Ljava/lang/Object;)V
    goto :pending
    :done
    return-void
.end method
""", encoding="utf-8")
