package age.of.civilizations2.jakowski.lukasz;

import java.util.List;

/**
 * v300：海军母港与任务（参照钢铁雄心4）。
 *
 * 1. 舰队被打退（组织度耗尽、警戒撤离、自动接班等）时撤回母港，但区域任务保留；
 *    在港内整修到组织度 55%、耐久 60%（沿用原有出击门槛）后，自动驶回任务海域继续执行。
 *    玩家亲自下达的新航令、返港令或“停任务”仍会结束原任务（原有逻辑不变）。
 * 2. 玩家新造的舰船不再留在“预备舰”里等手动出港：每回合自动编入停在本国港口的最大舰队；
 *    没有在港舰队时，在离首都最近的港口组成新舰队（可在 growth_rules.json 的 autoDeployShips 关闭）。
 * 3. 指定区域任务时，选完海域和任务类型后直接开始，不再进入逐站核对；开始失败时才打开核对页说明原因。
 * 4. 舰队状态文字说明港内整修进度、需要达到的门槛和下一步动作。
 */
final class NavalHome300 {
    private NavalHome300() {}

    /** 原有出击门槛（SeaAreas.willing）：组织度 55%、平均耐久 60%。 */
    static final int ORG_READY = 55;
    static final int HULL_READY = 60;

    static final int GUARD_IDLE = 0;
    static final int GUARD_RETREAT = 2;

    /** 有效的区域任务（至少一个海格、任务类型 1~3）。 */
    static boolean usableTask(SeaAreas$Task t) {
        return t != null && t.cells != null && t.cells.length > 0 && t.job >= 1 && t.job <= 3;
    }

    // ------------------------------------------------------------------ 撤退

    /** 替换 SeaBattle.retreat：原逻辑撤回本国港口，同时保留区域任务。 */
    static boolean retreat(int civ, int zone, NavalRules$Fleet f) {
        NavalRules$SavedState st = NavalRules.state(civ);
        int pos = SeaMap.fleetPosition(st, f);
        int[] route = SeaMap.portRoute(civ, pos, true);
        if (route == null || route.length < 2) return false;
        SeaBattle$Status s = SeaBattle.status(f);
        SeaAreas$Task keep = usableTask(s.area) ? s.area : null;
        s.stand = false;
        SeaMap.order(st, f, zone, route, true, null);
        f.mission = 0;
        if (keep != null) {
            s.area = keep;
            keep.guardState = GUARD_RETREAT;
            keep.reason = "撤回母港整修，恢复后自动返回任务";
            // 任务仍在，返港后不再记成“警戒撤离”
            s.retreatTask = null;
        }
        return true;
    }

    /** 替换 NavalOperations.arrived：任务仍保留的舰队只写一条返港说明。 */
    static void arrived(int civ, NavalRules$SavedState st, NavalRules$Fleet f) {
        SeaBattle$Status s = SeaBattle.status(f);
        SeaAreas$Task area = s.area;
        if (usableTask(area)) {
            s.retreatTask = null;
            area.guardState = GUARD_IDLE;
            area.reason = repairText(f);
            if (CountryControl.player(civ) >= 0 && FrontRoster.country() == civ) {
                FieldTouch.note(SeaAreas.name(f) + " 已回母港整修 · " + SeaAreas.jobs[area.job] + "任务保留，恢复后自动出港");
            }
            return;
        }
        SeaAreas$Task t = s.retreatTask;
        if (t == null) return;
        s.retreatTask = null;
        int zone = t.cells == null || t.cells.length == 0 ? -1 : NavalRules.zoneOf(t.cells[0]);
        SeaAreas.recordWithdrawal(civ, st, f, t, zone);
    }

    // ------------------------------------------------------------------ 每回合任务推进

    static boolean docked(NavalRules$SavedState st, NavalRules$Fleet f, int civ) {
        int pos = SeaMap.fleetPosition(st, f);
        if (pos < 0 || SeaMap.sea(pos)) return false;
        SeaMap$Voyage v = SeaMap.trip(st, f);
        return v == null || v.formationDocked || v.here() == v.end();
    }

    static String repairText(NavalRules$Fleet f) {
        int org = SeaBattle.status(f).org;
        int hull = SeaBattle.integrity(f);
        StringBuilder b = new StringBuilder("港内整修 · 组织度 ").append(org).append('%');
        if (org < ORG_READY) b.append("（需 ").append(ORG_READY).append("%）");
        b.append(" · 耐久 ").append(hull).append('%');
        if (hull < HULL_READY) b.append("（需 ").append(HULL_READY).append("%）");
        b.append(" · 恢复后自动出港");
        return b.toString();
    }

    /**
     * 替换 SeaAreas.step 中对 NavalOperations.unavailable 的调用。
     * 有任务的舰队在港内：未恢复就继续整修、保留任务；恢复后自动驶回任务海域。
     * 正在撤回母港途中：保留任务。其余情况沿用原逻辑。
     */
    static void unavailable(int civ, NavalRules$SavedState st, NavalRules$Fleet f) {
        SeaBattle$Status s = SeaBattle.status(f);
        SeaAreas$Task task = s.area;
        if (!usableTask(task) || f.total() <= 0) {
            NavalOperations.unavailable(civ, st, f);
            return;
        }
        int pos = SeaMap.fleetPosition(st, f);
        SeaMap$Voyage v = SeaMap.trip(st, f);
        if (pos >= 0 && SeaMap.sea(pos)) {
            if (v != null && v.home) {
                // 撤回母港途中
                task.guardState = GUARD_RETREAT;
                task.reason = "撤回母港整修，恢复后自动返回任务";
                return;
            }
            NavalOperations.unavailable(civ, st, f);
            if (s.area == null && v != null && SeaMap.trip(st, f) != null && SeaMap.trip(st, f).home) {
                // 原逻辑已下撤退令并清掉任务：补回
                s.area = task;
                task.guardState = GUARD_RETREAT;
                task.reason = "撤回母港整修，恢复后自动返回任务";
            }
            return;
        }
        if (pos < 0) {
            NavalOperations.unavailable(civ, st, f);
            return;
        }
        // 在港内
        if (!SeaAreas.willing(f)) {
            task.guardState = GUARD_IDLE;
            task.reason = repairText(f);
            return;
        }
        int idx = Math.max(0, Math.min(task.cells.length - 1, task.index));
        int[] path = SeaAreas.path(pos, task.cells[idx]);
        if (!SeaAreas.usable(civ, path)) {
            task.guardState = GUARD_IDLE;
            task.reason = "已整修完毕 · 去任务海域的航线不通，港内等待";
            return;
        }
        task.index = idx;
        task.guardState = GUARD_IDLE;
        task.reason = null;
        f.mission = Math.max(1, Math.min(3, task.job));
        SeaAreas.start(st, f, task, path, civ);
        SeaAreas.updateRole(f, task, pos);
        if (CountryControl.player(civ) >= 0 && FrontRoster.country() == civ) {
            FieldTouch.note(SeaAreas.name(f) + " 整修完毕 · 驶回" + SeaAreas.jobs[task.job] + "海域");
        }
    }

    // ------------------------------------------------------------------ 状态文字

    /** 替换 SeaAreas.describe：所有任务类型都显示原因，港内整修时显示进度。 */
    static String describe(NavalRules$Fleet f) {
        SeaAreas$Task t = SeaBattle.status(f).area;
        if (t == null) return SeaMap.task(f);
        int job = Math.max(0, Math.min(SeaAreas.jobs.length - 1, t.job));
        StringBuilder b = new StringBuilder(SeaAreas.jobs[job]);
        b.append(" · ").append(t.cells == null ? 0 : t.cells.length).append(" 个海域");
        if (t.reason != null && t.reason.length() > 0) {
            b.append(" · ").append(t.reason);
        } else if (job == 1 && t.guardState >= 0 && t.guardState < SeaAreas.guardLabels.length) {
            b.append(" · ").append(SeaAreas.guardLabels[t.guardState]);
        }
        return b.toString();
    }

    // ------------------------------------------------------------------ 新舰自动编入

    /** 每回合：玩家国家把预备舰编入母港舰队。由 SeaAreas.step 开头调用。 */
    static void turn(int civ, NavalRules$SavedState st) {
        try {
            if (CountryControl.player(civ) < 0) return;
            if (!GrowthRules292.autoDeployShips()) return;
            autoDeploy(civ, st);
        } catch (RuntimeException ex) {
            // 自动编入失败不影响海军结算
        }
    }

    static int reserveCount(int[] reserve) {
        if (reserve == null) return 0;
        int n = 0;
        for (int i = 0; i < Math.min(4, reserve.length); i++) n += Math.max(0, reserve[i]);
        return n;
    }

    static void autoDeploy(int civ, NavalRules$SavedState st) {
        if (reserveCount(st.reserve) <= 0) return;
        NavalRules$Fleet best = null;
        int bestSize = -1;
        List trips = SeaMap.trips(st);
        if (trips != null) {
            for (Object o : trips) {
                SeaMap$Voyage v = (SeaMap$Voyage) o;
                if (v == null || v.fleet == null || !SeaBattle.valid(st, v)) continue;
                if (v.path == null || v.path.length == 0) continue;
                if (!(v.formationDocked || (v.home && v.here() == v.end()))) continue;
                if (!SeaMap.port(v.here(), civ)) continue;
                int size = v.fleet.total();
                if (size > bestSize) { best = v.fleet; bestSize = size; }
            }
        }
        int moved = reserveCount(st.reserve);
        String where;
        if (best != null) {
            for (int i = 0; i < Math.min(4, st.reserve.length); i++) {
                int n = Math.max(0, st.reserve[i]);
                if (n == 0) continue;
                best.ships[i] += n;
                st.reserve[i] -= n;
            }
            SeaBattle.status(best).cached = false;
            where = "编入 " + SeaAreas.name(best);
        } else {
            int port = homePort(civ);
            if (port < 0) return;
            NavalRules$Fleet f = new NavalRules$Fleet();
            for (int i = 0; i < Math.min(4, st.reserve.length); i++) {
                int n = Math.max(0, st.reserve[i]);
                f.ships[i] = n;
                st.reserve[i] -= n;
            }
            SeaMap$Voyage v = SeaMap.order(st, f, -1, new int[]{port}, true, null);
            // 与玩家舰队返港后一样停泊在港内（原版 NavalFormations.keepInPort）
            if (v != null) NavalFormations.keepInPort(civ, st, v);
            where = "在 " + SeaMap.place(port) + " 组成新舰队";
        }
        try {
            SupplyRules.invalidateMaritime();
            Hoi4Hud.invalidateAlerts();
        } catch (RuntimeException ex) {
            // 忽略
        }
        if (FrontRoster.country() == civ) FieldTouch.note("新造舰船 " + moved + " 艘已" + where);
    }

    /** 离首都最近的本国港口；没有时返回 -1。 */
    static int homePort(int civ) {
        Game g = CFG.game;
        int capital = -1;
        try {
            capital = g.getCiv(civ).getCapitalProvinceID();
        } catch (RuntimeException ex) {
            // 没有首都
        }
        Province cp = capital >= 0 ? FrontlineRules.province(capital) : null;
        int best = -1;
        long bestD = Long.MAX_VALUE;
        int n = g.getProvincesSize();
        for (int p = 0; p < n; p++) {
            if (!SeaMap.port(p, civ)) continue;
            long d = 0;
            if (cp != null) {
                Province pp = FrontlineRules.province(p);
                if (pp != null) {
                    long dx = pp.getCenterX() - cp.getCenterX();
                    long dy = pp.getCenterY() - cp.getCenterY();
                    d = dx * dx + dy * dy;
                }
            }
            if (d < bestD) { bestD = d; best = p; }
        }
        return best;
    }

    // ------------------------------------------------------------------ 快速下达任务

    /** 选完任务类型（或点“核对并开始”）后直接开始；失败时打开原核对页说明原因。 */
    static void quickStart(SeaAreas$Draft d) {
        if (d == null) return;
        if (d.editingExisting && !SeaAreas.changed(d)) {
            // 查看原任务：沿用原核对页
            SeaAreas.review(d, true);
            return;
        }
        if (d.job < 1 || d.job > 3 || d.zones == null || d.zones.isEmpty()) {
            SeaAreas.review(d, true);
            return;
        }
        boolean ok;
        List<Undo> snap = snapshot(d);
        synchronized (NavalRules.class) {
            ok = SeaAreas.commit(d);
        }
        if (ok) remember(d.civ, snap);
        if (!ok) {
            if (d.failure != null) FieldTouch.note(d.failure);
            SeaAreas.review(d, true);
            return;
        }
        if (d.recovery != null && d.job == 1 && SeaAreas.sameAreas(d, d.recovery)) {
            StringBuilder names = new StringBuilder("[");
            for (int i = 0; i < d.fleets.size(); i++) {
                if (i > 0) names.append(", ");
                names.append(SeaAreas.name((NavalRules$Fleet) d.fleets.get(i)));
            }
            d.recovery.restoredBy = names.append(']').toString();
        }
        SeaAreas.cancel();
        SupplyRules.invalidateMaritime();
        Hoi4Hud.invalidateAlerts();
        if (d.partialNotice != null) FieldTouch.note(d.partialNotice);
        else FieldTouch.note("已开始" + SeaAreas.jobs[d.job] + " · 可点左下「撤销任务」撤回");
    }

    // ------------------------------------------------------------------ v304 撤销刚下达的区域任务

    /** 一支舰队下令前的状态。 */
    static final class Undo {
        NavalRules$Fleet fleet;
        SeaAreas$Task area;
        SeaAreas$Task retreat;
        int mission;
        boolean hadTrip;
        SeaMap$Voyage trip;
        int slot;
        int[] path;
        int rate;
        int index;
        boolean home;
        NavalRules$Fleet join;
        boolean waiting;
        boolean formationDocked;
        int last;
        boolean fuelWaiting;
    }

    static List<Undo> undo;
    static int undoCiv = -1;
    static int undoTurn = Integer.MIN_VALUE;
    static Game undoGame;
    /** 提醒按钮用的标记任务，不会写入存档。 */
    static final SeaAreas$Task UNDO_MARK = new SeaAreas$Task(new int[]{0}, 1);

    static List<Undo> snapshot(SeaAreas$Draft d) {
        List<Undo> out = new java.util.ArrayList<Undo>();
        try {
            NavalRules$SavedState st = NavalRules.state(d.civ);
            for (Object o : d.fleets) {
                NavalRules$Fleet f = (NavalRules$Fleet) o;
                Undo u = new Undo();
                u.fleet = f;
                SeaBattle$Status s = SeaBattle.status(f);
                u.area = s.area;
                u.retreat = s.retreatTask;
                u.mission = f.mission;
                SeaMap$Voyage v = SeaMap.trip(st, f);
                u.hadTrip = v != null;
                if (v != null) {
                    u.trip = v;
                    u.slot = v.slot;
                    u.path = v.path == null ? null : v.path.clone();
                    u.rate = v.rate;
                    u.index = v.index;
                    u.home = v.home;
                    u.join = v.join;
                    u.waiting = v.waiting;
                    u.formationDocked = v.formationDocked;
                    u.last = v.last;
                    u.fuelWaiting = v.fuelWaiting231;
                }
                out.add(u);
            }
        } catch (RuntimeException ex) {
            out.clear();
        }
        return out;
    }

    static void remember(int civ, List<Undo> snap) {
        if (snap == null || snap.isEmpty()) return;
        undo = snap;
        undoCiv = civ;
        undoTurn = PhaseClock.turn();
        undoGame = CFG.game;
    }

    static boolean undoAvailable(int civ) {
        return undo != null && undoCiv == civ && undoTurn == PhaseClock.turn() && undoGame == CFG.game;
    }

    /** 替换 SeaAreas.draw / button 中的 withdrawn(state)：有可撤销的任务时让左下按钮显示“撤销任务”。 */
    static SeaAreas$Task slot0(NavalRules$SavedState st) {
        try {
            if (undoAvailable(FieldTouch.civ)) return UNDO_MARK;
        } catch (RuntimeException ex) {
            // 忽略
        }
        return SeaAreas.withdrawn(st);
    }

    /** 替换 SeaAreas.recoveryLabel。 */
    static String recoveryLabel(SeaAreas$Task t) {
        if (t == UNDO_MARK) return "撤销任务";
        while (t != null) {
            if (t.restoredBy == null) return "重新部署";
            t = t.earlier;
        }
        return "沿用范围";
    }

    /** 替换 SeaAreas.action 中对 redeploy() 的调用。 */
    static void slot0Action() {
        if (undoAvailable(FieldTouch.civ)) {
            undoLast();
            return;
        }
        SeaAreas.redeploy();
    }

    static void undoLast() {
        List<Undo> list = undo;
        int civ = undoCiv;
        undo = null;
        if (list == null) return;
        int restored = 0;
        synchronized (NavalRules.class) {
            NavalRules$SavedState st = NavalRules.state(civ);
            List trips = SeaMap.trips(st);
            for (Undo u : list) {
                NavalRules$Fleet f = u.fleet;
                if (f == null || f.total() <= 0) continue;
                SeaBattle$Status s = SeaBattle.status(f);
                s.area = u.area;
                s.retreatTask = u.retreat;
                f.mission = u.mission;
                SeaMap$Voyage now = SeaMap.trip(st, f);
                if (!u.hadTrip) {
                    if (now != null && trips != null) trips.remove(now);
                } else {
                    SeaMap$Voyage v = now != null ? now : u.trip;
                    if (now == null && trips != null && !trips.contains(v)) trips.add(v);
                    v.fleet = f;
                    v.slot = u.slot;
                    v.path = u.path;
                    v.rate = u.rate;
                    v.index = u.index;
                    v.home = u.home;
                    v.join = u.join;
                    v.waiting = u.waiting;
                    v.formationDocked = u.formationDocked;
                    v.last = u.last;
                    v.fuelWaiting231 = u.fuelWaiting;
                }
                restored++;
            }
        }
        try {
            SupplyRules.invalidateMaritime();
            Hoi4Hud.invalidateAlerts();
        } catch (RuntimeException ex) {
            // 忽略
        }
        FieldTouch.note(restored > 0 ? "已撤销刚才的任务 · " + restored + " 支舰队恢复原命令" : "没有可撤销的舰队");
    }
}
