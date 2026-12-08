package age.of.civilizations2.jakowski.lukasz;

/**
 * v399s7：民族精神栏（国家总览里的精神条）的布局计算，纯整数运算，不碰任何存档字段。
 *
 * 两种版式：
 *  1. 新版式（钢铁雄心4 风格）：栏头在上（金色标题 + 1px 分隔线），下面是边长 T 的方块，从左到右排列、换行；
 *     先定列数再均分：gap = max(inset, dp(4))，cols = max(1, floor((W - gap) / (dp(48) + gap)))，
 *     T = min(dp(64), floor((W - (cols+1)*gap) / cols))（永不小于 dp(48)），方块在行内均匀铺满（余数左右平分）；
 *     W 是栏的可用宽度。需要的行数 needRows = ceil(n / cols)；可视行数 = min(needRows, maxRows)，
 *     maxRows：画面高度 GAME_HEIGHT >= 8*T 时 2，否则 1；只有 needRows 超过可视行数才在栏内滚动。
 *     0 个精神时只保留栏头 + 一行“暂无”（TEXT_HEIGHT 高）。
 *  2. 旧版式（回退）：左侧标题列 + 单行图标，与 v399s6l 完全相同的算法。
 *
 * 栏总高 stripHeight = 2*inset（上下外边距，旧版就有）+ 栏头高 + rows*(T+gap) + gap（0 个精神：栏头高 + TEXT_HEIGHT + gap）；
 * 栏高按当前国家的精神个数与名义栏宽（CIV_INFO_MENU_WIDTH - 2*inset）算，随国家切换由各面板初始化时取用；超过 GAME_HEIGHT/4 时整体回退旧版式，
 * 旧版栏高仍是原来的 44~88 公式，保证下方列表（belowStrip/listHeight 联动）在小屏仍可用。
 */
final class SpiritLayout400s7 {
    private SpiritLayout400s7() {}

    /** 当前显示中的布局（由 CountrySpirits$View.fit 每帧写入，draw 读取；只存在内存里）。 */
    static Layout shown;

    /** 一次布局结果（不可变；同样的输入复用同一个对象，避免每帧分配）。 */
    static final class Layout {
        /** 是否新版式。 */
        boolean modern;
        /** 栏宽、栏总高（含栏头）、精神个数。 */
        int w, h, count;
        /** 方块边长、方块间距、栏头高（旧版式为 0）。 */
        int tile, gap, header;
        /** 旧版式左侧标题列宽（新版式为 0）。 */
        int titleWidth;
        /** 第一个方块相对“方块区”左上角的偏移。 */
        int padX, padY;
        /** 每行方块数、可视行数、内容总行数。 */
        int cols, rows, contentRows;
        /** 滚动条用的内容总高。 */
        int contentHeight;
        /** 方块区（不含栏头）高度。 */
        int areaHeight;

        int step() {
            return tile + gap;
        }

        /** 内容行数超过可视行数时才需要滚动。 */
        boolean scrollable() {
            return contentRows > rows;
        }
    }

    // ------------------------------------------------------------------ 基础尺寸

    /** 边距，与旧版 CountrySpirits.inset() 相同。 */
    static int inset() {
        return Math.max(2, Math.min(5, CFG.PADDING));
    }

    static int gap() {
        return Math.max(inset(), Touch399s6b.dp(4));
    }

    /** 栏头高。 */
    static int header() {
        return CFG.TEXT_HEIGHT + gap();
    }

    /** 外框线宽：至少 1 像素。 */
    static int border() {
        return Math.max(1, Touch399s6b.dp(1) / 2);
    }

    /** 名义栏宽：国家总览面板宽（CIV_INFO_MENU_WIDTH）减去左右外边距。 */
    static int nominalWidth() {
        return CFG.CIV_INFO_MENU_WIDTH - 2 * inset();
    }

    /** 宽度 w 放得下新版式（至少一列 48 dp 的方块加两侧间距）。 */
    static boolean wideEnough(int w) {
        return w >= Touch399s6b.dp(48) + 2 * gap();
    }

    /** 列数：先按最小边长 48 dp 定。 */
    static int cols(int w) {
        return Math.max(1, (w - gap()) / (Touch399s6b.dp(48) + gap()));
    }

    /** 方块边长：把宽度按列数均分，最大 64 dp，不小于 48 dp（宽度够时）。 */
    static int tile(int w) {
        int c = cols(w);
        return Math.min(Touch399s6b.dp(64), (w - (c + 1) * gap()) / c);
    }

    /** 最多可视行数：画面高度够 8 个方块高就 2 行，否则 1 行。 */
    static int maxRows(int tile) {
        return CFG.GAME_HEIGHT >= 8 * tile ? 2 : 1;
    }

    /** 宽 w、count 个精神时的可视行数（0 个精神为 0）。 */
    static int rowsFor(int w, int count) {
        if (count <= 0) return 0;
        int c = cols(w);
        int need = (count + c - 1) / c;
        return Math.min(need, maxRows(tile(w)));
    }

    /** 新版式栏内高（栏头 + 方块区），不含上下外边距。 */
    static int box(int w, int count) {
        if (count <= 0) return header() + CFG.TEXT_HEIGHT + gap();
        return header() + rowsFor(w, count) * (tile(w) + gap()) + gap();
    }

    /** 新版式栏总高（含上下外边距），按名义栏宽。 */
    static int modernStrip(int count) {
        return 2 * inset() + box(nominalWidth(), count);
    }

    /** 旧版栏总高：与 v399s6l 的 CountrySpirits.stripHeight 相同。 */
    static int legacyStrip() {
        int by = Math.max(72, CFG.TEXT_HEIGHT * 2 + 42);
        int by2 = Math.max(44, Math.min(88, CFG.GAME_HEIGHT / 6));
        return Math.min(by, by2);
    }

    /** 当前国家的民族精神个数（没有游戏或国家时为 0）。 */
    static int activeCount() {
        Game game = CFG.game;
        int id = CFG.getActiveCivInfo();
        if (game == null || !FrontlineRules.valid(id)) return 0;
        Civilization civ = game.getCiv(id);
        if (civ == null) return 0;
        int count = 0;
        int size = civ.getBonusesSize();
        for (int i = 0; i < size; i++) {
            CivBonus_GameData bonus = civ.getBonus(i);
            if (bonus != null && bonus.BONUS_TYPE == CivBonus_Type.BONUS) count++;
        }
        return count;
    }

    /** 新版式是否放得下：栏总高不超过画面高度的四分之一，且名义栏宽够放一列。 */
    static boolean modernFits(int count) {
        return wideEnough(nominalWidth()) && modernStrip(count) <= CFG.GAME_HEIGHT / 4;
    }

    /** 栏总高：能放新版式就用新版式，否则回退旧公式。 */
    static int stripHeight() {
        int count = activeCount();
        return modernFits(count) ? modernStrip(count) : legacyStrip();
    }

    // ------------------------------------------------------------------ 布局

    private static Layout last;
    private static int keyW, keyH, keyCount, keyGame, keyText, keyPad, keyMenu;
    private static float keyDensity;

    /** 按栏宽 w、栏总高 h（含栏头）和精神个数 count 算出布局；环境没变且输入相同时返回上一次的对象。 */
    static Layout get(int w, int h, int count) {
        float density = Touch399s6b.density();
        Layout cached = last;
        if (cached != null && keyW == w && keyH == h && keyCount == count && keyGame == CFG.GAME_HEIGHT
                && keyText == CFG.TEXT_HEIGHT && keyPad == CFG.PADDING && keyMenu == CFG.CIV_INFO_MENU_WIDTH
                && keyDensity == density) {
            return cached;
        }
        Layout layout = compute(w, h, count);
        last = layout;
        keyW = w;
        keyH = h;
        keyCount = count;
        keyGame = CFG.GAME_HEIGHT;
        keyText = CFG.TEXT_HEIGHT;
        keyPad = CFG.PADDING;
        keyMenu = CFG.CIV_INFO_MENU_WIDTH;
        keyDensity = density;
        return layout;
    }

    /** 不带缓存的布局计算（测试直接调用）。 */
    static Layout compute(int w, int h, int count) {
        Layout l = new Layout();
        l.w = w;
        l.h = h;
        l.count = Math.max(0, count);
        int inset = inset();
        int gap = gap();
        int header = header();
        if (modernFits(l.count) && wideEnough(w)) {
            int cols = cols(w);
            int tile = tile(w);
            int rows = rowsFor(w, l.count);
            if (l.count > 0) rows = Math.min(rows, (h - header - gap) / (tile + gap));
            if (l.count == 0 ? h >= header + CFG.TEXT_HEIGHT : rows >= 1) {
                l.modern = true;
                l.tile = tile;
                l.gap = gap;
                l.header = header;
                l.titleWidth = 0;
                l.cols = cols;
                l.rows = rows;
                l.padX = gap + (w - (cols * tile + (cols + 1) * gap)) / 2;
                l.padY = gap;
                l.areaHeight = h - header;
                l.contentRows = (l.count + cols - 1) / cols;
                l.contentHeight = l.contentRows * (tile + gap);
                return l;
            }
        }
        // 旧版式：与 v399s6l 的 CountrySpirits$View.fit 相同。
        int icon = h - 2 * inset;
        int step = icon + inset;
        int title = Math.min(w / 3, Math.max(50, CFG.frontTextWidth("民族精神") + 2 * inset));
        l.modern = false;
        l.tile = icon;
        l.gap = inset;
        l.header = 0;
        l.titleWidth = title;
        l.padX = title;
        l.padY = inset;
        l.cols = Math.max(1, (w - title - 5) / step);
        l.rows = 1;
        l.areaHeight = h;
        l.contentRows = (l.count + l.cols - 1) / l.cols;
        l.contentHeight = l.contentRows * step;
        return l;
    }
}
