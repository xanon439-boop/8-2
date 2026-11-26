package age.of.civilizations2.jakowski.lukasz;

/** v359d：统计栏投降进度、文字自动缩放等小修正。 */
final class Fix359 {
    private Fix359() {}

    /** 统计栏“投降进度”：用模组实际判定投降的进度（失去胜利点的比例），保留一位小数。 */
    static float capit(Civilization c) {
        try {
            double v = WarDiplomacyRules.capitulationProgress(c.getCivID());
            return Math.round(v * 10.0) / 10f;
        } catch (RuntimeException ex) {
            try {
                return Math.round(c.getCapitulationPoints() * 10f) / 10f;
            } catch (RuntimeException ex2) {
                return 0f;
            }
        }
    }

    /** 顶栏右侧“外交”“地图模式”：最大 0.8，放不下就缩小。 */
    static float topScale(Text t) {
        try {
            int icon = ImageManager.getImage(Images.top_left2).getWidth();
            return fit(t.getText(), t.getWidth() - icon - CFG.PADDING * 3, 0.8f);
        } catch (RuntimeException ex) {
            return 0.6f;
        }
    }

    /** 图表页签：最大 0.75，放不下就缩小。 */
    static float tabScale(Button b) {
        try {
            return fit(b.getText(), b.getWidth() - CFG.PADDING * 2, 0.75f);
        } catch (RuntimeException ex) {
            return 0.6f;
        }
    }

    private static float fit(String s, int avail, float max) {
        if (s == null || s.isEmpty() || avail <= 0) return max;
        int w = CFG.frontTextWidth(s);
        if (w <= 0) return max;
        return Math.max(0.45f, Math.min(max, avail / (float) w));
    }
}
