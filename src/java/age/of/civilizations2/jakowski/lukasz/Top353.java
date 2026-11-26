package age.of.civilizations2.jakowski.lukasz;

/**
 * v353：世界紧张度放到屏幕右上角（参照钢铁雄心4）。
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
        int right = CFG.GAME_WIDTH - Math.max(0, AoCGame.RIGHT) - pad - w;
        AdaptiveUi.tensionX = Math.max(last[0], right);
        AdaptiveUi.tensionY = last[1];
        AdaptiveUi.tensionH = Math.max(1, rowH);
        AdaptiveUi.bottom = Math.max(AdaptiveUi.bottom, last[1] + AdaptiveUi.tensionH);
    }
}
