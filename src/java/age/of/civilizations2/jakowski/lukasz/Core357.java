package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.List;

/**
 * v357：整合领土（钢铁雄心4式决议）。非核心领土不再因顺从度自动变核心。
 *  - 条件：省份归本国、不是本国核心、不是战时占领，顺从度 ≥ 80；
 *  - 花费：每省 25 政治点数；用时 180 天（按当前时代每回合天数换算成回合）；
 *  - 进行中顺从度跌破 70、省份易手或已成核心时取消（不退点数）；
 *  - 完成：获得核心，退还该省驻军（与原来自动造核心时相同）。
 *  - 电脑：政治点数多于“花费 + 150”时，每回合最多启动 2 个，顺从度最高的优先。
 *  入口：消息栏“可整合领土”。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Core357 {
    private Core357() {}

    static final int COST = 25;
    static final int DAYS = 180;
    static final float NEED = 80f;
    static final float KEEP = 70f;

    static int turns() {
        int days = 6;
        try {
            days = Math.max(1, CFG.gameAges.getAge_TurnDays(Game_Calendar.CURRENT_AGEID));
        } catch (RuntimeException ex) {
            days = 6;
        }
        return Math.max(1, (DAYS + days - 1) / days);
    }

    static int daysLeft(Save_Provinces_GameData d) {
        int left = Math.max(0, d.coreEnd357 - Game_Calendar.TURN_ID);
        int days = 6;
        try {
            days = Math.max(1, CFG.gameAges.getAge_TurnDays(Game_Calendar.CURRENT_AGEID));
        } catch (RuntimeException ex) {
            days = 6;
        }
        return left * days;
    }

    /** 本国名下、非核心、非战时占领。 */
    static boolean candidate(Province p, int civ) {
        if (p == null || p.getSeaProvince() || p.saveProvinceData == null) return false;
        if (p.getCivID() != civ || p.getTrueOwnerOfProvince() != civ) return false;
        return Occ340.occupied(p) && !Occ340.warOccupied(p);
    }

    static boolean ready(Province p, int civ) {
        return candidate(p, civ) && p.saveProvinceData.coreEnd357 <= 0 && Occ340.comply(p) >= NEED;
    }

    static boolean inProgress(Province p, int civ) {
        return candidate(p, civ) && p.saveProvinceData.coreEnd357 > 0;
    }

    static List<Integer> list(int civ, boolean progress) {
        List<Integer> out = new ArrayList<Integer>();
        try {
            Civilization c = CFG.game.getCiv(civ);
            for (int i = 0; i < c.getNumOfProvinces(); i++) {
                int id = c.getProvinceID(i);
                Province p = CFG.game.getProvince(id);
                if (progress ? inProgress(p, civ) : ready(p, civ)) out.add(id);
            }
        } catch (RuntimeException ex) {
            // 忽略
        }
        return out;
    }

    static boolean start(int civ, int prov) {
        Province p = CFG.game.getProvince(prov);
        if (!ready(p, civ) || !PoliticalPower.spend(civ, COST)) return false;
        p.saveProvinceData.coreEnd357 = Game_Calendar.TURN_ID + turns();
        return true;
    }

    /** 每回合（Dip345.advance）：结算完成 / 取消，电脑启动新的整合。 */
    static void tick(Game g) {
        int turn = Game_Calendar.TURN_ID;
        for (int i = 0; i < g.getProvincesSize(); i++) {
            try {
                Province p = g.getProvince(i);
                if (p == null || p.saveProvinceData == null || p.saveProvinceData.coreEnd357 <= 0) continue;
                final Save_Provinces_GameData d = p.saveProvinceData;
                final int civ = p.getCivID();
                if (!candidate(p, civ) || Occ340.comply(p) < KEEP) {
                    d.coreEnd357 = 0;
                    continue;
                }
                if (turn < d.coreEnd357) continue;
                finish(p, civ, d);
            } catch (RuntimeException ex) {
                // 跳过该省
            }
        }
        for (int civ = 1; civ < g.getCivsSize(); civ++) {
            try {
                if (CountryControl.player(civ) >= 0) continue;
                int started = 0;
                while (started < 2 && PoliticalPower.get(civ) >= COST + 150) {
                    int best = -1;
                    float top = -1;
                    for (int id : list(civ, false)) {
                        float c = Occ340.comply(g.getProvince(id));
                        if (c > top) {
                            top = c;
                            best = id;
                        }
                    }
                    if (best < 0 || !start(civ, best)) break;
                    started++;
                }
            } catch (RuntimeException ex) {
                // 跳过该国
            }
        }
    }

    private static void finish(final Province p, final int civ, final Save_Provinces_GameData d) {
        p.getCore().addNewCore(civ, Game_Calendar.TURN_ID);
        Rifles350.transaction(civ, d, false, true, new Runnable() {
            public void run() {
                Occ340.refund(civ, d.occGarrison341, Garrison348.stored(d));
                d.occGarrison341 = 0;
            }
        });
        d.occOwner340 = 0;
        d.occResist340 = 0f;
        d.occComply340 = 0f;
        d.occGarrison341 = 0;
        d.occSabotage341 = 0;
        d.occHigh341 = 0;
        d.coreEnd357 = 0;
    }

    // ------------------------------------------------------------------ 界面

    static String name(int prov) {
        try {
            return CFG.game.getProvince(prov).getName();
        } catch (RuntimeException ex) {
            return "#" + prov;
        }
    }

    static void open(final int civ) {
        final List<Integer> ready = list(civ, false);
        List<Integer> running = list(civ, true);
        List<String> rows = new ArrayList<String>();
        final List<Integer> act = new ArrayList<Integer>();
        if (ready.size() > 1) {
            rows.add(Hi341.KEY + "全部整合 · " + ready.size() + " 省 · " + ready.size() * COST + " PP ›");
            act.add(-1);
        }
        for (int id : ready) {
            rows.add(name(id) + " · 顺从 " + Math.round(Occ340.comply(CFG.game.getProvince(id))) + "% · 整合 " + COST + " PP / " + DAYS + " 天 ›");
            act.add(id);
        }
        for (int id : running) {
            rows.add(Hi341.GOOD + name(id) + " · 整合中，剩约 " + daysLeft(CFG.game.getProvince(id).saveProvinceData) + " 天");
            act.add(-2);
        }
        if (rows.isEmpty()) rows.add("暂无可整合的领土（需要本国名下的非核心领土顺从度达到 80%）");
        OrderMenu.show("整合领土 · 政治点数 " + PoliticalPower.get(civ), rows, new OrderMenu$Pick() {
            public void choose(int i) {
                if (i < 0 || i >= act.size()) return;
                int a = act.get(i);
                if (a == -2) return;
                int done = 0;
                if (a == -1) {
                    for (int id : ready) if (start(civ, id)) done++;
                } else if (start(civ, a)) {
                    done = 1;
                }
                FieldTouch.note(done > 0 ? "已开始整合 " + done + " 个省份，约 " + DAYS + " 天后成为核心" : "政治点数不足或条件已变化");
                open(civ);
            }
        }, null);
    }
}
