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
    private static final Color DARK = new Color(.09f, .11f, .12f, 1f);
    private static final Color STEEL = new Color(.18f, .22f, .24f, 1f);
    private static final Color SELECTED = new Color(.29f, .32f, .32f, 1f);
    private static final Color BRASS = new Color(.55f, .42f, .23f, 1f);
    private static final Color GOLD = new Color(.93f, .76f, .43f, 1f);
    private static final Color BORDER_GOLD = new Color(0.84f, 0.71f, 0.34f, 0.96f);
    private static final Color DARK_BRASS = new Color(0.32f, 0.27f, 0.17f, 0.90f);
    private static final Color PAPER = new Color(.89f, .85f, .74f, 1f);
    private static final Color GREEN = new Color(.61f, .81f, .51f, 1f);
    private static final Color RED = new Color(.96f, .52f, .45f, 1f);
    private static final Color COPPER = new Color(.43f, .21f, .17f, 1f);

    private List<CivBonus_GameData> spirits;
    private List<MenuElement> elements;
    private HeaderTitle header;
    private CloseBtn close;
    private int pad, leftW, rightX, rightW, rowH, gap, selected;
    private int closeIdx = -1;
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
        detailIndex = -1;
        pad = Math.max(6, Touch399s6b.dp(7));
        int modalW = Math.min(CFG.GAME_WIDTH - pad * 4,
                Math.max(Touch399s6b.dp(460), CFG.GAME_WIDTH * 68 / 100));
        int headerH = Math.max(CFG.TEXT_HEIGHT + CFG.PADDING * 3, Touch399s6b.dp(34));
        int closeH = Touch399s6b.dp(36);
        int safeTop = Math.max(pad, AdaptiveUi.bottom + pad);
        int desiredBodyH = Math.max(Touch399s6b.dp(240), CFG.GAME_HEIGHT * 72 / 100);
        int remaining = CFG.GAME_HEIGHT - safeTop - headerH - pad * 2;
        int maxBodyH = Math.max(Touch399s6b.dp(120), remaining);
        int modalH = Math.min(desiredBodyH, maxBodyH);
        // The nominal body floor can exceed the available space on short screens.
        modalH = Math.max(closeH + pad, Math.min(modalH, remaining));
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
        int closeW = Math.max(Math.min(modalW - pad * 2, Touch399s6b.dp(88)),
                Math.min(rightW, modalW - pad * 2));
        int closeX = Math.max(pad, modalW - pad - closeW);
        close = new CloseBtn(closeX, modalH - pad - closeH, closeW, closeH);
        closeIdx = elements.size();
        elements.add(close);
        header = new HeaderTitle(civ, headerH, list.size());
        initMenu(header, modalX, modalY, modalW, modalH, elements, true, true);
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
        return bonus.iTurnsLeft <= 0 || bonus.iTurnsLeft >= 9999
                ? "永久生效" : "剩余 " + bonus.iTurnsLeft + " 回合";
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
            count = size == 0 ? "暂无" : size + " 项生效";
        }

        @Override
        public void draw(SpriteBatch batch, int ox, int x, int y, int w, boolean active) {
            float saved = batch.getPackedColor();
            try {
                x += ox;
                int h = getHeight(), top = y - h;
                frame(batch, x, top, w, h, STEEL);
                Image flag = civ.getFlag();
                int flagW = 0;
                if (flag != null) {
                    int fh = Math.min(flag.getHeight(), h - pad);
                    flagW = flag.getWidth() * fh / Math.max(1, flag.getHeight());
                    batch.setColor(Color.WHITE);
                    flag.draw(batch, x + pad, top + (h - fh) / 2 - flag.getHeight(), flagW, fh);
                }
                int pillW = CFG.frontTextWidth(count) + pad * 2;
                int pillX = x + w - pad - pillW;
                int titleX = x + pad * 2 + flagW;
                text(batch, civ.getCivName() + " · 民族精神图鉴", titleX, top, pillX - titleX - pad,
                        h, GOLD, false);
                frame(batch, pillX, top + pad, pillW, h - 2 * pad, DARK);
                text(batch, count, pillX, top + pad, pillW, h - 2 * pad, PAPER, true);
            } finally {
                batch.setPackedColor(saved);
            }
        }
    }

    private final class SpiritRow extends MenuElement {
        private final SpiritPanel399s9 owner = SpiritPanel399s9.this;
        private final int index;
        SpiritRow(int index, int y, int w, int h) {
            this.index = index;
            this.setPosX(pad);
            this.setPosY(y);
            this.setWidth(w);
            this.setHeight(h);
            this.setVisible(true);
            this.setClickable(true);
        }
        @Override public int getPosX() { return pad; }
        @Override public int getPosY() { return pad + index * (rowH + gap); }
        @Override public int getWidth() { return leftW; }
        @Override public int getHeight() { return rowH; }

        boolean isRowInClip() {
            int y = owner.getMenuPosY() + getPosY();
            return y + rowH > owner.getPosY() + pad
                    && y < owner.getPosY() + owner.getHeight() - pad;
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

    private final class CloseBtn extends MenuElement {
        private final SpiritPanel399s9 owner = SpiritPanel399s9.this;
        private final int x, baseY, w, h;
        CloseBtn(int x, int y, int w, int h) {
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

        void drawButton(SpriteBatch batch, int x, int y) {
            float saved = batch.getPackedColor();
            try {
                frame(batch, x, y, w, h, COPPER);
                text(batch, "关闭", x, y, w, h, GOLD, true);
            } finally {
                batch.setPackedColor(saved);
            }
        }
    }

    @Override
    public void updateMenuElements_IsInView() {
        for (MenuElement element : elements) {
            element.setIsInView(element instanceof CloseBtn
                    || (element instanceof SpiritRow && ((SpiritRow) element).isRowInClip()));
        }
    }

    private void drawDetail(SpriteBatch batch, int x, int y, int h) {
        frame(batch, x, y, rightW, h, DARK);
        if (selected < 0) return;
        CivBonus_GameData bonus = spirits.get(selected);
        int size = Math.min(Touch399s6b.dp(64), rightW / 3);
        int lineH = CFG.TEXT_HEIGHT + gap;
        icon(batch, bonus, x + pad, y + pad, size, true);
        int tx = x + size + pad * 2, tw = x + rightW - pad - tx;
        text(batch, SpiritMenu382.caption(bonus), tx, y + pad, tw, lineH, GOLD, false);
        String duration = duration(bonus);
        int pillW = Math.min(tw, CFG.frontTextWidth(duration) + pad * 2);
        frame(batch, tx, y + pad + lineH, pillW, lineH, STEEL);
        text(batch, duration, tx, y + pad + lineH, pillW, lineH, PAPER, true);
        int lineY = y + Math.max(size, lineH * 2) + pad * 2, width = rightW - pad * 2;
        updateDetailLines(bonus, width);
        for (int i = 0; i < detailLines.size() && lineY + lineH <= y + h - pad; i++) {
            GameUiPolish399s9.drawBoundedText(batch, detailLines.get(i), x + pad, lineY,
                    width, lineH, detailColors.get(i), false);
            lineY += lineH;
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
        for (String raw : SpiritRules.detail(bonus).split("\n")) {
            String line = GameUiPolish399s9.normalizeGlyphs(raw.trim());
            Color color = line.startsWith("+") ? GREEN : line.startsWith("-") ? RED : PAPER;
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
                        if (row.isRowInClip()) row.drawRow(batch, clipX, getMenuPosY() + oy + row.getPosY());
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
            close.drawButton(batch, x + close.getPosX(), y + close.baseY);
        } finally {
            batch.setPackedColor(saved);
        }
    }

    @Override public void actionElement(int iID) {
        if (iID == closeIdx && closeIdx >= 0) actionClose();
        else if (iID >= 0 && iID < spirits.size()) selected = iID;
    }
    @Override public void actionClose() {
        setVisible(false);
        ModalGuard399s9.deactivate(this);
    }

    @Override public void onBackPressed() {
        actionClose();
    }
}
