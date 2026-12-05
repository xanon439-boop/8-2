package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

/**
 * v399s6g：剧本编辑器“省份归属”页右侧浮动工具条（涂色/填充/吸管/撤销一笔/重做）。
 *
 * 仅在当前视图为原版省份归属页（MenuManager.getInCreateScenario_Assign()）时显示与响应触控，
 * 离开该页时自动将模式复位为普通涂色。所有字段与方法均为 static，不新增存档字段。
 */
final class AssignBar400 {
    private static final String[] LABELS = {"涂色", "填充", "吸管", "撤销一笔", "重做"};
    private static final int COUNT = LABELS.length;
    private static final int BTN_MIN_DP = 48;
    private static final int GAP_DP = 8;

    private static final Color EDGE = new Color(0.72f, 0.60f, 0.36f, 1f);
    private static final Color BTN = new Color(0.16f, 0.15f, 0.11f, 0.94f);
    private static final Color BTN_DOWN = new Color(0.36f, 0.30f, 0.14f, 0.96f);
    private static final Color TAB_ON = new Color(0.30f, 0.25f, 0.12f, 0.96f);
    private static final Color TEXT = new Color(0.92f, 0.90f, 0.84f, 1f);
    private static final Color GOLD = new Color(0.95f, 0.80f, 0.42f, 1f);

    private static int pressedIdx = -1;
    private static int capturedPointer = -1;
    /** 最近一次布局结果：[x, y0, w, h, gap]。 */
    private static final int[] BOX = new int[5];

    private AssignBar400() {}

    /** 判断当前是否处于原版“省份归属”页。 */
    private static boolean inAssignView() {
        try {
            return CFG.menuManager != null && CFG.menuManager.getInCreateScenario_Assign();
        } catch (RuntimeException ex) {
            return false;
        }
    }

    /** 离开归属页时复位工具模式与触控状态。 */
    private static void onLeave() {
        AssignTools400.mode = AssignTools400.MODE_PAINT;
        pressedIdx = -1;
        capturedPointer = -1;
    }

    /** 计算右侧安全区内 5 个竖排按钮的位置与尺寸，避开顶栏和底部小地图/按钮。 */
    private static boolean computeLayout() {
        int gw = CFG.GAME_WIDTH;
        int gh = CFG.GAME_HEIGHT;
        if (gw <= 0 || gh <= 0) return false;
        float density = CFG.DENSITY * MenuSurface.tradeScale400();
        int touch = BoardLayout400.dp(density, BTN_MIN_DP);
        int gap = BoardLayout400.dp(density, GAP_DP);
        int pad = Math.max(4, BoardLayout400.dp(density, 8));
        int th = Math.max(1, CFG.TEXT_HEIGHT);
        int h = Math.max(touch, th + pad * 2);
        int maxTextW = 0;
        for (int i = 0; i < COUNT; i++) {
            int tw = CFG.frontTextWidth(LABELS[i]);
            if (tw > maxTextW) maxTextW = tw;
        }
        int w = Math.max(touch, maxTextW + pad * 2);

        int rightSafe = Math.max(0, AoCGame.RIGHT);
        int topSafe = Math.max(0, AoCGame.TOP);
        int bottomSafe = Math.max(0, AoCGame.BOTTOM);
        int x = gw - rightSafe - gap - w;
        if (x < Math.max(0, AoCGame.LEFT) + gap) {
            x = Math.max(0, gw - w - gap);
        }

        int topLimit = topSafe + CFG.BUTTON_HEIGHT + CFG.PADDING * 2 + gap;
        int minimapH = 0;
        if (CFG.map != null && CFG.map.getMapBG() != null) {
            minimapH = CFG.map.getMapBG().getMinimapHeight();
        }
        int bottomReserve = Math.max(CFG.BUTTON_HEIGHT + CFG.PADDING * 2, minimapH);
        int botLimit = gh - bottomSafe - bottomReserve - gap;

        int totalH = COUNT * h + (COUNT - 1) * gap;
        int y0;
        if (botLimit - topLimit >= totalH) {
            y0 = topLimit + (botLimit - topLimit - totalH) / 2;
        } else {
            int safeTop = topSafe + gap;
            int safeBot = gh - bottomSafe - gap;
            int avail = safeBot - safeTop;
            if (avail < totalH && avail > COUNT * 16) {
                h = Math.max(16, (avail - (COUNT - 1) * gap) / COUNT);
                totalH = COUNT * h + (COUNT - 1) * gap;
            }
            y0 = Math.max(safeTop, Math.min(topLimit, safeBot - totalH));
        }

        BOX[0] = x;
        BOX[1] = y0;
        BOX[2] = w;
        BOX[3] = h;
        BOX[4] = gap;
        return true;
    }

    /** 命中测试：返回按钮下标 0..4，未命中返回 -1。 */
    private static int hit(int px, int py) {
        if (!computeLayout()) return -1;
        int x = BOX[0];
        int y0 = BOX[1];
        int w = BOX[2];
        int h = BOX[3];
        int gap = BOX[4];
        if (px < x || px >= x + w) return -1;
        for (int i = 0; i < COUNT; i++) {
            int by = y0 + i * (h + gap);
            if (py >= by && py < by + h) return i;
        }
        return -1;
    }

    private static void trigger(int idx) {
        if (idx == 0) {
            AssignTools400.mode = AssignTools400.MODE_PAINT;
        } else if (idx == 1) {
            AssignTools400.mode = AssignTools400.MODE_FILL;
        } else if (idx == 2) {
            AssignTools400.mode = AssignTools400.MODE_PICK;
        } else if (idx == 3) {
            if (!AssignTools400.undoStroke()) {
                AssignTools400.note("没有可撤销的笔划");
            }
        } else if (idx == 4) {
            if (!AssignTools400.redo()) {
                AssignTools400.note("没有可重做的内容");
            }
        }
    }

    // ------------------------------------------------------------------ 触控

    static boolean down(int x, int y, int pointer, int button) {
        try {
            if (!inAssignView()) {
                onLeave();
                return false;
            }
            int idx = hit(x, y);
            if (idx < 0) return false;
            if (pointer == 0 && button == 0) {
                pressedIdx = idx;
                capturedPointer = pointer;
                AssignTools400.redraw();
            }
            return true;
        } catch (RuntimeException ex) {
            AssignTools400.log(ex);
            return false;
        }
    }

    static boolean move(int x, int y, int pointer) {
        try {
            if (!inAssignView()) {
                onLeave();
                return false;
            }
            if (capturedPointer != pointer) return false;
            if (pressedIdx >= 0 && hit(x, y) != pressedIdx) {
                pressedIdx = -1;
                AssignTools400.redraw();
            }
            return true;
        } catch (RuntimeException ex) {
            AssignTools400.log(ex);
            return false;
        }
    }

    static boolean up(int x, int y, int pointer, int button) {
        try {
            if (!inAssignView()) {
                onLeave();
                return false;
            }
            if (capturedPointer != pointer) return false;
            int idx = pressedIdx;
            pressedIdx = -1;
            capturedPointer = -1;
            if (idx >= 0 && hit(x, y) == idx) {
                trigger(idx);
            }
            AssignTools400.redraw();
            return true;
        } catch (RuntimeException ex) {
            AssignTools400.log(ex);
            pressedIdx = -1;
            capturedPointer = -1;
            return false;
        }
    }

    static boolean cancel(int pointer) {
        if (capturedPointer == pointer) {
            pressedIdx = -1;
            capturedPointer = -1;
            AssignTools400.redraw();
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ 绘制

    static void draw(SpriteBatch b) {
        try {
            if (!inAssignView()) {
                onLeave();
                return;
            }
            if (!computeLayout()) return;
            int x = BOX[0];
            int y0 = BOX[1];
            int w = BOX[2];
            int h = BOX[3];
            int gap = BOX[4];
            int th = CFG.TEXT_HEIGHT;
            for (int i = 0; i < COUNT; i++) {
                int by = y0 + i * (h + gap);
                boolean active = i < 3 && AssignTools400.mode == i;
                boolean down = i == pressedIdx;
                Color edge = active ? GOLD : EDGE;
                Color fill = down ? BTN_DOWN : active ? TAB_ON : BTN;
                frame(b, x, by, w, h, edge, fill);
                UiLayout.text(b, LABELS[i], x + 2, by + (h - th) / 2, w - 4, th, active ? GOLD : TEXT, true);
            }
            b.setColor(Color.WHITE);
        } catch (RuntimeException ex) {
            AssignTools400.log(ex);
        }
    }

    private static void rect(SpriteBatch b, int x, int y, int w, int h, Color c) {
        if (w > 0 && h > 0) IndustryUi$StockCard.rect(b, x, y, w, h, c);
    }

    private static void frame(SpriteBatch b, int x, int y, int w, int h, Color edge, Color fill) {
        rect(b, x, y, w, h, edge);
        rect(b, x + 1, y + 1, w - 2, h - 2, fill);
    }
}
