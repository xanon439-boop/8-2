#!/usr/bin/env python3
"""v399s60: silent realtime movement, hourly warfare hooks and daily UI units."""
import re
from pathlib import Path
from tempfile import TemporaryDirectory

import build_v399s59
from build_v399s56 import method_patch, operations, replace_block, require_hook
from build_v399s59 import ENGINE, P, PKG, prev

version = "v399s60"
WAR = P + "HourlyWarfare399s60;"


def sources(tmp):
    yield from build_v399s59.sources(tmp)
    yield Path(__file__).resolve().parents[1] / "src/v399s60-realtime/HourlyWarfare399s60.java"


def patch_arrow(body):
    call = f"invoke-virtual {{p1, p2}}, {P}Game;->autoBuildChooseProvinceMode(Z)V"
    before = ["const/4 p2, 0x0", call, f"sget-object p1, {P}CFG;->game:{P}Game;"]
    return require_hook(replace_block(body, before, [before[0], "nop", before[2]]), call, 0)


def patch_playback(body):
    require_hook(body, ".registers 17")
    action = P + "Game_Action;"
    roll = f"invoke-virtual {{v2}}, {action}->rollDices()V"
    flag = f"sget-boolean v2, {P}CFG;->SHOW_ALL_MOVES:Z"
    hook = f"invoke-static {{}}, {ENGINE}->suppressLegacyTurnPlayback()Z"
    code = [op for _, op in operations(body)]
    for show, silent, loop in (("745", "8a8", "1b8"), ("10e1", "1244", "8dc")):
        # Both edges overwrite v2 before use. Keep the native dice and battle calls.
        label = ":cond_" + silent
        require_hook(body, label)
        i = code.index(label)
        if code[i + 1:i + 4] != [
            f"sget-object v2, {P}CFG;->gameAction:{action}",
            f"invoke-virtual {{v2}}, {action}->battleSystemSelect()V",
            "goto/16 :goto_" + loop,
        ]:
            raise ValueError("Unexpected silent settlement at " + label)
        tail = [flag, "if-nez v2, :cond_" + show]
        guard = [hook, "move-result v2", "if-nez v2, " + label]
        body = replace_block(body, [roll] + tail, [roll] + guard + tail)
    return require_hook(body, hook, 2)


def patch_march(body):
    require_hook(body, ".registers 4")
    state = P + "DivisionModel$State;"
    head = ["add-int/lit8 p1, p1, 0x1", "if-ne v1, p1, :cond_b", "return-void", ":cond_b"]
    resume = f"invoke-static {{p0, v0}}, {P}LandMarch;->resume(I{state})V"
    store = f"iput p1, v0, {state}->marchTurnPlusOne:I"
    hook = f"invoke-static {{v1}}, {WAR}->shouldSkipMidnightMarch(I)Z"
    # v1's previous stamp is dead after the comparison. p1 stays turn + 1.
    label = ":s60_stamp_march"
    guarded = ["add-int/lit8 v1, p1, -0x1", hook, "move-result v1",
               "if-nez v1, " + label, resume, label, store]
    body = replace_block(body, head + [resume, store], head + guarded)
    return require_hook(require_hook(body, label), hook)


def patch_hit(body):
    require_hook(body, ".registers 21")
    # Instance method: p3/p4 are v19/v20. Scale once before both multiplications.
    hook = f"invoke-static/range {{p3 .. p4}}, {WAR}->scaleCombatHit(D)D"
    first = ["move-object/from16 v0, p0", "move/from16 v1, p2"]
    body = replace_block(body, [".end annotation"] + first,
                         [".end annotation", hook, "move-result-wide p3"] + first)
    return require_hook(body, hook)


PATCHES = {
    "Map_TouchManager$11": ("public extraAction(II)V", patch_arrow),
    "Game_Action": ("private timedBody_turnMoves()V", patch_playback),
    "PhaseSettlement": ("private static settleMarch(II)V", patch_march),
    "Daily398t$Hit": ("apply(Ljava/util/List;ID)V", patch_hit),
}

# Restrict edits to known display producers. Exclude persistence, timing and logs.
DISPLAY = frozenset("""
Advisors Alert352 Alert397x Army398t ArmyDesk ArmyLimit389 ArmyStats399s26
ArmyTraining ArmyView400 AuditRules
BattleDesk397p BattleReportLog Board400 BoardData400 CampaignOps CampaignReadout
CampaignRepairs CampaignRuleEditor CampaignRules CampaignStats CampaignTrade Claim359
CommanderLedger399s15 CommandHud326 ConscriptionRules ConstructionCalendar ConstructionOverview
CountryPanelChrome399s9 CountryPanelText399s9 Create379a Danger354 Decide358
DecisionDesk Designer398s Desk348 Dip345 Dip400 DipData400 DipDesk400
DiplomacyTransition DiplomaticIntel DivisionModel DivisionUi DockProject
DockyardConstruction EconomyRules EndTurn325 Equipment EventDataUi EventEditorUi
EventManpower EventTools FactoryConstruction FieldTouch Fix358k Fleet397v Fleet398t
FleetDesk FleetFuel FleetOverlay Focus398f FormationDesk FormationOrders FrontlineRules
FrontStatus FuelAccounts FuelLogistics FuelOperations GameUiPolish399s9 HarborOrders
Hi341 IndustrialPlan291 Industry9c IndustryUi IntelPanel399s9 Land397l Landing
LandingCombat LandingPlan LandMarch Law341 Law400 LawData400 LawDesk400 LineTransfer
ManpowerSupport Markers397r Marshal389Ui MobileReserve NativeConstruction NavalAlerts386
NavalCommand NavalDockWorks NavalFleetCard NavalIndustry NavalPanel398k NavalPressureMap
NavalUi OccMap340 PartyDecisions PartyDrift PartyElections PartyHistory PartyRoutes
PolicyCards PoliticalPower Production398z ProductionBoard ProductionDesk Progress398p
ProvinceResources279 Rail398t RailConstruction399s38 RailDesk399s37
Refit398s RefitQueueUi Research310 ResearchSettlement
ResearchUi ResourceEditor ResourceMap RifleMenu350 ScenarioSetup SeaAreas SeaLaneUx397j
SeaMap SeaPlan SpiritHover400s7 SpiritPanel399s9 SpiritRules Stats398e Stock398o
SupplyReplenishment SystemHub TemplateStatsUi TensionBalance Trade323 Trade339
TradeDesk400 TradeDeskView400 TradeLimit400s6f TradeMarket399s TradePanels399s
UiCopy Vol340 VolunteerRecall399s9b WarDiplomacyRules WarSupportRules WorkReview
WorldTensionDisplay
""".split())
STRING = re.compile(
    r'(?m)^([ \t]*const-string(?:/jumbo)?[ \t]+[vp]\d+,[ \t]*")'
    r'((?:[^"\\\r\n]|\\(?:u[0-9a-fA-F]{4}|[nrt]))*)("[ \t]*(?:#.*)?$)')
ESCAPE = re.compile(r"\\u([0-9a-fA-F]{4})")


def daily_text(match):
    prefix, raw, suffix = match.groups()
    value = ESCAPE.sub(lambda m: chr(int(m[1], 16)), raw)
    if ("回合" not in value and "下次结算" not in value) or re.search(
            r'[_{}"=]|[A-Za-z]回合|回合[A-Za-z]', value):
        return match[0]
    # Keep all unrelated escapes verbatim, including \u00b7.
    tokens = re.findall(r"\\u[0-9a-fA-F]{4}|.", raw)
    for hit in reversed(list(re.finditer("下次结算|回合", value))):
        start, end = hit.span()
        replacement = "日" if hit[0] == "回合" else "实时结算"
        if any(t.startswith("\\u") for t in tokens[start:end]):
            replacement = "".join(f"\\u{ord(c):04x}" for c in replacement)
        tokens[start:end] = [replacement]
    updated = "".join(tokens)
    return prefix + updated + suffix


def patch(host, text):
    if host in PATCHES:
        text = method_patch(text, *PATCHES[host])
    if host.partition("$")[0] in DISPLAY:
        text = STRING.sub(daily_text, text)
    return text


def overlay(smali):
    build_v399s59.overlay(smali)
    root = smali / PKG
    changes = {}
    for host in PATCHES:
        if not (root / (host + ".smali")).is_file():
            raise FileNotFoundError(host)
    for path in root.glob("*.smali"):
        host = path.stem
        if host not in PATCHES and host.partition("$")[0] not in DISPLAY:
            continue
        text = path.read_text(encoding="utf-8")
        after = patch(host, text)
        if after != text:
            if patch(host, after) != after:
                raise ValueError("Non-idempotent s60 patch: " + host)
            changes[path] = after
    for path, after in changes.items():
        path.write_text(after, encoding="utf-8")


if __name__ == "__main__":
    with TemporaryDirectory(prefix=version + "-") as d:
        prev.old.prev.prev.old.s34.build(
            version, list(sources(Path(d))), overlay, __doc__, prev.old.prev.api,
        )
