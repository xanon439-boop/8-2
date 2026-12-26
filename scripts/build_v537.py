#!/usr/bin/env python3
"""v537: prune legacy flag panels, decisions, AI actions and hot-path logging."""
import argparse
import hashlib
import re
from pathlib import Path
from tempfile import TemporaryDirectory

import build_v536 as prev

version = "v537"
P = prev.P
HUD = prev.HUD
base = prev.base
method = prev.method
unique = prev.unique
edit = prev.edit
strip_logs = prev.strip_logs


def sources(root):
    return prev.sources(root)


ACTION = "protected actionElement(I)V"
VISIBLE = P + "SliderMenu;->setVisible(Z)V"
AI_STYLE = P + "AI_Style;->"
DIP = P + "DiplomacyManager;->"


def _once(text, pattern, replacement):
    new, count = re.subn(pattern, replacement, text, flags=re.M)
    if count != 1:
        raise ValueError(f"v537 expected one match for {pattern}, found {count}")
    return new


def exec_lines(text, keep_labels=False):
    lines = (line.partition("#")[0].strip() for line in text.splitlines())
    return [line for line in lines if line and not line.startswith(".")
            and (keep_labels or not line.startswith(":"))]


def _contains(lines, sequence):
    return any(lines[i:i + len(sequence)] == sequence for i in range(len(lines)))


def _retire(text, instruction, tag, result=False):
    replacement = "    " + ("const/4 v0, 0x0" if result else "nop") + "  # v537 retired " + tag
    marker = "# v537 retired " + tag
    if marker not in text:
        pattern = "^    " + re.escape(instruction) + "$"
        if result:
            pattern += r"\s+move-result v0$"
        text = _once(text, pattern, replacement)
    match = re.search("^" + re.escape(replacement) + "$", text, re.M)
    if not match or text.count(marker) != 1 or instruction in text:
        raise ValueError(f"v537 incomplete retirement of {tag}")
    for line in text[match.end():].splitlines():
        line = line.strip()
        if re.match(r"^\.end\s+method\b", line):
            break
        if not line or line.startswith(("#", ".", ":")):
            continue
        if line.startswith("move-result"):
            raise ValueError("Orphaned move-result after _retire")
        break
    return text


def patch_menu_manager_flag_action(text):
    sig = "protected final setVisible_InGame_FlagAction(Z)V"
    body = method(text, sig)
    first = f"    invoke-virtual {{v0, p1}}, {VISIBLE}"
    zero = "    const/4 v2, 0x0"
    manager = P + "MenuManager;->"
    budget = f"    invoke-virtual {{p0, v0}}, {manager}setVisible_InGame_Budget(Z)V"
    early, separator, rest = body.partition("    const/4 v0, 0x0")
    rebuild, call, late = rest.partition(budget)
    panels = ("Bot_Left", "Bot_Right_Right", "Stats", "Bot_Right_Left")
    last = f"    invoke-virtual {{v1, p1}}, {VISIBLE}"
    hidden = first.replace("p1", "v2")
    closed = last.replace("p1", "v0")
    lines = exec_lines(body, keep_labels=True)
    if any(marker.strip() in lines for marker in (zero, hidden, closed)):
        fields = ["", "_BOT", "_BOT_RIGHT_LEFT", "_GRAPH_MODES"]
        fields += ["_" + panel.upper() for panel in panels]
        calls = [first] + [hidden] * 3 + [closed] * 4
        expected = []
        for i, (field, invoke) in enumerate(zip(fields, calls)):
            reg = "v1" if i < 4 else "v2"
            expected.extend([f"iget {reg}, p0, {manager}INGAME_FLAG_ACTION{field}:I", invoke.strip()])
        # Console and FocusTree use {p1, v0}, separate from the four {v1, v0} calls.
        other = f"invoke-virtual {{p1, v0}}, {VISIBLE}"
        events = [s for s in lines if "->INGAME_FLAG_ACTION" in s or
                  (s.startswith("invoke-") and "->setVisible(Z)" in s and s != other)]
        retired = {f"{P}Menu_InGame_FlagAction_{p};" for p in panels}
        branches = [s for s in lines if s.startswith(("if-", "goto"))]
        head, _, tail = "\n".join(lines).partition("\nconst/4 v0, 0x0\n")
        branch, _, after = tail.partition("\n")
        budget_line, _, companions = after.partition("\n")
        before_last = companions.rsplit(closed.strip(), 1)[0].replace(closed.strip(), "")
        if (events[:len(expected)] != expected or
                any(s.startswith("invoke-") for s in events[len(expected):]) or
                not _contains(head.splitlines(), [first.strip(), zero.strip()]) or head.count("v2") != 4 or
                any(s.startswith("new-instance") and s.split(",")[-1].strip() in retired for s in lines) or
                not re.fullmatch(r"if-eqz p1, :\w+", branch) or lines.count(budget.strip()) != 1 or
                budget_line != budget.strip() or companions.splitlines()[:1] != [branch.split()[-1]] or
                any(not s.split()[-1].startswith(":") or lines.count(s.split()[-1]) != 1 for s in branches) or
                companions.splitlines().count(closed.strip()) != 4 or re.search(r"\bv0\b", before_last)):
            raise ValueError("v537 incomplete FlagAction visibility patch")
        return text
    if (not separator or not call or early.count(first) != 4 or
            re.search(r"\bv2\b", early) or
            re.findall(r"->INGAME_FLAG_ACTION(\w*):I", early) !=
            ["", "_BOT", "_BOT_RIGHT_LEFT", "_GRAPH_MODES"]):
        raise ValueError("v537 unexpected FlagAction visibility sequence")
    # v2 is unused until the first iget after Budget. v0 stays zero from
    # the original branch through all four remaining companion calls.
    before, _, after = early.partition(first)
    early = before + first + "\n" + zero + after.replace(first, first.replace("p1", "v2"))
    get = "Ljava/util/List;->get(I)Ljava/lang/Object;"
    for panel in panels:
        cls = f"{P}Menu_InGame_FlagAction_{panel};"
        block = (f"iget-object v1, p0, {manager}menus:Ljava/util/List;",
                 f"iget v2, p0, {manager}INGAME:I",
                 f"invoke-interface {{v1, v2}}, {get}",
                 "move-result-object v1", "check-cast v1, Ljava/util/List;",
                 f"iget v2, p0, {manager}INGAME_FLAG_ACTION_{panel.upper()}:I",
                 f"new-instance v3, {cls}", f"invoke-direct {{v3}}, {cls}-><init>()V",
                 "invoke-interface {v1, v2, v3}, Ljava/util/List;->set(ILjava/lang/Object;)Ljava/lang/Object;")
        rebuild = _once(rebuild, "^    " + r"\s+".join(map(re.escape, block)) + r"\n+", "")
    if (not re.fullmatch(r"\s+if-eqz p1, :\w+\s+", rebuild) or late.count(last) != 4 or
            re.search(r"\bv0\b", late.rsplit(last, 1)[0]) or
            re.findall(r"->INGAME_FLAG_ACTION_(\w+):I", late)[:4] != [p.upper() for p in panels]):
        raise ValueError("v537 unexpected FlagAction reconstruction or v0 use")
    late = late.replace(last, closed)
    return text.replace(body, early + separator + rebuild + call + late, 1)


def patch_flag_action_stats(text):
    body = method(text, ACTION)
    new = _retire(body, f"invoke-static {{}}, {P}Menu_InGame_FlagAction;->clickStats()V", "FlagAction Stats")
    if "->clickStats()V" in new:
        raise ValueError("v537 legacy FlagAction Stats call remains")
    return text.replace(body, new, 1)


def patch_flag_action_bot(text):
    sig = "protected setVisible(Z)V"
    call = f"    invoke-super {{p0, p1}}, {VISIBLE}"
    forced = "    const/4 p1, 0x0\n" + call
    lines = exec_lines(method(text, sig))
    calls = [s for s in lines if s.startswith("invoke-") and "->setVisible(Z)" in s]
    if calls != [call.strip()]:
        raise ValueError("v537 unexpected FlagAction Bot visibility calls")
    index = lines.index(call.strip())
    if index and lines[index - 1] == "const/4 p1, 0x0":
        return text
    if "const/4 p1, 0x0" in lines:
        raise ValueError("v537 misplaced FlagAction Bot visibility guard")
    return edit(text, sig, call, forced)


def patch_decisions(text):
    sig = "protected constructor <init>()V"
    layout = f"    invoke-static {{v6, v4}}, {P}CountryPanelLive399s9;->layoutDecisions(Ljava/util/ArrayList;I)V"
    prune = f"    invoke-static {{v6}}, {HUD}pruneLegacyDecisionsList(Ljava/util/List;)V"
    ctor = method(text, sig)
    body = method(text, ACTION)
    guard = f"    invoke-static {{v0}}, {HUD}shouldBlockDecisionClick({P}MenuElement;)Z"
    # Both turn-state registers are dead here. The lookup overwrites the size in v0.
    if not re.search(r"^    \.(registers 4|locals 2)$", body, re.M):
        raise ValueError("v537 unexpected decision action layout")
    lookup = f"    invoke-virtual {{p0, p1}}, {P}SliderMenu;->getMenuElement(I){P}MenuElement;"
    dispatch = f"invoke-virtual {{v0, p1}}, {P}MenuElement;->actionElement(I)V"
    checked = f"""    if-ltz p1, :v537_dec_block
    invoke-virtual {{p0}}, {P}SliderMenu;->getMenuElementsSize()I
    move-result v0
    if-ge p1, v0, :v537_dec_block
{lookup}
    move-result-object v0
{guard}
    move-result v1
    if-eqz v1, :v537_dec_ok
    :v537_dec_block
    return-void
    :v537_dec_ok
    {dispatch}"""
    constructor = exec_lines(ctor)
    action = exec_lines(body, keep_labels=True)
    ctor_code = "\n".join(constructor)
    action_code = "\n".join(action)
    if ("->pruneLegacyDecisionsList(" in ctor_code or "->shouldBlockDecisionClick(" in action_code
            or ":v537_dec_" in action_code):
        sequence = exec_lines(checked, keep_labels=True)
        if (not _contains(constructor, [prune.strip(), layout.strip()]) or
                ctor_code.count("->pruneLegacyDecisionsList(") != 1 or ctor_code.count("->layoutDecisions(") != 1 or
                not _contains(action, sequence) or
                action_code.count("->getMenuElement(I)") != 1 or action_code.count("->getMenuElementsSize()") != 1 or
                action_code.count("->shouldBlockDecisionClick(") != 1 or action_code.count("->actionElement(I)V") != 1 or
                action_code.count(":v537_dec_block") != 3 or action_code.count(":v537_dec_ok") != 2):
            raise ValueError("v537 incomplete decision patch")
        return text
    text = edit(text, sig, layout, prune + "\n" + layout)
    new = _once(body, "^" + re.escape(lookup) + r"\s+move-result-object v0\s+" + re.escape(dispatch) + "$",
                checked)
    return text.replace(body, new, 1)


def patch_ai(text):
    text = _retire(text, f"invoke-virtual {{v3, v2}}, {AI_STYLE}playerInvestment(I)V", "playerInvestment")
    return _retire(text, f"invoke-virtual {{v2, v0}}, {AI_STYLE}manageVassalsTribute(I)V", "manageVassalsTribute")


def patch_ai_style(text):
    text = _retire(text, f"invoke-virtual {{p0, p1, v0, v2}}, {AI_STYLE}"
                   "abandonOrReleaseAsVassalProvinces(ILjava/util/List;Z)Z", "abandonOrReleaseAsVassalProvinces")
    text = _retire(text, f"invoke-virtual {{p0, p1}}, {AI_STYLE}tryToExpandBeforeCivilize(I)Z",
                   "tryToExpandBeforeCivilize", result=True)
    start = f"    iput v5, v4, {P}TradeRequest_List;->iFormCoalitionAgainst:I"
    end = f"    invoke-virtual {{v2, v7, v7, v3, v0}}, {P}CivPlans;->addNewWarPreparations(IIII)V"
    prefix, anchor, rest = text.partition(start)
    block, stop, suffix = rest.partition(end)
    if not anchor or not stop or start in rest or ".end method" in block:
        raise ValueError("v537 missing or ambiguous coalition block")
    trade = f"invoke-static {{v4, v7, v3}}, {DIP}sendTradeRequest(II{P}TradeRequest_GameData;)Z"
    block = _retire(block, trade, "coalitionTradeRequest")
    text = prefix + anchor + block + stop + suffix
    return _retire(text, f"invoke-static {{v4, v1, v5}}, {DIP}sendDefensivePactProposal(III)V",
                   "defensivePactProposal")


def patch_game_new_game(text):
    return strip_logs(text, "Game_NewGame", 28)


def patch_cfg(text):
    return strip_logs(text, "CFG", 24)


def patch_naval_invasion(text):
    return strip_logs(text, "CivArmyMission_NavalInvasion", 13)


def patch_province(text):
    return strip_logs(text, "Province", 10)


def patch_text_slider_line(text):
    return strip_logs(text, "TextSlider_Line", 10)


TARGETS = (
    ("MenuManager", patch_menu_manager_flag_action),
    ("Menu_InGame_FlagAction", patch_flag_action_stats),
    ("Menu_InGame_FlagAction_Bot", patch_flag_action_bot),
    ("Menu_InGame_CivInfo_Stats_Decisions", patch_decisions),
    ("AI", patch_ai),
    ("AI_Style", patch_ai_style),
    ("Game_NewGame", patch_game_new_game),
    ("CFG", patch_cfg),
    ("CivArmyMission_NavalInvasion", patch_naval_invasion),
    ("Province", patch_province),
    ("TextSlider_Line", patch_text_slider_line),
)


def overlay(work_dir):
    prev.overlay(work_dir)
    root = Path(work_dir) / base.PKG
    changes = {}
    for name, patch in TARGETS:
        path = root / (name + ".smali")
        raw = path.read_bytes().decode("utf-8")
        nl = "\r\n" if "\r\n" in raw else "\n"
        original = raw.replace(nl, "\n")
        patched = patch(original)
        if patch(patched) != patched:
            raise ValueError(f"{name}: non-idempotent v537 patch")
        if patched != original:
            changes[path] = patched.replace("\n", nl).encode("utf-8")
    for path, data in changes.items():
        path.write_bytes(data)


patch_smali_tree = overlay


def main():
    parser = argparse.ArgumentParser(add_help=False)
    parser.add_argument(
        "--output",
        type=Path,
        default=Path(__file__).resolve().parents[1] / "release" / version / "classes.dex",
    )
    args, _ = parser.parse_known_args()
    dex = args.output.resolve()
    sums = dex.with_name("SHA256SUMS.txt")
    if dex == sums:
        parser.error("DEX output conflicts with SHA256SUMS.txt")
    with TemporaryDirectory(prefix=version + "-") as d:
        base.prev.old.prev.prev.old.s34.build(
            version, list(sources(Path(d))), overlay, __doc__, base.prev.old.prev.api,
        )
    digest = hashlib.sha256(dex.read_bytes()).hexdigest()
    sums.write_bytes(f"{digest}  {dex.name}\n".encode("utf-8"))


if __name__ == "__main__":
    main()
