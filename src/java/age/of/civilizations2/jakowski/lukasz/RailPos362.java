package age.of.civilizations2.jakowski.lukasz;

/**
 * v362：铁路画在屏幕上的位置。
 * 原来用 Province.getTranslateProvincePosX()，但游戏只在省份进入屏幕时才更新这个值，
 * 屏幕外的省保留旧值，于是铁路线连到错误位置（画到海上）并且随着拖动屏幕一起走。
 * 现在：省份这帧在屏幕内就用游戏算好的值；否则按地图当前位置自己算，
 * 并在地图左右循环的几种位置里选离屏幕最近的一个。
 * v362b：资源视图、补给中心标记、前线/海图等所有叠加层统一走这里（SeaMap.x 和 tx）。
 */
final class RailPos362 {
    private RailPos362() {}

    static int x(Province p, float scale) {
        return (int) ((p.getCenterX() + p.getShiftX() + tx(p, scale)) * scale);
    }

    /** 代替 Province.getTranslateProvincePosX()：屏幕外的省也给出当前正确的横向平移。 */
    static int tx(Province p) {
        float s = 1f;
        try {
            s = CFG.map.getMapScale().getCurrentScale();
        } catch (RuntimeException ex) {
            s = 1f;
        }
        return tx(p, s);
    }

    static int tx(Province p, float scale) {
        if (p.getDrawProvince()) return p.getTranslateProvincePosX();
        int base = p.getCenterX() + p.getShiftX();
        int best = p.getTranslateProvincePosX();
        float bestD = Float.MAX_VALUE;
        try {
            Map_Coordinates mc = CFG.map.getMapCoordinates();
            int pos = mc.getPosX();
            int w = 0;
            try {
                w = CFG.map.getMapBG().getWidth();
            } catch (RuntimeException ex) {
                w = 0;
            }
            int[] cand = {pos, pos + mc.getSecondSideOfMap_MoveX(), pos + w, pos - w};
            float mid = CFG.GAME_WIDTH / 2f;
            for (int t : cand) {
                float sx = (base + t) * scale;
                float d = Math.abs(sx - mid);
                if (d < bestD) {
                    bestD = d;
                    best = t;
                }
            }
            return best;
        } catch (RuntimeException ex) {
            return p.getTranslateProvincePosX();
        }
    }

    static int y(Province p, float scale) {
        return SeaMap.y(p, scale);
    }
}
