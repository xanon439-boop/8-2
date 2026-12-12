package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.Collections;
import java.util.List;
import java.util.WeakHashMap;

public final class IntelPanel399s9 extends SliderMenu {
    private static final WeakHashMap<MenuManager, IntelPanel399s9> PANELS =
            new WeakHashMap<MenuManager, IntelPanel399s9>();
    private static final String[] METRICS = {"可用人力", "民工和军工", "现役陆军人数", "可用船坞"};
    private static final Color DIM = new Color(0f, 0f, 0f, 0.46f);
    private static final Color STEEL = new Color(0x141B22FF);
    private static final Color PLATE = new Color(0x1B242EFF);
    private static final Color BRASS = new Color(0xB89A62FF);
    private static final Color GOLD = new Color(0xE6C578FF);
    private static final Color IVORY = new Color(0.98f, 0.93f, 0.81f, 1f);
    private static final Color GREEN = new Color(0.49f, 0.79f, 0.55f, 1f);
    private static final Color AMBER = new Color(0.94f, 0.71f, 0.32f, 1f);
    private static final Color MUTED = new Color(0.68f, 0.71f, 0.73f, 1f);
    private static final Color CRIMSON = new Color(0x822D3BFF);
    private static final Color CRIMSON_DOWN = new Color(0x61202CFF);

    private HeaderTitle header;
    private CloseBtn close;
    private int lastW, lastH, lastTextH;
    private final String[] values = new String[METRICS.length];
    private int pad;
    private int footerY;
    private int footerH;
    private String footer;

    public static void open(SliderMenu source) {
        MenuManager manager = CFG.menuManager;
        if (CFG.game == null || manager == null || !DiplomaticIntel.sourceVisible(source)) {
            return;
        }
        int viewer = DiplomaticIntel.viewer();
        int target = CFG.getActiveCivInfo();
        if (!FrontlineRules.valid(target) || CFG.game.getCiv(target) == null) {
            return;
        }

        IntelPanel399s9 panel = PANELS.get(manager);
        if (panel == null) {
            panel = new IntelPanel399s9();
            PANELS.put(manager, panel);
        }
        if (panel.header == null || panel.lastW != CFG.GAME_WIDTH
                || panel.lastH != CFG.GAME_HEIGHT || panel.lastTextH != CFG.TEXT_HEIGHT) {
            panel.rebuild();
        }
        List<?> active = manager.getActiveMenu();
        if (active == null || !active.contains(panel)) {
            manager.pbufAddPanel(manager.getViewID(), panel);
        }
        panel.bind(viewer, target);
        active = manager.getActiveMenu();
        int index = active == null ? -1 : active.indexOf(panel);
        if (index >= 0) {
            manager.setOrderOfMenu(index);
        }
        panel.setVisible(true);
        ModalGuard399s9.activate(manager, panel, panel.header.getHeight());
    }

    public static boolean openForCiv(int target) {
        MenuManager manager = CFG.menuManager;
        if (CFG.game == null || manager == null || !FrontlineRules.valid(target)
                || CFG.game.getCiv(target) == null) {
            return false;
        }
        int viewer = DiplomaticIntel.viewer();

        IntelPanel399s9 panel = PANELS.get(manager);
        if (panel == null) {
            panel = new IntelPanel399s9();
            PANELS.put(manager, panel);
        }
        if (panel.header == null || panel.lastW != CFG.GAME_WIDTH
                || panel.lastH != CFG.GAME_HEIGHT || panel.lastTextH != CFG.TEXT_HEIGHT) {
            panel.rebuild();
        }
        List<?> active = manager.getActiveMenu();
        if (active == null || !active.contains(panel)) {
            manager.pbufAddPanel(manager.getViewID(), panel);
        }
        panel.bind(viewer, target);
        active = manager.getActiveMenu();
        int index = active == null ? -1 : active.indexOf(panel);
        if (index >= 0) {
            manager.setOrderOfMenu(index);
        }
        panel.setVisible(true);
        ModalGuard399s9.activate(manager, panel, panel.header.getHeight());
        return true;
    }

    static void hideIfOpen() {
        for (IntelPanel399s9 panel : PANELS.values()) {
            if (panel.getVisible()) {
                panel.actionClose();
            }
        }
    }

    private IntelPanel399s9() {
    }

    private void rebuild() {
        lastW = CFG.GAME_WIDTH;
        lastH = CFG.GAME_HEIGHT;
        lastTextH = CFG.TEXT_HEIGHT;
        pad = Math.max(1, CFG.PADDING);
        int modalW = Math.min(CFG.GAME_WIDTH - pad * 4,
                Math.max(Touch399s6b.dp(360), CFG.GAME_WIDTH * 54 / 100));
        int headerH = Math.max(CFG.TEXT_HEIGHT + CFG.PADDING * 3, Touch399s6b.dp(34));
        int modalH = Math.min(CFG.GAME_HEIGHT - headerH - pad * 4,
                Math.max(Touch399s6b.dp(220), CFG.GAME_HEIGHT * 58 / 100));
        int x = (CFG.GAME_WIDTH - modalW) / 2;
        int y = (CFG.GAME_HEIGHT - modalH + headerH) / 2;

        header = new HeaderTitle(headerH);
        int closeW = Math.min(modalW - pad * 2, Touch399s6b.dp(124));
        footerH = Math.max(CFG.TEXT_HEIGHT + pad * 2, Touch399s6b.dp(32));
        int minCardH = Math.round(CFG.TEXT_HEIGHT * 0.8f) + Touch399s6b.dp(4)
                + CFG.TEXT_HEIGHT + 2 * pad;
        int closeH = Math.max(Touch399s6b.dp(36),
                Math.min(Touch399s6b.dp(40), modalH - footerH - 5 * pad - 2 * minCardH));
        close = new CloseBtn((modalW - closeW) / 2, modalH - pad - closeH, closeW, closeH);
        footerY = close.getPosY() - pad - footerH;
        initMenu(header, x, y, modalW, modalH,
                Collections.<MenuElement>singletonList(close), false, true);
    }

    private void bind(int viewer, int target) {
        long[] snapshot = DiplomaticIntel.snapshot(viewer, target);
        boolean exact = DiplomaticIntel.exact(viewer, target);
        int observedTurn = DiplomaticIntel.observedTurn(target);
        int currentTurn = Game_Calendar.currentTurn();
        int evalTurn = exact || observedTurn < 0 ? currentTurn : observedTurn;
        boolean hasData = false;
        for (int i = 0; i < values.length; i++) {
            long value = snapshot == null || i >= snapshot.length ? -1 : snapshot[i];
            if (value < 0) {
                values[i] = "未知";
            } else {
                hasData = true;
                values[i] = (exact ? "" : "约 ")
                        + DiplomaticIntel.metric(value, exact, viewer, target, evalTurn, i, false);
            }
        }

        header.civ = CFG.game.getCiv(target);
        if (!hasData) {
            header.status = "暂无可靠情报";
            header.statusColor = MUTED;
            footer = "尚未采集到可靠情报，请等待回合推进或提升情报覆盖。";
        } else if (exact) {
            header.status = "实际数据";
            header.statusColor = GREEN;
            footer = (viewer == target ? "本国实时统计数据" : "他国精确情报")
                    + " · 工厂按控制地原有厂数统计，含闲置与受损工厂。";
        } else {
            header.status = "误差 +-20% · 第" + evalTurn + "回合";
            header.statusColor = AMBER;
            footer = "估算误差 +-20% · 工厂按控制地原有厂数统计（含闲置与受损）"
                    + (observedTurn < 0 ? " · 待更新" : (" · 第 " + observedTurn + " 回合"
                    + (observedTurn < currentTurn ? " · 旧情报" : "")));
        }
    }

    @Override
    protected void draw(SpriteBatch batch, int ox, int oy, boolean active) {
        float saved = batch.getPackedColor();
        try {
            int x = getPosX() + ox;
            int y = getPosY() + oy;
            int w = getWidth();
            AdaptiveUi$Theme.rect(batch, 0, 0, CFG.GAME_WIDTH, CFG.GAME_HEIGHT, DIM);
            plate(batch, x, y, w, getHeight(), STEEL, BRASS);
            header.draw(batch, ox, getPosX(), y, w, active);

            int gridW = w - pad * 3;
            int gridH = footerY - pad * 3;
            int leftW = gridW / 2;
            int topH = gridH / 2;
            for (int i = 0; i < METRICS.length; i++) {
                boolean left = i % 2 == 0;
                boolean top = i < 2;
                int cardX = x + pad + (left ? 0 : leftW + pad);
                int cardY = y + pad + (top ? 0 : topH + pad);
                int cardW = left ? leftW : gridW - leftW;
                int cardH = top ? topH : gridH - topH;
                plate(batch, cardX, cardY, cardW, cardH, PLATE, BRASS);
                float labelScale = 0.8f;
                int labelH = Math.round(CFG.TEXT_HEIGHT * labelScale) + Touch399s6b.dp(4);
                int bandH = Math.min(cardH, pad + labelH);
                if (bandH <= 12 || !GameUiPolish399s9.drawDeskCardHeaderPlate(batch, cardX, cardY, cardW, bandH)) {
                    AdaptiveUi$Theme.rect(batch, cardX, cardY, cardW, Math.max(1, pad / 3), BRASS);
                }
                int textW = cardW - pad * 2;
                String label = UiLayout.fit(METRICS[i], textW, labelScale);
                UiLayout.label(batch, label, cardX + pad, cardY + pad, BRASS, labelScale);
                int valTop = cardY + pad + labelH;
                int valH = Math.max(1, cardY + cardH - pad - valTop);
                if (textW > 0 && valTop < cardY + cardH - pad) {
                    String value = GameUiPolish399s9.normalizeGlyphs(values[i]);
                    float wantValScale = Math.min(1f, textW / (float) Math.max(1, CFG.frontTextWidth(value)));
                    float valScale = Math.min(wantValScale, valH / (float) Math.max(1, CFG.TEXT_HEIGHT));
                    value = UiLayout.fit(value, textW, valScale);
                    int valueW = Math.round(CFG.frontTextWidth(value) * valScale);
                    int valueH = Math.round(CFG.TEXT_HEIGHT * valScale);
                    UiLayout.label(batch, value, cardX + pad + (textW - valueW) / 2,
                            valTop + (valH - valueH) / 2, IVORY, valScale);
                }
            }

            int bannerW = w - pad * 2;
            plate(batch, x + pad, y + footerY, bannerW, footerH, PLATE, BRASS);
            bounded(batch, footer, x + pad * 2, y + footerY, bannerW - pad * 2, footerH, MUTED, true);
            close.setIsInView(true);
            close.draw(batch, x, y, active, false);
        } finally {
            batch.setPackedColor(saved);
        }
    }

    private static void plate(SpriteBatch batch, int x, int y, int w, int h, Color fill, Color edge) {
        AdaptiveUi$Theme.rect(batch, x, y, w, h, edge);
        AdaptiveUi$Theme.rect(batch, x + 1, y + 1, w - 2, h - 2, fill);
    }

    private static void bounded(SpriteBatch batch, String text, int x, int y, int w, int h,
            Color color, boolean center) {
        GameUiPolish399s9.drawBoundedText(batch, GameUiPolish399s9.normalizeGlyphs(text),
                x, y, w, h, color, center);
    }

    @Override
    protected void actionElement(int index) {
        actionClose();
    }

    @Override
    protected void actionClose() {
        setVisible(false);
        ModalGuard399s9.deactivate(this);
    }

    @Override
    public void onBackPressed() {
        actionClose();
    }

    private static final class HeaderTitle extends SliderMenuTitle {
        private Civilization civ;
        private String status;
        private Color statusColor;

        private HeaderTitle(int height) {
            super("", height, false, false);
        }

        @Override
        protected void draw(SpriteBatch batch, int ox, int x, int y, int w, boolean active) {
            float saved = batch.getPackedColor();
            try {
                if (civ == null) {
                    return;
                }
                x += ox;
                int h = getHeight();
                int top = y - h;
                int pad = Math.max(Touch399s6b.dp(8), CFG.PADDING);
                String statusText = GameUiPolish399s9.normalizeGlyphs(status);
                int minTitleW = Math.min(Math.max(40, w * 40 / 100), Math.max(0, w - pad * 2));
                int rawBadgeW = CFG.frontTextWidth(statusText) + pad * 2;
                int badgeCap = w / 3;
                int badgeW = Math.min(rawBadgeW, Math.max(0, Math.min(badgeCap, w - pad * 3 - minTitleW)));
                int badgeSpace = badgeW >= 16 ? badgeW + pad : 0;
                int maxFlagW = Math.max(0, w - pad * 3 - badgeSpace - minTitleW);

                if (!GameUiPolish399s9.drawDeskHeaderPlate(batch, x, top, w, h)) {
                    plate(batch, x, top, w, h, PLATE, BRASS);
                }
                int contentH = h - pad * 2;
                int titleX = x + pad;
                if (civ.getFlag() != null && contentH > 0) {
                    int flagH = Math.min(Touch399s6b.dp(20), contentH);
                    int rawFlagW = flagH * 3 / 2;
                    int flagW = Math.min(rawFlagW, Math.min(maxFlagW, Math.max(24, w / 5)));
                    if (flagW >= 10) {
                        batch.setColor(Color.WHITE);
                        civ.getFlag().draw(batch, titleX, top + (h - flagH) / 2 - civ.getFlag().getHeight(),
                                flagW, flagH);
                        titleX += flagW + pad;
                    }
                }
                int titleW = Math.max(0, x + w - pad - badgeSpace - titleX);
                bounded(batch, civ.getCivName() + " · 国力情报评估",
                        titleX, top + pad, titleW, contentH, IVORY, false);
                if (badgeW >= 16) {
                    int badgeX = x + w - pad - badgeW;
                    plate(batch, badgeX, top + pad, badgeW, contentH, STEEL, statusColor);
                    bounded(batch, status, badgeX + pad / 2, top + pad, badgeW - pad, contentH, statusColor, true);
                }
            } finally {
                batch.setPackedColor(saved);
            }
        }
    }

    private static final class CloseBtn extends MenuElement {
        private CloseBtn(int x, int y, int w, int h) {
            setPosX(x);
            setPosY(y);
            setWidth(w);
            setHeight(h);
            setVisible(true);
            setClickable(true);
            setIsInView(true);
        }

        @Override
        protected void draw(SpriteBatch batch, int ox, int oy, boolean active, boolean scrollable) {
            float saved = batch.getPackedColor();
            try {
                int x = ox + getPosX();
                int y = oy + getPosY();
                int w = getWidth();
                int h = getHeight();
                if (!GameUiPolish399s9.drawHoi4CloseButton(batch, x, y, w, h, active)) {
                    plate(batch, x, y, w, h, getIsHovered() ? CRIMSON_DOWN : CRIMSON, BRASS);
                }
                bounded(batch, "关闭", x, y, w, h, IVORY, true);
            } finally {
                batch.setPackedColor(saved);
            }
        }
    }
}
