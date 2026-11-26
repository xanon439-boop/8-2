package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.List;

/**
 * v341：贸易法与占领法（钢铁雄心4）。
 *
 * 贸易法（存档值 0 = 出口导向，与旧版 50% 出口上限一致）：
 *   钢铁雄心4 原值：出口导向 +10%/+5%，自由贸易 +15%/+10%，有限出口 +5%/+1%，封闭经济 0。
 *   v342c 起出口份额完全照钢铁雄心4：产量 × 份额 摆上市场，别国能买走，不管自己够不够用。
 *   本模组的工厂产出和科研是按“大家都在出口导向”校准的，所以换算成相对出口导向：
 *   出口导向  出口上限 50%，±0
 *   自由贸易  出口上限 80%，工厂产出 +5%，科研 +5%
 *   有限出口  出口上限 25%，工厂产出 −5%，科研 −4%
 *   封闭经济  不出口，工厂产出 −10%，科研 −5%；只有战争中才能选
 *   本地图的民用工厂就是建造力，所以“建造速度”加成并入工厂产出。换法后 10 回合内不能再换（代替政治点数）。
 *
 * 占领法（存档值 0 = 标准）：换法后所有效果在 10 回合内从旧法线性过渡到新法。
 *   标准  抵抗 ±0，顺从增长 ×1，驻军 ×1，产出 ×1，人力 ×0.7
 *   宽松  抵抗 +10，顺从增长 ×1.5，驻军 ×0.5，产出 ×0.85，人力 ×1
 *   严厉  抵抗 −15，顺从增长 ×0.5，驻军 ×2，产出 ×1.15，人力 ×0.4
 *
 * 电脑：和平时出口导向（缺 2 种以上原料时有限出口），战争中有限出口（缺 3 种以上时封闭经济）；
 *       占领法默认标准，人力不够时宽松，抵抗高且人力充足时严厉。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Law341 {
    private Law341() {}

    static final String[] TRADE = {"出口导向", "自由贸易", "有限出口", "封闭经济"};
    static final double[] SHARE = {0.5, 0.8, 0.25, 0.0};
    /** 相对出口导向（原版平衡就是按出口导向的产出校准的，所以出口导向记作 0）。 */
    static final double[] FACTORY = {0.0, 0.05, -0.05, -0.10};
    static final double[] RESEARCH = {0.0, 0.05, -0.04, -0.05};
    static final int COOLDOWN = 10;

    static final String[] OCC = {"标准占领", "宽松占领", "严厉镇压"};
    static final double[] O_RESIST = {0, 10, -15};
    static final double[] O_COMPLY = {1.0, 1.5, 0.5};
    static final double[] O_GARRISON = {1.0, 0.5, 2.0};
    static final double[] O_OUTPUT = {1.0, 0.85, 1.15};
    static final double[] O_MANPOWER = {0.7, 1.0, 0.4};

    private static IndustryRules$Country country(int civ) {
        try {
            return civ > 0 ? Equipment.ensure(civ) : null;
        } catch (RuntimeException ex) {
            return null;
        }
    }

    static int trade(int civ) {
        IndustryRules$Country c = Dip345.peek(civ);
        int v = c == null ? 0 : c.tradeLaw341;
        return v < 0 || v >= TRADE.length ? 0 : v;
    }

    static int occ(int civ) {
        IndustryRules$Country c = Dip345.peek(civ);
        int v = c == null ? 0 : c.occLaw341;
        return v < 0 || v >= OCC.length ? 0 : v;
    }

    static double exportShare(int civ) { return SHARE[trade(civ)]; }

    static double factoryBonus(int civ) { return 1.0 + FACTORY[trade(civ)]; }

    static double research(int civ) { return RESEARCH[trade(civ)]; }

    /** 换占领法后，各项效果在 RAMP 回合内从旧法线性过渡到新法（来回切换得不到好处）。 */
    static final int RAMP = 10;

    /** 新法生效进度 0~1。 */
    static double progress(int civ) {
        IndustryRules$Country c = Dip345.peek(civ);
        if (c == null || c.occLawTurn341 <= 0) return 1.0;
        return Math.max(0, Math.min(1.0, (Game_Calendar.TURN_ID - c.occLawTurn341) / (double) RAMP));
    }

    static int occPrev(int civ) {
        IndustryRules$Country c = Dip345.peek(civ);
        int v = c == null ? 0 : c.occLawPrev341;
        return v < 0 || v >= OCC.length ? 0 : v;
    }

    private static double eff(double[] a, int civ) {
        double k = progress(civ);
        return a[occPrev(civ)] + (a[occ(civ)] - a[occPrev(civ)]) * k;
    }

    static double occResist(int civ) { return eff(O_RESIST, civ); }

    static double occComply(int civ) { return eff(O_COMPLY, civ); }

    static double occGarrison(int civ) { return eff(O_GARRISON, civ); }

    static double occOutput(int civ) { return eff(O_OUTPUT, civ); }

    static double occManpower(int civ) { return eff(O_MANPOWER, civ); }

    /** Research.speed 的包装。 */
    static double researchSpeed(int civ, double base) {
        return base * (1.0 + research(civ));
    }

    static boolean atWar(int civ) {
        try {
            return CFG.game.getCiv(civ).isAtWar();
        } catch (RuntimeException ex) {
            return false;
        }
    }

    static int cooldown(int civ) {
        IndustryRules$Country c = Dip345.peek(civ);
        if (c == null || c.tradeLawTurn341 <= 0) return 0;
        return Math.max(0, c.tradeLawTurn341 + COOLDOWN - Game_Calendar.TURN_ID);
    }

    static void setTrade(int civ, int law) {
        IndustryRules$Country c = country(civ);
        if (c == null || law < 0 || law >= TRADE.length || c.tradeLaw341 == law) return;
        if (law == 3 && !atWar(civ)) return;
        c.tradeLaw341 = law;
        c.tradeLawTurn341 = Game_Calendar.TURN_ID;
        Occ340.version++;
    }

    static void setOcc(int civ, int law) {
        IndustryRules$Country c = country(civ);
        if (c == null || law < 0 || law >= OCC.length || law == occ(civ)) return;
        // 过渡途中再换：从更接近的那一档开始（最多跳半程）
        int from = progress(civ) >= 0.5 ? occ(civ) : occPrev(civ);
        c.occLawPrev341 = from;
        c.occLaw341 = law;
        c.occLawTurn341 = Game_Calendar.TURN_ID;
        Occ340.version++;
    }

    /** 电脑每回合（World340.tick）调整法律。 */
    static void ai(Game g) {
        int size = g.getCivsSize();
        int turn = Game_Calendar.TURN_ID;
        for (int civ = 1; civ < size; civ++) {
            try {
                if (CountryControl.player(civ) >= 0) {
                    // 玩家：战争结束后封闭经济自动改回出口导向
                    if (trade(civ) == 3 && !atWar(civ)) {
                        IndustryRules$Country c = country(civ);
                        if (c != null) c.tradeLaw341 = 0;
                    }
                    continue;
                }
                Civilization c = g.getCiv(civ);
                if (c == null || c.getNumOfProvinces() <= 0) continue;
                if ((turn + civ) % 5 != 0) continue;
                IndustryRules$Country k = country(civ);
                if (k == null) continue;
                // 按缺口调整：和平时缺 2 种以上原料改有限出口；战时有限出口，缺 3 种以上改封闭经济
                int shortN = 0;
                try {
                    CampaignTrade$Result r = CampaignTrade.current323(civ);
                    if (r != null) for (int m = 0; m < Res322.N; m++) if (r.balance(m) < 0) shortN++;
                } catch (RuntimeException ex) {
                    shortN = 0;
                }
                int want = c.isAtWar() ? (shortN >= 3 ? 3 : 2) : (shortN >= 2 ? 2 : 0);
                if (k.tradeLaw341 != want && cooldown(civ) == 0) {
                    k.tradeLaw341 = want;
                    k.tradeLawTurn341 = turn;
                }
                // 占领法
                int n = 0;
                double rs = 0, fill = 0;
                for (int i = 0; i < c.getNumOfProvinces(); i++) {
                    Province p = g.getProvince(c.getProvinceID(i));
                    if (p == null || !Occ340.occupied(p)) continue;
                    n++;
                    rs += Occ340.resist(p);
                    fill += Occ340.fill(p, civ);
                }
                int law = occ(civ);
                if (n > 0) {
                    rs /= n;
                    // 换算成“按标准占领需求”的驻军满员度，免得宽松（需求减半）后满员度翻倍又换回去
                    double std = fill / n * occGarrison(civ);
                    int avail = ManpowerSupport.available(c);
                    if (std < 0.4) law = 1;
                    else if (rs > 60 && std > 0.9 && avail > 40L * need(c, civ)) law = 2;
                    else if (std > 0.7 && (law == 1 || rs < 45)) law = 0;
                } else {
                    law = 0;
                }
                setOcc(civ, law);
            } catch (RuntimeException ex) {
                // 跳过这个国家
            }
        }
    }

    /** 本国全部占领区的驻军需求（人）。 */
    static long need(Civilization c, int civ) {
        long n = 0;
        for (int i = 0; i < c.getNumOfProvinces(); i++) {
            Province p = CFG.game.getProvince(c.getProvinceID(i));
            if (p != null && Occ340.occupied(p)) n += Occ340.need(p, civ);
        }
        return n;
    }

    // ------------------------------------------------------------------ 界面

    static void tradeMenu(final int civ, final Runnable back) {
        List<String> rows = new ArrayList<String>();
        final int cur = trade(civ);
        final int cd = cooldown(civ);
        String head = "当前：" + TRADE[cur] + (cd > 0 ? " · " + cd + " 回合后才能再换" : "") + "\n加成都是相对出口导向而言";
        rows.add(cd > 0 ? Hi341.warn(head) : head);
        rows.add(Hi341.key("出口份额 = 本国原料产量摆上市场的比例，别国可以买走，即使本国自己也需要；卖出能换来民工"));
        for (int i = 0; i < TRADE.length; i++) {
            StringBuilder sb = new StringBuilder(i == cur ? Hi341.KEY + "✓ " : "").append(TRADE[i]);
            sb.append("\n出口上限 ").append(Math.round(SHARE[i] * 100)).append("% · 工厂产出 ").append(pct(FACTORY[i]))
                    .append(" · 科研 ").append(pct(RESEARCH[i]));
            if (i == 3) sb.append(" · 仅战争中可选");
            if (i == 3 && !atWar(civ) && i != cur) {
                rows.add(Hi341.WARN + sb.toString());
                continue;
            }
            rows.add(sb.toString());
        }
        OrderMenu.show("贸易法", rows, new OrderMenu$Pick() {
            public void choose(int i) {
                int law = i - 2;
                if (law < 0 || law >= TRADE.length || law == cur) return;
                if (cd > 0) {
                    toast("还要 " + cd + " 回合才能再换贸易法");
                    return;
                }
                if (law == 3 && !atWar(civ)) {
                    toast("封闭经济只能在战争中选择");
                    return;
                }
                setTrade(civ, law);
                try { CampaignTrade.invalidateCountryPreview(civ); } catch (RuntimeException ex) { /* 下回合重算 */ }
                if (back != null) back.run();
            }
        }, back);
    }

    static void occMenu(final int civ, final Runnable back) {
        List<String> rows = new ArrayList<String>();
        final int cur = occ(civ);
        double k = progress(civ);
        rows.add(k < 1.0 ? Hi341.warn("正在从" + OCC[occPrev(civ)] + "过渡到" + OCC[cur] + " · " + Math.round(k * 100)
                + "%（每回合 +" + (100 / RAMP) + "%）")
                : Hi341.key("占领法决定驻军多少、抵抗与顺从，以及从占领区拿多少东西；换法后效果在 " + RAMP + " 回合内逐步生效"));
        for (int i = 0; i < OCC.length; i++) {
            StringBuilder sb = new StringBuilder(i == cur ? Hi341.KEY + "✓ " : "").append(OCC[i]);
            sb.append("\n抵抗 ").append(O_RESIST[i] > 0 ? "+" : "").append(Math.round(O_RESIST[i]))
                    .append(" · 顺从增长 ×").append(O_COMPLY[i]).append(" · 驻军 ×").append(O_GARRISON[i])
                    .append(" · 产出 ×").append(O_OUTPUT[i]).append(" · 人力 ×").append(O_MANPOWER[i]);
            rows.add(sb.toString());
        }
        OrderMenu.show("占领法", rows, new OrderMenu$Pick() {
            public void choose(int i) {
                int law = i - 1;
                if (law < 0 || law >= OCC.length) return;
                setOcc(civ, law);
                if (back != null) back.run();
            }
        }, back);
    }

    static String pct(double v) {
        long n = Math.round(v * 100);
        return n == 0 ? "±0" : (n > 0 ? "+" + n + "%" : n + "%");
    }

    static void toast(String s) {
        try {
            CFG.toast.setInView(s);
        } catch (RuntimeException ex) {
            // 忽略
        }
    }
}
