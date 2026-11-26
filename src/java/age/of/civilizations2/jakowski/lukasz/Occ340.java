package age.of.civilizations2.jakowski.lukasz;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * 占领区抵抗与顺从（钢铁雄心4）。
 *
 * v340：
 *  - 占领区 = 控制者不是法理拥有者的省份；抵抗度每回合向目标靠近 20%；抵抗 < 25 时顺从 +1，> 50 时 −0.5。
 *  - 产出系数 = 0.2 + 0.7×顺从 − 0.3×抵抗，作用于工厂和资源点。
 *
 * v341：
 *  - 本国拥有、但没有核心的省份也算“非核心领土”，同样有抵抗和顺从（基础抵抗较低）；顺从 ≥ 80 时获得核心。
 *  - 占领法（宽松 / 标准 / 严厉）：影响抵抗目标、顺从增长、驻军需求和产出。
 *  - 自动驻军：每个占领省按占领法需要一定人力和步兵装备（每人 0.1 件），从人力池和库存里扣；
 *    每回合全国最多抽 5% 的可用人力、10% 的步兵装备库存，免得掏空前线补充。满员时抵抗目标 −40；离开占领区时退回。
 *  - 平衡（v341b）：顺从每回合变化 = (1 − 抵抗/40) × 占领法系数（下降时最多 −0.5）；产出 = 0.25 + 0.65×顺从 − 0.25×抵抗。
 *  - 抵抗后果（v341b 调整门槛：有驻军时抵抗一般压在 50 以下，这些后果主要惩罚不驻军）：
 *    抵抗 > 50 袭击驻军（驻军和省内的师掉人），并有 (抵抗−50)% 几率破坏（5 回合产出减半）；
 *    ≥ 60 且驻军不足 1/4、原拥有国仍在交战、省内无占领方部队，连续 3 回合后起义，省份回到原拥有国。
 *  - 顺从带来人力：非核心省份按 人口 × 50% × 顺从 × 占领法系数 折算，乘动员比例后加到可动员人力
 *    （v342b 起不再算进“有核心地区人口”，免得影响国策、决议的人口条件）。
 *  - 贸易法加成在这里一起乘到工厂产出上（见 Law341）。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Occ340 {
    private Occ340() {}

    static int version;
    private static final Random RNG = new Random();

    // ------------------------------------------------------------------ 判定

    /** 是否本国核心（读不到核心数据时按核心处理）。 */
    static boolean core(Province p, int civ) {
        try {
            Province_Core c = p.getCore();
            return c == null || c.getHaveACore(civ);
        } catch (RuntimeException ex) {
            return true;
        }
    }

    /** 控制者和法理拥有者是盟友或宗主/附庸：友军代管，不算占领。 */
    private static final Map<Long, Boolean> FRIENDLY = new HashMap<Long, Boolean>();
    private static int friendlyTurn = Integer.MIN_VALUE;

    /** 每回合缓存（工厂产出计算会反复调用占领判定）。 */
    static boolean friendly(int civ, int owner) {
        if (friendlyTurn != Game_Calendar.TURN_ID) {
            FRIENDLY.clear();
            friendlyTurn = Game_Calendar.TURN_ID;
        }
        Long key = Long.valueOf(((long) civ << 32) | (owner & 0xffffffffL));
        Boolean v = FRIENDLY.get(key);
        if (v == null) {
            v = Boolean.valueOf(friendly0(civ, owner));
            FRIENDLY.put(key, v);
        }
        return v.booleanValue();
    }

    private static boolean friendly0(int civ, int owner) {
        try {
            Game g = CFG.game;
            if (g.isAlly(civ, owner)) return true;
            Civilization o = g.getCiv(owner);
            Civilization c = g.getCiv(civ);
            return (o != null && o.getPuppetOfCivID() == civ) || (c != null && c.getPuppetOfCivID() == owner);
        } catch (RuntimeException ex) {
            return false;
        }
    }

    /** 战时占领（控制者 ≠ 法理拥有者，且不是友军代管）。 */
    static boolean warOccupied(Province p) {
        if (p == null || p.getSeaProvince()) return false;
        int civ = p.getCivID();
        int owner = p.getTrueOwnerOfProvince();
        return civ > 0 && owner > 0 && civ != owner && !friendly(civ, owner);
    }

    /** 占领区：战时占领，或本国拥有但没有核心。 */
    static boolean occupied(Province p) {
        if (p == null || p.getSeaProvince()) return false;
        int civ = p.getCivID();
        if (civ <= 0) return false;
        if (warOccupied(p)) return true;
        if (p.getTrueOwnerOfProvince() != civ) return false; // 友军代管
        try {
            if (p.getWasteland() >= 0) return false;
        } catch (RuntimeException ex) {
            return false;
        }
        return !core(p, civ);
    }

    static double factor(Province p, int civ) {
        if (!occupied(p) || p.getCivID() != civ) return 1.0;
        Save_Provinces_GameData s = p.saveProvinceData;
        if (s == null || s.occOwner340 != civ) return 0.2;
        double f = 0.25 + 0.65 * s.occComply340 / 100.0 - 0.25 * s.occResist340 / 100.0;
        f *= Law341.occOutput(civ);
        if (s.occSabotage341 > 0) f *= 0.5;
        return Math.max(0.05, Math.min(1.0, f));
    }

    /** IndustryRules.occupation 的替代：占领区工厂产出系数 × 贸易法加成。 */
    static double factory(IndustryRules$Site site, int civ) {
        double trade = Law341.factoryBonus(civ);
        try {
            Province p = CFG.game.getProvince(site.province);
            if (p == null) return trade;
            if (!occupied(p)) return (p.getTrueOwnerOfProvince() == civ ? 1.0 : 0.4) * trade; // 友军代管照原版 40%
            return factor(p, civ) * trade;
        } catch (RuntimeException ex) {
            return 0.4;
        }
    }

    static float resist(Province p) {
        return p == null || p.saveProvinceData == null ? 0f : p.saveProvinceData.occResist340;
    }

    static float comply(Province p) {
        return p == null || p.saveProvinceData == null ? 0f : p.saveProvinceData.occComply340;
    }

    static int garrison(Province p) {
        return p == null || p.saveProvinceData == null ? 0 : p.saveProvinceData.occGarrison341;
    }

    static int sabotage(Province p) {
        return p == null || p.saveProvinceData == null ? 0 : p.saveProvinceData.occSabotage341;
    }

    private static int pop(Province p) {
        try {
            Province_Population pd = p.getPopulationData();
            return pd == null ? 0 : Math.max(0, pd.getPopulation());
        } catch (RuntimeException ex) {
            return 0;
        }
    }

    /** 该省需要的驻军人数。 */
    static int need(Province p, int civ) {
        double base = 500 + pop(p) / 2000.0;
        return (int) Math.min(3000 * Law341.occGarrison(civ), base * Law341.occGarrison(civ));
    }

    static double fill(Province p, int civ) {
        int n = need(p, civ);
        return n <= 0 ? 1.0 : Math.min(1.0, garrison(p) / (double) n);
    }

    // ------------------------------------------------------------------ 驻军的人力与装备

    /** 驻军按纯步兵算：每人 0.1 件步兵装备（步兵营 1000 人 / 100 件）。 */
    private static final double[] PER_MAN = {0.1, 0, 0, 0, 0};

    private static double[] perMan(int civ) {
        return PER_MAN;
    }

    /** 本回合累计的人力变动（正 = 征用，负 = 退回），回合末一次结算。 */
    private static final Map<Integer, long[]> PENDING = new HashMap<Integer, long[]>();

    private static void charge(int civ, long n) {
        long[] a = PENDING.get(civ);
        if (a == null) PENDING.put(civ, a = new long[1]);
        a[0] += n;
    }

    private static void settle() {
        for (Map.Entry<Integer, long[]> e : PENDING.entrySet()) {
            if (e.getValue()[0] == 0) continue;
            try {
                Civilization c = CFG.game.getCiv(e.getKey());
                if (c != null) ManpowerSupport.change(c, e.getValue()[0]);
            } catch (RuntimeException ex) {
                // 忽略
            }
        }
        PENDING.clear();
    }

    /** 每个国家本回合驻军还能抽的人力和步兵装备（人力 5%、装备库存 10%）。 */
    private static final Map<Integer, double[]> BUDGET = new HashMap<Integer, double[]>();

    private static double[] budget(int civ) {
        double[] b = BUDGET.get(civ);
        if (b != null) return b;
        b = new double[2];
        try {
            b[0] = ManpowerSupport.available(CFG.game.getCiv(civ)) * 0.05;
            IndustryRules$Country k = Equipment.ensure(civ);
            b[1] = k.equipmentStock == null ? 0 : Math.max(0, k.equipmentStock[0]) * 0.1;
        } catch (RuntimeException ex) {
            // 抽不到
        }
        BUDGET.put(civ, b);
        return b;
    }

    /** 尽量补充 want 名驻军，返回实际补到的人数。 */
    private static int take(int civ, int want, double[] per) {
        if (want <= 0) return 0;
        try {
            double[] b = budget(civ);
            int n = (int) Math.min(want, Math.floor(b[0]));
            if (per != null && per[0] > 0) n = (int) Math.min(n, Math.floor(b[1] / per[0]));
            if (n <= 0) return 0;
            if (per != null && per[0] > 0) {
                // 按“招募训练”的装备优先级领取：不会占用现役补充优先拿的那部分库存
                double[] recipe = new double[Equipment.N];
                recipe[0] = per[0] * n;
                double[] got = Equipment.issue(new DivisionRuntime$World(civ), recipe, recipe[0], 1);
                double have = got == null ? 0 : got[0];
                int m = (int) Math.floor(have / per[0] + 1e-9);
                double extra = have - m * per[0];
                if (extra > 1e-9) Equipment.add(civ, 0, extra);
                n = Math.min(n, m);
                if (n <= 0) return 0;
            }
            charge(civ, n);
            b[0] -= n;
            if (per != null) b[1] -= per[0] * n;
            return n;
        } catch (RuntimeException ex) {
            return 0;
        }
    }

    /** 退回 n 名驻军（人力与装备）。 */
    private static void refund(int civ, int n, double[] per) {
        if (n <= 0 || civ <= 0) return;
        try {
            charge(civ, -n);
            if (per != null) {
                for (int i = 0; i < per.length && i < Equipment.SUPPLY; i++) {
                    if (per[i] > 0) Equipment.add(civ, i, per[i] * n);
                }
            }
        } catch (RuntimeException ex) {
            // 忽略
        }
    }

    // ------------------------------------------------------------------ 人力

    private static final Map<Integer, long[]> MANPOWER = new HashMap<Integer, long[]>();

    /** ManpowerSupport.mobilized 的附加：占领区人口 × 当前动员比例。 */
    static int mobilized(Civilization c, int base) {
        try {
            long add = (long) Math.floor(core(c, 0L) * c.civGameData.mpMobilizedRate);
            return (int) Math.min(Integer.MAX_VALUE, Math.max(0, base + add));
        } catch (RuntimeException ex) {
            return base;
        }
    }

    /** ManpowerSupport.total 的附加：占领区人口 × 征兵法案比例。 */
    static int total(Civilization c, int base) {
        try {
            long add = (long) Math.floor(core(c, 0L) * ManpowerSupport.RATES[ManpowerSupport.law(c)]);
            return (int) Math.min(Integer.MAX_VALUE, Math.max(0, base + add));
        } catch (RuntimeException ex) {
            return base;
        }
    }

    /** 非核心省份按顺从折算的人口（只计入可动员人力，不算作“有核心地区人口”）。 */
    static long core(Civilization c, long base) {
        if (c == null) return base;
        try {
            int civ = c.getCivID();
            int turn = Game_Calendar.TURN_ID;
            long[] cache = MANPOWER.get(civ);
            if (cache != null && cache[0] == turn && cache[2] == version) return base + cache[1];
            long add = 0;
            Game g = CFG.game;
            double law = Law341.occManpower(civ);
            for (int i = 0; i < c.getNumOfProvinces(); i++) {
                Province p = g.getProvince(c.getProvinceID(i));
                if (p == null || p.getCivID() != civ || !occupied(p)) continue;
                Save_Provinces_GameData s = p.saveProvinceData;
                if (s == null || s.occOwner340 != civ) continue;
                add += (long) (pop(p) * 0.5 * s.occComply340 / 100.0 * law);
            }
            MANPOWER.put(civ, new long[] {turn, add, version});
            return base + add;
        } catch (RuntimeException ex) {
            return base;
        }
    }

    // ------------------------------------------------------------------ 每回合

    /** 每回合推进（World340.tick 调用）。 */
    static void advance(Game g) {
        BUDGET.clear();
        PENDING.clear();
        try {
            advance0(g);
        } finally {
            settle();
        }
    }

    private static void advance0(Game g) {
        int size = g.getProvincesSize();
        Map<Integer, Map<Integer, Integer>> garrison = new HashMap<Integer, Map<Integer, Integer>>();
        Map<Integer, double[]> per = new HashMap<Integer, double[]>();
        Map<Integer, Boolean> perDone = new HashMap<Integer, Boolean>();
        for (int id = 0; id < size; id++) {
            Province p = g.getProvince(id);
            if (p == null || p.getSeaProvince()) continue;
            Save_Provinces_GameData s = p.saveProvinceData;
            if (s == null) continue;
            int civ = p.getCivID();
            if (!occupied(p)) {
                if (s.occOwner340 != 0) {
                    // 同一国家获得核心、或和平移交（新控制者与原驻军国不在交战）：驻军退回；被敌人夺走：驻军损失
                    int was = s.occOwner340;
                    boolean captured = false;
                    try {
                        captured = was != civ && civ > 0 && g.getCivsAtWar(was, civ);
                    } catch (RuntimeException ex) {
                        captured = false;
                    }
                    if (!captured) refund(was, s.occGarrison341, perOf(per, perDone, was));
                    s.occOwner340 = 0;
                    s.occResist340 = 0f;
                    s.occComply340 = 0f;
                    s.occGarrison341 = 0;
                    s.occSabotage341 = 0;
                    s.occHigh341 = 0;
                }
                continue;
            }
            int owner = p.getTrueOwnerOfProvince();
            boolean war = civ != owner;
            if (s.occOwner340 != civ) {
                // 换了占领者：旧驻军损失
                s.occOwner340 = civ;
                s.occGarrison341 = 0;
                s.occSabotage341 = 0;
                s.occHigh341 = 0;
                if (war) {
                    s.occResist340 = 40f;
                    s.occComply340 = 0f;
                } else {
                    s.occResist340 = 10f;
                    s.occComply340 = Game_Calendar.TURN_ID <= 2 ? 75f : 50f;
                }
            }
            double[] pm = perOf(per, perDone, civ);

            // 自动驻军
            int needN = need(p, civ);
            if (s.occGarrison341 < needN) {
                s.occGarrison341 += take(civ, needN - s.occGarrison341, pm);
            } else if (s.occGarrison341 > needN) {
                refund(civ, s.occGarrison341 - needN, pm);
                s.occGarrison341 = needN;
            }
            double fill = needN <= 0 ? 1.0 : Math.min(1.0, s.occGarrison341 / (double) needN);

            // 抵抗目标
            double target;
            boolean ownerAlive = false;
            boolean atWar = false;
            if (war) {
                target = 30;
                try {
                    Civilization oc = g.getCiv(owner);
                    ownerAlive = oc != null && oc.getNumOfProvinces() > 0;
                    if (ownerAlive) target += 20;
                    atWar = g.getCivsAtWar(civ, owner);
                    if (atWar) target += 15;
                } catch (RuntimeException ex) {
                    // 忽略
                }
            } else {
                target = 10;
                try {
                    Province_Core pc = p.getCore();
                    for (int k = 0; pc != null && k < pc.getCivsSize(); k++) {
                        int other = pc.getCivID(k);
                        if (other == civ || other <= 0) continue;
                        Civilization oc = g.getCiv(other);
                        if (oc != null && oc.getNumOfProvinces() > 0) {
                            target += 15;
                            break;
                        }
                    }
                } catch (RuntimeException ex) {
                    // 忽略
                }
            }
            target += Law341.occResist(civ);
            Map<Integer, Integer> gm = garrison.get(civ);
            if (gm == null) {
                gm = divisionsByProvince(civ);
                garrison.put(civ, gm);
            }
            Integer here = gm.get(id);
            int divs = here == null ? 0 : here;
            target -= Math.min(60, 40 * fill + Math.min(45, 22 * divs));
            target = Math.max(0, Math.min(100, target));
            float r = s.occResist340 + (float) ((target - s.occResist340) * 0.2);
            float c = s.occComply340;
            // 抵抗 0 时每回合 +1（乘占领法系数），抵抗 40 时不变，更高时下降（最多 −0.5）
            double dc = 1.0 - r / 40.0;
            c += (float) (dc > 0 ? dc * Law341.occComply(civ) : Math.max(-0.5, dc * 0.5));
            s.occResist340 = Math.max(0f, Math.min(100f, r));
            s.occComply340 = Math.max(0f, Math.min(100f, c));
            r = s.occResist340;

            // 抵抗后果
            if (s.occSabotage341 > 0) s.occSabotage341--;
            if (r > 50) {
                int lost = (int) Math.ceil(s.occGarrison341 * (r - 50) / 100.0 * 0.2);
                s.occGarrison341 = Math.max(0, s.occGarrison341 - lost);
                if (fill < 0.5 && divs > 0) hitDivisions(civ, id, (r - 50) / 100.0 * 0.03);
            }
            if (r > 50 && s.occSabotage341 == 0 && RNG.nextDouble() < (r - 50) / 100.0) s.occSabotage341 = 5;
            if (r >= 60 && war && ownerAlive && atWar && fill < 0.25 && divs == 0 && armyOf(p, civ) == 0) {
                s.occHigh341++;
                if (s.occHigh341 >= 3) {
                    revolt(p, owner);
                    s.occOwner340 = 0;
                    s.occResist340 = 0f;
                    s.occComply340 = 0f;
                    s.occGarrison341 = 0;
                    s.occSabotage341 = 0;
                    s.occHigh341 = 0;
                    continue;
                }
            } else {
                s.occHigh341 = 0;
            }

            // 非核心领土顺从 ≥ 80：获得核心
            if (!war && s.occComply340 >= 80f) {
                try {
                    Province_Core pc = p.getCore();
                    if (pc != null) {
                        pc.addNewCore(civ, Game_Calendar.TURN_ID);
                        refund(civ, s.occGarrison341, pm);
                        s.occOwner340 = 0;
                        s.occResist340 = 0f;
                        s.occComply340 = 0f;
                        s.occGarrison341 = 0;
                        s.occSabotage341 = 0;
                        s.occHigh341 = 0;
                    }
                } catch (RuntimeException ex) {
                    // 忽略
                }
            }
        }
        version++;
    }

    private static double[] perOf(Map<Integer, double[]> per, Map<Integer, Boolean> done, int civ) {
        if (!done.containsKey(civ)) {
            per.put(civ, perMan(civ));
            done.put(civ, Boolean.TRUE);
        }
        return per.get(civ);
    }

    private static Map<Integer, Integer> divisionsByProvince(int civ) {
        Map<Integer, Integer> gm = new HashMap<Integer, Integer>();
        try {
            if (DivisionRuntime.active(civ)) {
                for (Object o : DivisionRuntime.state(civ).divisions) {
                    DivisionModel$Division d = (DivisionModel$Division) o;
                    if (d == null || d.men <= 0) continue;
                    Integer c = gm.get(d.province);
                    gm.put(d.province, c == null ? 1 : c + 1);
                }
            }
        } catch (RuntimeException ex) {
            // 忽略
        }
        return gm;
    }

    private static void hitDivisions(int civ, int province, double share) {
        try {
            for (Object o : DivisionRuntime.state(civ).divisions) {
                DivisionModel$Division d = (DivisionModel$Division) o;
                if (d == null || d.men <= 1 || d.province != province) continue;
                int lost = (int) Math.ceil(d.men * share);
                d.men = Math.max(1, d.men - lost);
            }
        } catch (RuntimeException ex) {
            // 忽略
        }
    }

    private static int armyOf(Province p, int civ) {
        try {
            return p.getArmyCivID(civ);
        } catch (RuntimeException ex) {
            return 1;
        }
    }

    /** 照原版 Turn_NewTurn 归还省份的顺序：先清控制者军队，换控制者，再把旧控制者的军队放回 / 移除。 */
    private static void revolt(Province p, int owner) {
        try {
            int old = p.getCivID();
            int oldArmy = p.getArmy(0);
            p.updateArmy(0);
            p.setCivID(owner, false);
            p.updateArmy(old, oldArmy);
        } catch (RuntimeException ex) {
            // 忽略
        }
    }
}
