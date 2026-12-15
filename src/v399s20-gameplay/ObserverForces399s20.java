package age.of.civilizations2.jakowski.lukasz;

import static age.of.civilizations2.jakowski.lukasz.ObserverEconomy399s20.label;
import static age.of.civilizations2.jakowski.lukasz.ObserverEconomy399s20.place;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** Snapshot only. Runtime state accessors may create troops or reconcile their equipment. */
final class ObserverForces399s20 {
    private ObserverForces399s20() {}

    static void rows(int civ, int tab, List<String> rows) {
        if (tab != 5 && tab != 6) return;
        Civilization c = CFG.game == null || civ < 1 || civ >= CFG.game.getCivsSize()
                ? null : CFG.game.getCiv(civ);
        Save_Civ_GameData data = c == null ? null : c.civGameData;
        if (data == null) rows.add("暂无国家资料");
        else if (tab == 5) land(data, rows);
        else navy(data.industry == null ? null : data.industry.persistedNaval, rows);
    }

    private static Collection<?> items(Collection<?> values) {
        return values == null ? Collections.emptyList() : values;
    }

    private static Map<?, ?> map(Map<?, ?> values) {
        return values == null ? Collections.emptyMap() : values;
    }

    private static String text(Object value) {
        if (value == null || "".equals(value)) return "无";
        if (value instanceof int[]) return Arrays.toString((int[]) value);
        if (value instanceof Collection && ((Collection<?>) value).isEmpty()) return "无";
        if (value instanceof Map && ((Map<?, ?>) value).isEmpty()) return "无";
        return value.toString().replace('\n', ' ').replace('\r', ' ');
    }

    private static String amount(double value) {
        if (value == (long) value) return Long.toString((long) value);
        long rounded = Math.round(value * 100);
        return Double.toString(rounded == 0 ? value : rounded / 100.0);
    }

    private static String quantities(String[] names, double[] values) {
        if (values == null || values.length == 0) return "未记录";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < values.length; i++) {
            if (i > 0) b.append(" · ");
            b.append(label(names, i)).append(' ').append(amount(values[i]));
        }
        return b.toString();
    }

    // Use already loaded catalogs. Loading a roster could change hiring and assignment state.
    private static String commander(Object id) {
        if (!(id instanceof String) || ((String) id).isEmpty()) return "未指派";
        Object cmd = map(Command375.CMDS).get(id);
        if (cmd instanceof Command375$Cmd) {
            Command375$Cmd g = (Command375$Cmd) cmd;
            return text(g.name) + " (" + id + ") 技能 " + g.skill + " 攻 " + g.atk + " 防 " + g.dfn
                    + " 计划 " + g.plan + " 后勤 " + g.log + " 特质 " + text(g.traitText);
        }
        Object general = map(Generals.BY_ID).get(id);
        if (!(general instanceof Generals$General)) return text(id);
        Generals$General g = (Generals$General) general;
        return text(g.name) + " (" + id + ") " + text(g.trait);
    }

    private static String army(DivisionModel$State state, Object id) {
        if (!(id instanceof Number) || ((Number) id).longValue() == 0) return "未编入集团军";
        Object n = map(state.armyNumbers).get(id);
        return (n == null ? "集团军" : "第" + n + "集团军") + "#" + id;
    }

    private static void command(DivisionModel$State state, List<String> rows) {
        Command375$State cmd = state.command375 instanceof Command375$State
                ? (Command375$State) state.command375 : null;
        rows.add("【集团军群与将领】");
        Collection<?> groups = cmd == null ? Collections.emptyList() : items(cmd.groups);
        if (groups.isEmpty()) rows.add("暂无集团军群");
        for (Object item : groups) {
            if (!(item instanceof Command375$Group)) continue;
            Command375$Group g = (Command375$Group) item;
            rows.add(text(g.name) + "#" + g.id + " · 元帅 " + commander(g.marshal));
            rows.add("下辖集团军编号 " + text(g.armies) + " · 元帅线 " + text(g.marshalLine389)
                    + " · 路线 " + text(g.marshalRoute390));
        }
        if (items(state.hiredGenerals399s9c).isEmpty()) rows.add("无已聘将领记录");
        for (Object id : items(state.hiredGenerals399s9c)) rows.add("已聘 " + commander(id));
        if (cmd != null) for (Map.Entry<?, ?> e : map(cmd.xp378).entrySet()) {
            rows.add("将领 " + e.getKey() + " 经验、升级数及攻防计划后勤增量 " + text(e.getValue()));
        }
        rows.add("【集团军】");
        if (map(state.armySlots).isEmpty()) rows.add("暂无集团军");
        for (Map.Entry<?, ?> e : map(state.armySlots).entrySet()) {
            Object id = e.getKey();
            Object priority = map(state.armyPriority398t).get(id);
            int level = priority instanceof Number ? ((Number) priority).intValue() : 0;
            rows.add(army(state, id) + " · 补装优先级 " + (level < 0 ? "低" : level > 0 ? "高" : "普通")
                    + " · 将领 " + commander(e.getValue()));
        }
    }

    private static String template(DivisionModel$Template t) {
        if (t == null) return "编制未记录";
        String title = text(t.name) + "#" + t.id + " 第" + t.revision + "版";
        if (t.legacyMen > 0) return title + " · " + t.legacyMen + "人 · 装备 " + amount(t.legacyGear);
        StringBuilder b = new StringBuilder(title);
        if (t.line == null) b.append(" · 营未记录");
        else {
            int[] counts = new int[7];
            for (int i = 0; i < t.line.length; i++) {
                int type = TemplateSpecialties.lineType(t, i);
                if (type >= 0 && type < counts.length) counts[type]++;
            }
            for (int i = 0; i < counts.length; i++) if (counts[i] > 0) {
                String name = i == 6 ? "海军陆战营" : i == 5 ? "山地营" : label(DivisionModel.TYPES, i);
                b.append(" · ").append(name).append(counts[i]);
            }
        }
        if (t.support == null) b.append(" · 支援未记录");
        else for (int i = 0; i < t.support.length; i++) {
            if (t.support[i]) b.append(" · ").append(label(DivisionModel.SUPPORT, i));
        }
        if (t.line != null && TemplateSpecialties.hasAntitank(t)) b.append(" · 反坦克连");
        return b.toString();
    }

    private static void fuel(FuelLogistics$Usage usage, List<String> rows) {
        if (usage != null) rows.add("回合 " + usage.turn + " 燃油供应 " + amount(usage.supplied)
                + " / 需求 " + amount(usage.wanted) + (usage.blocked235 ? " · 受阻" : ""));
    }

    private static void unit(DivisionModel$State state, DivisionModel$Division d, List<String> rows) {
        rows.add("【" + text(d.name) + "#" + d.id + "】");
        rows.add(place(d.province) + " · " + d.men + "人 · " + army(state, map(state.armyMembers).get(d.id))
                + (d.moving ? " · 移动中" : "") + (d.exercising ? " · 训练中" : "")
                + (d.exercisePaused ? " · 训练暂停" : ""));
        rows.add(template(d.template));
        rows.add("组织度 " + amount(d.stability) + " · 堑壕 " + amount(d.entrenchment) + " · 计划 "
                + amount(d.planning) + " · 经验 " + amount(d.serviceXP) + " · 连续推进 " + d.advanceStreak);
        rows.add("随身补给 " + amount(d.supplies) + " · 补给短缺回合 " + d.supplyShortage + " · 装备总量 "
                + amount(d.gear) + (d.priority350 ? " · 步枪优先换装" : ""));
        rows.add("装备 " + quantities(Equipment.NAMES, d.equipment));
        rows.add("步枪 " + quantities(Rifles350.NAMES, d.rifles350));
        fuel(d.fuel230, rows);
        if (d.volunteerFrom340 > 0) rows.add("志愿军派遣国 #" + d.volunteerFrom340 + " · 转运 " + d.volunteerTransit343);
        // LandMarch stores the next waypoint and final province as two one-based IDs.
        if (d.marchTarget != 0) rows.add((d.marchAttack ? "进攻" : "行军") + " · 下一站 "
                + place((int) (d.marchTarget >>> 32) - 1) + " · 目的地 " + place((int) d.marchTarget - 1)
                + " · 等待 " + d.marchWait + (d.marchEnemy > 0 ? " · 敌国 #" + d.marchEnemy : ""));
        if (d.marchBlocked != null && !d.marchBlocked.isEmpty()) rows.add("行军受阻 " + text(d.marchBlocked));
        if (d.rail398t != null) rows.add("铁路转运 " + text(d.rail398t) + " · 进度 " + d.railStep398t);
        if (d.withdrawTo397l > 0) rows.add("撤退至 " + place(d.withdrawTo397l - 1) + " · 回合 " + d.withdrawDue397l);
    }

    private static void plan(DivisionModel$State state, BattlePlans$Plan p, List<String> rows) {
        String type = p.marine || p.aiLanding ? "登陆" : p.fallback ? "后撤" : "前线";
        rows.add(type + "计划 #" + p.id + " · " + army(state, p.armySlot) + " · 将领 " + commander(p.generalId));
        rows.add((p.enabled ? "启用" : "停用") + (p.holdUntilWar ? " · 待开战" : "")
                + " · " + label(BattlePlans.STANCES, p.stance) + " · 准备加成 " + p.ready398t
                + "% · 敌国 " + (p.enemy > 0 ? "#" + p.enemy : "未指定") + " · 状态 " + text(p.status));
        rows.add("前线 " + text(p.front) + " · 目标 " + text(p.goals) + " · 后续阶段 " + text(p.stages));
        rows.add("参战师编号 " + text(p.units) + " · 暂停 " + text(p.pausedUnits));
        if (p.marine || p.aiLanding) {
            rows.add("航路 " + text(p.seaRoute) + " · 补给线 " + text(p.landingSupplyRoute)
                    + " · 登陆位置 " + text(p.landingPositions));
            rows.add("初始 " + p.landingInitial + " · 抵达 " + p.landingArrived + " · 损失 " + p.landingLost
                    + " · 撤退中 " + p.landingRetreating + " · 已撤 " + p.landingWithdrawn);
        }
    }

    private static void land(Save_Civ_GameData data, List<String> rows) {
        DivisionModel$State state = data.divisionState;
        rows.add("【陆军与补给】");
        rows.add("人力记录 " + data.iManPower + " · 战时损失 " + data.supplyWarLosses
                + " · 损耗 " + data.supplyAttritionLosses + " · 被俘 " + data.frontlineCaptured
                + " · 俘获 " + data.frontlinePrisoners);
        if (state == null) {
            rows.add("暂无陆军编制、部署与命令记录");
            return;
        }
        long men = 0;
        int count = 0;
        for (Object item : items(state.divisions)) if (item instanceof DivisionModel$Division) {
            men += ((DivisionModel$Division) item).men;
            count++;
        }
        rows.add("部署 " + count + " 师 · " + men + "人 · 招募 " + items(state.recruits).size()
                + " · 命令 " + items(state.orders).size() + " · 作战计划 " + items(state.battlePlans).size());
        command(state, rows);
        if (data.industry != null) for (Map.Entry<?, ?> e : map(data.industry.generalXp292).entrySet()) {
            if (!(e.getValue() instanceof double[])) continue;
            double[] xp = (double[]) e.getValue();
            if (xp.length > 0) rows.add("将领 " + e.getKey() + " · 历史作战经验 " + amount(xp[0]));
        }
        rows.add("【作战计划】");
        if (items(state.battlePlans).isEmpty()) rows.add("暂无作战计划");
        for (Object item : items(state.battlePlans)) if (item instanceof BattlePlans$Plan)
            plan(state, (BattlePlans$Plan) item, rows);
        rows.add("【行军与战斗命令】");
        if (items(state.orders).isEmpty()) rows.add("暂无命令");
        for (Object item : items(state.orders)) if (item instanceof DivisionModel$Order) {
            DivisionModel$Order o = (DivisionModel$Order) item;
            rows.add("命令 #" + o.id + " · " + place(o.from) + (o.viaPlusOne > 0 ? " 经 " + place(o.viaPlusOne - 1) : "")
                    + " 至 " + place(o.to) + " · 下达回合 " + o.created + " · 行动力 " + o.moveCost);
            rows.add("师编号 " + text(o.divisions) + " · 计划 " + (o.planSource > 0 ? "#" + o.planSource : "无")
                    + (o.warEnemy > 0 ? " · 敌国 #" + o.warEnemy : "") + (o.combatSuspended ? " · 战斗暂停" : ""));
            if (o.battleDays397k > 0) rows.add("交战 " + o.battleDays397k + " 天 · 进攻方 " + o.battlePct397m + "%");
        }
        rows.add("【编制模板】");
        if (items(state.templates).isEmpty()) rows.add("暂无编制模板");
        for (Object item : items(state.templates)) if (item instanceof DivisionModel$Template)
            rows.add(template((DivisionModel$Template) item));
        rows.add("【招募与换装】");
        if (items(state.recruits).isEmpty()) rows.add("暂无招募");
        for (Object item : items(state.recruits)) if (item instanceof DivisionModel$Recruit) {
            DivisionModel$Recruit r = (DivisionModel$Recruit) item;
            rows.add("招募 #" + r.id + " · " + template(r.template) + " · " + place(r.province));
            rows.add("回合 " + r.created + " 至 " + r.due + " · 已付 " + r.paid + " · 人力 " + r.paidMen398p
                    + " · 装备 " + amount(r.gear));
            rows.add(quantities(Equipment.NAMES, r.equipment) + " · 步枪 " + quantities(Rifles350.NAMES, r.rifles350));
        }
        rows.add("换装领用顺序 " + (state.refitPriority398t == 2 ? "最先"
                : state.refitPriority398t == 1 ? "补员与招募之间" : "最后"));
        if (map(state.refitOrders201).isEmpty()) rows.add("暂无换装");
        for (Object item : map(state.refitOrders201).values()) if (item instanceof FormationRefit$Batch) {
            FormationRefit$Batch b = (FormationRefit$Batch) item;
            rows.add("换装 " + template(b.target) + " · 每回合上限 " + b.limit + " · 待换装师编号 " + map(b.pending).keySet());
        }
        if (state.issued398t != null && state.issued398t.length >= 18) {
            rows.add("【回合 " + (state.stockTurn398t - 1) + " 净领用】");
            for (int i = 0; i < 6; i++) rows.add(label(Equipment.NAMES, i) + " · 补员 " + amount(state.issued398t[i])
                    + " · 招募 " + amount(state.issued398t[i + 6]) + " · 换装 " + amount(state.issued398t[i + 12]));
        }
        rows.add("【各师部署】");
        if (count == 0) rows.add("暂无部署");
        for (Object item : items(state.divisions)) if (item instanceof DivisionModel$Division)
            unit(state, (DivisionModel$Division) item, rows);
    }

    private static String ships(int[] counts) {
        if (counts == null || counts.length == 0) return "未记录";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < counts.length; i++) {
            if (i > 0) b.append(" · ");
            b.append(label(NavalRules.SHIP_NAMES, i)).append(' ').append(counts[i]);
        }
        return b.toString();
    }

    private static String job(int id) {
        return id == 0 ? "待命" : label(SeaAreas.jobs, id);
    }

    private static void task(String title, SeaAreas$Task task, List<String> rows) {
        if (task != null) rows.add(title + " " + job(task.job) + " · 海区 " + text(task.cells)
                + " · 路线索引 " + task.index + " · 回合 " + task.turn
                + (task.job == 1 ? " · " + label(SeaAreas.guardLabels, task.guardState) : ""));
    }

    private static void fleet(Object value, String location, IdentityHashMap<NavalRules$Fleet, Integer> seen,
                              List<String> rows) {
        if (!(value instanceof NavalRules$Fleet)) return;
        NavalRules$Fleet f = (NavalRules$Fleet) value;
        if (seen.containsKey(f)) return;
        seen.put(f, seen.size() + 1);
        rows.add("【舰队 " + seen.get(f) + " · " + text(f.identifier) + "】");
        rows.add(location + " · 位置 " + (f.mapPositionPlusOne > 0 ? "#" + (f.mapPositionPlusOne - 1) : "未记录")
                + " · " + label(NavalRules.MISSION_NAMES, f.mission)
                + " · 编队 " + (f.navalFormation > 0 ? "#" + f.navalFormation : "无"));
        rows.add(ships(f.ships));
        fuel(f.fuel230, rows);
        if (f.formationTaskPending) rows.add("待执行 " + job(f.pendingFormationJob) + " · 海区 "
                + text(f.pendingFormationAreas) + " · 等待 " + f.pendingRouteWait);
        SeaBattle$Status s = f.combat;
        if (s == null) {
            rows.add("暂无海战状态");
            return;
        }
        String policy = s.engagement == 2 ? "主动接战" : s.engagement == 1 ? "只侦察" : "有利时接战";
        rows.add("组织度 " + s.org + "% · " + policy + (s.stand ? " · 坚守" : ""));
        task("当前任务", s.area, rows);
        task("撤退任务", s.retreatTask, rows);
        for (int i = 0; f.ships != null && i < f.ships.length; i++) {
            if (f.ships[i] <= 0) continue;
            int[] hull = s.hull != null && i < s.hull.length ? s.hull[i] : null;
            int[] cohesion = s.cohesion != null && i < s.cohesion.length ? s.cohesion[i] : null;
            rows.add(label(NavalRules.SHIP_NAMES, i) + " · 各舰耐久 " + text(hull) + " · 组织度 " + text(cohesion));
        }
    }

    private static void navy(NavalRules$SavedState n, List<String> rows) {
        rows.add("【海军与造船】");
        if (n == null) {
            rows.add("暂无舰队、航行与造船记录");
            return;
        }
        rows.add("船坞 " + n.dockyards + " · 自动建造 " + (n.autoDockyard ? "开" : "关") + " · 运输船 " + n.transports);
        rows.add("预备舰艇 " + ships(n.reserve));
        rows.add("船坞分布 " + text(n.dockSites) + " · 在建 " + text(n.dockProjects) + " · 暂停 " + text(n.dockPaused));
        rows.add("建造剩余工作量 " + text(n.dockWork) + " · 民工上限 " + text(n.dockCrew) + " · 分配 " + text(n.dockAssigned));
        String[] names = NavalRules.SHIP_NAMES;
        String priority = n.shipPriority == 0 ? "自动轮换" : n.shipPriority == names.length + 1
                ? "运输船" : label(names, n.shipPriority - 1);
        rows.add("生产优先 " + priority + " · 生产线 " + ships(n.lines));
        rows.add("建造进度 " + quantities(names, n.progress));
        rows.add("运输船队列 " + text(n.transportQueue) + " · 暂停 " + text(n.pausedTransports)
                + " · 进度余量 " + amount(n.transportFraction398z));
        rows.add("【海军编队】");
        if (map(n.navalFormations).isEmpty()) rows.add("暂无海军编队");
        for (Object item : map(n.navalFormations).values()) if (item instanceof NavalFormations$Formation) {
            NavalFormations$Formation f = (NavalFormations$Formation) item;
            rows.add("编队 #" + f.id + " · 提督 " + text(f.admiral) + " · " + job(f.job) + " · 海区 " + text(f.areas));
        }
        // A fleet may still occupy a sea-zone slot while its voyage is active.
        IdentityHashMap<NavalRules$Fleet, Integer> seen = new IdentityHashMap<NavalRules$Fleet, Integer>();
        for (Map.Entry<?, ?> e : map(n.fleets).entrySet())
            fleet(e.getValue(), "海区 #" + e.getKey(), seen, rows);
        for (Object item : items(n.voyages)) if (item instanceof SeaMap$Voyage)
            fleet(((SeaMap$Voyage) item).fleet, "航行中", seen, rows);
        for (Object item : items(n.unplacedFleets)) fleet(item, "未部署", seen, rows);
        if (seen.isEmpty()) rows.add("暂无舰队");
        rows.add("【航行路线】");
        if (items(n.voyages).isEmpty()) rows.add("暂无航行");
        for (Object item : items(n.voyages)) if (item instanceof SeaMap$Voyage) {
            SeaMap$Voyage v = (SeaMap$Voyage) item;
            rows.add("舰队 " + text(seen.get(v.fleet)) + (v.home ? " · 返航" : " · 航行")
                    + (v.waiting ? " · 等待" : "") + (v.fuelWaiting231 ? " · 缺油" : "")
                    + (v.formationDocked ? " · 停靠" : "") + (v.strike398t ? " · 出击" : "")
                    + (v.join == null ? "" : " · 汇合 " + text(v.join.identifier)));
            rows.add("航线 " + text(v.path) + " · 当前位置索引 " + v.index + " · 航速 " + v.rate);
        }
    }
}
