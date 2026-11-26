package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

import java.util.ArrayList;
import java.util.List;

/**
 * v358i：原版“剧本设置”页重新排版（替代 v358h 的单列排法）。
 *  - 顶部（名称 / 日期 / 作者 / 国家预览）位置不动：原版 draw 按这几个元素画背景；
 *  - 下面分组、加小标题，按钮改两列：
 *      地图与国家：核心、殖民、国家颜色、外交关系、初始人口、幸福度、初始资金、国策树
 *      军队与剧本逻辑：军队设置、事件、神圣罗马帝国、特殊音乐
 *      模组工具：模组追加的入口（满宽，文字较长）
 *      开局数值与增长系数：滑条，每行一条
 *  - 原版 updateLanguage 按下标 0~37 改文字、actionElement 把最后一个元素当地块 Buff 按钮，
 *    所以新增的标题和“特殊音乐”都插在最后一个元素之前，下标 0~37 和最后一个都不变。
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class Layout358 {
    private Layout358() {}

    private static final int[] MAP = {23, 27, 18, 12, 14, 24, 22, 16};
    private static final int[] ARMY = {15, 26, 25};
    private static final int[] SLIDERS = {3, 6, 9, 19, 29, 32, 35};
    private static final int HIDDEN = 13; // 科技等级行，已被 TechnologyRetirement 隐藏

    static void apply(List list) {
        if (list == null || list.size() <= 38) return;
        try {
            int p = CFG.PADDING;
            int bh = CFG.BUTTON_HEIGHT;
            int row = bh + p;
            int gap = p * 3;
            int w = Menu_InGame_FlagAction.getWindowWidth();
            int col = (w - p) / 2;
            int headH = CFG.TEXT_HEIGHT + p * 3;

            // 模组追加的入口：38 ~ 倒数第二个（最后一个是地块 Buff 按钮）
            List<MenuElement> extras = new ArrayList<MenuElement>();
            for (int i = 38; i < list.size() - 1; i++) extras.add((MenuElement) list.get(i));
            MenuElement buff = (MenuElement) list.get(list.size() - 1);

            // 顶部：保持 v358h 的位置
            int y = p * 3;
            el(list, 0).setPosY(y);
            el(list, 1).setPosY(y + bh + p);
            el(list, 2).setPosY(y + bh * 2);
            el(list, 17).setPosY(y);
            y += bh * 3 + p * 2;
            y = full(el(list, 28), y, w, row);

            List<MenuElement> heads = new ArrayList<MenuElement>();

            y += gap / 2;
            heads.add(new Head358("地图与国家", y, w, headH));
            y += headH;
            y = grid(list, MAP, null, y, col, w, row);

            y += gap / 2;
            heads.add(new Head358("军队与剧本逻辑", y, w, headH));
            y += headH;
            SystemHub$Entry music = new SystemHub$Entry("特殊音乐触发 ›", 0, col, new Runnable() {
                public void run() {
                    try {
                        MusicPick358.open();
                    } catch (RuntimeException ex) {
                        FieldTouch.note("无法打开特殊音乐");
                    }
                }
            });
            y = grid(list, ARMY, music, y, col, w, row);

            if (!extras.isEmpty() || buff != null) {
                y += gap / 2;
                heads.add(new Head358("模组工具", y, w, headH));
                y += headH;
                for (MenuElement e : extras) y = full(e, y, w, row);
                if (buff != null) y = full(buff, y, w, row);
            }

            y += gap / 2;
            heads.add(new Head358("开局数值与增长系数", y, w, headH));
            y += headH;
            for (int s : SLIDERS) {
                el(list, s).setPosY(y);
                el(list, s + 1).setPosY(y + p);
                el(list, s + 2).setPosY(y);
                y += row;
            }

            int at = list.size() - 1;
            list.add(at++, music);
            for (MenuElement h : heads) list.add(at++, h);
        } catch (RuntimeException ex) {
            if (CFG.LOGS) CFG.exceptionStack(ex);
        }
    }

    private static MenuElement el(List list, int i) {
        return (MenuElement) list.get(i);
    }

    private static int full(MenuElement e, int y, int w, int row) {
        e.setPosX(0);
        e.setPosY(y);
        e.setWidth(w);
        return y + row;
    }

    /** 两列排；最后单出来的一个占满宽。 */
    private static int grid(List list, int[] ids, MenuElement extra, int y, int col, int w, int row) {
        List<MenuElement> es = new ArrayList<MenuElement>();
        for (int i : ids) {
            if (i == HIDDEN || i >= list.size()) continue;
            es.add(el(list, i));
        }
        if (extra != null) es.add(extra);
        int p = CFG.PADDING;
        for (int k = 0; k < es.size(); k++) {
            MenuElement e = es.get(k);
            boolean lone = k == es.size() - 1 && k % 2 == 0;
            if (lone) {
                y = full(e, y, w, row);
                continue;
            }
            e.setPosX(k % 2 == 0 ? 0 : col + p);
            e.setPosY(y);
            e.setWidth(col);
            if (k % 2 == 1) y += row;
        }
        return y;
    }
}

/** 分组小标题：金色文字 + 下面一条细线，不可点。 */
final class Head358 extends Text {
    private static final Color GOLD = new Color(0.93f, 0.80f, 0.45f, 1f);
    private static final Color LINE = new Color(0.93f, 0.80f, 0.45f, 0.35f);

    Head358(String text, int y, int w, int h) {
        super(text, 0, 0, y, h);
        setWidth(w);
        setClickable(false);
    }

    @Override
    protected void draw(SpriteBatch b, int ix, int iy, boolean active, boolean scroll) {
        int x = getPosX() + ix;
        int y = getPosY() + iy;
        int h = getHeight();
        int p = Math.max(2, CFG.PADDING);
        float s = 0.85f;
        int th = Math.round(CFG.TEXT_HEIGHT * s);
        int ty = y + h - th - p * 2;
        UiLayout.label(b, getText(), x + p, ty, GOLD, s);
        IndustryUi$StockCard.rect(b, x + p, y + h - p, getWidth() - p * 2, Math.max(1, p / 3), LINE);
        b.setColor(Color.WHITE);
    }
}
