"""KR 1.7.1 的条件及奖励如何映射到本模组。脚本在构建阶段转换，不向游戏注入可执行文本。"""
import math
import re
from collections import Counter

from pdx import get, all_


# 原作由事件选择的政治路线。在 AoC2 改为在国策页选择一项，完成后由存档的国策 ID 锁定路线。
CHOICES = (
    ("GER_red_general", "GER_conservative_revolution", "GER_victory_of_democracy"),
    ("USA_president_borah", "USA_president_landon", "USA_president_olson", "USA_president_long"),
    ("USA_gmbill_fails", "USA_gmbill_succeeds"),
    ("USA_american_caesar", "USA_democracy_triumphs"),
    ("RUS_right_victory", "RUS_centre_victory", "RUS_left_victory", "RUS_totalist_victory"),
    ("ENG_home_rule", "ENG_status_quo", "ENG_political_commissars"),
    ("AUS_sdap_industrial_workers_council", "AUS_cs_national_austerity_council"),
    ("AUS_status_quo", "AUS_military_occupation", "AUS_embrace_pluralism"),
    ("JAP_protect_constitutional_government", "JAP_military_centralism", "JAP_showa_restoration"),
    ("JAP_dawn_of_a_revolution", "JAP_white_dawn_eclipses_red_sun", "JAP_form_transitional_government"),
)
ROUTES = {
    "GER_is_du_path": "GER_victory_of_democracy",
    "GER_is_swr_path": "GER_conservative_revolution",
    "GER_is_schleicher_path": "GER_red_general",
    "APG_long_in_power": "USA_president_long",
    "RUS_wrangel_path": "RUS_black_baron",
    "RUS_savinkov": "RUS_control_supreme_court",
}
PRESIDENTS = CHOICES[1]
# AoC2剧本以1936年1月开局。只在缺失的事件入口设置替代门槛；
# 原脚本明确的日期由通用条件翻译器保留。
EARLIEST = {
    **dict.fromkeys(PRESIDENTS, 19361103),
    "GER_von_schleicher_cabinet": 19360203,
    "AUS_elections": 19360101, "AUS_ausgleich": 19370101,
    "FRA_the_congress_of_the_internationale": 19360501,
    "CAN_quebec_in_flames": 19360101, "CAN_americans_at_war": 19370301,
    "USA_victory_in_the_civil_war": 19370301,
    "JAP_NSA_focus": 19360201,
}
AFTER = {
    **{key: ["GER_von_schleicher_cabinet"] for key in CHOICES[0]},
    "USA_victory_in_the_civil_war": list(PRESIDENTS),
    "USA_democracy_triumphs": ["USA_victory_in_the_civil_war"],
    "USA_american_caesar": ["USA_victory_in_the_civil_war"],
    "CAN_quebec_in_flames": ["CAN_kings_speech"],
    "AUS_ausgleich": ["AUS_elections"],
}
TITLES = {
    "GER_von_schleicher_cabinet":"施莱歇尔内阁", "GER_arbeitsschlacht":"就业攻势", "GER_renew_rathenauplan":"重启拉特瑙计划",
    "GER_red_general":"红色将军的政权", "GER_conservative_revolution":"保守革命", "GER_victory_of_democracy":"民主的胜利",
    "GER_master_of_the_world":"世界的主人", "GER_leader_of_the_flock":"引领诸国", "GER_european_brotherhood":"欧洲兄弟情谊",
    "GER_france_invaded":"工团主义的打击", "GER_invade_france":"沙恩霍斯特行动", "GER_army_reform_stuff":"启动军事改革",
    "GER_pax_germanica":"德意志治下的和平", "GER_bauer_putsch":"鲍尔政变", "GER_the_republic":"德意志共和国",
    "FRA_vanguard_of_the_revolution":"革命先锋", "FRA_the_congress_of_the_internationale":"第三国际代表大会",
    "FRA_office_des_chemins_de_fer":"铁路局", "FRA_build_the_autoroutes":"修建高速公路", "FRA_integrate_the_corps_francs":"整编自由军团",
    "FRA_the_riflemans_friend":"步枪手之友", "FRA_eyes_on_the_ligne_bleue":"望向孚日山脉", "FRA_restructure_the_marine_federale":"改组联邦海军",
    "FRA_la_lutte_aerienne":"空中斗争", "ENG_tuc":"1936年工会代表大会", "ENG_the_common_land":"公共土地", "ENG_centralise_officers":"集中规划",
    "ENG_officer_autonomy":"保留军官自主权", "ENG_revolutionary_admiralty":"检阅共和海军", "ENG_international":"不列颠与第三国际",
    "CAN_kings_speech":"国王的演说", "CAN_quebec_in_flames":"魁北克烽火", "CAN_crown_corporations":"王室公司", "CAN_expand_air_force":"扩建空军",
    "CAN_overhaul_navy":"整顿海军", "CAN_address_army":"整顿陆军", "CAN_americans_at_war":"美国陷入战争", "CAN_return_of_the_king":"国王归来",
    "AUS_military_expansion":"扩建奥地利军队", "AUS_eco_council":"经济复兴计划", "AUS_elections":"1936年大选", "AUS_ausgleich":"奥匈妥协",
    "AUS_protector_of_the_balkans":"巴尔干的保护者", "RUS_control_supreme_court":"控制最高法院", "RUS_democracy_restored":"恢复民主",
    "RUS_triumphant_russian_nation":"胜利的俄罗斯", "RUS_black_baron":"黑男爵", "RUS_revolution_from_above":"选票革命",
    "RUS_red_flag_over_kremlin":"克里姆林宫上空的红旗", "RUS_second_stage_of_revolution":"革命的第二阶段",
    "RUS_ascendance_of_the_cult_of_action":"行动崇拜的兴起", "RUS_self_determination":"各民族自决",
    "RUS_right_victory":"重振马克思主义社会民主派", "RUS_centre_victory":"劳动解放", "RUS_left_victory":"争取民主", "RUS_totalist_victory":"革命不朽",
    "RUS_relief_work":"组织救济", "RUS_address_the_army":"整顿陆军", "RUS_boldyrev_plan":"博尔德列夫派的遗产",
    "RUS_expand_okhrana":"巩固安全机构", "RUS_rehabilitate_red_army":"重建红军", "RUS_third_europe":"第三欧洲",
    "RUS_evaluate_VVFR":"评估空军", "RUS_inspect_VMFR":"检阅海军", "RUS_steel_divisions":"钢铁之师",
    "USA_social_security_act":"社会保障法案", "USA_president_borah":"博拉总统", "USA_president_landon":"兰登总统",
    "USA_president_olson":"奥尔森总统", "USA_president_long":"朗总统", "USA_war_department":"扩充陆军部", "USA_victory_in_the_civil_war":"内战后的胜利",
    "USA_gmbill_fails":"加纳－瓦格纳法案未通过", "USA_gmbill_succeeds":"加纳－瓦格纳法案获通过", "USA_democracy_triumphs":"民主凯旋",
    "USA_american_caesar":"美利坚的凯撒", "USA_navy":"美国海军", "USA_back_in_business":"重振经济", "APG_every_man_a_king":"人人皆国王",
    "JAP_NSA_focus":"国家安全保障法", "JAP_land_reform_focus":"土地改革", "JAP_revise_imperial_defence_policy":"修订帝国国防方针",
    "JAP_rising_sun":"八纮一宇", "JAP_showa_restoration":"昭和维新", "JAP_form_transitional_government":"成立过渡政府",
    "JAP_dawn_of_a_revolution":"革命的曙光", "JAP_white_dawn_eclipses_red_sun":"白色黎明遮蔽红日",
    "JAP_create_the_national_police_reserve":"组建警察预备队", "JAP_create_the_coastal_security_force":"建立海岸警备队",
}
SUFFIXES = {"totalist":"极", "syndicalist":"工", "radical_socialist":"激", "social_democrat":"社",
            "social_liberal":"自", "market_liberal":"贸", "social_conservative":"保",
            "authoritarian_democrat":"威", "paternal_autocrat":"家", "national_populist":"国"}
GOV_TESTS = {"has_socialist_government":"极工激", "has_democratic_government":"社自贸保", "has_liberal_government":"社自贸",
             "has_elected_government":"社自贸保", "has_authoritarian_government":"威家国"}
GOV_ROUTES = {"ENG_home_rule":"激", "ENG_status_quo":"工", "ENG_political_commissars":"极",
              "AUS_sdap_industrial_workers_council":"社", "AUS_cs_national_austerity_council":"保"}
STATS = {
    "num_of_civilian_factories": "factories.civilian", "num_of_military_factories": "factories.military",
    "num_of_naval_factories": "navy.dockyards", "has_manpower": "manpower.available",
    "threat": "world.tension", "has_war_support": "support.base", "has_stability": "happiness",
}
MAJORS = ("GER", "FRA", "ENG", "CAN", "AUS", "RUS", "USA", "JAP")
NAMES = dict(zip(MAJORS, ("德国", "法兰西公社", "不列颠联盟", "加拿大", "奥地利", "俄罗斯", "美国", "日本")))


def group(kind, items):
    kept = []
    for term in items:
        if term is not None and term not in kept: kept.append(term)
    items = kept
    if not items:
        return None
    truth = kind == "all"
    if ["always", not truth] in items: return ["always", not truth]
    items = [item for item in items if item != ["always", truth]]
    if not items: return ["always", truth]
    return items[0] if len(items) == 1 else [kind, *items]


def number(value):
    try:
        return float(value) if isinstance(value, str) and math.isfinite(float(value)) else None
    except ValueError:
        return None


def game_date(value):
    year, month, day = map(int, value.split("."))
    return year * 10000 + month * 100 + day


def predicate(key, op, val, own, ident, unknown):
    if key in ("tooltip", "log", "set_temp_variable"):
        return None
    if key in ("AND", "OR", "NOT", "hidden_trigger", "custom_override_tooltip") and isinstance(val, list):
        before = len(unknown)
        children = [predicate(k, o, v, own, ident, unknown) for k, o, v in val]
        # 不完整的 OR 或取反无法代表整个条件。交给节点的等效事件处理。
        if key in ("OR", "NOT") and len(unknown) > before:
            return None
        found = group("any" if key in ("OR", "NOT") else "all", children)
        if key == "NOT" and found:
            return ["always", not found[1]] if found[0]=="always" else ["not", found]
        return found
    if key == "has_government" and isinstance(val, str) and val in SUFFIXES:
        code = SUFFIXES[val]
        if GOV_ROUTES.get(ident) == code: return ["always", True]
        return ["ideology", code]
    if key in GOV_TESTS and val in ("yes", "no"):
        test = ["ideology", GOV_TESTS[key]]
        return test if val == "yes" else ["not",test]
    if key == "country_exists" and isinstance(val, str) and val in MAJORS:
        return ["exists", val]
    if key == "has_completed_focus" and val in own:
        return ["done", val]
    if key in ROUTES and ROUTES[key] in own and val in ("yes", "no"):
        # 解锁本路线的根国策不能反过来要求已经完成它自己。
        if ROUTES[key] == ident:
            return ["always", val == "yes"]
        return ["route" if val == "yes" else "notRoute", ROUTES[key]]
    if key in ("has_war", "is_subject") and val in ("yes", "no"):
        return ["war" if key == "has_war" else "subject", val == "yes"]
    if key == "date" and isinstance(val, str) and re.fullmatch(r"\d{4}\.\d{1,2}\.\d{1,2}", val):
        return ["date", op, game_date(val)]
    if key in STATS and number(val) is not None:
        return ["stat", STATS[key], op, round(number(val) * (100 if key in ("threat", "has_war_support", "has_stability") else 1), 6)]
    if key == "has_war_with" and isinstance(val, str) and val in MAJORS:
        return ["warWith", val]
    if key in MAJORS and isinstance(val, list):
        # 外国作用域只转换已实装的八国国策或战争状态。
        children = []
        for k, o, v in val:
            if k == "has_completed_focus" and isinstance(v, str) and v.startswith(key + "_"):
                children.append(["foreignDone", key, v])
            elif k == "has_war" and v in ("yes", "no"):
                children.append(["foreignWar", key, v == "yes"])
            else:
                unknown.append(str(k))
        return group("all", children)
    if key == "always" and val == "yes":
        return ["always", True]
    unknown.append(str(key))
    return None


def gate(node, ids, tag):
    ident = get(node, "id")
    unknown, clauses = [], []
    for field in ("allow_branch", "available"):
        for block in all_(node, field):
            for k, op, v in block:
                clauses.append(predicate(k, op, v, ids, ident, unknown))
    if ident in EARLIEST:
        clauses.append(["date", ">=", EARLIEST[ident]])
    if ident in AFTER:
        clauses.append(group("any", (["done", key] for key in AFTER[ident])))
    if ident == "USA_victory_in_the_civil_war":
        clauses.append(["war", False])
    if ident == "CAN_americans_at_war":
        clauses.append(group("any", [["foreignWar", "USA", True], ["foreignDone", "USA", "USA_victory_in_the_civil_war"]]))
    result = group("all", clauses)
    return (None if result == ["always", True] else result), sorted(set(unknown))


# 模组当前的可结算库。分支需要独有的原作系统时，只兑现一项主题奖励，避免多重条件重复给奖。
THEMES = {
    "political": ("pp", 15, "政治协商", "focuses/pol_1.png"),
    "stability": ("happiness", 2, "稳定局势", "focuses/pol_1.png"),
    "trade": ("supply", 15, "贸易与运输", "focuses/ind_1.png"),
    "industry": ("research.boost_industry1", 6, "工业建设", "focuses/ind_1.png"),
    "production": ("infantryGear", 15, "生产动员", "focuses/ind_1.png"),
    "research": ("research.boost", 3, "科研投入", "focuses/ind_1.png"),
    "army": ("research.boost_plan1", 6, "陆军改革", "focuses/mil_1.png"),
    "navy": ("research.boost_dock1", 6, "海军建设", "focuses/gen_navy.png"),
    "air": ("research.boost", 4, "航空科研", "focuses/mil_1.png"),
    "manpower": ("manpowerPct", 0.002, "人力动员", "focuses/mil_1.png"),
    "war": ("warSupport", 2, "国防动员", "focuses/mil_1.png"),
}
# 复合筛选沿用原优先级。按完整标签匹配，AFFAIRS、REPAIRS 等词不含航空语义。
FILTERS = (
    ({"NAVY", "NAVY_BONUS", "NAVY_XP"}, "navy"),
    ({"AIR", "AIR_BONUS", "AIR_XP", "AIRFORCE", "AIRFORCE_BONUS", "AIRFORCE_XP"}, "air"),
    ({"ARMY", "ARMY_BONUS", "ARMY_XP"}, "army"),
    ({"MANPOWER"}, "manpower"), ({"RESEARCH"}, "research"),
    ({"INDUSTRY"}, "industry"), ({"PRODUCTION"}, "production"),
    ({"TRADE", "INTERNATIONAL_TRADE"}, "trade"),
    ({"WAR_SUPPORT", "ANNEXATION"}, "war"),
    ({"STABILITY", "RESISTANCE"}, "stability"),
    ({"POLITICAL", "POLITICAL_CHARACTER", "INTERNAL_AFFAIRS", "FOREIGN_AFFAIRS", "DOMESTIC_AFFAIRS"}, "political"),
)
DEDICATED = {
    "GER_renew_rathenauplan":("civilFactories", 1, "拉特瑙复苏计划转为兴建一座民用工厂"),
    "GER_arbeitsschlacht":("happiness", 3, "就业工程改善国内稳定"),
    "GER_von_schleicher_cabinet":("pp", 25, "组阁完成，开放内阁后续路线"),
    "CAN_kings_speech":("happiness", 3, "王室演说凝聚国内支持"),
    "CAN_quebec_in_flames":("warSupport", -2, "魁北克征兵争议降低战争支持"),
    "AUS_elections":("pp", 20, "国民议会选举产生组阁授权"),
    "ENG_tuc":("pp", 20, "工会代表大会授权新一轮施政"),
    "FRA_the_congress_of_the_internationale":("warSupport", 3, "国际代表大会通过共同防卫决议"),
    "JAP_NSA_focus":("pp", 15, "国会表决完成，开放国家安全路线"),
    "CAN_negotiate_with_duplessis":("happiness", 4, "与魁北克当局达成协商方案"),
    "CAN_send_in_the_rcmp":("warSupport", 3, "调动皇家骑警，强化征兵动员"),
    "AUS_embrace_pluralism":("happiness", 4, "多民族议会达成联邦安排"),
    "AUS_status_quo":("pp", 25, "续订妥协协议，巩固现有制度"),
    "AUS_military_occupation":("warSupport", 3, "实施军事接管，动员后备力量"),
    "JAP_protect_constitutional_government":("happiness", 4, "议会确认宪政路线"),
    "JAP_military_centralism":("militaryFactories", 1, "军部统一调配军工产能"),
    "JAP_showa_restoration":("warSupport", 4, "维新派取得军政支持"),
    "ENG_home_rule":("happiness", 3, "工会大会采纳地方自治路线"),
    "ENG_status_quo":("pp", 25, "工会大会确认现有制度"),
    "ENG_political_commissars":("warSupport", 3, "向部队派遣政治委员"),
    "RUS_control_supreme_court":("pp", 20, "调整最高法院后提升政府的施政能力"),
    "USA_victory_in_the_civil_war":("happiness", 5, "国内危机告一段落，启动战后重建"),
    "USA_gmbill_fails":("happiness", -2, "国会否决救济法案"),
    "USA_gmbill_succeeds":("civilFactories", 1, "国会通过法案，拨款建设民用工厂"),
    **{k:("pp", 20, "总统就职，其他候选人的路线关闭") for k in PRESIDENTS},
}
NATIVE = {"add_political_power": ("pp", 1), "add_stability": ("happiness", 100),
          "add_war_support": ("warSupport", 100), "add_manpower": ("manpower.available", 1), "add_research_slot": ("research.slots", 1)}
BUILD = {"add_one_random_civilian_factory":"civilFactories", "add_one_random_military_factory":"militaryFactories",
         "add_one_random_dockyard":"dockyards"}
FILTER_RE = re.compile(r"naval|navy|dockyard|fleet|admiral|submarine|destroyer|marine_federale")
ARMY_RE = re.compile(r"army|infantry|artillery|panzer|arm[oy]ur|doctrine|rifle|soldier|military")
IND_RE = re.compile(r"industr|economic|black_monday|cardgame|factory|railway|construction|industrial|recover")


def leaves(block):
    for key, op, val in block:
        if key == "hidden_effect" and isinstance(val, list):
            yield from leaves(val)
        else:
            yield key, val


def theme(node, script):
    filters = all_(node, "search_filters")
    tags = {str(v).removeprefix("FOCUS_FILTER_") for b in filters for k, _, v in b if k is None}
    for keys, category in FILTERS:
        if tags & keys:
            return category
    clue = " ".join((str(get(node, "icon", "")), get(node, "id"), script)).lower()
    if FILTER_RE.search(clue): return "navy"
    if re.search("aircraft|airforce|air_force|aviation", clue): return "air"
    if IND_RE.search(clue): return "industry"
    if ARMY_RE.search(clue): return "army"
    return "political"


def rewards(node, ident, gated, ids):
    block = get(node, "completion_reward", [])
    script = str(block).lower()
    kind = theme(node, script)
    sums, converted = Counter(), []
    claim = None
    def add(key, value):
        sums[key] += value
    for key, value in leaves(block):
        n = number(value)
        if key in NATIVE and n is not None:
            dest, scale = NATIVE[key]; add(dest, round(n * scale, 5))
        elif key in BUILD and value == "yes":
            add(BUILD[key], 1)
        elif key == "add_named_threat" and isinstance(value, list) and number(get(value, "threat")) is not None:
            add("tension", number(get(value, "threat")))
        elif key == "create_wargoal" and isinstance(value, list) and get(value, "target") in ("JAP", "PHI", "LEC"):
            claim = get(value, "target").lower()
        elif key == "random_owned_controlled_state" and isinstance(value, list):
            assigned = False
            for action in all_(value, "add_building_construction"):
                kind_name = {"industrial_complex":"civilFactories", "arms_factory":"militaryFactories",
                             "dockyard":"dockyards"}.get(get(action,"type"))
                level = number(get(action,"level"))
                if kind_name and level is not None and level > 0:
                    add(kind_name, int(level)); assigned = True
            if not assigned: converted.append(key)
        elif key == "add_doctrine_cost_reduction" and isinstance(value, list):
            category = get(value, "category",""); field = "research.boost_plan1"
            if "nav" in str(category): field = "research.boost_dock1"
            elif "air" in str(category): field = "research.boost"
            uses = number(get(value, "uses")) or 1
            add(field, max(1,round(6 * uses * (number(get(value,"cost_reduction")) or 1))))
        elif key == "add_tech_bonus" and isinstance(value, list):
            tech = str(value).lower()
            project = ("dock1" if FILTER_RE.search(tech) else "armor1" if "armor" in tech else
                       "industry1" if IND_RE.search(tech) else "motor1" if "motor" in tech else
                       "rifle1" if "infantry" in tech else "plan1" if "doctrine" in tech else "")
            add("research.boost" + ("_" + project if project else ""), max(1, round(6 * (number(get(value,"bonus")) or 1))))
        elif key not in ("log","custom_effect_tooltip","show_ideas_tooltip","effect_tooltip","mark_focus_tree_layout_dirty",
                         "set_temp_variable","custom_override_tooltip","unlock_decision_tooltip"):
            converted.append(str(key))
    text = ""
    if ident in DEDICATED:
        field, amount, text = DEDICATED[ident]
        # 同一资源已有来自原作的明确数额时，保留原数额。
        if not sums[field]: add(field, amount)
    elif "bm_card" in script or "black_monday_card" in script:
        add("research.boost_industry1", 6)
        text = "经济危机卡牌改为工业复苏投资"
        kind = "industry"
    elif converted or not any(sums.values()):
        field, amount, text = THEMES[kind][:3]
        if not sums[field]:
            add(field, amount)
        text += "按本国对应的政策效果结算"
    effects, stats = {}, []
    for k, v in sums.items():
        if v:
            v = round(v, 5)
            if float(v).is_integer(): v = int(v)
            if "." in k: stats.append(f"{k} add {v}")
            else: effects[k] = v
    if claim: effects["claimTag"] = claim
    return effects, stats, text, kind, sorted(set(converted))
