#!/usr/bin/env python3
"""v399s57: schedule hourly country AI and deduplicate midnight updates."""
import re
from pathlib import Path
from tempfile import TemporaryDirectory

import build_v399s56
from build_v399s56 import ENGINE, P, PKG, prev, replace_block, require_hook, operations

version = "v399s57"

# v0..v3 are locals, p0=v4 is the AI instance and p1=v5 is the country ID.
AI_METHOD = f""".method protected final runHourlyCountry399s57(I)Z
    .registers 6

    :try_start_s57
    sget-object v0, {P}CFG;->game:{P}Game;
    if-eqz v0, :s57_failed
    if-lez p1, :s57_failed
    invoke-virtual {{v0}}, {P}Game;->getCivsSize()I
    move-result v1
    if-ge p1, v1, :s57_failed
    invoke-virtual {{v0, p1}}, {P}Game;->getCiv(I){P}Civilization;
    move-result-object v0
    if-eqz v0, :s57_failed
    invoke-virtual {{v0}}, {P}Civilization;->getControlledByPlayer()Z
    move-result v1
    if-nez v1, :s57_failed

    iget-object v1, p0, {P}AI;->lAI_Styles:Ljava/util/List;
    if-eqz v1, :s57_failed
    invoke-virtual {{v0}}, {P}Civilization;->getAI_Style()I
    move-result v2
    if-ltz v2, :s57_failed
    invoke-interface {{v1}}, Ljava/util/List;->size()I
    move-result v3
    if-ge v2, v3, :s57_failed
    invoke-interface {{v1, v2}}, Ljava/util/List;->get(I)Ljava/lang/Object;
    move-result-object v1
    check-cast v1, {P}AI_Style;
    if-eqz v1, :s57_failed

    invoke-virtual {{v0}}, {P}Civilization;->getNumOfProvinces()I
    move-result v2
    if-lez v2, :s57_messages
    iput p1, p0, {P}AI;->iLoadingTurnActionsOfCivID:I
    invoke-virtual {{v1, p1}}, {P}AI_Style;->turnOrdersEssential(I)V
    invoke-virtual {{v1, p1}}, {P}AI_Style;->turnOrders(I)V
    goto :s57_done

    :s57_messages
    invoke-virtual {{v1, p1}}, {P}AI_Style;->respondToMessages(I)V
    :try_end_s57
    .catch Ljava/lang/Exception; {{:try_start_s57 .. :try_end_s57}} :catch_s57

    :s57_done
    const/4 v0, 0x1
    return v0

    :catch_s57
    move-exception v0
    :s57_failed
    const/4 v0, 0x0
    return v0
.end method
"""


SCHED = P + "HourlyScheduler399s57;"
NATIVE = "runHourlyCountry399s57(I)Z"
RES = P + "DivisionModel$Resources;"
GAIN = f"({P}DivisionModel$Division;{RES}D)D"


def sources(tmp):
    yield from build_v399s56.sources(tmp)
    src = Path(__file__).resolve().parents[1] / "src"
    for kind in ("engine", "gameplay"):
        yield from sorted((src / (version + "-" + kind)).rglob("*.java"))


def normalize(body):
    def clean(line):
        if not line.lstrip().startswith(("invoke-", "sget", "iget", "iput", "if-", "const/4", "check-cast", ".catch ")):
            return line
        line = re.sub(r"[ \t]*,[ \t]*", ", ", line)
        line = re.sub(r"[ \t]*\{[ \t]*", " {", line)
        return re.sub(r"[ \t]*\}", "}", line)
    return "\n".join(clean(line) for line in body.split("\n"))


def swap(body, registers, old, new, tail):
    body = normalize(body)
    prefix = "invoke-static {" + registers + "}, "
    body = replace_block(body, [prefix + old] + tail, [prefix + new] + tail)
    if old in body or body.count(new) != 1:
        raise ValueError("Conflicting hook " + new)
    require_hook(body, prefix + new)
    if tail[-1].startswith("if-eqz "):
        require_hook(body, tail[-1])
    return body


def patch_ai(body):
    require_hook(body, ":goto_169")
    body = swap(body, "v2", ENGINE + "->shouldRunAiCountryTurn(I)Z",
                SCHED + "->shouldRunMidnightAi(I)Z",
                ["move-result v3", "if-eqz v3, :goto_169"])
    code = [op for _, op in operations(body)]
    start = code.index("if-eqz v3, :goto_169")
    calls = [i for i, op in enumerate(code) if op.startswith("invoke-virtual ")
             and op.endswith(f", {P}AI_Style;->turnOrders(I)V")]
    if (len(calls) != 1 or not start < calls[0] < code.index(":goto_169")
            or not re.match(r"invoke-virtual \{[vp]\d+, v2\}, ", code[calls[0]])):
        raise ValueError("Unexpected AI turnOrders guard order")
    return body


def patch_rest(body):
    return swap(body, "v0, p1, v6, v7", P + "RestBridge43;->gain" + GAIN,
                P + "HourlyRecovery399s57;->dailyGain" + GAIN, ["move-result-wide v6"])


def patch_action(body):
    native = {
        "eco": f"invoke-static {{}}, {P}Turn_NewTurn;->updateGameData()V",
        "stab": f"invoke-virtual {{v1}}, {P}Game_NextTurnUpdate;->updateProvinceStability()V",
    }
    for old, new, label in (("MacroEconomyTick", "GameData", "eco"),
                            ("StabilityTick", "Stability", "stab")):
        body = swap(body, "", ENGINE + "->shouldRun" + old + "()Z",
                    SCHED + "->shouldRunMidnight" + new + "()Z",
                    ["move-result v1", f"if-eqz v1, :skip_{label}50"])
        target = f":skip_{label}50"
        require_hook(body, target)
        require_hook(body, native[label])
        code = [op for _, op in operations(body)]
        start = code.index(f"if-eqz v1, {target}")
        end = code.index(target)
        # s50 closes the stability timer inside the guard.
        tail = [native[label]]
        if label == "stab":
            tail = [
                f"sget-object v1, {P}CFG;->game_NextTurnUpdate:{P}Game_NextTurnUpdate;",
                f"invoke-static {{}}, {P}TurnTiming;->stabilityStart()V",
                native[label],
                f"invoke-static {{}}, {P}TurnTiming;->stabilityEnd()V",
            ]
        if code[start + 1:end] != tail:
            raise ValueError("Unexpected native call before " + target)
    for name, field, owner, method, overwrite in (
        ("Supply", "gameAction", "Game_Action", "updateIsSupplied", "sget-object"),
        ("Rank", "gameAction", "Game_Action", "buildRank_Score", "sget-boolean"),
        ("Cities", "game_NextTurnUpdate", "Game_NextTurnUpdate", "update", "sget-object"),
    ):
        hook = f"invoke-static {{}}, {SCHED}->shouldRunMidnight{name}()Z"
        label = ":s57_skip_" + name.lower()
        call = [f"sget-object v1, {P}CFG;->{field}:{P}{owner};",
                (f"invoke-static {{v1}}, {P}Cities399s24;->{method}({P}{owner};)V"
                 if name == "Cities" else f"invoke-virtual {{v1}}, {P}{owner};->{method}()V")]
        require_hook(body, call[1])
        code = [op for _, op in operations(body)]
        end = code.index(call[1]) + 1
        if end < len(code) and code[end] == label:
            end += 1
        if end >= len(code) or not code[end].startswith(overwrite + " v1, "):
            raise ValueError("Unsafe v1 reuse after " + method)
        guarded = [hook, "move-result v1", "if-eqz v1, " + label] + call + [label]
        body = replace_block(body, call + [code[end]], guarded + [code[end]])
        require_hook(body, hook)
        require_hook(body, guarded[2])
        require_hook(body, label)
        code = [op for _, op in operations(body)]
        if not code.index(guarded[2]) < code.index(call[1]) < code.index(label):
            raise ValueError("Unexpected guard order for " + method)
    return body


def patch_bridge(body):
    target = [
        ".registers 3", f"sget-object v0, {P}CFG;->oAI:{P}AI;",
        "if-nez v0, :cond_s57_ai", "const/4 v0, 0x0", "return v0",
        ":cond_s57_ai", f"invoke-virtual {{v0, p0}}, {P}AI;->{NATIVE}",
        "move-result v0", "return v0",
    ]
    code = [op for _, op in operations(normalize(body))
            if op not in (".prologue", ".end param")
            and not op.startswith((".locals ", ".registers ", ".param "))]
    if code not in (target[3:5], ["const/4 p0, 0x0", "return p0"], target[1:]):
        raise ValueError("Unexpected hourly AI bridge stub")
    return "\n".join("    " + op for op in target)


PATCHES = {
    "AI": ("protected final turnOrders()V", patch_ai),
    "HourlyScheduler399s57": ("public static invokeNativeAiCountry(I)Z", patch_bridge),
    "Turn_NewTurn": ("protected static doAction()V", patch_action),
    "DivisionModel": (f"static replenish({P}DivisionModel$State;{RES})V", patch_rest),
}


def patch(name, text):
    signature, transform = PATCHES[name]
    lines = text.split("\n")
    headers = [i for i, line in enumerate(lines)
               if " ".join(line.split()) == ".method " + signature]
    if len(headers) != 1:
        raise ValueError("Missing or duplicate " + signature)
    start = headers[0] + 1
    end = next(i for i in range(start, len(lines)) if lines[i].strip() == ".end method")
    lines[start:end] = transform("\n".join(lines[start:end])).split("\n")
    if name == "AI":
        methods = [i for i, line in enumerate(lines)
                   if line.strip().startswith(".method") and NATIVE in line]
        if not methods:
            lines.extend(["", AI_METHOD.strip(), ""])
        else:
            i, = methods
            expected = [op for _, op in operations(AI_METHOD)]
            actual = [op for _, op in operations(normalize("\n".join(lines[i:])))]
            if actual[:len(expected)] != expected:
                raise ValueError("Conflicting hourly AI implementation")
    return "\n".join(lines)


def overlay(smali):
    root = smali / PKG
    # s43, s50 and s52 require their original calls on first installation.
    # On replay validate the entire replacement set without reinstalling them.
    if NATIVE not in (root / "AI.smali").read_text(encoding="utf-8"):
        build_v399s56.overlay(smali)
    changes = {}
    for name in PATCHES:
        path = root / (name + ".smali")
        text = path.read_text(encoding="utf-8")
        after = patch(name, text)
        if patch(name, after) != after:
            raise ValueError("Non-idempotent s57 patch: " + name)
        if after != text:
            changes[path] = after
    for path, after in changes.items():
        path.write_text(after, encoding="utf-8")


if __name__ == "__main__":
    with TemporaryDirectory(prefix=version + "-") as d:
        prev.old.prev.prev.old.s34.build(
            version, list(sources(Path(d))), overlay, __doc__, prev.old.prev.api,
        )

