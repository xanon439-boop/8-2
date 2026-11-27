package age.of.civilizations2.jakowski.lukasz;

/** 作战摘要读取当前任命和当前国家的成长记录，旧作战经验只供查阅。 */
final class KrGrowth378a {
    private KrGrowth378a() {}

    static IndustryRules$Country existing(int civ) {
        try {
            return CFG.game.getCiv(civ).civGameData.industry;
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    static String assigned(BattlePlans$Plan plan) {
        if (plan == null) return null;
        if (plan.armySlot > 0) {
            try {
                int civ = CFG.game.getPlayer(CFG.PLAYER_TURNID).getCivID();
                DivisionModel$State st = CFG.game.getCiv(civ).civGameData.divisionState;
                Long slot = Long.valueOf(plan.armySlot);
                if (st != null && st.armySlots != null && st.armySlots.containsKey(slot)) {
                    Object id = st.armySlots.get(slot);
                    return id instanceof String ? (String) id : null;
                }
            } catch (RuntimeException ignored) {}
        }
        return plan.generalId;
    }

    static Generals$General selectedGeneral(String id) {
        try {
            int civ = CFG.game.getPlayer(CFG.PLAYER_TURNID).getCivID();
            return Gen378.general(civ, id);
        } catch (RuntimeException ignored) {
            return Generals.get(id);
        }
    }

    static String summary(int civ, String id, String base) {
        if (!Gen378.managed(civ, id)) return null;
        String progress = Gen378.progress(civ, id);
        String label = base == null ? "" : base;
        if (progress != null && !progress.isEmpty()) label += " · " + progress;
        IndustryRules$Country country = existing(civ);
        if (country != null && country.generalXp292 != null) {
            Object saved = country.generalXp292.get(id);
            if (saved instanceof double[]) {
                double[] history = (double[]) saved;
                if (history.length >= 5 && history[0] > 0 && !Double.isInfinite(history[0]))
                    label += " · 历史作战经验 " + (long) history[0];
            }
        }
        return label;
    }
}
