package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.scenes.scene2d.utils.ScissorStack;
import java.util.ArrayList;
import java.util.List;
import java.util.WeakHashMap;

public final class SpiritPanel399s9 extends SliderMenu {
    static final WeakHashMap<MenuManager, SpiritPanel399s9> PANELS =
            new WeakHashMap<MenuManager, SpiritPanel399s9>();
    private static final Color DIM = new Color(0f, 0f, 0f, .68f);
    private static final Color DARK = new Color(0x101419FF);
    private static final Color STEEL = new Color(0x1B242EFF);
    private static final Color SELECTED = new Color(0x293440FF);
    private static final Color BRASS = new Color(0xB89A62FF);
    private static final Color GOLD = new Color(0xE6C578FF);
    private static final Color BORDER_GOLD = new Color(0.84f, 0.71f, 0.34f, 0.96f);
    private static final Color DARK_BRASS = new Color(0.32f, 0.27f, 0.17f, 0.90f);
    private static final Color PAPER = new Color(.89f, .85f, .74f, 1f);
    private static final Color GREEN = new Color(.61f, .81f, .51f, 1f);
    private static final Color RED = new Color(.96f, .52f, .45f, 1f);
    private static final Color CRIMSON = new Color(0x822D3BFF);
    private static final Color CRIMSON_DOWN = new Color(0x61202CFF);

    private List<CivBonus_GameData> spirits;
    private List<MenuElement> elements;
    private HeaderTitle header;
    private FooterButton close, scrollUp, scrollDown;
    private int detailScrollLine = 0;
    private int detailClipX, detailClipY, detailClipW, detailClipH, detailLineStep;
    private int dragPointer = -1;
    private int dragLastY, dragAccumY;
    private int visibleLines;
    private int maxDetailScroll;
    private int pad, leftW, rightX, rightW, rowH, gap, selected;
    private int closeIdx = -1;
    private boolean measuringRows;
    private static int lastCivId = -1;
    private int civId;
    private int detailCivId, detailIndex = -1, detailWidth, detailTextHeight;
    private List<String> detailLines;
    private List<Color> detailColors;

    public static void open(int civId, int initialIndex) {
        if (CFG.game == null || CFG.menuManager == null) return;
        Civilization civ = SpiritMenu382.country(civId);
        if (civ == null) return;
        List<CivBonus_GameData> spirits = new ArrayList<CivBonus_GameData>();
        for (int i = 0; i < civ.getBonusesSize(); i++) {
            CivBonus_GameData bonus = civ.getBonus(i);
            if (bonus != null && bonus.BONUS_TYPE == CivBonus_Type.BONUS) spirits.add(bonus);
        }
        MenuManager manager = CFG.menuManager;
        SpiritPanel399s9 panel = PANELS.get(manager);
        if (panel == null) {
            panel = new SpiritPanel399s9();
            PANELS.put(manager, panel);
        }
        List<?> active = manager.getActiveMenu();
        if (active == null || !active.contains(panel)) manager.pbufAddPanel(manager.getViewID(), panel);
        lastCivId = civId;
        AdaptiveUi$SpiritPanel.iCivID = civId;
        panel.civId = civId;
        panel.bind(civ, spirits, initialIndex);
        active = manager.getActiveMenu();
        int idx = active == null ? -1 : active.indexOf(panel);
        if (idx >= 0) manager.setOrderOfMenu(idx);
        panel.setVisible(true);
        ModalGuard399s9.activate(manager, panel, panel.header.getHeight());
    }

    public static void openDetail(int idx) {
        open(lastCivId > 0 ? lastCivId : CFG.getActiveCivInfo(), idx);
    }

    static void hideIfOpen() {
        for (SpiritPanel399s9 panel : PANELS.values()) {
            if (panel.getVisible()) {
                panel.actionClose();
            }
        }
    }

    private void bind(Civilization civ, List<CivBonus_GameData> list, int initialIndex) {
        resetDetailDrag();
        detailClipH = 0;
        detailIndex = -1;
        detailScrollLine = 0;
        maxDetailScroll = 0;
        pad = Math.max(6, Touch399s6b.dp(7));
        int modalW = Math.min(CFG.GAME_WIDTH - pad * 4,
                Math.max(Touch399s6b.dp(460), CFG.GAME_WIDTH * 68 / 100));
        int headerH = Math.max(CFG.TEXT_HEIGHT + CFG.PADDING * 3, Touch399s6b.dp(34));
        int closeFloor = Touch399s6b.dp(36);
        int safeTop = Math.max(pad, AdaptiveUi.bottom + pad);
        int desiredBodyH = Math.max(Touch399s6b.dp(240), CFG.GAME_HEIGHT * 72 / 100);
        int remaining = CFG.GAME_HEIGHT - safeTop - headerH - pad * 2;
        int maxBodyH = Math.max(Touch399s6b.dp(120), remaining);
        int modalH = Math.min(desiredBodyH, maxBodyH);
        // The nominal body floor can exceed the available space on short screens.
        modalH = Math.max(closeFloor + pad, Math.min(modalH, remaining));
        int closeH = Math.max(closeFloor, Math.min(Touch399s6b.dp(40),
                modalH - 6 * pad - 3 * (CFG.TEXT_HEIGHT + Math.max(2, pad / 2))));
        int modalX = Math.max(pad, (CFG.GAME_WIDTH - modalW) / 2);
        int modalY = safeTop + headerH + Math.max(0, (remaining - modalH) / 2);
        modalY = Math.max(0, Math.min(modalY, CFG.GAME_HEIGHT - modalH));
        int innerW = Math.max(1, modalW - pad * 3);
        int desiredLeft = Math.max(Touch399s6b.dp(72), modalW * 40 / 100);
        int minRight = Math.min(innerW / 2, Touch399s6b.dp(96));
        leftW = Math.max(1, Math.min(desiredLeft, innerW - minRight));
        rightX = pad + leftW + pad;
        rightW = Math.max(1, innerW - leftW);
        rowH = Math.max(Touch399s6b.dp(44), (int) (CFG.TEXT_HEIGHT * 2.15f) + Touch399s6b.dp(12));
        gap = Math.max(2, pad / 2);
        spirits = list;
        selected = list.isEmpty() ? -1 : Math.max(0, Math.min(initialIndex, list.size() - 1));
        elements = new ArrayList<MenuElement>();
        for (int i = 0; i < list.size(); i++) {
            elements.add(new SpiritRow(i, pad + i * (rowH + gap), leftW, rowH));
        }
        int footerY = modalH - pad - closeH;
        int buttonGap = Math.min(gap, rightW / 8);
        int scrollW = Math.min(closeH, (rightW - 2 * buttonGap) / 3);
        int closeW = rightW - 2 * (scrollW + buttonGap);
        int closeX = rightX + rightW - closeW;
        close = new FooterButton("关闭", closeX, footerY, closeW, closeH);
        scrollUp = new FooterButton("<", rightX, footerY, scrollW, closeH);
        scrollDown = new FooterButton(">", rightX + scrollW + buttonGap, footerY, scrollW, closeH);
        closeIdx = elements.size();
        elements.add(close);
        elements.add(scrollUp);
        elements.add(scrollDown);
        header = new HeaderTitle(civ, headerH, list.size());
        // Include the entire last row and the bottom inset in SliderMenu's scroll range.
        measuringRows = true;
        initMenu(header, modalX, modalY, modalW, modalH, elements, true, true);
        measuringRows = false;
        updateMenuElements_IsInView();
    }

    private static void rect(SpriteBatch batch, int x, int y, int w, int h, Color color) {
        AdaptiveUi$Theme.rect(batch, x, y, w, h, color);
    }

    private static void frame(SpriteBatch batch, int x, int y, int w, int h, Color fill) {
        rect(batch, x, y, w, h, BRASS);
        rect(batch, x + 1, y + 1, w - 2, h - 2, fill);
    }

    private static void text(SpriteBatch batch, String text, int x, int y, int w, int h,
                             Color color, boolean center) {
        GameUiPolish399s9.drawBoundedText(batch, GameUiPolish399s9.normalizeGlyphs(text),
                x, y, w, h, color, center);
    }

    private static String duration(CivBonus_GameData bonus) {
        String term = bonus.iTurnsLeft > 0 ? "剩余 " + bonus.iTurnsLeft + " 回合" : "";
        if (bonus.iEndYear > 0) {
            term += (term.isEmpty() ? "" : " · ") + "截至 " + bonus.iEndYear + " 年";
        }
        if (bonus.systemSpiritInactive) return term.isEmpty() ? "暂未生效" : "暂未生效 · " + term;
        return term.isEmpty() ? "永久生效" : term;
    }

    private static void icon(SpriteBatch batch, CivBonus_GameData bonus, int x, int y,
                             int size, boolean active) {
        Image img = SpiritMenu382.icon(bonus);
        if (img == null) {
            CountryPanelChrome399s9.drawSpiritSlotBg(batch, x, y, size, size, active);
            CountryPanelChrome399s9.drawSpiritLetterTile(batch, x, y, size, size, active,
                    bonus, CFG.TEXT_HEIGHT, size);
        } else {
            batch.setColor(Color.WHITE);
            img.draw(batch, x, y - img.getHeight(), size, size);
        }
    }

    private final class HeaderTitle extends SliderMenuTitle {
        private final Civilization civ;
        private final String count;

        HeaderTitle(Civilization civ, int height, int size) {
            super("", height, false, false);
            this.civ = civ;
            int active = 0;
            for (CivBonus_GameData bonus : spirits) {
                if (!bonus.systemSpiritInactive) active++;
            }
            count = size == 0 ? "暂无" : "生效 " + active + "/" + size;
        }

        @Override
        public void draw(SpriteBatch batch, int ox, int x, int y, int w, boolean active) {
            float saved = batch.getPackedColor();
            try {
                x += ox;
                int h = getHeight(), top = y - h;
                int minTitleW = Math.min(Math.max(40, w * 40 / 100), Math.max(0, w - pad * 2));
                int rawBadgeW = CFG.frontTextWidth(count) + pad * 2;
                int badgeCap = w * 34 / 100;
                int badgeW = Math.min(rawBadgeW, Math.max(0, Math.min(badgeCap, w - pad * 3 - minTitleW)));
                int badgeSpace = badgeW >= 16 ? badgeW + pad : 0;
                int maxFlagW = Math.max(0, w - pad * 3 - badgeSpace - minTitleW);

                if (!GameUiPolish399s9.drawDeskHeaderPlate(batch, x, top, w, h)) {
                    frame(batch, x, top, w, h, STEEL);
                }
                int contentH = h - pad * 2;
                int titleX = x + pad;
                Image flag = civ.getFlag();
                if (flag != null && contentH > 0) {
                    int flagH = Math.min(flag.getHeight(), contentH);
                    int rawFlagW = (int) ((long) flag.getWidth() * flagH / Math.max(1, flag.getHeight()));
                    int flagW = Math.min(rawFlagW, Math.min(maxFlagW, Math.max(24, w / 5)));
                    if (flagW >= 10) {
                        batch.setColor(Color.WHITE);
                        flag.draw(batch, titleX, top + (h - flagH) / 2 - flag.getHeight(),
                                flagW, flagH);
                        titleX += flagW + pad;
                    }
                }
                int titleW = Math.max(0, x + w - pad - badgeSpace - titleX);
                text(batch, civ.getCivName() + " · 民族精神图鉴", titleX, top + pad, titleW,
                        contentH, GOLD, false);
                if (badgeW >= 16) {
                    int badgeX = x + w - pad - badgeW;
                    frame(batch, badgeX, top + pad, badgeW, contentH, DARK);
                    text(batch, count, badgeX, top + pad, badgeW, contentH, PAPER, true);
                }
            } finally {
                batch.setPackedColor(saved);
            }
        }
    }

    private final class SpiritRow extends MenuElement {
        private final SpiritPanel399s9 owner = SpiritPanel399s9.this;
        private final int index, rowY;
        SpiritRow(int index, int y, int w, int h) {
            this.index = index;
            rowY = y;
            this.setPosX(pad);
            this.setPosY(y);
            this.setWidth(w);
            this.setHeight(h);
            this.setVisible(true);
            this.setClickable(true);
        }
        @Override public int getPosX() { return pad; }
        @Override public int getPosY() {
            int listTop = owner.getPosY() - owner.getMenuPosY() + pad;
            return Math.max(rowY, listTop);
        }

        @Override public int getWidth() { return leftW; }

        @Override public int getHeight() {
            if (owner.measuringRows) return rowH + pad;
            int listBottom = owner.getPosY() - owner.getMenuPosY() + owner.getHeight() - pad;
            return Math.max(0, Math.min(rowY + rowH, listBottom) - getPosY());
        }

        boolean hasClickableSlice() {
            return getHeight() >= Touch399s6b.dp(16);
        }

        void drawRow(SpriteBatch batch, int x, int y) {
            float saved = batch.getPackedColor();
            try {
                CivBonus_GameData bonus = spirits.get(index);
                boolean active = selected == index;
                rect(batch, x, y, leftW, rowH, active ? BORDER_GOLD : DARK_BRASS);
                rect(batch, x + 1, y + 1, leftW - 2, rowH - 2, active ? SELECTED : STEEL);
                int size = rowH - pad * 2;
                icon(batch, bonus, x + pad, y + pad, size, active);
                int tx = x + size + pad * 2, tw = x + leftW - pad - tx;
                text(batch, SpiritMenu382.caption(bonus), tx, y, tw, rowH / 2, GOLD, false);
                text(batch, duration(bonus), tx, y + rowH / 2, tw, rowH / 2, PAPER, false);
            } finally {
                batch.setPackedColor(saved);
            }
        }
    }

    private final class FooterButton extends MenuElement {
        private final SpiritPanel399s9 owner = SpiritPanel399s9.this;
        private final int x, baseY, w, h;
        private final String caption;

        FooterButton(String caption, int x, int y, int w, int h) {
            this.caption = caption;
            this.x = x;
            baseY = y;
            this.w = w;
            this.h = h;
            this.setPosX(x);
            this.setPosY(y);
            this.setWidth(w);
            this.setHeight(h);
            this.setVisible(true);
            this.setClickable(true);
        }
        @Override public int getPosX() { return x; }
        @Override public int getPosY() { return baseY + (owner.getPosY() - owner.getMenuPosY()); }
        @Override public int getWidth() { return w; }
        @Override public int getHeight() { return h; }

        void drawButton(SpriteBatch batch, int x, int y, boolean active) {
            float saved = batch.getPackedColor();
            try {
                boolean isClose = this == close;
                boolean painted = isClose
                        ? GameUiPolish399s9.drawHoi4CloseButton(batch, x, y, w, h, active)
                        : GameUiPolish399s9.drawHoi4SteelButton(batch, x, y, w, h, active,
                                getIsHovered(), getClickable());
                if (!painted) {
                    frame(batch, x, y, w, h, isClose ? CRIMSON : STEEL);
                }
                text(batch, caption, x, y, w, h, isClose ? PAPER : GOLD, true);
            } finally {
                batch.setPackedColor(saved);
            }
        }
    }

    @Override
    public void updateMenuElements_IsInView() {
        for (MenuElement element : elements) {
            if (element instanceof FooterButton) {
                boolean visible = element == close || maxDetailScroll > 0;
                element.setVisible(visible);
                element.setIsInView(visible);
            } else if (element instanceof SpiritRow) {
                SpiritRow row = (SpiritRow) element;
                row.setIsInView(row.getHeight() > 0);
                row.setClickable(row.hasClickableSlice());
            }
        }
    }

    private void drawDetail(SpriteBatch batch, int x, int y, int h) {
        float saved = batch.getPackedColor();
        try {
            detailClipH = 0;
            frame(batch, x, y, rightW, h, DARK);
            if (selected < 0) return;
            CivBonus_GameData bonus = spirits.get(selected);
            int lineH = CFG.TEXT_HEIGHT + gap;
            int headerSpace = Math.max(0, h - 3 * pad - lineH);
            int headerLineH = Math.min(lineH, headerSpace / 2);
            int size = Math.min(Math.min(Touch399s6b.dp(64), rightW / 3), headerSpace);
            if (size > 0) icon(batch, bonus, x + pad, y + pad, size, true);
            int tx = x + size + pad * 2, tw = x + rightW - pad - tx;
            if (headerLineH > 0 && tw > 0) {
                if (!GameUiPolish399s9.drawDeskCardHeaderPlate(batch, tx, y + pad, tw, headerLineH)) {
                    frame(batch, tx, y + pad, tw, headerLineH, STEEL);
                }
                text(batch, SpiritMenu382.caption(bonus), tx + gap, y + pad, tw - 2 * gap,
                        headerLineH, GOLD, false);
                String duration = duration(bonus);
                int pillW = Math.min(tw, CFG.frontTextWidth(duration) + pad * 2);
                frame(batch, tx, y + pad + headerLineH, pillW, headerLineH, STEEL);
                text(batch, duration, tx, y + pad + headerLineH, pillW, headerLineH, PAPER, true);
            }
            int lineY = y + Math.max(size, headerLineH * 2) + pad * 2;
            int width = rightW - pad * 2;
            updateDetailLines(bonus, width);
            visibleLines = Math.max(0, (y + h - pad - lineY) / lineH);
            maxDetailScroll = visibleLines > 0 ? Math.max(0, detailLines.size() - visibleLines) : 0;
            detailScrollLine = Math.min(detailScrollLine, maxDetailScroll);
            int clipH = visibleLines * lineH;
            if (clipH <= 0 || width <= 0) return;

            batch.flush();
            if (ScissorStack.pushGame(new Rectangle(x + pad, CFG.GAME_HEIGHT - lineY - clipH,
                    width, clipH))) {
                detailClipX = x + pad;
                detailClipY = lineY;
                detailClipW = width;
                detailClipH = clipH;
                detailLineStep = lineH;
                try {
                    int end = Math.min(detailLines.size(), detailScrollLine + visibleLines);
                    int textY = lineY;
                    for (int i = detailScrollLine; i < end; i++) {
                        GameUiPolish399s9.drawBoundedText(batch, detailLines.get(i), x + pad, textY,
                                width, lineH, detailColors.get(i), false);
                        textY += lineH;
                    }
                } finally {
                    try {
                        batch.flush();
                    } finally {
                        ScissorStack.popScissors();
                    }
                }
            }
            if (maxDetailScroll > 0) {
                int barW = Math.max(1, gap / 2);
                int barX = x + rightW - gap - barW;
                int thumbH = Math.min(clipH, Math.max(pad, clipH * visibleLines / detailLines.size()));
                int thumbY = lineY + (clipH - thumbH) * detailScrollLine / maxDetailScroll;
                rect(batch, barX, lineY, barW, clipH, DARK_BRASS);
                rect(batch, barX, thumbY, barW, thumbH, BORDER_GOLD);
            }
        } finally {
            batch.setPackedColor(saved);
        }
    }

    private void updateDetailLines(CivBonus_GameData bonus, int width) {
        if (detailCivId == civId && detailIndex == selected && detailWidth == width
                && detailTextHeight == CFG.TEXT_HEIGHT) {
            return;
        }
        detailLines = new ArrayList<String>();
        detailColors = new ArrayList<Color>();
        if (width > 0) {
            wrapDetail(bonus, width);
        }
        detailCivId = civId;
        detailIndex = selected;
        detailWidth = width;
        detailTextHeight = CFG.TEXT_HEIGHT;
    }

    private void wrapDetail(CivBonus_GameData bonus, int width) {
        String name = SpiritRules.text(bonus.sName).trim();
        wrapLines(name.isEmpty() ? "民族精神" : name, width, PAPER);
        wrapLines(SpiritRules.text(bonus.sDescription), width, PAPER);
        if (bonus.systemSpiritInactive) wrapLines("暂未生效", width, GOLD);
        if (bonus.iTurnsLeft > 0) wrapLines("剩余：" + bonus.iTurnsLeft + " 回合", width, PAPER);
        if (bonus.iEndYear > 0) wrapLines("截止年份：" + bonus.iEndYear, width, PAPER);

        // Only generated modifier lines carry the hover palette. Keep author text literal.
        String modifiers = SpiritHover400s7.modifiers(bonus);
        if (!modifiers.isEmpty()) {
            for (String row : modifiers.split("\n")) {
                Color color = row.startsWith("#" + SpiritHover400s7.GOOD + "/") ? GREEN : RED;
                wrapLines(row.substring(row.indexOf('/') + 1, row.length() - "%stop".length()), width, color);
            }
        }
        wrapLines(CampaignRules.detail("", bonus), width, PAPER);
    }

    private void wrapLines(String text, int width, Color color) {
        for (String raw : text.split("\n")) {
            String line = GameUiPolish399s9.normalizeGlyphs(raw.trim());
            while (!line.isEmpty()) {
                int end = line.length();
                while (end > 1 && CFG.frontTextWidth(line.substring(0, end)) > width) end--;
                int space = line.lastIndexOf(' ', end);
                if (end < line.length() && space > 0) end = space;
                detailLines.add(line.substring(0, end));
                detailColors.add(color);
                line = line.substring(end).trim();
            }
        }
    }

    @Override
    public void draw(SpriteBatch batch, int ox, int oy, boolean active) {
        updateMenuElements_IsInView();
        float saved = batch.getPackedColor();
        int x = getPosX() + ox, y = getPosY() + oy, w = getWidth(), h = getHeight();
        int clipX = x + pad, clipY = y + pad, clipH = h - 2 * pad;
        try {
            rect(batch, 0, 0, CFG.GAME_WIDTH, CFG.GAME_HEIGHT, DIM);
            frame(batch, x, y, w, h, DARK);
            header.draw(batch, 0, x, y, w, active);
            rect(batch, x + rightX - pad / 2, clipY, 1, clipH, BRASS);
            drawDetail(batch, x + rightX, clipY, close.baseY - 2 * pad);
            batch.flush();
            if (ScissorStack.pushGame(new Rectangle(clipX, CFG.GAME_HEIGHT - clipY - clipH,
                    leftW + gap, clipH))) {
                try {
                    if (spirits.isEmpty()) text(batch, "当前国家暂无民族精神", clipX, clipY, leftW, rowH, PAPER, true);
                    for (int i = 0; i < spirits.size(); i++) {
                        SpiritRow row = (SpiritRow) elements.get(i);
                        if (row.getHeight() > 0) {
                            row.drawRow(batch, clipX, getMenuPosY() + oy + row.rowY);
                        }
                    }
                    int contentH = spirits.size() * (rowH + gap) - gap;
                    if (contentH > clipH) {
                        int thumb = Math.min(clipH, Math.max(pad, clipH * clipH / contentH));
                        int scroll = Math.max(0, Math.min(contentH - clipH, getPosY() - getMenuPosY()));
                        rect(batch, clipX + leftW, clipY + (clipH - thumb) * scroll / (contentH - clipH),
                                Math.max(1, gap / 2), thumb, BRASS);
                    }
                } finally {
                    try {
                        batch.flush();
                    } finally {
                        ScissorStack.popScissors();
                    }
                }
            }
            updateMenuElements_IsInView();
            if (maxDetailScroll > 0) {
                scrollUp.drawButton(batch, x + scrollUp.getPosX(), y + scrollUp.baseY, active);
                scrollDown.drawButton(batch, x + scrollDown.getPosX(), y + scrollDown.baseY, active);
            }
            close.drawButton(batch, x + close.getPosX(), y + close.baseY, active);
        } finally {
            batch.setPackedColor(saved);
        }
    }

    @Override public void actionElement(int iID) {
        if (iID == closeIdx && closeIdx >= 0) {
            actionClose();
        } else if (iID == closeIdx + 1 || iID == closeIdx + 2) {
            int delta = iID == closeIdx + 1 ? -visibleLines : visibleLines;
            detailScrollLine = Math.max(0, Math.min(maxDetailScroll, detailScrollLine + delta));
        } else if (iID >= 0 && iID < spirits.size() && selected != iID
                && ((SpiritRow) elements.get(iID)).hasClickableSlice()) {
            resetDetailDrag();
            selected = iID;
            detailScrollLine = 0;
            maxDetailScroll = 0;
        }
    }
    void resetDetailDrag() {
        dragPointer = -1;
        dragLastY = 0;
        dragAccumY = 0;
    }

    int detailDragPointer() {
        return dragPointer;
    }

    boolean isDetailDragging() {
        return dragPointer >= 0;
    }

    boolean handleDetailTouch(int action, int x, int y, int pointer) {
        if (action == 0) {
            if (isDetailDragging()) {
                return true;
            }
            if (maxDetailScroll > 0 && detailClipH > 0 && detailLineStep > 0
                    && x >= detailClipX && x < detailClipX + detailClipW
                    && y >= detailClipY && y < detailClipY + detailClipH) {
                dragPointer = pointer;
                dragLastY = y;
                dragAccumY = 0;
                return true;
            }
        } else if (action == 1 && isDetailDragging()) {
            if (pointer != dragPointer) {
                return true;
            }
            int dy = dragLastY - y;
            dragLastY = y;
            dragAccumY += dy;
            int step = Math.max(1, detailLineStep);
            int lines = dragAccumY / step;
            if (lines != 0) {
                int next = Math.max(0, Math.min(maxDetailScroll, detailScrollLine + lines));
                if (next != detailScrollLine) {
                    detailScrollLine = next;
                    CFG.setRender_3(true);
                }
                dragAccumY -= lines * step;
            }
            return true;
        } else if (action == 2 && isDetailDragging()) {
            if (pointer == dragPointer) {
                resetDetailDrag();
            }
            return true;
        }
        return false;
    }

    @Override public void actionClose() {
        resetDetailDrag();
        setVisible(false);
        ModalGuard399s9.deactivate(this);
    }

    @Override public void onBackPressed() {
        actionClose();
    }
}
