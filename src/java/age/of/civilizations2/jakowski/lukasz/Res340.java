package age.of.civilizations2.jakowski.lukasz;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * v340：合成炼油厂 + 资源产出的占领修正。
 *  - 合成炼油厂：每座每回合产石油 2、橡胶 3（钢铁雄心4 的合成炼油厂）；建造期间占用 1 名民工，建成后不再占用；
 *    建造需 10 回合，同时只建 1 座；上限为民用工厂数的 1/4（至少 1 座）。
 *  - 占领区资源点按顺从度/抵抗度打折（见 Occ340）。
 *  - 电脑缺石油或橡胶、民用工厂 ≥ 8 时自动建造。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Res340 {
    private Res340() {}

    static final int OIL = 1;
    static final int RUBBER = 2;
    static final int OIL_PER = 2;
    static final int RUBBER_PER = 3;
    static final int BUILD_TURNS = 10;

    static int version;
    private static Map cached;
    private static Object cachedBase;
    private static int cachedTurn = Integer.MIN_VALUE;
    private static int cachedVersion = -1;

    static IndustryRules$Country country(int civ) {
        try {
            return IndustryRules.country(civ);
        } catch (RuntimeException ex) {
            return null;
        }
    }

    static int built(int civ) {
        IndustryRules$Country c = country(civ);
        return c == null ? 0 : Math.max(0, c.refinery340);
    }

    static int queued(int civ) {
        IndustryRules$Country c = country(civ);
        return c == null ? 0 : Math.max(0, c.refineryQueue340);
    }

    static int cap(int civ) {
        try {
            return Math.max(1, (int) (IndustryRules.factories(civ, false) / 4.0));
        } catch (RuntimeException ex) {
            return 1;
        }
    }

    /** 炼油厂占用的民工：只在建造期间占 1 名（v341 起按钢铁雄心4，建成后不再占用）。 */
    static int used(int civ) {
        return queued(civ) > 0 ? 1 : 0;
    }

    /** IndustryRules.labor：从可用民工中扣除炼油厂占用。 */
    static double labor(int civ, double avail) {
        try {
            return Math.max(0.0, avail - used(civ));
        } catch (RuntimeException ex) {
            return avail;
        }
    }

    static boolean queue(int civ) {
        IndustryRules$Country c = country(civ);
        if (c == null) return false;
        if (built(civ) + queued(civ) >= cap(civ)) return false;
        c.refineryQueue340++;
        version++;
        return true;
    }

    static boolean cancel(int civ) {
        IndustryRules$Country c = country(civ);
        if (c == null || c.refineryQueue340 <= 0) return false;
        c.refineryQueue340--;
        if (c.refineryQueue340 == 0) c.refineryProgress340 = 0;
        version++;
        return true;
    }

    static boolean demolish(int civ) {
        IndustryRules$Country c = country(civ);
        if (c == null || c.refinery340 <= 0) return false;
        c.refinery340--;
        version++;
        return true;
    }

    /** 每回合推进建造（World340.tick 调用）。 */
    static void advance(int civ) {
        IndustryRules$Country c = country(civ);
        if (c == null || c.refineryQueue340 <= 0) return;
        c.refineryProgress340++;
        if (c.refineryProgress340 >= BUILD_TURNS) {
            c.refineryProgress340 = 0;
            c.refineryQueue340--;
            c.refinery340++;
            version++;
        }
    }

    /** 电脑：缺石油或橡胶时建。 */
    static void ai(int civ) {
        try {
            if (CountryControl.player(civ) >= 0) return;
            if (queued(civ) > 0 || built(civ) >= cap(civ)) return;
            if (IndustryRules.factories(civ, false) < 8) return;
            CampaignTrade$Result r = CampaignTrade.current323(civ);
            if (r == null) return;
            if (r.balance(OIL) < 0 || r.balance(RUBBER) < 0) queue(civ);
        } catch (RuntimeException ex) {
            // 忽略
        }
    }

    /** 取代经济结算里的 ResourceYield.perTurn：加上占领修正和炼油厂产出。 */
    static synchronized Map yield(Game g) {
        Map base = ResourceYield.perTurn(g);
        int turn = Game_Calendar.TURN_ID;
        int ver = version + Occ340.version;
        if (cached != null && cachedBase == base && cachedTurn == turn && cachedVersion == ver) return cached;
        Map<Integer, int[]> out = new LinkedHashMap<Integer, int[]>();
        try {
            for (Object o : base.entrySet()) {
                Map.Entry e = (Map.Entry) o;
                int id = ((Integer) e.getKey()).intValue();
                int[] a = (int[]) e.getValue();
                double f = 1.0;
                try {
                    Province p = g.getProvince(id);
                    if (p != null) f = Occ340.factor(p, p.getCivID());
                } catch (RuntimeException ex) {
                    f = 1.0;
                }
                if (f >= 0.999) {
                    out.put(id, a);
                } else {
                    int[] b = a.clone();
                    for (int k = 0; k < b.length; k++) b[k] = (int) Math.floor(b[k] * f);
                    out.put(id, b);
                }
            }
            int n = g.getCivsSize();
            for (int civ = 1; civ < n; civ++) {
                int k = built(civ);
                if (k <= 0) continue;
                Civilization c = g.getCiv(civ);
                if (c == null || c.getNumOfProvinces() <= 0) continue;
                int cap = c.getCapitalProvinceID();
                Province p = g.getProvince(cap);
                if (p == null || p.getCivID() != civ) cap = c.getProvinceID(0);
                int[] a = out.get(cap);
                int[] b = a == null ? new int[Res322.N] : a.clone();
                if (b.length > RUBBER) {
                    b[OIL] += OIL_PER * k;
                    b[RUBBER] += RUBBER_PER * k;
                }
                out.put(cap, b);
            }
        } catch (RuntimeException ex) {
            return base;
        }
        cached = out;
        cachedBase = base;
        cachedTurn = turn;
        cachedVersion = ver;
        return out;
    }
}
