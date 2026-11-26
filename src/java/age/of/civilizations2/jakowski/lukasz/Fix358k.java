package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.files.FileHandle;

import java.util.ArrayList;
import java.util.List;

/**
 * v358k：界面排布与互动修正（按 v358j 检查清单）。
 *  - 国家视图顶行的指令输入框：显示回合 / 政治点数 / 可执行决议，点按仍可输入控制台指令；
 *  - 右侧停靠面板避开右上角紧张度仪表；
 *  - 顶部消息条的数量角标移到按钮右上角内侧，不再被裁掉；
 *  - 图表页签文字更亮；图表最高值 / 平均值数字加深色底；
 *  - 燃油条文字加阴影；
 *  - 选音乐文件时先列出 music/ 下的文件，不必手打路径。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Fix358k {
    private Fix358k() {}

    static final Color TAB = new Color(0.82f, 0.84f, 0.86f, 1f);
    private static final Color SHADOW = new Color(0f, 0f, 0f, 0.85f);
    private static final Color LABEL_BG = new Color(0.05f, 0.06f, 0.07f, 0.78f);
    private static final Color BADGE_BG = new Color(0.10f, 0.10f, 0.11f, 0.88f);

    // ------------------------------------------------------------------ 顶行输入框

    /** Menu_InGame_FlagAction 构造时：下标 1 是指令输入框，改成显示国家概况。 */
    static void chat(List list) {
        try {
            if (list == null || list.size() < 2) return;
            MenuElement e = (MenuElement) list.get(1);
            e.setText(summary());
        } catch (RuntimeException ex) {
            // 保持原样
        }
    }

    /** 国家视图打开时刷新顶行概况（v359d：原来只在进入游戏时算一次）。 */
    static void refreshChat(SliderMenu m, boolean visible) {
        if (!visible || m == null) return;
        try {
            if (m.getMenuElementsSize() > 1) m.getMenuElement(1).setText(summary());
        } catch (RuntimeException ex) {
            // 忽略
        }
    }

    static String summary() {
        StringBuilder b = new StringBuilder();
        b.append("第 ").append(Game_Calendar.TURN_ID).append(" 回合");
        int me = FrontRoster.country();
        if (me > 0) {
            try {
                b.append(" · 政治点数 ").append(PoliticalPower.get(me));
            } catch (RuntimeException ex) {
                // 忽略
            }
            int n = 0;
            try {
                DecisionDesk$Status st = new DecisionDesk$Status(me);
                for (DecisionDesk$Decision d : DecisionDesk$Decision.values()) if (st.ready(d)) n++;
            } catch (RuntimeException ex) {
                n = -1;
            }
            if (n > 0) b.append(" · 可执行决议 ").append(n).append(" 项");
            else if (n == 0) b.append(" · 暂无可执行决议");
        }
        b.append(" · 点按输入控制台指令");
        return b.toString();
    }

    // ------------------------------------------------------------------ 停靠面板避让

    /** AdaptiveUi$Dock.box 的结果 {x, y, w, h}：与右上角仪表重叠时往下挪。 */
    static int[] dock(int[] r) {
        try {
            if (r == null || r.length < 4) return r;
            int tw = AdaptiveUi.tensionW, th = AdaptiveUi.tensionH;
            if (tw <= 0 || th <= 0) return r;
            int tx = AdaptiveUi.tensionX, ty = AdaptiveUi.tensionY;
            boolean overlapX = r[0] < tx + tw && r[0] + r[2] > tx;
            boolean overlapY = r[1] < ty + th && r[1] + r[3] > ty;
            if (!overlapX || !overlapY) return r;
            int ny = ty + th + Math.max(2, CFG.PADDING);
            int nh = r[3] - (ny - r[1]);
            if (nh < CFG.BUTTON_HEIGHT) return r; // 挪不下就保持原位
            r[1] = ny;
            r[3] = nh;
        } catch (RuntimeException ex) {
            // 忽略
        }
        return r;
    }

    // ------------------------------------------------------------------ 消息条角标

    static void badge(Alert352 a, String s, SpriteBatch b, int ix, int iy) {
        if (s == null || s.isEmpty()) return;
        int p = Math.max(2, CFG.PADDING / 2);
        float sc = 0.65f;
        int tw = Math.round(CFG.frontTextWidth(s) * sc);
        int th = Math.round(CFG.TEXT_HEIGHT * sc);
        int bw = tw + p * 2;
        int bh = th + p;
        int x = a.getPosX() + ix + a.getWidth() - bw - 1;
        int y = a.getPosY() + iy + 1;
        IndustryUi$StockCard.rect(b, x, y, bw, bh, BADGE_BG);
        UiLayout.label(b, s, x + p, y + (bh - th) / 2, Color.WHITE, sc);
        b.setColor(Color.WHITE);
    }

    // ------------------------------------------------------------------ 图表数字底色 / 燃油文字阴影

    static void boxText(SpriteBatch b, String s, int x, int y, Color c) {
        try {
            float sc = CFG.fontMain.getData().scaleX;
            int w = Math.round(CFG.frontTextWidth(s) * sc);
            int h = Math.round(CFG.TEXT_HEIGHT * sc);
            int p = Math.max(1, CFG.PADDING / 2);
            IndustryUi$StockCard.rect(b, x - p, y - p, w + p * 2, h + p * 2, LABEL_BG);
        } catch (RuntimeException ex) {
            // 忽略
        }
        b.setColor(Color.WHITE);
        CFG.drawText(b, s, x, y, c);
    }

    static void shadowText(SpriteBatch b, String s, int x, int y, int w, int h, Color c, boolean center) {
        UiLayout.text(b, s, x + 1, y + 1, w, h, SHADOW, center);
        UiLayout.text(b, s, x, y, w, h, c, center);
    }

    // ------------------------------------------------------------------ 音乐文件选择

    /** 代替 EditorKeyboard.open：先列出 music/ 下的音乐文件，最后一项“手动输入路径”。 */
    static void musicFile(final int mode, final String init, final EditorKeyboard$Saved saved, final boolean flag) {
        final List<String> files = new ArrayList<String>();
        try {
            FileHandle dir = com.badlogic.gdx.Gdx.files.internal("music");
            for (FileHandle f : dir.list()) {
                String n = f.name();
                String l = n.toLowerCase(java.util.Locale.ROOT);
                if (l.endsWith(".ogg") || l.endsWith(".mp3") || l.endsWith(".wav")) files.add(n);
            }
            java.util.Collections.sort(files);
        } catch (RuntimeException ex) {
            // 列不出就只给手动输入
        }
        if (files.isEmpty()) {
            EditorKeyboard.open(mode, init, saved, flag);
            return;
        }
        List<String> rows = new ArrayList<String>();
        rows.add(Hi341.KEY + "手动输入路径（相对路径 / 完整路径）›");
        for (String f : files) rows.add(f);
        OrderMenu.show("选择音乐 · music/ 目录", rows, new OrderMenu$Pick() {
            public void choose(int i) {
                if (i == 0) {
                    EditorKeyboard.open(mode, init, saved, flag);
                    return;
                }
                if (i < 1 || i > files.size()) return;
                saved.input(files.get(i - 1));
            }
        }, null);
    }
}

/** 决议面板按钮：不弹出重复文字的悬停框；不能执行的显示为暗色。 */
final class Btn358 extends EventEditorUi$Row {
    private static final Color DIM_TEXT = new Color(0.55f, 0.56f, 0.58f, 1f);
    private static final Color DIM_BG = new Color(0f, 0f, 0f, 0.38f);
    final boolean dim;

    Btn358(String text, int x, int y, int w, int h, Runnable r, boolean dim) {
        super(text, x, y, w, h, r);
        this.dim = dim;
    }

    @Override
    protected void buildElementHover() {
        menuElementHover = null;
    }

    @Override
    protected Color getColor(boolean active) {
        return dim ? DIM_TEXT : super.getColor(active);
    }

    @Override
    protected void drawButtonBG(SpriteBatch b, int ix, int iy, boolean active) {
        super.drawButtonBG(b, ix, iy, active);
        if (dim) {
            IndustryUi$StockCard.rect(b, getPosX() + ix, getPosY() + iy, getWidth(), getHeight(), DIM_BG);
            b.setColor(Color.WHITE);
        }
    }
}

/** 剧本设置页的“特殊音乐触发”：先选目标省（可按名称 / 编号搜索），再打开规则列表。 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class MusicPick358 {
    private MusicPick358() {}

    static void open() {
        int id = valid(CFG.game.getActiveProvinceID());
        List<String> rows = new ArrayList<String>();
        rows.add((id >= 0 ? Hi341.KEY + "目标省份：" + name(id) : Hi341.WARN + "目标省份：未选择") + " · 点按搜索更换 ›");
        rows.add("规则列表 / 新增规则 ›");
        OrderMenu.show("特殊音乐触发", rows, new OrderMenu$Pick() {
            public void choose(int i) {
                if (i == 0) {
                    search(false);
                } else if (i == 1) {
                    if (valid(CFG.game.getActiveProvinceID()) < 0) search(true);
                    else Music358.editor();
                }
            }
        }, null);
    }

    private static int valid(int id) {
        try {
            if (id < 0 || id >= CFG.game.getProvincesSize()) return -1;
            Province p = CFG.game.getProvince(id);
            return p == null || p.getSeaProvince() ? -1 : id;
        } catch (RuntimeException ex) {
            return -1;
        }
    }

    private static String name(int id) {
        try {
            return CFG.game.getProvince(id).getName() + " #" + id;
        } catch (RuntimeException ex) {
            return "#" + id;
        }
    }

    private static void search(final boolean thenEditor) {
        FieldTouch.note("输入目标省份的名称或编号，例如 柏林");
        EditorKeyboard.open(0, "", new EditorKeyboard$Saved() {
            public void input(String q) {
                results(q == null ? "" : q.trim(), thenEditor);
            }
        }, false);
    }

    private static void results(String q, final boolean thenEditor) {
        final List<Integer> hits = new ArrayList<Integer>();
        String lq = q.toLowerCase(java.util.Locale.ROOT);
        Game g = CFG.game;
        for (int i = 0; i < g.getProvincesSize() && hits.size() < 60; i++) {
            try {
                Province p = g.getProvince(i);
                if (p == null || p.getSeaProvince()) continue;
                String n = p.getName() == null ? "" : p.getName();
                if (String.valueOf(i).equals(lq) || !lq.isEmpty() && n.toLowerCase(java.util.Locale.ROOT).contains(lq)) hits.add(i);
            } catch (RuntimeException ex) {
                // 跳过
            }
        }
        List<String> rows = new ArrayList<String>();
        if (hits.isEmpty()) rows.add("没有找到「" + q + "」· 点按重新搜索");
        for (int i : hits) {
            Province p = g.getProvince(i);
            String owner;
            try {
                owner = p.getCivID() > 0 ? g.getCiv(p.getCivID()).getCivName() : "无主";
            } catch (RuntimeException ex) {
                owner = "";
            }
            rows.add(p.getName() + " · #" + i + " · " + owner + " ›");
        }
        OrderMenu.show("选择目标省份：" + q, rows, new OrderMenu$Pick() {
            public void choose(int k) {
                if (hits.isEmpty()) {
                    search(thenEditor);
                    return;
                }
                if (k < 0 || k >= hits.size()) return;
                int id = hits.get(k);
                try {
                    CFG.game.setActiveProvinceID(id);
                } catch (RuntimeException ex) {
                    // 忽略
                }
                if (thenEditor) Music358.editor();
                else open();
            }
        }, new Runnable() { public void run() { open(); } });
    }
}
