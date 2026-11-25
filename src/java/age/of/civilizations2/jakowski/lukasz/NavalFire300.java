package age.of.civilizations2.jakowski.lukasz;

import java.util.Random;

/**
 * v300：海战命中目标选择（参照钢铁雄心4 的“掩护”规则）。
 *
 * 原版每次命中在全舰队里等概率抽一艘，战列舰和驱逐舰挨打的机会一样，护航舰起不到保护作用。
 * 现在按舰种加权：驱逐舰、巡洋舰为 1；战列舰按掩护率降低，掩护满（每艘战列舰配 3 艘驱逐/巡洋）时只剩 0.25；
 * 潜艇较难被发现，为 0.6。返回值沿用原来的编码：按舰种顺序（驱逐、巡洋、战列、潜艇）累计的序号。
 */
final class NavalFire300 {
    private NavalFire300() {}

    static final int DESTROYER = 0;
    static final int CRUISER = 1;
    static final int BATTLESHIP = 2;
    static final int SUBMARINE = 3;

    /** 每艘战列舰需要几艘驱逐/巡洋才算掩护满。 */
    static final double SCREENS_PER_CAPITAL = 3.0;
    /** 掩护满时战列舰的被选中权重。 */
    static final double SCREENED_CAPITAL = 0.25;
    /** 潜艇的被选中权重。 */
    static final double SUBMARINE_WEIGHT = 0.6;

    /** 掩护率 0..1。 */
    static double screening(int[] ships) {
        int capital = count(ships, BATTLESHIP);
        if (capital <= 0) return 1.0;
        double screens = count(ships, DESTROYER) + count(ships, CRUISER);
        return Math.max(0.0, Math.min(1.0, screens / (capital * SCREENS_PER_CAPITAL)));
    }

    /** 某舰种单艘的被选中权重。 */
    static double weight(int type, double screening) {
        switch (type) {
            case BATTLESHIP: return 1.0 - (1.0 - SCREENED_CAPITAL) * screening;
            case SUBMARINE: return SUBMARINE_WEIGHT;
            default: return 1.0;
        }
    }

    private static int count(int[] ships, int type) {
        return ships != null && type < ships.length ? Math.max(0, ships[type]) : 0;
    }

    /** 按权重抽取一艘被命中的舰船；无舰船时返回 0。 */
    static int pick(int[] ships, Random dice) {
        if (ships == null) return 0;
        double screen = screening(ships);
        double total = 0.0;
        int n = Math.min(4, ships.length);
        for (int t = 0; t < n; t++) total += count(ships, t) * weight(t, screen);
        if (total <= 0.0) return 0;
        double r = (dice == null ? Math.random() : dice.nextDouble()) * total;
        int base = 0;
        for (int t = 0; t < n; t++) {
            int c = count(ships, t);
            double w = c * weight(t, screen);
            if (c > 0 && r < w) {
                int i = (int) (r / weight(t, screen));
                return base + Math.max(0, Math.min(c - 1, i));
            }
            r -= w;
            base += c;
        }
        // 浮点误差兜底：最后一艘
        return Math.max(0, base - 1);
    }
}
