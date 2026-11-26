package age.of.civilizations2.jakowski.lukasz;

/** v340：每回合推进一次的世界逻辑（占领区、炼油厂建造、志愿军）。挂在 LandMarch.advance 开头。 */
final class World340 {
    private World340() {}

    static void tick() {
        try {
            Game g = CFG.game;
            if (g == null || g.getProvincesSize() <= 0) return;
            Province p0 = g.getProvince(0);
            Save_Provinces_GameData mark = p0 == null ? null : p0.saveProvinceData;
            int turn = Game_Calendar.TURN_ID;
            if (mark != null) {
                if (mark.occTurn340 == turn + 1) return;
                mark.occTurn340 = turn + 1;
            }
            try { Law341.ai(g); } catch (RuntimeException ex) { /* 跳过 */ }
            try { Occ340.advance(g); } catch (RuntimeException ex) { /* 跳过 */ }
            for (int civ = 1; civ < g.getCivsSize(); civ++) {
                try {
                    Civilization c = g.getCiv(civ);
                    if (c == null || c.getNumOfProvinces() <= 0) continue;
                    Res340.advance(civ);
                    Res340.ai(civ);
                } catch (RuntimeException ex) {
                    // 跳过这个国家
                }
            }
            try { Vol340.advance(g); } catch (RuntimeException ex) { /* 跳过 */ }
            try { Dip345.advance(g); } catch (RuntimeException ex) { /* 跳过 */ }
        } catch (RuntimeException ex) {
            // 不影响回合结算
        }
    }
}
