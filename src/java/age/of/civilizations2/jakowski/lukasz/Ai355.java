package age.of.civilizations2.jakowski.lukasz;

import java.util.Set;

/**
 * v355：电脑补上四项原来只有玩家会用的功能。每个电脑国家每 5 回合（按国家错开）考虑一次，每项各自独立。
 *
 *  1. 志愿军：自己没在打仗、没人宣称自己、世界紧张度 ≥ 10% 时，给正在打仗、关系 ≥ 50（意识形态相同时 ≥ 0）
 *     且自己没卷入那场战争的国家派志愿军，一次派满可用名额；自己一旦开战，召回所有志愿军。
 *  2. 租借法案：自己没在打仗、没人宣称自己时，把多余装备（库存减去自己部队缺口和 25% 周转）的三成
 *     送给最缺装备、正在打仗、关系 ≥ 50 或同盟的国家；不超过对方缺口；双方关系 +5。
 *  3. 保障：与玩家相同的规则（花 0.5 外交点，期限与玩家一样，两国都须独立、不在交战、不是盟友）。
 *     保护邻近或关系 ≥ 50、实力明显弱于自己（师数不到 1/3）、而且正被别国宣称的国家；最多同时保障 3 个，留 1 点外交点。
 *  4. 驻军编制：有占领区时，从现有编制里挑镇压效率最高、按全部占领区需要的人数用现有库存装备得起的那个；
 *     没有更好的就保持默认步兵配置。每 10 回合重新挑一次。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Ai355 {
    private Ai355() {}

    static void tick(Game g) {
        int turn = Game_Calendar.TURN_ID;
        for (int civ = 1; civ < g.getCivsSize(); civ++) {
            try {
                if ((turn + civ) % 5 != 2) continue;
                if (CountryControl.player(civ) >= 0) continue;
                Civilization c = g.getCiv(civ);
                if (c == null || c.getNumOfProvinces() <= 0 || !FrontlineRules.valid(civ)) continue;
                final int me = civ;
                safe(new Runnable() { public void run() { volunteers(me); } });
                safe(new Runnable() { public void run() { lendLease(me); } });
                safe(new Runnable() { public void run() { guarantee(me); } });
                if ((turn + civ) % 10 == 2) safe(new Runnable() { public void run() { garrison(me); } });
            } catch (RuntimeException ex) {
                // 跳过该国
            }
        }
    }

    private static void safe(Runnable r) {
        try {
            r.run();
        } catch (RuntimeException ex) {
            // 单项出错不影响其他项
        }
    }

    private static boolean live(Game g, int t) {
        Civilization c = t > 0 && t < g.getCivsSize() ? g.getCiv(t) : null;
        return c != null && c.getNumOfProvinces() > 0 && FrontlineRules.valid(t);
    }

    private static boolean threatened(int civ) {
        try {
            Set s = WarDiplomacyRules.claimThreatsOn(civ);
            return s != null && !s.isEmpty();
        } catch (RuntimeException ex) {
            return false;
        }
    }

    private static boolean sameIdeology(Game g, int a, int b) {
        return Politics356.same(a, b);
    }

    /** v356 内战选边：t 在内战中时，与自己执政路线相同的一方返回 1，对立一方返回 -1，不在内战返回 0。 */
    private static int civilSide(int civ, int t) {
        int opp = Politics356.civilWarOpponent(t);
        if (opp <= 0) return 0;
        if (Politics356.same(civ, t)) return 1;
        if (Politics356.same(civ, opp)) return -1;
        return 0;
    }

    // ------------------------------------------------------------------ 1. 志愿军

    static void volunteers(int civ) {
        Game g = CFG.game;
        Civilization c = g.getCiv(civ);
        if (c.isAtWar()) {
            for (int t = 1; t < g.getCivsSize(); t++) {
                if (t != civ && Vol340.at(civ, t) > 0) Vol340.recall(civ, t);
            }
            return;
        }
        if (threatened(civ) || WorldTension.get() < 10f) return;
        if (Vol340.limit(civ) - Vol340.abroad(civ) <= 0) return;
        int best = -1;
        float top = -1e9f;
        for (int t = 1; t < g.getCivsSize(); t++) {
            if (t == civ || !live(g, t) || !g.getCiv(t).isAtWar()) continue;
            if (Vol340.involved(civ, t) || Vol340.room(civ, t) <= 0) continue;
            int side = civilSide(civ, t);
            if (side < 0) continue;
            float r = g.getCivRelation_OfCivB(civ, t);
            boolean same = sameIdeology(g, civ, t);
            if (side == 0 && r < (same ? 0f : 50f)) continue;
            float score = r + (same ? 30f : 0f) + (g.isAlly(civ, t) ? 40f : 0f) + (side > 0 ? 50f : 0f);
            if (score > top) {
                top = score;
                best = t;
            }
        }
        if (best > 0) Vol340.send(civ, best, Vol340.room(civ, best));
    }

    // ------------------------------------------------------------------ 2. 租借法案

    /** 本国部队按编制补满还差的装备（0..SUPPLY-1 各类）。 */
    private static final java.util.Map<Integer, double[]> DEF = new java.util.HashMap<Integer, double[]>();
    private static int defTurn = -1;
    private static Object defGame;

    static double[] deficit(int civ) {
        if (defTurn != Game_Calendar.TURN_ID || defGame != CFG.game) {
            DEF.clear();
            defTurn = Game_Calendar.TURN_ID;
            defGame = CFG.game;
        }
        double[] hit = DEF.get(civ);
        if (hit != null) return hit;
        double[] r = deficit0(civ);
        DEF.put(civ, r);
        return r;
    }

    private static double[] deficit0(int civ) {
        double[] need = new double[Equipment.N];
        if (!DivisionRuntime.active(civ)) return need;
        DivisionModel$State st = DivisionRuntime.state(civ);
        if (st == null || st.divisions == null) return need;
        for (Object o : st.divisions.toArray()) {
            DivisionModel$Division d = (DivisionModel$Division) o;
            if (d == null || d.template == null || d.men <= 0) continue;
            double[] full = Equipment.recipe(d.template, d.template.manpower());
            for (int t = 0; t < Equipment.SUPPLY && t < full.length; t++) {
                double have = d.equipment != null && t < d.equipment.length ? d.equipment[t] : 0;
                need[t] += Math.max(0, full[t] - have);
            }
        }
        return need;
    }

    static double[] inUse(int civ) {
        double[] use = new double[Equipment.N];
        if (!DivisionRuntime.active(civ)) return use;
        DivisionModel$State st = DivisionRuntime.state(civ);
        if (st == null || st.divisions == null) return use;
        for (Object o : st.divisions.toArray()) {
            DivisionModel$Division d = (DivisionModel$Division) o;
            if (d == null || d.equipment == null) continue;
            for (int t = 0; t < Equipment.SUPPLY && t < d.equipment.length; t++) use[t] += Math.max(0, d.equipment[t]);
        }
        return use;
    }

    static void lendLease(int civ) {
        Game g = CFG.game;
        if (g.getCiv(civ).isAtWar() || threatened(civ)) return;
        double[] own = deficit(civ);
        double[] use = inUse(civ);
        double[] spare = new double[Equipment.N];
        double total = 0;
        for (int t = 0; t < Equipment.SUPPLY; t++) {
            spare[t] = Math.max(0, Equipment.stock(civ, t) - own[t] - use[t] * 0.25);
            total += spare[t];
        }
        if (total < 1.0) return;
        int best = -1;
        double bestNeed = 0;
        double[] bestDef = null;
        for (int t = 1; t < g.getCivsSize(); t++) {
            if (t == civ || !live(g, t) || !g.getCiv(t).isAtWar() || g.getCivsAtWar(civ, t)) continue;
            if (!Dip345.lend(civ, t)) continue;
            boolean ally = g.isAlly(civ, t);
            int side = civilSide(civ, t);
            if (side < 0) continue;
            if (!ally && side == 0 && g.getCivRelation_OfCivB(civ, t) < 50f) continue;
            double[] def = deficit(t);
            double n = 0;
            for (int k = 0; k < Equipment.SUPPLY; k++) n += Math.min(def[k], spare[k]);
            if (side > 0) n *= 1.5;
            if (n > bestNeed) {
                bestNeed = n;
                best = t;
                bestDef = def;
            }
        }
        if (best < 0 || bestNeed < 1.0) return;
        double sent = 0;
        for (int k = 0; k < Equipment.SUPPLY; k++) {
            double amount = Math.min(spare[k] * 0.30, bestDef[k]);
            if (amount >= 0.5) sent += Equipment.lendLease(civ, best, k, amount);
        }
        DEF.remove(civ);
        DEF.remove(best);
        if (sent > 0) Dip345.relation(civ, best, 5f);
    }

    // ------------------------------------------------------------------ 3. 保障

    private static boolean independent(Civilization c, int id) {
        try {
            int p = c.getPuppetOfCivID();
            return p == id || p <= 0;
        } catch (RuntimeException ex) {
            return true;
        }
    }

    private static int divisions(int civ) {
        try {
            if (!DivisionRuntime.active(civ)) return 0;
            DivisionModel$State s = DivisionRuntime.state(civ);
            return s == null || s.divisions == null ? 0 : s.divisions.size();
        } catch (RuntimeException ex) {
            return 0;
        }
    }

    private static boolean borders(Game g, int a, int b) {
        Civilization c = g.getCiv(a);
        for (int i = 0; i < c.getNumOfProvinces(); i++) {
            Province p = g.getProvince(c.getProvinceID(i));
            if (p == null) continue;
            for (int k = 0; k < p.getNeighboringProvincesSize(); k++) {
                Province q = g.getProvince(p.getNeighboringProvinces(k));
                if (q != null && !q.getSeaProvince() && q.getCivID() == b) return true;
            }
        }
        return false;
    }

    static void guarantee(int civ) {
        Game g = CFG.game;
        Civilization c = g.getCiv(civ);
        if (c.getDiplomacyPoints() < 15 || !independent(c, civ)) return;
        int active = 0;
        for (int t = 1; t < g.getCivsSize(); t++) if (t != civ && g.getGuarantee(civ, t) > 0) active++;
        if (active >= 3) return;
        int mine = Math.max(1, divisions(civ));
        int best = -1;
        float top = -1e9f;
        for (int t = 1; t < g.getCivsSize(); t++) {
            if (t == civ || !live(g, t) || g.getGuarantee(civ, t) > 0) continue;
            Civilization ct = g.getCiv(t);
            if (!independent(ct, t) || g.getCivsAtWar(civ, t) || g.isAlly(civ, t)) continue;
            if (divisions(t) * 3 >= mine) continue;
            Set claimers = WarDiplomacyRules.claimThreatsOn(t);
            if (claimers == null || claimers.isEmpty() || claimers.contains(civ)) continue;
            float r = g.getCivRelation_OfCivB(civ, t);
            boolean same = sameIdeology(g, civ, t);
            if (r < (same ? 0f : 25f)) continue;
            if (r < 50f && !borders(g, civ, t)) continue;
            // 宣称者里有和自己关系差的国家时更愿意出手
            float rival = 0;
            for (Object o : claimers) {
                int x = ((Integer) o).intValue();
                if (x > 0 && x < g.getCivsSize()) rival = Math.max(rival, -g.getCivRelation_OfCivB(civ, x));
            }
            float score = r + (same ? 20f : 0f) + rival;
            if (score > top) {
                top = score;
                best = t;
            }
        }
        if (best < 0) return;
        int turns = DiplomacyTransition.guaranteeTurns();
        if (!g.setGuarantee(civ, best, turns) || g.getGuarantee(civ, best) <= 0) return;
        c.setDiplomacyPoints(c.getDiplomacyPoints() - 5);
    }

    // ------------------------------------------------------------------ 4. 驻军编制

    static void garrison(int civ) {
        Game g = CFG.game;
        DivisionModel$State st = DivisionRuntime.state(civ);
        if (st == null || st.templates == null || st.templates.isEmpty()) return;
        Civilization c = g.getCiv(civ);
        long men = 0;
        for (int i = 0; i < c.getNumOfProvinces(); i++) {
            Province p = g.getProvince(c.getProvinceID(i));
            if (p != null && Occ340.occupied(p)) men += Occ340.base(p, civ);
        }
        if (men <= 0) return;
        DivisionModel$Template best = null;
        double bestEff = 1.0;
        double bestKit = Double.MAX_VALUE;
        for (Object o : st.templates.toArray()) {
            DivisionModel$Template t = (DivisionModel$Template) o;
            if (t == null || t.manpower() <= 0) continue;
            double eff = Garrison348.efficiency(t);
            double scale = Math.sqrt(eff);
            double[] kit = Equipment.recipe(t, 1.0);
            double need = men / Math.max(0.1, scale);
            boolean ok = true;
            double sum = 0;
            for (int k = 0; k < Equipment.SUPPLY && k < kit.length; k++) {
                sum += kit[k];
                if (kit[k] > 0 && Equipment.stock(civ, k) < kit[k] * need * 0.5) {
                    ok = false;
                    break;
                }
            }
            if (!ok) continue;
            if (eff > bestEff + 1e-6 || (best != null && Math.abs(eff - bestEff) < 1e-6 && sum < bestKit)) {
                best = t;
                bestEff = eff;
                bestKit = sum;
            }
        }
        long want = best == null ? 0L : best.id;
        if (st.garrisonTemplate348 != want) st.garrisonTemplate348 = want;
    }
}
