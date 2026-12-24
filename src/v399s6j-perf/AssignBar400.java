package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

import java.util.ArrayList;
import java.util.List;

/**
 * v399s6g：剧本编辑器“省份归属”页右侧浮动工具条（涂色/填充/吸管/撤销一笔/重做/更多）。
 *
 * 仅在当前视图为原版省份归属页（MenuManager.getInCreateScenario_Assign()）时显示与响应触控，
 * 离开该页时自动将模式复位为普通涂色。所有字段与方法均为 static，不新增存档字段。
 */
final class AssignBar400 {
    private static final String[] LABELS = {"涂色", "填充", "吸管", "撤销一笔", "重做", "更多"};
    static final int COUNT = LABELS.length;
    static final int BTN_MIN_DP = 48;
    static final int GAP_DP = 8;

    private static Color EDGE;
    private static Color BTN;
    private static Color BTN_DOWN;
    private static Color TAB_ON;
    private static Color TEXT;
    private static Color GOLD;

    private static int pressedIdx = -1;
    private static int capturedPointer = -1;
    /** 最近一次布局结果：每个按钮的 [x, y, w, h]。 */
    private static int[][] rects;

    private AssignBar400() {}

    private static void ensureColors() {
        if (EDGE != null) return;
        EDGE = new Color(0.72f, 0.60f, 0.36f, 1f);
        BTN = new Color(0.106f, 0.141f, 0.180f, 0.94f);
        BTN_DOWN = new Color(0.161f, 0.204f, 0.251f, 0.96f);
        TAB_ON = new Color(0.169f, 0.231f, 0.294f, 0.96f);
        TEXT = new Color(0.92f, 0.90f, 0.84f, 1f);
        GOLD = new Color(0.95f, 0.80f, 0.42f, 1f);
    }

    /** 按密度换算 dp 为像素（与 BoardLayout400.dp 口径一致，便于离线调用）。 */
    static int dp(float density, int dp) {
        return Math.round(dp * Math.max(1f, density));
    }

    /**
     * 纯函数布局计算：单列放不下 6 个按钮时改为两列（每列 3 个），置于右侧安全区，
     * 优先避开顶部与底部保留区，空间不足时缩小按钮和间距。返回 COUNT 个 [x, y, w, h] 矩形。
     */
    static int[][] layout(
            int gw, int gh, float density,
            int leftSafe, int topSafe, int rightSafe, int bottomSafe,
            int topReserve, int bottomReserve,
            int maxTextW, int textH) {
        if (gw <= 0 || gh <= 0) return null;
        int ls = Math.max(0, leftSafe);
        int ts = Math.max(0, topSafe);
        int rs = Math.max(0, rightSafe);
        int bs = Math.max(0, bottomSafe);
        int tr = Math.max(0, topReserve);
        int br = Math.max(0, bottomReserve);

        int touch = dp(density, BTN_MIN_DP);
        int gap = dp(density, GAP_DP);
        int pad = Math.max(4, dp(density, 8));
        int th = Math.max(1, textH);
        int h = Math.max(touch, th + pad * 2);
        int w = Math.max(touch, Math.max(0, maxTextW) + pad * 2);

        int availW = gw - ls - rs;
        int safeH = gh - ts - bs;
        if (availW <= 0 || safeH <= 0) return null;

        int topLimit = ts + tr;
        int availH = safeH - tr - br;
        int cols = 1;
        int rows = COUNT;
        int twoRows = (COUNT + 1) / 2;
        int minTouch = dp(density, 36);
        if (availH < COUNT * h + (COUNT + 1) * gap
                && availW >= 2 && (availW >= 2 * minTouch || safeH < COUNT)) {
            cols = 2;
            rows = twoRows;
        }
        if (availH < rows * minTouch) {
            topLimit = ts;
            availH = safeH;
        }
        if (availH < rows && cols == 1 && availW >= 2) {
            cols = 2;
            rows = twoRows;
        }
        if (availH < rows) return null;

        int gapX = Math.min(gap, Math.max(0, (availW - cols * minTouch) / (cols + 1)));
        int gapY = Math.min(gap, Math.max(0, (availH - rows * minTouch) / (rows + 1)));
        w = Math.min(w, (availW - (cols + 1) * gapX) / cols);
        h = Math.min(h, (availH - (rows + 1) * gapY) / rows);
        int totalW = cols * w + (cols - 1) * gapX;
        int totalH = rows * h + (rows - 1) * gapY;
        int x0 = gw - rs - gapX - totalW;
        int y0 = topLimit + (availH - totalH) / 2;

        int[][] out = new int[COUNT][4];
        for (int i = 0; i < COUNT; i++) {
            int col = cols == 1 ? 0 : (i / rows);
            int row = cols == 1 ? i : (i % rows);
            out[i][0] = x0 + col * (w + gapX);
            out[i][1] = y0 + row * (h + gapY);
            out[i][2] = w;
            out[i][3] = h;
        }
        return out;
    }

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

    // v399s6j：computeLayout 的结果按全部输入缓存；hit/draw 每帧、每次触控都会调它，原先每次都对 6 个标签测宽并重排。
    // 输入（画面宽高、密度、四边安全区、按钮高度、内边距、文字高度、小地图高度）都不变时直接复用上次的 rects。
    // 缓存状态放在 Perf400s6j（barOk/barKey/barDensity），本类不新增字段。

    /** 读取游戏屏幕参数并计算 6 个按钮的位置与尺寸。 */
    private static boolean computeLayout() {
        int gw = CFG.GAME_WIDTH;
        int gh = CFG.GAME_HEIGHT;
        if (gw <= 0 || gh <= 0) return false;
        float density = CFG.DENSITY * MenuSurface.tradeScale400();
        int minimapH = 0;
        if (CFG.map != null && CFG.map.getMapBG() != null) {
            minimapH = CFG.map.getMapBG().getMinimapHeight();
        }
        int[] now = new int[] {gw, gh, AoCGame.LEFT, AoCGame.TOP, AoCGame.RIGHT, AoCGame.BOTTOM,
                CFG.BUTTON_HEIGHT, CFG.PADDING, CFG.TEXT_HEIGHT, minimapH};
        if (rects != null && Perf400s6j.barKey != null && density == Perf400s6j.barDensity && java.util.Arrays.equals(now, Perf400s6j.barKey)) {
            return Perf400s6j.barOk;
        }
        int maxTextW = 0;
        for (int i = 0; i < COUNT; i++) {
            int tw = CFG.frontTextWidth(LABELS[i]);
            if (tw > maxTextW) maxTextW = tw;
        }
        int topReserve = CFG.BUTTON_HEIGHT + CFG.PADDING * 2;
        int bottomReserve = Math.max(CFG.BUTTON_HEIGHT + CFG.PADDING * 2, minimapH);
        rects = layout(
                gw, gh, density,
                AoCGame.LEFT, AoCGame.TOP, AoCGame.RIGHT, AoCGame.BOTTOM,
                topReserve, bottomReserve,
                maxTextW, CFG.TEXT_HEIGHT
        );
        Perf400s6j.barOk = rects != null && rects.length == COUNT;
        Perf400s6j.barKey = now;
        Perf400s6j.barDensity = density;
        return Perf400s6j.barOk;
    }

    /** 命中测试：返回按钮下标 0..5，未命中返回 -1。 */
    private static int hit(int px, int py) {
        if (!computeLayout()) return -1;
        for (int i = 0; i < COUNT; i++) {
            int[] r = rects[i];
            if (px >= r[0] && px < r[0] + r[2] && py >= r[1] && py < r[1] + r[3]) {
                return i;
            }
        }
        return -1;
    }

    /** 弹出“归属工具”更多列表（OrderMenu 关闭后自动 pbufRestoreView 回到归属页）。 */
    private static void openMore() {
        try {
            ArrayList<String> rows = new ArrayList<String>();
            rows.add("查找国家（名称 / 标签 / 编号）");
            rows.add("当前国家：全部领土设为核心");
            rows.add("当前国家：清除失地上的核心");
            rows.add("撤销上次批量核心");
            rows.add("剧本体检");
            OrderMenu.show("归属工具", rows, new OrderMenu$Pick() {
                public void choose(int idx) {
                    try {
                        if (idx == 0) {
                            searchCountry();
                        } else if (idx == 1) {
                            int civ = CFG.iCreateScenario_AssignProvinces_Civ;
                            if (civ < 1) {
                                AssignTools400.note("请先选择国家");
                            } else {
                                CoreBatch400.claimAll(civ);
                            }
                        } else if (idx == 2) {
                            int civ = CFG.iCreateScenario_AssignProvinces_Civ;
                            if (civ < 1) {
                                AssignTools400.note("请先选择国家");
                            } else {
                                CoreBatch400.dropLost(civ);
                            }
                        } else if (idx == 3) {
                            CoreBatch400.undoLast();
                        } else if (idx == 4) {
                            ScenarioGuard400.show(null);
                        }
                    } catch (RuntimeException ex) {
                        AssignTools400.log(ex);
                    }
                }
            }, null);
        } catch (RuntimeException ex) {
            AssignTools400.log(ex);
        }
    }

    /** 打开键盘输入国家关键词，参照 Hub347.searchCountry。 */
    private static void searchCountry() {
        try {
            EditorKeyboard.open(0, "", new EditorKeyboard$Saved() {
                public void input(String q) {
                    countryResults(q == null ? "" : q.trim());
                }
            }, false);
        } catch (RuntimeException ex) {
            AssignTools400.log(ex);
        }
    }

    /** 展示国家搜索结果（最多 60 条），选中后切换涂色国家并居中地图。 */
    private static void countryResults(String q) {
        try {
            if (CFG.game == null) return;
            final List<Integer> hits = new ArrayList<Integer>();
            String lq = q.toLowerCase();
            Game g = CFG.game;
            for (int i = 1; i < g.getCivsSize(); i++) {
                try {
                    Civilization c = g.getCiv(i);
                    if (c == null) continue;
                    String n = c.getCivName() == null ? "" : c.getCivName();
                    String tag = c.getCivTag() == null ? "" : c.getCivTag();
                    if (lq.isEmpty()
                            || n.toLowerCase().contains(lq)
                            || tag.toLowerCase().contains(lq)
                            || String.valueOf(i).equals(lq)) {
                        hits.add(Integer.valueOf(i));
                    }
                } catch (RuntimeException ex) {
                    // 跳过异常国家条目
                }
                if (hits.size() >= 60) break;
            }
            List<String> rows = new ArrayList<String>();
            if (hits.isEmpty()) {
                rows.add("没有找到匹配国家");
            }
            for (int i = 0; i < hits.size(); i++) {
                int id = hits.get(i).intValue();
                Civilization c = g.getCiv(id);
                String n = c.getCivName() == null ? "" : c.getCivName();
                String tag = c.getCivTag() == null ? "" : c.getCivTag();
                rows.add(n + " · " + tag + " · #" + id + " · " + c.getNumOfProvinces() + " 省");
            }
            OrderMenu.show("查找国家：" + q, rows, new OrderMenu$Pick() {
                public void choose(int k) {
                    if (k < 0 || k >= hits.size()) return;
                    selectCountry(hits.get(k).intValue());
                }
            }, null);
        } catch (RuntimeException ex) {
            AssignTools400.log(ex);
        }
    }

    /** 选中涂色国家、居中到首都（无首都取第一省）、切回涂色模式并提示。 */
    private static void selectCountry(int civ) {
        try {
            if (CFG.game == null || civ < 1 || civ >= CFG.game.getCivsSize()) return;
            CFG.iCreateScenario_AssignProvinces_Civ = civ;
            Civilization c = CFG.game.getCiv(civ);
            String name = "#" + civ;
            if (c != null) {
                if (c.getCivName() != null && !c.getCivName().isEmpty()) {
                    name = c.getCivName();
                }
                int provSize = CFG.game.getProvincesSize();
                int target = c.getCapitalProvinceID();
                if (target < 0 || target >= provSize) {
                    target = c.getNumOfProvinces() > 0 ? c.getProvinceID(0) : -1;
                }
                if (target >= 0 && target < provSize && CFG.map != null) {
                    CFG.map.getMapCoordinates().centerToProvinceID(target);
                }
            }
            AssignTools400.mode = AssignTools400.MODE_PAINT;
            AssignTools400.note("当前涂色国家：" + name);
            AssignTools400.redraw();
        } catch (RuntimeException ex) {
            AssignTools400.log(ex);
        }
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
        } else if (idx == 5) {
            openMore();
        }
    }

    // ------------------------------------------------------------------ 触控

    static boolean down(int x, int y, int pointer, int button) {
        try {
            if (!inAssignView()) {
                onLeave();
                return false;
            }
            if (pointer != 0 || button != 0) return false;
            int idx = hit(x, y);
            if (idx < 0) return false;
            pressedIdx = idx;
            capturedPointer = pointer;
            AssignTools400.redraw();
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
        float saved = b.getPackedColor();
        try {
            if (!inAssignView()) {
                onLeave();
                return;
            }
            if (!computeLayout()) return;
            ensureColors();
            int th = CFG.TEXT_HEIGHT;
            for (int i = 0; i < COUNT; i++) {
                int[] r = rects[i];
                int rx = r[0];
                int ry = r[1];
                int rw = r[2];
                int rh = r[3];
                boolean active = i < 3 && AssignTools400.mode == i;
                boolean down = i == pressedIdx;
                Color edge = active ? GOLD : EDGE;
                Color fill = down ? BTN_DOWN : active ? TAB_ON : BTN;
                frame(b, rx, ry, rw, rh, edge, fill);
                if (rw > 4 && rh >= th) {
                    UiLayout.text(b, LABELS[i], rx + 2, ry + (rh - th) / 2, rw - 4, th, active ? GOLD : TEXT, true);
                }
            }
        } catch (RuntimeException ex) {
            AssignTools400.log(ex);
        } finally {
            b.setPackedColor(saved);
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
