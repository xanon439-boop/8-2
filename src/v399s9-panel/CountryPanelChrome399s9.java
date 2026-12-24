package age.of.civilizations2.jakowski.lukasz;

import age.of.civilizations2.jakowski.lukasz.CountryPanelAssets399s9.Asset;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.List;

public final class CountryPanelChrome399s9 {
    private static final Color CABINET = new Color(16 / 255f, 24 / 255f, 32 / 255f, 1f);
    private static final Color EMPTY_SLOT = new Color(0.72f, 0.60f, 0.36f, 0.20f);
    private static final Color SHADOW = new Color(0.025f, 0.035f, 0.045f, 1f);
    private static final Color STEEL = new Color(0.13f, 0.15f, 0.17f, 1f);
    private static final Color DARK = new Color(0.08f, 0.09f, 0.10f, 1f);
    private static final Color BRASS = new Color(0.72f, 0.60f, 0.36f, 1f);
    private static final Color DARK_BRASS = new Color(0.42f, 0.34f, 0.22f, 1f);
    private static final Color GOLD = new Color(0.90f, 0.74f, 0.40f, 1f);
    private static final Color PAPER = new Color(0.94f, 0.89f, 0.77f, 1f);
    private static final Color MUTED = new Color(0.51f, 0.53f, 0.55f, 1f);
    private static final Color COPPER = new Color(0.14f, 0.10f, 0.07f, 1f);
    private static final Color WELL = new Color(14 / 255f, 20 / 255f, 28 / 255f, 1f);
    private static final Color WELL_EDGE = new Color(52 / 255f, 67 / 255f, 84 / 255f, 1f);
    private static final Color PROGRESS_LIGHT = new Color(0.90f - 0.28f / 3, 0.74f - 0.25f / 3,
            0.40f - 0.14f / 3, 1f);
    private static final Color PROGRESS_MIDDLE = new Color(0.76f, 0.615f, 0.33f, 1f);
    private static final Color PROGRESS_DARKER = new Color(0.90f - 0.28f * 2 / 3,
            0.74f - 0.25f * 2 / 3, 0.40f - 0.14f * 2 / 3, 1f);
    private static final Color PROGRESS_DARK = new Color(0.62f, 0.49f, 0.26f, 1f);
    private static final Color INTEL_DIVIDER = new Color(0.42f, 0.34f, 0.22f, 0.50f);
    private static final Color[] LETTER_BASE = letterPalette(1f, 0f);
    private static final Color[] LETTER_ACTIVE = letterPalette(1f, 0.08f);
    private static final Color[] SLOT_LETTER_BASE = letterPalette(0.85f, 0f);
    private static final Color[] SLOT_LETTER_ACTIVE = letterPalette(0.85f, 0.08f);

    private static int lastFocusCiv, lastFocusProgress, lastFocusTurns, lastFocusDays;
    private static String lastFocusLabel;
    private static String lastTitleText, fittedTitle;
    private static int lastTitleWidth, lastTitleHeight, lastTitleFontHeight;
    private static float lastTitleScale;
    private static boolean hasTitleLayout;

    private CountryPanelChrome399s9() {}

    public static void drawHeaderChrome(SliderMenu menu, SpriteBatch batch, int ox, int oy) {
        if (menu == null) return;
        if (batch == null || !batch.isDrawing()) return;
        try {
            Color color = batch.getColor();
            float oldR = color.r, oldG = color.g, oldB = color.b, oldA = color.a;
            try {
                int x = menu.getPosX() + ox, y = menu.getPosY() + oy;
                int w = menu.getWidth(), h = menu.getHeight();
                if (w <= 0 || h <= 0) return;
                if (!patch(batch, Asset.HEADER_PLATE, x, y, w, h, 16, Math.min(14, h / 3))) {
                    rect(batch, x, y, w, h, STEEL);
                    int line = Math.min(2, h);
                    rect(batch, x, y, w, line, BRASS);
                    rect(batch, x, y + h - line, w, line, BRASS);
                }
            } finally {
                batch.setColor(oldR, oldG, oldB, oldA);
            }
        } catch (Throwable ignored) {}
    }

    public static void drawGreatPowerBadge(SliderMenu menu, SpriteBatch batch, int ox, int oy, String label) {
        if (menu == null || batch == null || !batch.isDrawing()) return;
        if (label == null || label.trim().isEmpty()) label = "列强";

        float oldColor = batch.getPackedColor();
        try {
            int w = menu.getWidth(), h = menu.getHeight();
            int pad = Math.max(4, CFG.PADDING);
            int bh = Math.min(Math.max(CFG.TEXT_HEIGHT + 2, Touch399s6b.dp(17)),
                    Math.min(h * 36 / 100, h - pad));
            int maxW = Math.min(w * 32 / 100, w - pad);
            if (bh < 5 || maxW < 5) return;

            int inset = Math.min(pad, Math.min(bh, maxW) / 4);
            int textW = Math.max(1, CFG.frontTextWidth(label));
            int textH = Math.max(1, CFG.TEXT_HEIGHT);
            float scale = Math.min(1f, (bh - 2f) / textH);

            Image rank = null;
            int iconSize = Math.min(bh - 4, maxW / 4);
            if (iconSize >= 3) {
                try {
                    if (Images.rank >= 0) {
                        Image candidate = ImageManager.getImage(Images.rank);
                        if (candidate != null && candidate.getWidth() > 0 && candidate.getHeight() > 0) {
                            rank = candidate;
                        }
                    }
                } catch (RuntimeException | LinkageError unavailable) {
                    // The label can still be drawn if the rank image is unavailable.
                }
            }
            int iconSpace = rank == null ? 0 : iconSize + 2;
            int bw = Math.min(maxW, 2 * inset + iconSpace + Math.max(1, Math.round(textW * scale)));
            int bx = menu.getPosX() + ox + w - pad - bw;
            int by = menu.getPosY() + oy + h - pad - bh;
            scale = Math.min(scale, (bw - 2 * inset - iconSpace) / (float) textW);
            int drawnW = Math.round(textW * scale), drawnH = Math.round(textH * scale);

            rect(batch, bx + 1, by, bw - 2, bh, BRASS);
            rect(batch, bx, by + 1, bw, bh - 2, BRASS);
            rect(batch, bx + 1, by + 1, bw - 2, bh - 2, COPPER);
            int contentX = bx + (bw - iconSpace - drawnW) / 2;
            if (rank != null) {
                batch.setColor(1f, 1f, 1f, 1f);
                rank.draw(batch, contentX, by + (bh - iconSize) / 2 - rank.getHeight(), iconSize, iconSize);
            }
            UiLayout.label(batch, label, contentX + iconSpace, by + (bh - drawnH) / 2, GOLD, scale);
        } finally {
            batch.setPackedColor(oldColor);
        }
    }

    public static String spiritHeaderText(int count, boolean scrollable) {
        if (count <= 0) return "民族精神 · 暂无";
        if (scrollable) return "民族精神 " + count + " · 点击展开 >";
        return "民族精神 " + count;
    }

    public static void drawStatsChrome(SliderMenu menu, SpriteBatch batch, int ox, int oy) {
        if (menu == null) return;
        if (batch == null || !batch.isDrawing()) return;
        try {
            Color color = batch.getColor();
            float oldR = color.r, oldG = color.g, oldB = color.b, oldA = color.a;
            try {
                int x = menu.getPosX() + ox, y = menu.getPosY() + oy;
                int w = menu.getWidth();
                int strip = CountrySpirits.stripHeight();
                int h = Math.max(0, menu.getHeight() - strip);
                if (w <= 0 || h <= 0) return;
                if (!patch(batch, Asset.POLITICS_FRAME, x, y, w, h, 20, 14)) {
                    try {
                        Color edge = ShellSkin327.edge(BRASS);
                        Color fill = ShellSkin327.panel(DARK);
                        frame(batch, x, y, w, h, edge == null ? BRASS : edge, fill == null ? DARK : fill);
                    } catch (Throwable ignored) {
                        frame(batch, x, y, w, h, BRASS, DARK);
                    }
                }
            } finally {
                batch.setColor(oldR, oldG, oldB, oldA);
            }
        } catch (Throwable ignored) {}
    }

    private static void drawWell(SpriteBatch batch, int x, int y, int w, int h) {
        frame(batch, x, y, w, h, WELL_EDGE, WELL);
        rect(batch, x, y, w, 1, DARK_BRASS);
    }

    static void drawGauge(SpriteBatch batch, int x, int y, int w, float value, Color fill) {
        float saved = batch.getPackedColor();
        try {
            drawWell(batch, x, y, w, 7);
            rect(batch, x + 1, y + 1, Math.round((w - 2) * value), 5, fill);
        } finally {
            batch.setPackedColor(saved);
        }
    }

    public static void drawFocusBadge(MenuElement element, SpriteBatch batch, int x, int y, int civId) {
        if (element == null) return;
        if (batch == null || !batch.isDrawing()) return;
        try {
            float saved = batch.getPackedColor();
            try {
                int w = element.getWidth(), h = element.getHeight();
                if (w <= 0 || h <= 0) return;
                boolean hovered = element.getIsHovered();
                patch(batch, Asset.FOCUS_STRIP, x, y, w, h, 14, 10);
                outline(batch, x, y, w, h, hovered ? GOLD : BRASS);
                if (w > 4 && h > 4) {
                    drawWell(batch, x + 2, y + 2, w - 4, h - 4);
                    rect(batch, x + 1, y + 1, w - 2, 1, hovered ? GOLD : BRASS);
                }
                if (isPlayerCiv(civId)) {
                    try {
                        drawActiveFocus(batch, x, y, w, h, civId);
                    } catch (Throwable unavailable) {
                        drawIdleFocus(batch, x, y, w, h);
                    }
                } else {
                    drawForeignFocus(batch, x, y, w, h, civId);
                }
            } finally {
                batch.setPackedColor(saved);
            }
        } catch (Throwable ignored) {}
    }

    private static void drawActiveFocus(SpriteBatch batch, int x, int y, int w, int h, int civId) {
        FocusTrees$CountryState state = FocusTrees.state(civId);
        FocusTrees$Node node = activeFocusNode(civId, state);
        if (node == null) {
            drawIdleFocus(batch, x, y, w, h);
            return;
        }

        int pad = Math.min(6, Math.min(w, h) / 5);
        int iconSize = Math.min(h - 2 * pad, w / 4);
        if (iconSize > 2) {
            int ix = x + pad, iy = y + (h - iconSize) / 2;
            frame(batch, ix, iy, iconSize, iconSize, DARK_BRASS, DARK);
            String image = node.image == null ? "" : node.image.trim();
            boolean drawn = false;
            if (!image.isEmpty()) {
                try {
                    FocusTrees.drawIcon(batch, image, ix + 1, iy + 1, iconSize - 2);
                    drawn = true;
                } catch (Throwable ignored) {}
            }
            if (!drawn) drawFocusDiamond(batch, ix, iy, iconSize);
        }

        float progress = Math.max(0f, Math.min(1f, state.progress / (float) Math.max(1, node.turns)));
        if (lastFocusLabel == null || lastFocusCiv != civId || lastFocusProgress != state.progress
                || lastFocusTurns != node.turns || lastFocusDays != node.krDays391) {
            lastFocusCiv = civId;
            lastFocusProgress = state.progress;
            lastFocusTurns = node.turns;
            lastFocusDays = node.krDays391;
            lastFocusLabel = focusProgressLabel(state, node, progress);
        }
        String label = lastFocusLabel;
        int contentX = x + 2 * pad + iconSize;
        int contentW = w - 3 * pad - iconSize;
        if (contentW <= 0) return;
        int barH = Math.min(8, h / 5);
        int textH = h - 2 * pad - barH;
        int labelW = Math.min(contentW / 2, Math.max(0, CFG.frontTextWidth(label)));
        drawFocusTitle(batch, node.name, contentX, y + pad, contentW - labelW - pad, textH);
        drawText(batch, label, contentX + contentW - labelW, y + pad, labelW, textH, GOLD);
        int barY = y + h - pad - barH;
        if (barH <= 0) return;
        drawWell(batch, contentX, barY, contentW, barH);
        if (barH > 2 && contentW > 2) {
            contentX++;
            contentW -= 2;
            barY++;
            barH -= 2;
        }
        int filled = Math.round(contentW * progress);
        for (int row = 0; row < barH && filled > 0; row++) {
            Color tint = GOLD;
            if (row == barH - 1 && row > 0) tint = PROGRESS_DARK;
            else if (row > 0) tint = barH == 3 ? PROGRESS_MIDDLE : row == 1 ? PROGRESS_LIGHT : PROGRESS_DARKER;
            rect(batch, contentX, barY + row, filled, 1, tint);
        }
    }

    private static void drawFocusTitle(SpriteBatch batch, String name, int x, int y, int w, int h) {
        if (w <= 0 || h <= 0) return;
        int fontHeight = CFG.TEXT_HEIGHT;
        if (!hasTitleLayout || !java.util.Objects.equals(lastTitleText, name) || lastTitleWidth != w
                || lastTitleHeight != h || lastTitleFontHeight != fontHeight) {
            String title = name == null ? "" : name.trim().replace('\n', ' ').replace('\r', ' ');
            if (title.isEmpty()) title = "正在执行国策";
            float scale = Math.min(1f, h / (float) Math.max(1, fontHeight));
            scale = Math.min(scale, Math.max(0.65f, w / (float) Math.max(1, CFG.frontTextWidth(title))));
            fittedTitle = UiLayout.fit(title, w, scale);
            lastTitleScale = scale;
            lastTitleText = name;
            lastTitleWidth = w;
            lastTitleHeight = h;
            lastTitleFontHeight = fontHeight;
            hasTitleLayout = true;
        }
        int top = y + Math.max(0, (h - Math.round(fontHeight * lastTitleScale)) / 2);
        UiLayout.label(batch, fittedTitle, x, top, PAPER, lastTitleScale);
    }

    private static FocusTrees$Node activeFocusNode(int civId, FocusTrees$CountryState state) {
        if (state == null || state.activeId == null) return null;
        List<?> tree = FocusTrees.treeFor(civId);
        return tree == null ? null : FocusTrees.findNode(tree, state.activeId);
    }

    private static String focusProgressLabel(FocusTrees$CountryState state, FocusTrees$Node node, float progress) {
        return node.krDays391 > 0
                ? Math.round(progress * (double) node.krDays391) + "/" + node.krDays391 + "天"
                : state.progress + "/" + node.turns + "回合";
    }

    public static String focusHoverTitle(int civId) {
        if (!isPlayerCiv(civId)) {
            List<?> tree = FocusTrees.treeFor(civId);
            return tree == null || tree.isEmpty() ? "该国无专属国策树"
                    : "点击查看该国国策树（仅可浏览内容，进度与选择已保密）";
        }
        FocusTrees$CountryState state = FocusTrees.state(civId);
        FocusTrees$Node node = activeFocusNode(civId, state);
        if (node == null) return "点击选择国策";
        String name = node.name == null ? "" : node.name.trim();
        float progress = Math.max(0f, Math.min(1f, state.progress / (float) Math.max(1, node.turns)));
        return (name.isEmpty() ? "正在执行国策" : name) + " " + focusProgressLabel(state, node, progress);
    }

    public static boolean isPlayerCiv(int civId) {
        int player = CFG.PLAYER_TURNID;
        Game game = CFG.game;
        if (civId < 0 || game == null || player < 0 || player >= game.getPlayersSize()) return false;
        Player current = game.getPlayer(player);
        return current != null && current.getCivID() == civId;
    }

    private static void drawFocusDiamond(SpriteBatch batch, int x, int y, int size) {
        int center = (size - 1) / 2;
        int radius = Math.min(center - 1, Math.max(1, size / 3));
        for (int row = -radius; row <= radius; row++) {
            int half = radius - Math.abs(row);
            rect(batch, x + center - half, y + center + row, 2 * half + 1, 1, BRASS);
        }
        rect(batch, x + center, y + center, 1, 1, GOLD);
    }

    private static void drawForeignFocus(SpriteBatch batch, int x, int y, int w, int h, int civId) {
        List<?> tree = FocusTrees.treeFor(civId);
        int pad = Math.min(6, Math.min(w, h) / 5);
        if (tree == null || tree.isEmpty()) {
            drawText(batch, "无专属国策树", x + pad, y + pad, w - 2 * pad, h - 2 * pad, MUTED);
            return;
        }
        int size = Math.min(h - 2 * pad, w / 4);
        if (size > 2) {
            int ix = x + pad, iy = y + (h - size) / 2;
            frame(batch, ix, iy, size, size, DARK_BRASS, DARK);
            drawFocusDiamond(batch, ix, iy, size);
        }
        int contentX = x + size + 2 * pad, contentW = w - size - 3 * pad;
        String privacy = "进度保密 >";
        int privacyW = Math.min(contentW / 2, CFG.frontTextWidth(privacy));
        drawFocusTitle(batch, "查看国策树 (" + tree.size() + "项)", contentX, y + pad,
                contentW - privacyW - pad, h - 2 * pad);
        drawText(batch, privacy, x + w - pad - privacyW, y + pad, privacyW, h - 2 * pad, BRASS);
    }

    private static void drawIdleFocus(SpriteBatch batch, int x, int y, int w, int h) {
        int pad = Math.min(6, Math.min(w, h) / 5);
        int size = Math.min(h - 2 * pad, w / 4);
        int contentX = x + pad;
        if (size > 2) {
            int ix = x + pad, iy = y + (h - size) / 2;
            frame(batch, ix, iy, size, size, DARK_BRASS, DARK);
            drawFocusDiamond(batch, ix, iy, size);
            contentX += size + pad;
        }

        int contentW = x + w - pad - contentX;
        String cue = "选择 >";
        int cueW = CFG.frontTextWidth(cue);
        int titleMinW = CFG.frontTextWidth("未选择国策");
        if (contentW >= titleMinW + pad + cueW) {
            drawText(batch, "未选择国策", contentX, y + pad, contentW - pad - cueW, h - 2 * pad, GOLD);
            drawText(batch, cue, x + w - pad - cueW, y + pad, cueW, h - 2 * pad, BRASS);
            return;
        }

        int arrow = Math.min(contentW, Math.min(5, Math.min(w / 5, (h - 1) / 2)));
        drawText(batch, "未选择国策", contentX, y + pad, contentW - 2 * arrow, h - 2 * pad, GOLD);
        int tip = x + w - pad - 1, center = y + h / 2;
        for (int i = 0; i < arrow; i++) {
            rect(batch, tip - i, center - i, 1, 1, GOLD);
            rect(batch, tip - i, center + i, 1, 1, GOLD);
        }
    }

    public static void drawSpiritCabinet(SpriteBatch oSB, int x, int y, int w, int h,
                                         int cols, int slotSize, int gap) {
        if (oSB == null || !oSB.isDrawing() || w <= 0 || h <= 0) return;
        float saved = oSB.getPackedColor();
        try {
            frame(oSB, x, y, w, h, WELL_EDGE, CABINET);
            rect(oSB, x, y, w, 1, SHADOW);
            int cap = Math.min(2, w / 2);
            rect(oSB, x, y, cap, h, BRASS);
            rect(oSB, x + w - cap, y, cap, h, BRASS);
            if (cols <= 0 || slotSize <= 0 || slotSize > h || gap < 0) return;
            long stride = (long) slotSize + gap;
            long gridW = cols * stride - gap;
            if (gridW > w) return;
            int left = x + (w - (int) gridW) / 2;
            int top = y + (h - slotSize) / 2;
            for (int col = 0; col < cols; col++) {
                outline(oSB, left + (int) (col * stride), top, slotSize, slotSize, EMPTY_SLOT);
            }
        } finally {
            oSB.setPackedColor(saved);
        }
    }

    public static void drawSpiritSlotBg(SpriteBatch batch, int x, int y, int w, int h, boolean active) {
        if (w <= 0 || h <= 0) return;
        if (batch == null || !batch.isDrawing()) return;
        try {
            float prevPacked = batch.getPackedColor();
            try {
                drawWell(batch, x, y, w, h);
                if (!asset(batch, Asset.HOI4_SPIRIT_MEDALLION, x, y, w, h)) {
                    asset(batch, Asset.SPIRIT_SLOT, x, y, w, h);
                }
                outline(batch, x, y, w, h, active ? GOLD : DARK_BRASS);
            } finally {
                batch.setPackedColor(prevPacked);
            }
        } catch (Throwable ignored) {}
    }

    private static Color[] letterPalette(float shade, float lift) {
        float[][] bases = SpiritIcons400s7.BASE;
        Color[] colors = new Color[bases.length];
        for (int i = 0; i < bases.length; i++) {
            float[] rgb = bases[i];
            colors[i] = new Color((rgb[0] + lift) * shade, (rgb[1] + lift) * shade,
                    (rgb[2] + lift) * shade, 1f);
        }
        return colors;
    }

    public static void drawSpiritLetterTile(SpriteBatch batch, int x, int y, int w, int h,
                                            boolean active, CivBonus_GameData bonus, int line, int room) {
        boolean hasSlot = CountryPanelAssets399s9.get(Asset.HOI4_SPIRIT_MEDALLION) != null
                || CountryPanelAssets399s9.get(Asset.SPIRIT_SLOT) != null;
        int pad = hasSlot ? Math.max(line + 2, Math.min(w, h) * 15 / 100) : line;
        int iw = w - 2 * pad, ih = h - 2 * pad;
        int side = Math.min(iw, ih);
        if (side <= 0) return;
        int ix = x + pad, iy = y + pad;
        Color[] palette = hasSlot ? (active ? SLOT_LETTER_ACTIVE : SLOT_LETTER_BASE)
                : (active ? LETTER_ACTIVE : LETTER_BASE);
        rect(batch, ix, iy, iw, ih, palette[SpiritIcons400s7.baseIndex(bonus)]);

        String letter = SpiritIcons400s7.letter(bonus);
        int fontHeight = Math.max(1, CFG.TEXT_HEIGHT);
        int fontWidth = Math.max(1, CFG.frontTextWidth(letter));
        float scale = Math.min(4f, side * 0.56f / fontHeight);
        scale = Math.min(scale, iw / (float) fontWidth);
        int tw = Math.round(fontWidth * scale), th = Math.round(fontHeight * scale);
        UiLayout.label(batch, letter, ix + (iw - tw) / 2, iy + (ih - th) / 2, SpiritTile400s7.LETTER, scale);

        Image badge = SpiritIcons400s7.badge(SpiritIcons400s7.category(bonus));
        if (badge != null && Math.min(w, h) >= Touch399s6b.dp(32) && side > 4) {
            int bs = Math.min(side - 4, Math.max(8, (hasSlot ? side : room) * 9 / 32));
            int bx = ix + iw - bs - 2, by = iy + 2;
            rect(batch, bx - 1, by - 1, bs + 2, bs + 2, SpiritTile400s7.BADGE_BACK);
            badge.draw(batch, bx, by - badge.getHeight(), bs, bs);
        }
    }

    public static void drawIntelLabel(SpriteBatch batch, String text, int x, int y, int w, int h,
                                      Color color, boolean center) {
        if (text == null || w <= 0 || h <= 0) return;
        int fontWidth = CFG.frontTextWidth(text);
        if (w < fontWidth * 0.86f) {
            switch (text) {
                case "陆军人数": text = "陆军"; break;
                case "工厂总数": text = "工厂"; break;
                case "可用船坞": text = "船坞"; break;
                default: break;
            }
            fontWidth = CFG.frontTextWidth(text);
        }
        drawIntelText(batch, text, x, y, w, h, color, center, fontWidth, 0.72f);
    }

    public static void drawIntelValue(SpriteBatch batch, String text, int x, int y, int w, int h,
                                      Color color, boolean center) {
        if (text == null || w <= 0 || h <= 0) return;
        if (x > 0 && h > 2) rect(batch, x - 1, y + 2, 1, h - 2, INTEL_DIVIDER);
        drawIntelText(batch, text, x, y, w, h, color, center, CFG.frontTextWidth(text), 0.86f);
    }

    public static void drawIntelFooter(SpriteBatch batch, String text, int x, int y, int w, int h,
                                       Color color, boolean center) {
        if (text == null || w <= 0 || h <= 2) return;
        text = text.replace("估算 \u00b1", "误差")
                   .replace("估算\u00b1", "误差")
                   .replace('\u00b1', '约')
                   .replace('\u203a', '>');
        int tw = Math.max(1, CFG.frontTextWidth(text)), th = Math.max(1, CFG.TEXT_HEIGHT);
        float scale = Math.min(0.76f, Math.min(w / (float) tw, (h - 2f) / th));
        int left = x + (center ? (w - Math.round(tw * scale)) / 2 : 0);
        UiLayout.label(batch, text, left, y + (h - Math.round(th * scale)) / 2 - 1, color, scale);
    }

    private static void drawIntelText(SpriteBatch batch, String text, int x, int y, int w, int h,
                                      Color color, boolean center, int fontWidth, float cap) {
        int fontHeight = Math.max(1, CFG.TEXT_HEIGHT);
        fontWidth = Math.max(1, fontWidth);
        float scale = Math.min(cap, Math.max(1, h - 2) / (float) fontHeight);
        scale = Math.min(scale, Math.max(1, w - 4) / (float) fontWidth);
        int tw = Math.round(fontWidth * scale), th = Math.round(fontHeight * scale);
        int left = x + (center ? (w - tw) / 2 : Math.min(2, (w - tw) / 2));
        UiLayout.label(batch, text, left, y + (h - th) / 2, color, scale);
    }

    public static void drawSpiritRule(SpriteBatch batch, int x, int y, int w) {
        if (w <= 0) return;
        if (batch == null || !batch.isDrawing()) return;
        try {
            Color color = batch.getColor();
            float oldR = color.r, oldG = color.g, oldB = color.b, oldA = color.a;
            try {
                int h = Math.max(6, Math.min(12, w / 42));
                if (!asset(batch, Asset.SECTION_RULE, x, y - h / 2, w, h)) {
                    rect(batch, x, y + 1, w, 1, SHADOW);
                    rect(batch, x, y, w, 1, BRASS);
                    rect(batch, x, y - 1, w, 1, WELL_EDGE);
                }
            } finally {
                batch.setColor(oldR, oldG, oldB, oldA);
            }
        } catch (Throwable ignored) {}
    }

    public static void drawActionsChrome(SliderMenu menu, SpriteBatch batch, int ox, int oy) {
        if (menu == null) return;
        if (batch == null || !batch.isDrawing()) return;
        try {
            Color color = batch.getColor();
            float oldR = color.r, oldG = color.g, oldB = color.b, oldA = color.a;
            try {
                int x = menu.getPosX() + ox, y = menu.getPosY() + oy;
                int w = menu.getWidth(), h = menu.getHeight();
                if (w <= 0 || h <= 0) return;
                frame(batch, x, y, w, h, DARK_BRASS, STEEL);
                if (w > 6 && h > 6) {
                    outline(batch, x + 2, y + 2, w - 4, h - 4, WELL_EDGE);
                    rect(batch, x + 2, y + 2, w - 4, 1, SHADOW);
                    rect(batch, x + 2, y + 3, 1, h - 6, SHADOW);
                }
                drawSpiritRule(batch, x, y, w);
            } finally {
                batch.setColor(oldR, oldG, oldB, oldA);
            }
        } catch (Throwable ignored) {}
    }

    private static boolean patch(SpriteBatch batch, Asset asset, int x, int y, int w, int h,
                                 int srcEdge, int dstEdge) {
        try {
            return drawNinePatch(batch, CountryPanelAssets399s9.get(asset), x, y, w, h,
                    srcEdge, dstEdge, 1f, 1f, 1f, 1f);
        } catch (RuntimeException | LinkageError unavailable) {
            return false;
        }
    }

    private static boolean drawNinePatch(SpriteBatch batch, Texture tex, int x, int y, int w, int h,
                                         int srcEdge, int dstEdge, float r, float g, float b, float a) {
        if (tex == null || srcEdge <= 0 || dstEdge <= 0 || w <= 0 || h <= 0) return false;
        int tw = tex.getWidth(), th = tex.getHeight();
        if (tw <= 0 || th <= 0 || srcEdge > (tw - 1) / 2 || srcEdge > (th - 1) / 2) return false;
        if (batch == null || !batch.isDrawing()) return false;
        try {
            Color color = batch.getColor();
            float oldR = color.r, oldG = color.g, oldB = color.b, oldA = color.a;
            try {
                int edge = Math.min(dstEdge, Math.min(w, h) / 2);
                int sx1 = srcEdge, sx2 = tw - srcEdge;
                int sy1 = srcEdge, sy2 = th - srcEdge;
                int dx1 = x + edge, dx2 = x + w - edge, dx3 = x + w;
                int dy1 = y + edge, dy2 = y + h - edge, dy3 = y + h;
                batch.setColor(r, g, b, a);
                for (int row = 0; row < 3; row++) {
                    int sy = row == 0 ? 0 : row == 1 ? sy1 : sy2;
                    int syEnd = row == 0 ? sy1 : row == 1 ? sy2 : th;
                    int dy = row == 0 ? y : row == 1 ? dy1 : dy2;
                    int dyEnd = row == 0 ? dy1 : row == 1 ? dy2 : dy3;
                    int dh = dyEnd - dy;
                    if (dh <= 0) continue;
                    for (int col = 0; col < 3; col++) {
                        int sx = col == 0 ? 0 : col == 1 ? sx1 : sx2;
                        int sxEnd = col == 0 ? sx1 : col == 1 ? sx2 : tw;
                        int dx = col == 0 ? x : col == 1 ? dx1 : dx2;
                        int dxEnd = col == 0 ? dx1 : col == 1 ? dx2 : dx3;
                        int dw = dxEnd - dx;
                        if (dw <= 0) continue;
                        batch.draw(tex, dx, (float) -dyEnd, dw, dh,
                                sx, sy, sxEnd - sx, syEnd - sy, false, false);
                    }
                }
                return true;
            } finally {
                batch.setColor(oldR, oldG, oldB, oldA);
            }
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean asset(SpriteBatch batch, Asset asset, int x, int y, int w, int h) {
        if (batch == null || !batch.isDrawing() || w <= 0 || h <= 0) return false;
        try {
            Texture tex = CountryPanelAssets399s9.get(asset);
            if (tex == null || tex.getWidth() <= 0 || tex.getHeight() <= 0) return false;
            float prevPacked = batch.getPackedColor();
            try {
                batch.setColor(1f, 1f, 1f, 1f);
                batch.draw(tex, x, (float) (-y - h), w, h, 0, 0,
                        tex.getWidth(), tex.getHeight(), false, false);
                return true;
            } finally {
                batch.setPackedColor(prevPacked);
            }
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void frame(SpriteBatch batch, int x, int y, int w, int h, Color edge, Color fill) {
        rect(batch, x, y, w, h, edge);
        rect(batch, x + 1, y + 1, w - 2, h - 2, fill);
    }

    private static void outline(SpriteBatch batch, int x, int y, int w, int h, Color color) {
        if (w <= 0 || h <= 0) return;
        rect(batch, x, y, w, 1, color);
        rect(batch, x, y + h - 1, w, 1, color);
        rect(batch, x, y + 1, 1, h - 2, color);
        rect(batch, x + w - 1, y + 1, 1, h - 2, color);
    }

    private static void rect(SpriteBatch batch, int x, int y, int w, int h, Color color) {
        if (w > 0 && h > 0) AdaptiveUi$Theme.rect(batch, x, y, w, h, color);
    }

    private static void drawText(SpriteBatch batch, String text, int x, int y, int w, int h, Color color) {
        if (w > 0 && h > 0) UiLayout.text(batch, text, x, y, w, h, color, false);
    }
}
