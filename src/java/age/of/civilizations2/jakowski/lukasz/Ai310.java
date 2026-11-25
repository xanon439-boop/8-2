package age.of.civilizations2.jakowski.lukasz;

/**
 * v310：电脑编制。
 * 1. 和平时期选编制改为进攻、防御各半（原来只看防御，和平时几乎只招纯步兵，开战时没有炮兵师）；
 * 2. 电脑的三种编制补上钢铁雄心4 电脑常用的支援连：炮兵步兵师 工兵+支援炮兵+后勤，机动/装甲师 工兵+侦察+后勤。
 */
final class Ai310 {
    private Ai310() {}

    static double peace(DivisionModel$Template t) {
        return 0.5 * t.modifier(false) + 0.5 * t.modifier(true);
    }

    /** DivisionAi.prepare 末尾调用。 */
    static void upgrade(DivisionModel$State st) {
        try {
            if (st == null || st.templates == null) return;
            for (Object o : st.templates) {
                DivisionModel$Template t = (DivisionModel$Template) o;
                if (t == null || t.name == null || !t.name.startsWith("AI·")) continue;
                int[] want;
                if (t.name.contains("炮兵")) want = new int[] {0, 2, 4};
                else if (t.name.contains("机动") || t.name.contains("装甲")) want = new int[] {0, 1, 4};
                else continue;
                for (int type : want) add(t, type);
            }
        } catch (RuntimeException ex) {
            // 编制升级失败不影响招募
        }
    }

    private static void add(DivisionModel$Template t, int type) {
        int[] slots = t.supportSlots();
        if (slots == null) return;
        for (int s : slots) if (s == type) return;
        for (int i = 0; i < slots.length; i++) {
            if (slots[i] < 0) {
                t.setSupport(i, type);
                return;
            }
        }
    }
}
