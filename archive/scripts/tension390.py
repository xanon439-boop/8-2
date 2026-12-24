"""为实际 v359e 紧张度账本接入普通来源的三日额度。"""

from patch388 import P, cut, method, once, public_in_package

SNAP = P + "TensionBalance$Snapshot;"
NODE = P + "FocusTrees$Node;"
T = P + "Tension390;->"
LEGACY = P + "Tension359;->"
BALANCE = P + "TensionBalance;->"


def snapshot(source):
    old = ".field entries359e:Ljava/util/HashMap;\n"
    return once(source, old, old + "\n.field tensionPending390:Ljava/util/List;\n"
                "\n.field tensionSources390:Ljava/util/Set;\n"
                "\n.field tensionClaims390:Ljava/util/Set;\n"
                "\n.field tensionClaimTurn390:I\n"
                "\n.field tensionClock390:Z\n"
                "\n.field tensionDay390:J\n"
                "\n.field tensionRoom390:F\n")


def legacy(source):
    source = public_in_package(source, ["credit", "entries"])
    init = "    :cond_13\n"
    source = method(source, "add(IF)V", lambda body: once(
        body, init, init + "    invoke-static {v1, p0, p1}, " + T + "positive(" + SNAP + "IF)Z\n\n"
        "    move-result v2\n\n    if-nez v2, :cond_31\n\n"))
    settle = "    invoke-static {v0}, " + LEGACY + "script(" + SNAP + ")V\n"
    source = method(source, "advance()V", lambda body: once(body, settle, settle + "\n"
        "    invoke-static {v0}, " + T + "advance(" + SNAP + ")V\n"))

    def claim(body):
        body = once(body, ".registers 4", ".registers 5")
        size = "    invoke-static {p1}, " + LEGACY + "size(I)F"
        body = once(body, size, "    move v2, p1\n\n" + size)
        return cut(body, "    invoke-static {v0, p1}, " + BALANCE + "apply(", "    return-void\n.end method",
                   "    invoke-static {v0, p0, v2, p1}, " + T + "claim(" + SNAP + "IIF)V\n\n")

    def war(body):
        body = once(body, ".registers 9", ".registers 10")
        size = "    invoke-static {p1}, " + LEGACY + "size(I)F"
        body = once(body, size, "    move v7, p1\n\n" + size)
        return cut(body, "    invoke-static {v0, v1}, " + BALANCE + "apply(", "    :cond_64\n",
                   "    invoke-static {v0, p0, v7, v1}, " + T + "war(" + SNAP + "IIF)V\n\n")

    def treaty(body):
        return cut(body, "    .line 218\n", "    :cond_70\n",
                   "    iget v0, v0, " + P + "PeaceTreaty_Demands;->iCivID:I\n\n"
                   "    invoke-static {p0, v0, v1}, " + T + "treaty(" + SNAP + "IF)V\n\n"
                   "    goto :goto_7\n\n")

    source = method(source, "claimDone(II)V", claim)
    source = method(source, "war(II)V", war)
    return method(source, "charge(" + SNAP + "Ljava/util/List;)V", treaty)


def balance(source):
    def focus(body):
        anchor = "    .registers 4\n"
        return once(body, anchor, anchor + "\n    invoke-static {p0}, " + T + "positiveFocus(F)Z\n\n"
                    "    move-result v0\n\n    if-nez v0, :cond_1d\n")

    source = method(source, "focus(FLjava/lang/String;)V", focus)
    source = method(source, "ledger()" + SNAP, lambda body: cut(
        body, "    :cond_48\n", "    :cond_63\n",
        "    :cond_48\n    invoke-static {v0, v2}, " + T + "migrateDeferred(" + SNAP + "F)V\n\n"))
    anchor = "    iput p0, v0, " + SNAP + "->deferredApplied:F\n"
    source = method(source, "set(F)V", lambda body: once(body, anchor, anchor + "\n"
                    "    invoke-static {v0}, " + T + "resetPending(" + SNAP + ")V\n"))
    return method(source, "breakdown()Ljava/lang/String;", lambda body: once(
        body, "    return-object v0\n.end method", "    invoke-static {v0}, " + T
        + "breakdown(Ljava/lang/String;)Ljava/lang/String;\n\n"
        "    move-result-object v0\n\n    return-object v0\n.end method"))


def focus_action(source):
    return method(source, "run()V", lambda body: (
        ".method public run()V\n    .registers 3\n\n"
        "    iget v0, p0, " + P + "Tension359$1;->val$civ:I\n\n"
        "    iget-object v1, p0, " + P + "Tension359$1;->val$node:" + NODE + "\n\n"
        "    invoke-static {v0, v1}, " + T + "focusNode(I" + NODE + ")V\n\n"
        "    return-void\n.end method"))


def focus_legacy(source):
    return method(source, "applyEffects(I" + NODE + ")V", lambda body: once(
        body, "    invoke-static {p0, v1}, " + LEGACY + "add(IF)V",
        "    invoke-static {p0, p1}, " + T + "focusNode(I" + NODE + ")V"))


def patch(root):
    transforms = {
        "TensionBalance$Snapshot": snapshot,
        "Tension359": legacy,
        "TensionBalance": balance,
        "Tension359$1": focus_action,
        "FocusTrees": focus_legacy,
    }
    edits = {}
    for name, transform in transforms.items():
        path = root / (name + ".smali")
        edits[path] = transform(path.read_text(encoding="utf-8"))
    for path, data in edits.items():
        path.write_text(data, encoding="utf-8")
