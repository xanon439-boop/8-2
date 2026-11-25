package age.of.civilizations2.jakowski.lukasz;

import java.util.HashMap;
import java.util.Map;

/**
 * v340：占领区抵抗与顺从（钢铁雄心4）。
 *  占领区 = 控制者不是法理拥有者的省份。
 *  - 抵抗度目标：基础 30；原拥有国还存在 +20；双方仍在交战 +15；每个驻军师 −22（最多 −45）；每回合向目标靠近 20%。
 *  - 顺从度：抵抗 < 25 时每回合 +1；抵抗 > 50 时每回合 −0.5。
 *  - 产出系数 = 0.2 + 0.7×顺从 − 0.3×抵抗（限 0.05–0.9），作用于占领区的工厂和资源点
 *    （原来工厂一律 0.4、资源点不打折）。
 */
final class Occ340 {
    private Occ340() {}

    static int version;

    static boolean occupied(Province p) {
        if (p == null || p.getSeaProvince()) return false;
        int civ = p.getCivID();
        int owner = p.getTrueOwnerOfProvince();
        return civ > 0 && owner > 0 && civ != owner;
    }

    static double factor(Province p, int civ) {
        if (!occupied(p) || p.getCivID() != civ) return 1.0;
        Save_Provinces_GameData s = p.saveProvinceData;
        if (s == null || s.occOwner340 != civ) return 0.2;
        double f = 0.2 + 0.7 * s.occComply340 / 100.0 - 0.3 * s.occResist340 / 100.0;
        return Math.max(0.05, Math.min(0.9, f));
    }

    /** IndustryRules.occupation 的替代：占领区工厂产出系数。 */
    static double factory(IndustryRules$Site site, int civ) {
        try {
            Province p = CFG.game.getProvince(site.province);
            if (p == null) return 1.0;
            if (p.getTrueOwnerOfProvince() == civ) return 1.0;
            if (!occupied(p)) return 0.4;
            return factor(p, civ);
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

    /** 每回合推进（World340.tick 调用）。 */
    static void advance(Game g) {
        int size = g.getProvincesSize();
        Map<Integer, Map<Integer, Integer>> garrison = new HashMap<Integer, Map<Integer, Integer>>();
        for (int id = 0; id < size; id++) {
            Province p = g.getProvince(id);
            if (p == null || p.getSeaProvince()) continue;
            Save_Provinces_GameData s = p.saveProvinceData;
            if (s == null) continue;
            if (!occupied(p)) {
                if (s.occOwner340 != 0) {
                    s.occOwner340 = 0;
                    s.occResist340 = 0f;
                    s.occComply340 = 0f;
                }
                continue;
            }
            int civ = p.getCivID();
            int owner = p.getTrueOwnerOfProvince();
            if (s.occOwner340 != civ) {
                s.occOwner340 = civ;
                s.occResist340 = 40f;
                s.occComply340 = 0f;
            }
            double target = 30;
            try {
                Civilization oc = g.getCiv(owner);
                if (oc != null && oc.getNumOfProvinces() > 0) target += 20;
                if (g.getCivsAtWar(civ, owner)) target += 15;
            } catch (RuntimeException ex) {
                // 忽略
            }
            Map<Integer, Integer> gm = garrison.get(civ);
            if (gm == null) {
                gm = new HashMap<Integer, Integer>();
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
                garrison.put(civ, gm);
            }
            Integer here = gm.get(id);
            target -= Math.min(45, 22 * (here == null ? 0 : here));
            target = Math.max(0, Math.min(100, target));
            float r = s.occResist340 + (float) ((target - s.occResist340) * 0.2);
            float c = s.occComply340;
            if (r < 25) c += 1f;
            else if (r > 50) c -= 0.5f;
            s.occResist340 = Math.max(0f, Math.min(100f, r));
            s.occComply340 = Math.max(0f, Math.min(100f, c));
        }
        version++;
    }
}
