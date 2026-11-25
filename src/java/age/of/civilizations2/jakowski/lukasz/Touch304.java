package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * v304：操作手感（参照钢铁雄心4）。
 *  - 画线草稿跨回合或部分地块失效时，不再整条作废：剔除失效地块、刷新回合后继续保存；
 *  - 选中陆军后点一下目的地就下令（点在有本国师团的省份上仍是改选该省部队）；
 *  - 顶部提醒栏新增“闲置师团”“舰队待命”“预备舰船”，点一下定位。
 */
final class Touch304 {
    private Touch304() {}

    // ------------------------------------------------------------------ 画线草稿

    static boolean draftValid(int p) {
        int mode = ArmyDesk.mode;
        int c = ArmyDesk.c;
        if (mode == 3 || (mode == 5 && ArmyDesk.line != null && ArmyDesk.line.fallback)) {
            return ArmySlots.owner(p) == c;
        }
        if (mode == 1 || mode == 5) return ArmySlots.border(p, c, ArmyDesk.foe);
        return ArmyDesk.foe > 0 && ArmySlots.owner(p) == ArmyDesk.foe;
    }

    /** ArmyDesk.commit(Z) 开头调用。 */
    static void repairDraft() {
        try {
            int mode = ArmyDesk.mode;
            if (mode < 1 || mode > 5) return;
            List d = ArmyDesk.draft;
            if (d == null || d.isEmpty()) return;
            List keep = new ArrayList();
            for (Object o : d) {
                if (o instanceof Integer && draftValid(((Integer) o).intValue())) keep.add(o);
            }
            if (keep.isEmpty()) return; // 全部失效：沿用原提示
            int removed = d.size() - keep.size();
            boolean stale = ArmyDesk.draftTurn != Game_Calendar.TURN_ID;
            if (removed > 0) ArmyDesk.draft = keep;
            if (stale) ArmyDesk.draftTurn = Game_Calendar.TURN_ID;
            if (removed > 0) ArmyDesk.note("已剔除 " + removed + " 个失效地块，其余照常保存");
        } catch (RuntimeException ex) {
            // 保持原逻辑
        }
    }

    // ------------------------------------------------------------------ 点一下下令

    /** FieldTouch.up 中，框选/点选陆军后的单击。返回 true 表示已下令。 */
    private static int pendingTarget = -1;
    private static int pendingUnits;
    private static long pendingAt;

    static boolean tapOrder() {
        try {
            if (FieldTouch.units == null || FieldTouch.units.isEmpty()) return false;
            if (!FieldTouch.canBox()) return false;
            int p = FieldTouch.point();
            if (p < 0 || SeaMap.sea(p) || !FrontlineRules.visible(p)) return false;
            // 点在本国师团所在省：改选（钢铁雄心4的左键选择）
            List here = DivisionMap.located(FieldTouch.civ, p);
            if (here != null && !here.isEmpty()) return false;
            // v314：点一下只选定目的地，再点一次同一地块才下令，防止误触
            long now = System.currentTimeMillis();
            int sig = FieldTouch.units.hashCode();
            if (p == pendingTarget && sig == pendingUnits && now - pendingAt <= 6000L) {
                pendingTarget = -1;
                LandMarch.confirm(p);
                return true;
            }
            pendingTarget = p;
            pendingUnits = sig;
            pendingAt = now;
            String where = "";
            try {
                Province pr = FrontlineRules.province(p);
                if (pr != null && pr.getName() != null) where = pr.getName() + " ";
            } catch (RuntimeException ex) {
                // 无地名
            }
            FieldTouch.note("目的地已选定：" + where + "· 再点一次黄框确认行军");
            try {
                if (CFG.toast != null) CFG.toast.setTimeInView(6000);
            } catch (RuntimeException ex) {
                // 忽略
            }
            return true;
        } catch (RuntimeException ex) {
            return false;
        }
    }

    /** v315：FieldTouch.drawOrders 开头调用，在待确认的目的地画闪动黄框。 */
    static void drawPending(com.badlogic.gdx.graphics.g2d.SpriteBatch batch) {
        try {
            if (pendingTarget < 0) return;
            long now = System.currentTimeMillis();
            if (now - pendingAt > 6000L || FieldTouch.units == null || FieldTouch.units.isEmpty()
                    || FieldTouch.units.hashCode() != pendingUnits) {
                pendingTarget = -1;
                return;
            }
            Province pr = FrontlineRules.province(pendingTarget);
            if (pr == null) return;
            float scale = CFG.map.getMapScale().getCurrentScale();
            int x = SeaMap.x(pr, scale);
            int y = SeaMap.y(pr, scale);
            int r = 14 + (int) ((now / 120L) % 6L);
            com.badlogic.gdx.graphics.Color c = com.badlogic.gdx.graphics.Color.YELLOW;
            BattlePlans.segment(batch, x - r, y - r, x + r, y - r, 3, c);
            BattlePlans.segment(batch, x + r, y - r, x + r, y + r, 3, c);
            BattlePlans.segment(batch, x + r, y + r, x - r, y + r, 3, c);
            BattlePlans.segment(batch, x - r, y + r, x - r, y - r, 3, c);
        } catch (RuntimeException ex) {
            pendingTarget = -1;
        }
    }

    // ------------------------------------------------------------------ 提醒栏

    static void centerOn(int province) {
        try {
            if (province >= 0) CFG.map.getMapCoordinates().centerToProvinceID(province);
        } catch (RuntimeException ex) {
            // 忽略
        }
    }

    /** Hoi4Hud.collectAlerts 返回前调用，追加提醒。 */
    static void extra(List alerts) {
        try {
            int civ = FrontRoster.country();
            if (civ <= 0 || alerts == null) return;
            Civilization c = CFG.game.getCiv(civ);
            boolean war = c != null && c.isAtWar();
            if (war && DivisionRuntime.active(civ)) idleDivisions(civ, alerts);
            if (war) idleFleets(civ, alerts);
            Prod309.idleAlert(civ, alerts);
            Research310.idleAlert(civ, alerts);
            NavalRules$SavedState st = NavalRules.state(civ);
            if (st != null && NavalHome300.reserveCount(st.reserve) > 0) {
                alerts.add(new Hoi4Hud$AlertItem("预备舰船", IndustryUi$StockCard.GOLD, new Runnable() {
                    public void run() {
                        FleetDesk.open();
                    }
                }));
            }
        } catch (RuntimeException ex) {
            // 提醒失败不影响界面
        }
    }

    static void idleDivisions(int civ, List alerts) {
        DivisionModel$State st = DivisionRuntime.state(civ);
        if (st == null || st.divisions == null) return;
        Set<Long> assigned = new HashSet<Long>();
        if (st.battlePlans != null) {
            for (Object o : st.battlePlans) {
                BattlePlans$Plan p = (BattlePlans$Plan) o;
                if (p != null && p.units != null) for (Object u : p.units) assigned.add((Long) u);
            }
        }
        int count = 0;
        int first = -1;
        for (Object o : st.divisions) {
            DivisionModel$Division d = (DivisionModel$Division) o;
            if (d == null || d.men <= 0 || d.moving || assigned.contains(d.id)) continue;
            if (first < 0) first = d.province;
            count++;
        }
        if (count == 0) return;
        final int target = first;
        final int n = count;
        alerts.add(new Hoi4Hud$AlertItem("闲置师团", IndustryUi$StockCard.GOLD, new Runnable() {
            public void run() {
                centerOn(target);
                FieldTouch.note(n + " 个师未编入集团军也没有行军命令");
            }
        }));
    }

    static void idleFleets(int civ, List alerts) {
        NavalRules$SavedState st = NavalRules.state(civ);
        if (st == null) return;
        List trips = SeaMap.trips(st);
        if (trips == null) return;
        int count = 0;
        int first = -1;
        for (Object o : trips) {
            SeaMap$Voyage v = (SeaMap$Voyage) o;
            if (v == null || v.fleet == null || !SeaBattle.valid(st, v) || v.path == null || v.path.length == 0) continue;
            if (!(v.formationDocked || (v.home && v.here() == v.end()))) continue;
            if (v.fleet.total() <= 0 || v.fleet.mission != 0) continue;
            if (SeaBattle.status(v.fleet).area != null) continue;
            if (first < 0) first = v.here();
            count++;
        }
        if (count == 0) return;
        final int target = first;
        final int n = count;
        alerts.add(new Hoi4Hud$AlertItem("舰队待命", IndustryUi$StockCard.GOLD, new Runnable() {
            public void run() {
                centerOn(target);
                FieldTouch.note(n + " 支舰队停在港内、没有任务");
            }
        }));
    }
}
