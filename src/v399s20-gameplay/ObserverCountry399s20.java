package age.of.civilizations2.jakowski.lukasz;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** One snapshot, built on demand. Never select a player or create a country state. */
final class ObserverCountry399s20 {
    private ObserverCountry399s20() {}

    static void rows(int civ, int tab, List<String> rows) {
        Civilization country = country(civ);
        if (country == null || country.civGameData == null) {
            rows.add("暂无国家资料");
            return;
        }
        if (tab == 0) politics(civ, country, rows);
        if (tab == 1) diplomacy(civ, country, rows);
        if (tab == 2) projects(civ, country.civGameData, rows);
    }

    private static Civilization country(int id) {
        return CFG.game != null && id > 0 && id < CFG.game.getCivsSize() ? CFG.game.getCiv(id) : null;
    }

    private static String text(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value.trim();
    }

    private static String name(int id) {
        Civilization c = country(id);
        return c == null || c.civGameData == null ? "国家 #" + id
                : text(c.civGameData.sCivName, text(c.civGameData.sCivTag, "国家 #" + id));
    }

    private static String label(String[] names, int index) {
        return names != null && index >= 0 && index < names.length ? names[index] : "编号 " + index;
    }

    private static Number number(Map<?, ?> map, Object key) {
        Object value = map == null ? null : map.get(key);
        return value instanceof Number ? (Number) value : Integer.valueOf(0);
    }

    private static void detail(List<String> rows, String lines) {
        if (lines != null) {
            for (String line : lines.split("[\\r\\n]+")) {
                if (!line.trim().isEmpty()) rows.add(line.trim());
            }
        }
    }

    private static void politics(int id, Civilization c, List<String> rows) {
        Save_Civ_GameData d = c.civGameData;
        IndustryRules$Country economy = d.industry;
        rows.add("【政府与领袖】");
        int ideology = c.getIdeologyID();
        String system = "编号 " + ideology;
        if (CFG.ideologiesManager != null && ideology >= 0 && ideology < CFG.ideologiesManager.getIdeologiesSize()) {
            Ideology government = CFG.ideologiesManager.getIdeology(ideology);
            if (government != null) system = text(government.getName(), system);
        }
        int capital = d.iCapitalProvinceID;
        Province seat = capital >= 0 && capital < CFG.game.getProvincesSize() ? CFG.game.getProvince(capital) : null;
        rows.add("政体 " + system + " · 首都 " + (seat == null ? "无" : text(seat.getName(), "省份 #" + capital))
                + " · 领土 " + c.getNumOfProvinces() + " 省");
        LeaderOfCiv_GameData leader = d.leaderData;
        String deputy = text(d.deputyName, leader == null ? null : leader.deputyName);
        rows.add("领袖 " + (leader == null ? "无" : text(leader.getName(), "未具名")) + " · 副手 " + text(deputy, "无"));
        if (leader != null) detail(rows, leader.getDesc());
        int pp = economy != null && economy.politicalPointsEncoded > 0 ? economy.politicalPointsEncoded - 1
                : economy != null && economy.persistedPpActive ? c.legacyPointBalance() : PoliticalPower.INITIAL_PP;
        rows.add("政治点 " + PoliticalPower.fmt(pp) + " · 外交点 " + d.iDiplomacyPoints / 10.0);
        rows.add("稳定度 " + Math.round(c.getStability() * 100) + "% · 基础稳定度 "
                + NationalStability370.openingPercent(c) + "% · 基础战争支持度 "
                + Math.round(WarSupportRules.base(c)) + "% · 厌战度 " + Math.round(d.fWarWeariness * 100) + "%");
        parties(d.partyPolitics184, rows);
        rows.add("【法律记录】");
        rows.add("经济法 " + label(EconomyRules.NAMES, d.iEconomyLaw));
        if (d.iEconomyLaw >= 0 && d.iEconomyLaw < EconomyRules.NAMES.length) {
            rows.add(EconomyRules.effects(d.iEconomyLaw).replace("\n", " · "));
        }
        rows.add("兵役法 " + label(ManpowerSupport.LAWS, d.iConscriptionLaw));
        if (d.iConscriptionLaw >= 0 && d.iConscriptionLaw < ManpowerSupport.LAWS.length) {
            rows.add(ConscriptionRules.effect(d.iConscriptionLaw));
        }
        if (economy == null) rows.add("暂无贸易法与占领法记录");
        else rows.add("贸易法 " + label(Law341.TRADE, economy.tradeLaw341)
                + " · 占领法 " + label(Law341.OCC, economy.occLaw341));
        advisors(id, economy, rows);
        rows.add("【民族精神】");
        int start = rows.size();
        if (d.lBonuses != null) {
            for (Object bonus : d.lBonuses) {
                if (bonus instanceof CivBonus_GameData) detail(rows, SpiritRules.detail((CivBonus_GameData) bonus));
            }
        }
        if (rows.size() == start) rows.add("暂无民族精神");
        decisions(id, economy, rows);
        String tag = text(d.sCivTag, "").toLowerCase(Locale.ROOT);
        rows.add("【候选顾问】");
        start = rows.size();
        for (Object item : Advisors.CATALOG) {
            if (!(item instanceof Advisors$Advisor)) continue;
            Advisors$Advisor a = (Advisors$Advisor) item;
            if ("any".equals(a.country) || tag.equals(a.country) || tag.startsWith(a.country + "_")) {
                rows.add(advisor(a.id) + " · 标准聘用费 " + a.costPP + " 政治点");
            }
        }
        if (rows.size() == start) rows.add("暂无候选名册");
    }

    private static void parties(PartyPolitics$State state, List<String> rows) {
        rows.add("【政党与选举】");
        if (state == null || state.parties == null || state.parties.length == 0) {
            rows.add("暂无政党记录");
            return;
        }
        int date = state.nextElection;
        rows.add(state.electionsPaused ? "大选暂停" : date <= 0 ? "暂无下届大选日期"
                : "预定大选 " + date / 10000 + " 年 " + date / 100 % 100 + " 月 " + date % 100 + " 日");
        int turn = Game_Calendar.TURN_ID;
        rows.add("宣传冷却 " + Math.max(0, state.nextDecision - turn)
                + " 回合 · 封禁冷却 " + Math.max(0, state.nextBan - turn) + " 回合");
        for (int i = 0; i < state.parties.length; i++) {
            String key = state.parties[i];
            if (key == null) continue;
            String title = key;
            try {
                title = text(PartyPolitics.displayName(state, i), key);
            } catch (RuntimeException missingCatalog) {
                // A save can still reference a party absent from the installed scenario.
            }
            LeaderOfCiv_GameData nominee = state.leader(i);
            String share = state.shares != null && i < state.shares.length ? PartyPolitics.percent(state.shares[i]) : "未知";
            rows.add(title + " " + share + (key.equals(state.incumbent) ? " · 执政" : "")
                    + (state.banned != null && state.banned.contains(key) ? " · 已封禁" : "")
                    + (nominee == null ? "" : " · 候选人 " + text(nominee.getName(), "未具名")));
        }
    }

    private static String advisor(String key) {
        if (text(key, "").isEmpty()) return "空缺";
        Advisors$Advisor a = (Advisors$Advisor) Advisors.BY_ID.get(key);
        return a == null ? key : text(a.name, key) + " " + text(a.role, "") + " " + Advisors.effectsText(a);
    }

    private static void advisors(int id, IndustryRules$Country economy, List<String> rows) {
        rows.add("【内阁顾问】");
        String[] slots = Advisors.sessionGame == CFG.game ? (String[]) Advisors.ACTIVE.get(id) : null;
        Collection<?> hired = Advisors.sessionGame == CFG.game ? (Collection<?>) Advisors.HIRED.get(id) : null;
        if (slots == null && economy != null) slots = economy.persistedAdvisors;
        if (hired == null && economy != null) hired = economy.persistedHiredAdvisors;
        if (slots == null || slots.length == 0) rows.add("暂无内阁任命");
        Set<String> active = new LinkedHashSet<String>();
        if (slots != null) {
            for (int i = 0; i < slots.length; i++) {
                rows.add("席位 " + (i + 1) + " · " + advisor(slots[i]));
                active.add(slots[i]);
            }
        }
        if (hired != null) {
            for (Object key : hired) {
                if (key instanceof String && !active.contains(key)) rows.add("已聘待任 · " + advisor((String) key));
            }
        }
    }

    private static void decisions(int id, IndustryRules$Country economy, List<String> rows) {
        rows.add("【国家决议】");
        Map<?, ?> due = economy == null ? null : economy.persistedDecisionCooldowns;
        int turn = Game_Calendar.TURN_ID;
        if (economy == null) rows.add("暂无决议执行记录");
        else rows.add("工业加班剩余 " + economy.overtimeTurns + " 回合 · 配给措施剩余 " + economy.rationTurns
                + " 回合 · 战时内阁剩余 " + (economy.persistedCabinetUntil > 0 ? Math.max(0, economy.persistedCabinetUntil - turn + 1) : 0) + " 回合");
        for (DecisionDesk$Decision item : DecisionDesk$Decision.values()) {
            String key = id + ":" + item.key;
            int until = DecisionsUi.sessionGame == CFG.game && DecisionsUi.COOLDOWNS.containsKey(key)
                    ? number(DecisionsUi.COOLDOWNS, key).intValue() : number(due, item.key).intValue();
            int left = Math.max(0, until - turn);
            if (economy != null) {
                if (item == DecisionDesk$Decision.RATION) left = economy.rationCooldown;
                if (item == DecisionDesk$Decision.FORCED_MILITIA) left = economy.militiaCooldown;
                if (item == DecisionDesk$Decision.OVERTIME) left = economy.overtimeCooldown;
            }
            rows.add(item.title + " · " + item.price + (left > 0 ? " · 冷却剩余 " + left + " 回合" : "")
                    + " · " + item.effect);
        }
    }

    private static void diplomacy(int id, Civilization c, List<String> rows) {
        Save_Civ_GameData d = c.civGameData;
        rows.add("【阵营与附属关系】");
        int alliance = d.iAllianceID;
        Alliance a = alliance > 0 && alliance < CFG.game.getAlliancesSize() ? CFG.game.getAlliance(alliance) : null;
        if (a == null) rows.add(alliance <= 0 ? "未加入阵营" : "阵营 #" + alliance + " 暂无资料");
        else {
            rows.add("阵营 " + text(a.getAllianceName(), "#" + alliance) + " · 第 " + a.getFormationTurnID() + " 回合成立");
            for (int i = 0; i < a.getCivilizationsSize(); i++) {
                rows.add("成员 " + name(a.getCivilization(i)));
            }
        }
        rows.add(d.iPuppetOfCivID > 0 && d.iPuppetOfCivID != id ? "宗主国 " + name(d.iPuppetOfCivID)
                + " · 独立倾向 " + amount(d.fVassalLiberityDisere) + "%" : "无宗主国");
        int start = rows.size();
        for (int i = 1; i < CFG.game.getCivsSize(); i++) {
            Civilization other = country(i);
            if (i != id && other != null && other.civGameData != null && other.civGameData.iPuppetOfCivID == id) {
                rows.add("附属国 " + name(i) + " · 独立倾向 " + amount(other.civGameData.fVassalLiberityDisere) + "%");
            }
        }
        if (rows.size() == start) rows.add("无附属国");
        rows.add("【当前战争】");
        start = rows.size();
        for (int i = 0; i < CFG.game.getWarsSize(); i++) {
            War_GameData w = CFG.game.getWar(i);
            if (w == null || !(w.getIsInAggressors(id) || w.getIsInDefenders(id))) continue;
            rows.add(text(w.warName236, "战争 #" + (i + 1)) + " · 第 " + w.getWarTurnID() + " 回合开战");
            for (int j = 0; j < w.getAggressorsSize(); j++) belligerent("进攻方", w.getAggressorID(j), rows);
            for (int j = 0; j < w.getDefendersSize(); j++) belligerent("防守方", w.getDefenderID(j), rows);
        }
        if (rows.size() == start) rows.add("无参战记录");
        rows.add("【各国关系与条约】");
        rows.add("关系依次为本国、对方的记录 · 条约显示剩余回合");
        start = rows.size();
        for (int i = 1; i < CFG.game.getCivsSize(); i++) {
            Civilization other = country(i);
            if (i == id || other == null || other.civGameData == null) continue;
            Number own = at(d.lRelation, i - 1);
            Number theirs = at(other.civGameData.lRelation, id - 1);
            StringBuilder line = new StringBuilder(name(i));
            line.append(" · 关系 ").append(own == null ? "无" : own).append(" / ").append(theirs == null ? "无" : theirs);
            if ((own != null && own.intValue() <= -100) || (theirs != null && theirs.intValue() <= -100)) line.append(" · 交战");
            // Symmetric treaties are stored only in the lower ID's triangular row.
            Civilization lower = id < i ? c : other;
            int index = Math.abs(i - id) - 1;
            treaty(line, "防御", lower.lDefensivePact, index, false);
            treaty(line, "互不侵犯", lower.lNonAggressionPact, index, false);
            treaty(line, "停战", lower.lTruce, index, false);
            treaty(line, "保障对方", c.lGuarantee, i - 1, true);
            treaty(line, "对方保障", other.lGuarantee, id - 1, true);
            treaty(line, "本国可通行", c.lMilitirayAccess, i - 1, false);
            treaty(line, "对方可通行", other.lMilitirayAccess, id - 1, false);
            bilateral(line, d.industry, i, "本国");
            bilateral(line, other.civGameData.industry, id, "对方");
            rows.add(line.toString());
        }
        if (rows.size() == start) rows.add("暂无其他国家");
    }

    private static void belligerent(String side, WarCiv_GameData member, List<String> rows) {
        if (member != null) rows.add(side + " " + name(member.getCivID()) + " · 伤亡 " + member.casualties195()
                + " · 平民死亡 " + member.getCivilianDeaths() + " · 经济损失 " + member.getEconomicLosses()
                + " · 占领 " + member.getConqueredProvinces() + " 省");
    }

    // The native getters extend short lists on read, including in legacy saves.
    private static Number at(List<?> values, int index) {
        Object entry = values != null && index >= 0 && index < values.size() ? values.get(index) : null;
        return entry instanceof Number ? (Number) entry : null;
    }

    private static void treaty(StringBuilder line, String title, List<?> values, int index, boolean unsigned) {
        Number entry = at(values, index);
        if (entry == null) return;
        int left = unsigned ? entry.intValue() & 255 : entry.intValue();
        if (left > 0) line.append(" · ").append(title).append(' ').append(left);
    }

    private static void bilateral(StringBuilder line, IndustryRules$Country d, int other, String who) {
        if (d == null) return;
        if (d.attache345 != null && d.attache345.contains(other)) line.append(" · ").append(who).append("派驻武官");
        if (d.embargo345 != null && d.embargo345.contains(other)) line.append(" · ").append(who).append("实施禁运");
    }

    // treeFor(), state() and the generic-tree migration may initialize or rewrite a save.
    // Resolve only already loaded definitions and use the live state only in its own session.
    private static List<?> focusTree(int id, String tag) {
        Map<?, ?> trees = FocusTrees.TREES;
        if (trees == null || trees.isEmpty()) return Collections.emptyList();
        if (tag != null) {
            String key = tag.toLowerCase(Locale.ROOT);
            try {
                String national = FocusClock391.nationalKey(id, key);
                List<?> tree = national == null ? null : (List<?>) trees.get(national);
                if (tree != null && (!tree.isEmpty() || ScenarioFocusAuthority.authoritative())) return tree;
                key = PartyGovernment.focusTreeTag(id, key);
            } catch (RuntimeException missingScenario) {
                // The original tag can still resolve a tree from the catalog.
            }
            List<?> tree = (List<?>) trees.get(key);
            int split = key == null ? -1 : key.indexOf('_');
            if (tree == null && split > 0) tree = (List<?>) trees.get(key.substring(0, split));
            if (tree != null) return tree.isEmpty() ? tree : PartyGovernment.addPoliticalFocuses(tree);
        }
        List<?> fallback = (List<?>) trees.get("any");
        return fallback == null ? Collections.emptyList() : fallback;
    }

    private static void include(Set<String> keys, Collection<?> extra) {
        if (extra == null) return;
        for (Object item : extra) {
            if (item instanceof String && !((String) item).isEmpty()) keys.add((String) item);
        }
    }

    private static Set<String> keys(Collection<?> source) {
        Set<String> result = new LinkedHashSet<String>();
        include(result, source);
        return result;
    }

    private static String title(Map<String, FocusTrees$Node> catalog, String key) {
        FocusTrees$Node n = catalog.get(key);
        return n == null ? key : text(n.name, key);
    }

    private static void links(List<String> rows, String label, List<?> links, Map<String, FocusTrees$Node> catalog) {
        if (links == null || links.isEmpty()) return;
        StringBuilder result = new StringBuilder();
        for (Object key : links) {
            if (!(key instanceof String)) continue;
            if (result.length() > 0) result.append("、");
            result.append(title(catalog, (String) key));
        }
        if (result.length() > 0) rows.add(label + " " + result);
    }

    private static void requirements(List<String> rows, FocusTrees$Node node, Map<String, FocusTrees$Node> catalog) {
        links(rows, "前置", node.prereq, catalog);
        if (node.prereqAny321 != null) {
            for (Object group : node.prereqAny321) {
                if (group instanceof List) links(rows, "前置任选其一", (List<?>) group, catalog);
            }
        }
        links(rows, "互斥", node.mutuallyExclusive, catalog);
    }

    private static String focusProgress(Map<String, FocusTrees$Node> nodes, String key, long days) {
        FocusTrees$Node n = nodes.get(key);
        return title(nodes, key) + " · " + days + (n == null ? "" : " / " + FocusClock391.days(n)) + " 天";
    }

    private static void projects(int id, Save_Civ_GameData d, List<String> rows) {
        IndustryRules$Country saved = d.industry;
        FocusTrees$CountryState live = FocusTrees.sessionGame == CFG.game
                ? (FocusTrees$CountryState) FocusTrees.STATES.get(id) : null;
        String active = live != null ? live.activeId : saved == null ? null : saved.persistedActiveFocus;
        int progress = live != null ? live.progress : saved == null ? 0 : saved.persistedFocusProgress;
        Map<?, ?> paused = live != null ? live.suspended253 : saved == null ? null : saved.persistedFocusSuspended253;
        Map<?, ?> carry = saved == null ? null : saved.pausedFocusDays390;
        Set<String> done = keys(live != null ? live.completed : saved == null ? null : saved.persistedCompletedFocuses);
        Set<String> suspended = keys(paused == null ? null : paused.keySet());
        if (carry != null) include(suspended, carry.keySet());
        suspended.remove(active);
        suspended.removeAll(done);
        Map<String, FocusTrees$Node> nodes = new LinkedHashMap<String, FocusTrees$Node>();
        for (Object value : focusTree(id, d.sCivTag)) {
            if (value instanceof FocusTrees$Node) {
                FocusTrees$Node n = (FocusTrees$Node) value;
                if (n.id != null) nodes.put(n.id, n);
            }
        }
        rows.add("【国策进度】");
        int extra = saved != null && active != null && active.equals(saved.focusClock148) ? saved.focusDayCarry148 : 0;
        rows.add(text(active, "").isEmpty() ? "暂无执行中的国策" : "执行中 " + focusProgress(nodes, active, 6L * progress + extra));
        rows.add("已完成 " + done.size() + " 项 · 暂停 " + suspended.size() + " 项");
        for (String key : suspended) {
            long days = 6L * number(paused, key).longValue() + number(carry, key).longValue();
            rows.add("暂停 " + focusProgress(nodes, key, days));
        }
        researchProgress(d.researchProjects, rows);
        rows.add("【国策树】");
        if (nodes.isEmpty()) rows.add("暂无国策目录");
        for (FocusTrees$Node n : nodes.values()) {
            String status = n.id.equals(active) ? "执行中" : done.contains(n.id) ? "已完成"
                    : suspended.contains(n.id) ? "暂停" : "未完成";
            rows.add(status + " · " + title(nodes, n.id) + " · " + FocusClock391.days(n) + " 天");
            requirements(rows, n, nodes);
            detail(rows, FocusTrees.effectsSummary(n));
        }
        for (String key : done) if (!nodes.containsKey(key)) rows.add("已完成 · 旧国策 " + key);
        researchCatalog(d.researchProjects, rows);
    }

    private static String amount(double value) {
        return Double.toString(Math.round(value * 100.0) / 100.0);
    }

    private static void researchProgress(Research$State state, List<String> rows) {
        rows.add("【科研进度】");
        if (state == null) {
            rows.add("暂无科研记录");
            return;
        }
        rows.add("科研槽 " + state.slots + " · 已掌握 " + (state.done == null ? 0 : state.done.size())
                + " 项 · 基础速度 " + amount(state.speed) + "% · 待用工作量 " + amount(state.boost));
        Set<String> paused = keys(state.suspended);
        if (state.progress != null) include(paused, state.progress.keySet());
        if (state.done != null) paused.removeAll(state.done);
        for (int i = 0; i < state.slots; i++) {
            String key = state.running != null && i < state.running.length ? state.running[i] : null;
            paused.remove(key);
            rows.add("槽位 " + (i + 1) + " · " + researchWork(state, key));
        }
        for (String key : paused) rows.add("暂停 " + researchWork(state, key));
        Set<String> branches = keys(state.branchSpeed == null ? null : state.branchSpeed.keySet());
        if (state.branchBoost != null) include(branches, state.branchBoost.keySet());
        for (String branch : branches) {
            String group = branch;
            for (Object value : Research.catalog.values()) {
                if (value instanceof Research$Project && branch.equals(((Research$Project) value).groupId)) {
                    group = text(((Research$Project) value).group, branch);
                    break;
                }
            }
            double speed = state.branchSpeed == null || !state.branchSpeed.containsKey(branch)
                    ? 100 : number(state.branchSpeed, branch).doubleValue();
            rows.add(group + " · 分支速度 " + amount(speed) + "% · 待用工作量 "
                    + amount(number(state.branchBoost, branch).doubleValue()));
        }
    }

    private static String researchWork(Research$State state, String key) {
        if (text(key, "").isEmpty()) return "空闲";
        Research$Project p = (Research$Project) Research.catalog.get(key);
        return (p == null || p.n == null ? key : text(p.n.name, key)) + " · 工作量 "
                + amount(number(state.progress, key).doubleValue()) + (p == null ? "" : " / " + p.work);
    }

    private static void researchCatalog(Research$State state, List<String> rows) {
        rows.add("【科技树】");
        Set<String> done = keys(state == null ? null : state.done);
        Set<String> running = new LinkedHashSet<String>();
        if (state != null && state.running != null) {
            for (int i = 0; i < state.slots && i < state.running.length; i++) running.add(state.running[i]);
        }
        Map<String, FocusTrees$Node> nodes = new LinkedHashMap<String, FocusTrees$Node>();
        for (Object item : Research.catalog.values()) {
            if (item instanceof Research$Project) {
                FocusTrees$Node n = ((Research$Project) item).n;
                if (n != null && n.id != null) nodes.put(n.id, n);
            }
        }
        int start = rows.size();
        for (FocusTrees$Node n : nodes.values()) {
            Research$Project p = (Research$Project) Research.catalog.get(n.id);
            if (p == null) continue;
            boolean paused = state != null && ((state.suspended != null && state.suspended.contains(n.id))
                    || number(state.progress, n.id).doubleValue() > 0);
            boolean legacy = CatalogFilesAuthority.hidden(p);
            if (legacy && !done.contains(n.id) && !running.contains(n.id) && !paused) continue;
            String status = done.contains(n.id) ? "已掌握" : running.contains(n.id) ? "研究中"
                    : paused ? "暂停" : state == null ? "无记录" : "未掌握";
            rows.add(status + " · " + text(p.group, "未分类") + " · " + title(nodes, n.id)
                    + " · 工作量 " + p.work + (legacy ? " · 旧项目" : ""));
            requirements(rows, n, nodes);
            detail(rows, ResearchUi.effectsSummary(n));
        }
        if (rows.size() == start) rows.add("暂无科技目录");
        for (String key : done) if (!nodes.containsKey(key)) rows.add("已掌握 · 旧科技 " + key);
    }
}
