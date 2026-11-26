package age.of.civilizations2.jakowski.lukasz;

/**
 * v353：世界紧张度放到屏幕右上角（参照钢铁雄心4）。v358d：改为圆形仪表并放大。
 * 顶栏排布仍为它预留同样宽度（保证换行规则不变），但绘制位置移到所在那一行的最右端；
 * 它本来就是那一行的最后一项，挪到最右边不会压住其他按钮。
 */
final class Top353 {
    private Top353() {}

    static void place(int[][] slots, int rowH) {
        int pad = Math.max(2, CFG.PADDING);
        int w = HudPlacement.badgeWidth(CFG.GAME_WIDTH, pad * 2);
        AdaptiveUi.tensionW = w;
        if (w <= 0 || slots == null || slots.length == 0) {
            AdaptiveUi.tensionW = 0;
            AdaptiveUi.tensionH = 0;
            AdaptiveUi.tensionX = 0;
            AdaptiveUi.tensionY = 0;
            return;
        }
        int[] last = slots[slots.length - 1];
        // v358d：圆形仪表，直径约两行高，悬在顶栏右端下方（不把下面的界面往下推）
        int d = Math.max(w, Math.round(Math.max(1, rowH) * 2.1f));
        d = Math.min(d, Math.max(w, CFG.GAME_HEIGHT / 5));
        AdaptiveUi.tensionW = d;
        AdaptiveUi.tensionX = CFG.GAME_WIDTH - Math.max(0, AoCGame.RIGHT) - pad - d;
        AdaptiveUi.tensionY = last[1];
        AdaptiveUi.tensionH = d;
        AdaptiveUi.bottom = Math.max(AdaptiveUi.bottom, last[1] + Math.max(1, rowH));
    }
}
