package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

import java.util.ArrayList;
import java.util.List;

/**
 * v340：右侧大纲栏（钢铁雄心4 的 Outliner）。
 *  屏幕右侧中间常驻一个“大纲”小标签，点开列出：陆军、海军、生产、建设、科研、国策、贸易、占领区、志愿军，
 *  每一项点进去直接跳到对应界面。手机屏幕窄，所以平时收起，只留标签。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Outline340 {
    private Outline340() {}

    private static int x, y, w, h;
    private static boolean shown;
    private static final Color IDLE = new Color(0.16f, 0.19f, 0.22f, 0.95f);

    static void draw(SpriteBatch b) {
        shown = false;
        try {
            if (!FormationDockUi.mapAvailable() || FrontRoster.country() <= 0) return;
            int pad = Math.max(4, CFG.PADDING);
            w = CFG.frontTextWidth("大纲") + pad * 3;
            h = Math.max(CFG.BUTTON_HEIGHT * 3 / 4, CFG.TEXT_HEIGHT + pad * 2);
            x = CFG.GAME_WIDTH - Math.max(0, AoCGame.RIGHT) - w - pad;
            y = CFG.GAME_HEIGHT * 2 / 5;
            CommandHud326.tab(b, x, y, w, h, IDLE, "大纲");
            shown = true;
            Vol343.draw(b, x, y, w, h);
        } catch (RuntimeException ex) {
            shown = false;
        }
    }

    static boolean press(int px, int py) {
        if (shown && Vol343.press(px, py)) return true;
        if (!shown || px < x || px > x + w || py < y || py > y + h) return false;
        open();
        return true;
    }

    static void open() {
        final int civ = FrontRoster.country();
        if (civ <= 0) return;
        List<String> rows = new ArrayList<String>();
        final List<Runnable> acts = new ArrayList<Runnable>();
        Civilization c = CFG.game.getCiv(civ);
        try {
            int divs = 0, weak = 0;
            if (DivisionRuntime.active(civ)) {
                for (Object o : DivisionRuntime.state(civ).divisions) {
                    DivisionModel$Division d = (DivisionModel$Division) o;
                    if (d == null || d.men <= 0) continue;
                    divs++;
                    if (d.template != null && d.men < d.template.manpower() * 0.7) weak++;
                }
            }
            rows.add("陆军 · " + divs + " 个师" + (weak > 0 ? " · 缺编 " + weak : "") + " · 可用人力 "
                    + Res322.compact(ManpowerSupport.available(c)) + " › 征兵与编制");
            acts.add(new Runnable() { public void run() { Dept314.open(15); } });
        } catch (RuntimeException ex) {
            // 跳过
        }
        try {
            NavalRules$SavedState s = NavalRules.state(civ);
            int fleets = (s.fleets == null ? 0 : s.fleets.size()) + (s.voyages == null ? 0 : s.voyages.size());
            rows.add("海军 · 舰队 " + fleets + " 支 · 预备 " + (s.reserve == null ? 0 : SeaMap.count(s.reserve)) + " 艘 ›");
            acts.add(new Runnable() { public void run() { Naval338.open(); } });
        } catch (RuntimeException ex) {
            // 跳过
        }
        rows.add("生产 · 军工生产线 ›");
        acts.add(new Runnable() { public void run() { ProductionDesk.open(); } });
        try {
            String st = IndustrialPlan291.statusFor(civ);
            rows.add("建设 · " + (st == null || st.isEmpty() ? "工厂与船坞" : Panel304.clip(st, 22)) + " ›");
        } catch (RuntimeException ex) {
            rows.add("建设 · 工厂与船坞 ›");
        }
        acts.add(new Runnable() { public void run() { Dept314.open(13); } });
        try {
            String[] r = Research310.summary(civ);
            rows.add("科研 · " + (r.length > 0 ? r[0] : "") + " ›");
        } catch (RuntimeException ex) {
            rows.add("科研 ›");
        }
        acts.add(new Runnable() { public void run() { TechView.open(); } });
        rows.add("国策 ›");
        acts.add(new Runnable() { public void run() { FocusTrees.open(); } });
        try {
            CampaignTrade$Result r = CampaignTrade.current323(civ);
            int short_ = 0;
            if (r != null) for (int m = 0; m < Res322.N; m++) if (r.balance(m) < 0) short_++;
            String ts = "贸易 · " + (short_ > 0 ? short_ + " 种原料不足" : "原料够用") + " · " + Law341.TRADE[Law341.trade(civ)]
                    + " · 炼油厂 " + Res340.built(civ) + " ›";
            rows.add(short_ > 0 ? Hi341.warn(ts) : ts);
        } catch (RuntimeException ex) {
            rows.add("贸易 ›");
        }
        acts.add(new Runnable() { public void run() { CommandHud326.trade(); } });
        final List<Integer> occ = new ArrayList<Integer>();
        double rs = 0, cs = 0;
        for (int id = 0; id < CFG.game.getProvincesSize(); id++) {
            Province p = CFG.game.getProvince(id);
            if (p != null && p.getCivID() == civ && Occ340.occupied(p)) {
                occ.add(id);
                rs += Occ340.resist(p);
                cs += Occ340.comply(p);
            }
        }
        if (!occ.isEmpty()) {
            long ar = Math.round(rs / occ.size());
            int risk = 0;
            for (int id : occ) {
                Province p = CFG.game.getProvince(id);
                if (Occ340.resist(p) >= 60 || Occ340.sabotage(p) > 0) risk++;
            }
            String s = "占领区 · " + occ.size() + " 省 · 平均抵抗 " + ar + "% · 顺从 " + Math.round(cs / occ.size()) + "%"
                    + (risk > 0 ? " · " + risk + " 省危险" : "") + " · " + Law341.OCC[Law341.occ(civ)] + " ›";
            rows.add(risk > 0 || ar >= 50 ? Hi341.warn(s) : Hi341.key(s));
        } else {
            rows.add("占领区 · 无 · 占领法：" + Law341.OCC[Law341.occ(civ)] + "（可提前设定）›");
        }
        acts.add(new Runnable() { public void run() { occupation(civ, occ); } });
        int out = Vol340.abroad(civ);
        String vs = "志愿军 · 在外 " + out + " 个师" + (out > 0 ? "（由本国补充）" : "") + " ›";
        rows.add(out > 0 ? Hi341.key(vs) : vs);
        acts.add(new Runnable() { public void run() { Vol340.diplomacy(civ); } });
        OrderMenu.show("大纲", rows, new OrderMenu$Pick() {
            public void choose(int i) {
                if (i >= 0 && i < acts.size() && acts.get(i) != null) acts.get(i).run();
            }
        }, null);
    }

    static void occupation(final int civ, List<Integer> occ) {
        final List<Integer> list = new ArrayList<Integer>(occ);
        java.util.Collections.sort(list, new java.util.Comparator<Integer>() {
            public int compare(Integer a, Integer b) {
                return Float.compare(Occ340.resist(CFG.game.getProvince(b)), Occ340.resist(CFG.game.getProvince(a)));
            }
        });
        List<String> rows = new ArrayList<String>();
        rows.add(OccMap340.active() ? "关闭占领区地图模式" : "在地图上显示（占领区地图模式）›");
        double ramp = Law341.progress(civ);
        rows.add(Hi341.key("占领法：" + Law341.OCC[Law341.occ(civ)] + (ramp < 1.0 ? "（过渡中 " + Math.round(ramp * 100) + "%）" : "") + " ›"));
        int men = 0, need = 0;
        for (int id : list) {
            Province p = CFG.game.getProvince(id);
            men += Occ340.garrison(p);
            need += Occ340.need(p, civ);
        }
        String gs = "自动驻军 " + men + " / " + need + " 人 · 满员时抵抗 −40；顺从 ≥ 80 的非核心领土获得核心";
        rows.add(list.isEmpty() ? "目前没有占领区 · 占领法会在占领后生效" : (men < need / 2 ? Hi341.warn(gs + " · 驻军不足") : gs));
        for (int k = 0; k < list.size() && k < 30; k++) {
            Province p = CFG.game.getProvince(list.get(k));
            String s = p.getName() + (Occ340.warOccupied(p) ? "" : "（非核心）") + " · 抵抗 " + Math.round(Occ340.resist(p))
                    + "% · 顺从 " + Math.round(Occ340.comply(p)) + "% · 产出 " + Math.round(Occ340.factor(p, civ) * 100) + "%"
                    + " · 驻军 " + Math.round(Occ340.fill(p, civ) * 100) + "%" + (Occ340.sabotage(p) > 0 ? " · 遭破坏" : "");
            boolean danger = Occ340.resist(p) >= 60 || Occ340.sabotage(p) > 0 || Occ340.fill(p, civ) < 0.25;
            boolean nearCore = !Occ340.warOccupied(p) && Occ340.comply(p) >= 70;
            rows.add(danger ? Hi341.warn(s) : nearCore ? Hi341.good(s + " · 即将成为核心") : s);
        }
        OrderMenu.show("占领区", rows, new OrderMenu$Pick() {
            public void choose(int i) {
                if (i == 0) {
                    OccMap340.toggle();
                    return;
                }
                if (i == 1) {
                    Law341.occMenu(civ, new Runnable() { public void run() { occupation(civ, list); } });
                    return;
                }
                int k = i - 3;
                if (k < 0 || k >= list.size()) return;
                try {
                    CFG.map.getMapCoordinates().centerToProvinceID(list.get(k));
                } catch (RuntimeException ex) {
                    // 忽略
                }
            }
        }, new Runnable() { public void run() { open(); } });
    }
}
