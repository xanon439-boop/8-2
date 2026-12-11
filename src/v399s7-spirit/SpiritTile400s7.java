package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

/**
 * v399s7：民族精神方块（SpiritIcon）的绘制。只画不存：不读写任何存档字段，不新增任何已有类的字段。
 *
 * 方块 = 1px 金色外框 (0.72, 0.60, 0.36) + 深色内底 (0.08, 0.09, 0.08)，按下变亮；
 * 有图标时居中等比缩放；没有图标时画“首字方块”（按 sTag 哈希取 8 种低饱和深色之一，居中大字精神名第一个字，
 * 右上角画主要修饰类别的小角标）；iTurnsLeft > 0 时右下角画剩余回合数；systemSpiritInactive 时盖 50% 黑。
 * 全部用 AdaptiveUi$Theme.rect / UiLayout.label 画纯色矩形与文字，不新增任何图片。
 */
final class SpiritTile400s7 {
    private SpiritTile400s7() {}

    /** 栏头标题金色（与说明框标题同色 #D9B55A）。 */
    static final Color HEAD = new Color(0.851f, 0.710f, 0.353f, 1f);
    static final Color EDGE = new Color(0.72f, 0.60f, 0.36f, 1f);
    static final Color EDGE_ON = new Color(0.95f, 0.80f, 0.42f, 1f);
    static final Color FILL = new Color(0.08f, 0.09f, 0.08f, 1f);
    static final Color FILL_ON = new Color(0.16f, 0.17f, 0.14f, 1f);
    static final Color LETTER = new Color(0.93f, 0.88f, 0.72f, 1f);
    static final Color TURNS = new Color(1f, 0.92f, 0.60f, 1f);
    static final Color BADGE_BACK = new Color(0f, 0f, 0f, 0.38f);
    static final Color TURNS_BACK = new Color(0f, 0f, 0f, 0.62f);
    static final Color DIM = new Color(0f, 0f, 0f, 0.5f);

    // ------------------------------------------------------------------ 挂钩入口（SpiritIcon.drawButtonBG / drawText）

    /** 替代 AdaptiveUi$SpiritIcon.drawButtonBG：画外框与内底。 */
    static void bg(AdaptiveUi$SpiritIcon icon, SpriteBatch batch, int ox, int oy, boolean active) {
        int[] c = SpiritLayout400s7.cell(icon);
        int x = icon.getPosX() + ox;
        int y = icon.getPosY() + oy;
        if (c == null) bg(batch, x, y, icon.getWidth(), icon.getHeight(), active);
        else bg(batch, x + c[0], y + c[0], c[1], c[1], active);
    }

    /** 替代 AdaptiveUi$SpiritIcon.drawText：画图标或首字方块，再画回合数与未生效遮罩。 */
    static void face(AdaptiveUi$SpiritIcon icon, SpriteBatch batch, int ox, int oy, boolean active) {
        int[] c = SpiritLayout400s7.cell(icon);
        int x = icon.getPosX() + ox;
        int y = icon.getPosY() + oy;
        if (c == null) face(batch, x, y, icon.getWidth(), icon.getHeight(), active, icon.bonus, icon.image);
        else face(batch, x + c[0], y + c[0], c[1], c[1], active, icon.bonus, icon.image);
    }

    // ------------------------------------------------------------------ 绘制本体（按坐标与尺寸，便于测试与预览）

    static void bg(SpriteBatch batch, int x, int y, int w, int h, boolean active) {
        int line = SpiritLayout400s7.border();
        AdaptiveUi$Theme.rect(batch, x, y, w, h, active ? EDGE_ON : EDGE);
        AdaptiveUi$Theme.rect(batch, x + line, y + line, w - 2 * line, h - 2 * line, active ? FILL_ON : FILL);
    }

    static void face(SpriteBatch batch, int x, int y, int w, int h, boolean active, CivBonus_GameData bonus,
            Image image) {
        int line = SpiritLayout400s7.border();
        int side = Math.min(w, h);
        int pad = Math.max(line, side / 10);
        int room = Math.max(1, side - 2 * pad);
        if (image != null) {
            drawImage(batch, image, x + (w - room) / 2, y + (h - room) / 2, room);
        } else if (bonus != null) {
            letterTile(batch, x, y, w, h, active, bonus, line, room);
        }
        if (bonus == null) return;
        if (bonus.iTurnsLeft > 0) turns(batch, x, y, w, h, line, bonus.iTurnsLeft);
        if (bonus.systemSpiritInactive) {
            AdaptiveUi$Theme.rect(batch, x + line, y + line, w - 2 * line, h - 2 * line, DIM);
        }
    }

    /** 把 image 等比缩放进 box×box 的方框并居中（与旧 SpiritIcon.drawText 相同的缩放与 y 修正）。 */
    private static void drawImage(SpriteBatch batch, Image image, int bx, int by, int box) {
        int iw = Math.max(1, image.getWidth());
        int ih = Math.max(1, image.getHeight());
        int dw = iw >= ih ? box : Math.max(1, box * iw / ih);
        int dh = ih >= iw ? box : Math.max(1, box * ih / iw);
        int dx = bx + (box - dw) / 2;
        int dy = by + (box - dh) / 2;
        image.draw(batch, dx, dy - image.getHeight(), dw, dh);
    }

    private static void letterTile(SpriteBatch batch, int x, int y, int w, int h, boolean active, CivBonus_GameData bonus,
            int line, int room) {
        float[] c = SpiritIcons400s7.BASE[SpiritIcons400s7.baseIndex(bonus)];
        float lift = active ? 0.08f : 0f;
        Color base = new Color(c[0] + lift, c[1] + lift, c[2] + lift, 1f);
        AdaptiveUi$Theme.rect(batch, x + line, y + line, w - 2 * line, h - 2 * line, base);
        // 居中大字：字高约为方块的一半。
        String letter = SpiritIcons400s7.letter(bonus);
        float scale = Math.max(0.5f, Math.min(side(w, h) * 0.5f / Math.max(1, CFG.TEXT_HEIGHT), 4f));
        int tw = Math.round(CFG.frontTextWidth(letter) * scale);
        int th = Math.round(CFG.TEXT_HEIGHT * scale);
        UiLayout.label(batch, letter, x + (w - tw) / 2, y + (h - th) / 2, LETTER, scale);
        // 右上角类别小角标。
        Image badge = SpiritIcons400s7.badge(SpiritIcons400s7.category(bonus));
        // T 很小时省略角标，保证首字可读。
        if (badge != null && side(w, h) >= Touch399s6b.dp(32)) {
            int bs = Math.max(8, room * 9 / 32);
            int bx = x + w - line - bs - 2;
            int by = y + line + 2;
            AdaptiveUi$Theme.rect(batch, bx - 1, by - 1, bs + 2, bs + 2, BADGE_BACK);
            badge.draw(batch, bx, by - badge.getHeight(), bs, bs);
        }
    }

    private static int side(int w, int h) {
        return Math.min(w, h);
    }

    /** 右下角小字剩余回合，必要时缩小以适应方块宽度。 */
    private static void turns(SpriteBatch batch, int x, int y, int w, int h, int line, int turns) {
        String text = String.valueOf(turns);
        int maxBadgeWidth = w - 2 * Math.max(2, line);
        int textRoom = maxBadgeWidth - 4;
        if (textRoom <= 0) return;
        float scale = Math.max(0.6f, Math.min(0.75f, Math.min(w, h) * 0.28f / Math.max(1, CFG.TEXT_HEIGHT)));
        float textWidth = Math.max(1f, CFG.frontTextWidth(text));
        scale = Math.min(scale, textRoom / textWidth);
        int tw = Math.min(textRoom, (int) Math.ceil(textWidth * scale));
        int th = Math.round(CFG.TEXT_HEIGHT * scale);
        int bw = tw + 4;
        int bh = th + 2;
        int bx = x + w - line - bw;
        int by = y + h - line - bh;
        AdaptiveUi$Theme.rect(batch, bx, by, bw, bh, TURNS_BACK);
        UiLayout.label(batch, text, bx + 2, by + 1, TURNS, scale);
    }
}
