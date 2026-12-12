package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.scenes.scene2d.utils.ScissorStack;
import java.util.ArrayList;
import java.util.List;
import java.util.WeakHashMap;

public final class PartyPanel399s9 extends SliderMenu {
    private static final WeakHashMap<MenuManager, PartyPanel399s9> PANELS = new WeakHashMap<>();
    private static final Color DIM = new Color(0f, 0f, 0f, .45f);
    private static final Color BLACK = new Color(0x101419FF);
    private static final Color STEEL = new Color(0x1B242EFF);
    private static final Color HOVER = new Color(0x293440FF);
    private static final Color BRASS = new Color(0xB89A62FF);
    private static final Color GOLD = new Color(0xE6C578FF);
    private static final Color IVORY = new Color(0xF1EEE6FF);
    private static final Color CRIMSON = new Color(0x822D3BFF);
    private static final Color CRIMSON_DOWN = new Color(0x61202CFF);
    private static final Color MUTED = new Color(.68f, .73f, .75f, 1f);

    private PartyPolitics$State state;
    private Civilization civilization;
    private int civId;
    private boolean own;
    private int turn;
    private int ruling;
    private int leading;
    private int[] shares;
    private int pad;
    private int rightX;
    private int rightWidth;
    private int contentHeight;
    private HeaderTitle header;
    private List<MenuElement> elements = new ArrayList<>();
    private int selected;
    private boolean measuringRows;
    private int detailScroll = 0;
    private int detailClipX, detailClipY, detailClipW, detailClipH, detailLineStep;
    private int dragPointer = -1;
    private int dragLastY, dragAccumY;
    private int maxDetailScroll;
    private int maxVisibleLines;
    private int footerY;
    private int detailControlsY;
    private boolean compactHeader;
    private boolean pagerInFooter;
    private String standing;
    private String schedule;
    private String stability;
    private int detailCivId, detailIndex = -1, detailWidth, detailTextHeight;
    private List<String> driftLines, historyLines;

    public static void open(Game game, int civId) {
        MenuManager manager = CFG.menuManager;
        if (game == null || manager == null) {
            return;
        }
        PartyPolitics$State state = PartyPolitics.state(civId);
        if (state == null || state.parties == null || state.parties.length == 0
                || game.getCiv(civId) == null) {
            return;
        }
        PartyPanel399s9 panel = PANELS.get(manager);
        if (panel == null) {
            panel = new PartyPanel399s9();
            PANELS.put(manager, panel);
        }
        List<?> active = manager.getActiveMenu();
        if (active == null || !active.contains(panel)) {
            manager.pbufAddPanel(manager.getViewID(), panel);
        }
        panel.bind(game, civId, state);
        active = manager.getActiveMenu();
        int index = active == null ? -1 : active.indexOf(panel);
        if (index >= 0) {
            manager.setOrderOfMenu(index);
        }
        ModalGuard399s9.activate(manager, panel, panel.header.getHeight());
    }

    static void hideIfOpen() {
        for (PartyPanel399s9 panel : PANELS.values()) {
            if (panel.getVisible()) {
                panel.actionClose();
            }
        }
    }

    private PartyPanel399s9() {
    }

    private void bind(Game game, int civId, PartyPolitics$State state) {
        resetDetailDrag();
        detailClipH = 0;
        detailIndex = -1;
        detailScroll = 0;
        maxDetailScroll = 0;
        this.state = state;
        this.civId = civId;
        civilization = game.getCiv(civId);
        own = civId == FrontRoster.country();
        turn = Game_Calendar.currentTurn();
        ruling = PartyPolitics.incumbent(state);
        leading = PartyPolitics.winner(state);
        selected = ruling >= 0 && ruling < state.parties.length ? ruling : 0;
        shares = PartyChart.displayShares(civId, state);
        standing = PartyElections.standing(state);
        schedule = PartyElections.schedule(game, civId, state);
        stability = own ? PartyGovernment.stabilitySummary(civilization, state) : "";

        pad = Touch399s6b.dp(8);
        int width = Math.min(Touch399s6b.dp(820), CFG.GAME_WIDTH - 2 * pad);
        int topSafe = Math.max(pad, AdaptiveUi.bottom + pad);
        int botSafe = pad;
        int safeHeight = CFG.GAME_HEIGHT - topSafe - botSafe;
        int height = Math.min(safeHeight,
                Math.max(Touch399s6b.dp(480), CFG.GAME_HEIGHT * 86 / 100));
        header = new HeaderTitle(civilization, own, Touch399s6b.dp(34));
        contentHeight = height - header.getHeight();
        rightX = width * 38 / 100 + pad;
        rightWidth = width - rightX - 2 * pad;
        elements = new ArrayList<>();
        int rowHeight = Touch399s6b.dp(48);
        for (int i = 0; i < state.parties.length; i++) {
            elements.add(new PartyRow(this, i, pad + i * (rowHeight + pad), rowHeight));
        }
        int leftWidth = rightX - 3 * pad;
        int line = detailLineHeight();
        int inset = Math.max(1, pad / 2);
        int fiveLineBudget = 6 * line + pad + 5 * inset;
        int compactSummaryH = summaryLineCount() * Math.min(line, Touch399s6b.dp(16));
        int buttonFloor = Touch399s6b.dp(36);
        int buttonTarget = Touch399s6b.dp(40);
        int buttonBudget = contentHeight - pad - fiveLineBudget - compactSummaryH;
        pagerInFooter = own && buttonBudget < 2 * buttonFloor;
        if (own && !pagerInFooter) {
            buttonBudget /= 2;
        }
        int buttonHeight = Math.max(buttonFloor, Math.min(buttonTarget, buttonBudget));
        footerY = contentHeight - pad - buttonHeight;
        detailControlsY = pagerInFooter ? footerY : footerY - buttonHeight;
        compactHeader = (own ? detailControlsY : footerY) < fiveLineBudget
                + summaryLineCount() * line + pieSize(leftWidth);
        if (own) {
            int controlWidth = Math.min(buttonTarget, (leftWidth - 3 * inset) / 4);
            int footerX = pad;
            int footerWidth = leftWidth;
            if (pagerInFooter) {
                footerX += 2 * (controlWidth + inset);
                footerWidth -= 2 * (controlWidth + inset);
            }
            int decisionWidth = (footerWidth - inset) * 2 / 3;
            elements.add(new FixedBtn(this, "打开该党决议 >", footerX, footerY,
                    decisionWidth, buttonHeight, true));
            elements.add(new FixedBtn(this, "关闭", footerX + decisionWidth + inset, footerY,
                    footerWidth - decisionWidth - inset, buttonHeight, false));
            elements.add(new FixedBtn(this, "<", pad, detailControlsY,
                    controlWidth, buttonHeight, true));
            elements.add(new FixedBtn(this, ">", pad + controlWidth + inset, detailControlsY,
                    controlWidth, buttonHeight, true));
        } else {
            elements.add(new FixedBtn(this, "关闭", pad, footerY, leftWidth, buttonHeight, false));
        }
        // initMenu measures the full list before rows report clipped touch bounds.
        measuringRows = true;
        initMenu(header, (CFG.GAME_WIDTH - width) / 2,
                topSafe + (safeHeight - height) / 2 + header.getHeight(),
                width, contentHeight, elements, true, true);
        measuringRows = false;
        setVisible(true);
        updateMenuElements_IsInView();
    }

    @Override
    protected void actionElement(int index) {
        if (state == null || state.parties == null || index < 0 || index >= elements.size()) {
            return;
        }
        if (index < state.parties.length) {
            if (((PartyRow) elements.get(index)).hasClickableSlice() && selected != index) {
                resetDetailDrag();
                selected = index;
                detailScroll = 0;
                maxDetailScroll = 0;
            }
            return;
        }
        if (own && index >= state.parties.length + 2) {
            int delta = index == state.parties.length + 2 ? -maxVisibleLines : maxVisibleLines;
            detailScroll = Math.max(0, Math.min(maxDetailScroll, detailScroll + delta));
            return;
        }
        actionClose();
        if (own && index == state.parties.length && selected >= 0 && selected < state.parties.length) {
            PartyDecisions.openParty(state.parties[selected]);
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
                int next = Math.max(0, Math.min(maxDetailScroll, detailScroll + lines));
                if (next != detailScroll) {
                    detailScroll = next;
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

    @Override
    protected void actionClose() {
        resetDetailDrag();
        setVisible(false);
        ModalGuard399s9.deactivate(this);
    }

    @Override
    public void onBackPressed() {
        actionClose();
    }

    @Override
    protected void updateMenuElements_IsInView() {
        for (int i = 0; i < elements.size(); i++) {
            MenuElement e = elements.get(i);
            if (e instanceof FixedBtn) {
                boolean visible = i < state.parties.length + 2 || maxDetailScroll > 0;
                e.setVisible(visible);
                e.setIsInView(visible);
            } else if (e instanceof PartyRow) {
                PartyRow row = (PartyRow) e;
                row.setIsInView(row.getHeight() > 0);
                row.setClickable(row.hasClickableSlice());
            } else {
                e.setIsInView(false);
            }
        }
    }

    @Override
    protected void draw(SpriteBatch batch, int ox, int oy, boolean active) {
        updateMenuElements_IsInView();
        float saved = batch.getPackedColor();
        try {
            int x = ox + getPosX();
            int y = oy + getPosY();
            int width = getWidth();
            int height = getHeight();
            int titleY = y - header.getHeight();
            AdaptiveUi$Theme.rect(batch, 0, 0, CFG.GAME_WIDTH, CFG.GAME_HEIGHT, DIM);
            AdaptiveUi$Theme.rect(batch, x, titleY, width, height + header.getHeight(), BRASS);
            AdaptiveUi$Theme.rect(batch, x + 1, y, width - 2, height - 1, BLACK);
            header.draw(batch, 0, x, y, width, active);
            AdaptiveUi$Theme.rect(batch, x + rightX - pad, y + pad, 1, height - 2 * pad, BRASS);
            int inset = Math.max(1, pad / 2);
            drawLeft(batch, x + pad, y + pad, y + footerY - inset, y + detailControlsY - inset);
            updateMenuElements_IsInView();

            int clipX = x + rightX;
            int clipY = y + pad;
            int clipHeight = height - 2 * pad;
            batch.flush();
            if (ScissorStack.pushGame(new Rectangle(clipX,
                    CFG.GAME_HEIGHT - clipY - clipHeight, width - rightX - pad, clipHeight))) {
                try {
                    for (int i = 0; i < state.parties.length; i++) {
                        PartyRow row = (PartyRow) elements.get(i);
                        if (row.getIsInView()) {
                            row.draw(batch, ox + getMenuPosX(), oy + getMenuPosY(), active, true);
                        }
                    }
                    int rowsHeight = state.parties.length * (Touch399s6b.dp(48) + pad) - pad;
                    if (rowsHeight > clipHeight) {
                        int thumb = Math.max(pad, clipHeight * clipHeight / rowsHeight);
                        int offset = Math.max(0, getPosY() - getMenuPosY());
                        int travel = Math.min(clipHeight - thumb,
                                offset * (clipHeight - thumb) / (rowsHeight - clipHeight));
                        int barX = x + width - pad - Touch399s6b.dp(3);
                        AdaptiveUi$Theme.rect(batch, barX, clipY, Touch399s6b.dp(2), clipHeight, BRASS);
                        AdaptiveUi$Theme.rect(batch, barX, clipY + travel, Touch399s6b.dp(2), thumb, GOLD);
                    }
                } finally {
                    try {
                        batch.flush();
                    } finally {
                        ScissorStack.popScissors();
                    }
                }
            }
            for (int i = state.parties.length; i < elements.size(); i++) {
                MenuElement button = elements.get(i);
                if (button.getIsInView()) {
                    button.draw(batch, ox + getMenuPosX(), oy + getMenuPosY(), active, false);
                }
            }
        } finally {
            batch.setPackedColor(saved);
        }
    }

    private int detailLineHeight() {
        return Math.max(CFG.TEXT_HEIGHT, Touch399s6b.dp(14));
    }

    private int summaryLineCount() {
        return (ruling >= 0 && ruling < state.parties.length ? 3 : 2) + (own ? 1 : 0);
    }

    private int pieSize(int width) {
        return Math.min(width * 38 / 100, contentHeight * 26 / 100);
    }

    private void drawLeft(SpriteBatch batch, int x, int y, int bottom, int controlsY) {
        float saved = batch.getPackedColor();
        try {
            detailClipH = 0;
            int width = rightX - 3 * pad;
            int line = detailLineHeight();
            int inset = Math.max(1, pad / 2);
            int summaryLines = summaryLineCount();
            int detailBottom = own ? controlsY : bottom;
            int summaryLine = line;
            int size = pieSize(width);
            int summaryX = x;
            int summaryY = y + size + inset;
            int chartX = x + (width - size) / 2;
            int chartY = y;
            if (compactHeader) {
                int detailRows = own ? 6 : 2;
                int headerBudget = detailBottom - y - detailRows * line - 3 * inset;
                summaryLine = Math.min(line, Math.max(1, headerBudget / summaryLines));
                int summaryHeight = summaryLines * summaryLine;
                size = Math.min(size, summaryHeight);
                chartX = x;
                chartY = y + (summaryHeight - size) / 2;
                summaryX = x + size + inset;
                summaryY = y;
            }
            Texture chart = PartyChart.texture(batch, state, shares);
            if (chart != null && size > 0) {
                batch.setColor(Color.WHITE);
                batch.draw(chart, chartX, -(chartY + size), size, size);
            }
            int summaryWidth = x + width - summaryX;
            y = summaryY;
            if (ruling >= 0 && ruling < state.parties.length) {
                if (summaryLine > 4) {
                    AdaptiveUi$Theme.rect(batch, summaryX, y + 2, inset, summaryLine - 4, partyColor(ruling));
                }
                label(batch, PartyPolitics.displayName(state, ruling) + " · "
                        + PartyChart.familyName(civilization, state, ruling), summaryX + pad, y,
                        summaryWidth - pad, summaryLine, GOLD);
                y += summaryLine;
            }
            label(batch, standing, summaryX, y, summaryWidth, summaryLine, Color.WHITE);
            y += summaryLine;
            label(batch, schedule, summaryX, y, summaryWidth, summaryLine, MUTED);
            y += summaryLine;
            if (own) {
                label(batch, stability, summaryX, y, summaryWidth, summaryLine, MUTED);
                y += summaryLine;
            }
            y += inset;
            int textWidth = width - 2 * pad;
            int totalLines = 0;
            if (own) {
                updateDetailLines(textWidth);
                totalLines = driftLines.size() + historyLines.size();
            }
            int linesWithoutControls = Math.max(0, (bottom - y - 2 * inset) / line - 1);
            if (totalLines > linesWithoutControls) {
                bottom = controlsY;
            }
            maxVisibleLines = Math.max(0, (bottom - y - 2 * inset) / line - 1);
            maxDetailScroll = maxVisibleLines > 0 ? Math.max(0, totalLines - maxVisibleLines) : 0;
            detailScroll = Math.min(detailScroll, maxDetailScroll);
            int available = bottom - y;
            if (available < line + 2 * inset) {
                return;
            }
            AdaptiveUi$Theme.rect(batch, x, y, width, available, BRASS);
            AdaptiveUi$Theme.rect(batch, x + 1, y + 1, width - 2, available - 2, STEEL);
            int textX = x + pad;
            y += inset;
            if (!GameUiPolish399s9.drawDeskCardHeaderPlate(batch, x + 1, y, width - 2, line)) {
                AdaptiveUi$Theme.rect(batch, x + 1, y, width - 2, line, STEEL);
            }
            label(batch, leaderName(selected), textX, y, textWidth, line, GOLD);
            y += line;
            if (own) {
                int end = Math.min(totalLines, detailScroll + maxVisibleLines);
                if (maxDetailScroll > 0) {
                    int trackH = maxVisibleLines * line;
                    int thumbH = Math.min(trackH, Math.max(pad, trackH * maxVisibleLines / totalLines));
                    int thumbY = y + (trackH - thumbH) * detailScroll / maxDetailScroll;
                    int barX = x + width - inset;
                    int barW = Math.max(1, Touch399s6b.dp(2));
                    AdaptiveUi$Theme.rect(batch, barX, y, barW, trackH, BLACK);
                    AdaptiveUi$Theme.rect(batch, barX, thumbY, barW, thumbH, GOLD);
                }
                if (end > detailScroll && textWidth > 0) {
                    batch.flush();
                    int clipH = (end - detailScroll) * line;
                    if (ScissorStack.pushGame(new Rectangle(textX, CFG.GAME_HEIGHT - y - clipH,
                            textWidth, clipH))) {
                        detailClipX = textX;
                        detailClipY = y;
                        detailClipW = textWidth;
                        detailClipH = clipH;
                        detailLineStep = line;
                        try {
                            for (int i = detailScroll; i < end; i++) {
                                String text = i < driftLines.size() ? driftLines.get(i)
                                        : historyLines.get(i - driftLines.size());
                                label(batch, text, textX, y, textWidth, line, MUTED);
                                y += line;
                            }
                        } finally {
                            try {
                                batch.flush();
                            } finally {
                                ScissorStack.popScissors();
                            }
                        }
                    }
                }
            } else if (y + line <= bottom - inset) {
                label(batch, "他国政党支持度为估计值", textX, y, textWidth, line, MUTED);
            }
        } finally {
            batch.setPackedColor(saved);
        }
    }

    private String leaderName(int index) {
        LeaderOfCiv_GameData leader = state.leader(index);
        return leader == null ? "" : leader.getName();
    }

    private Color partyColor(int index) {
        int[] rgb = PartyModels399s6.colors(state, index);
        if (rgb == null || rgb.length < 3) {
            return GOLD;
        }
        return new Color(rgb[0] / 255f, rgb[1] / 255f, rgb[2] / 255f, 1f);
    }

    private static void label(SpriteBatch batch, String text, int x, int y, int w, int h, Color color) {
        if (text != null && !text.isEmpty() && w > 0 && h > 0) {
            GameUiPolish399s9.drawBoundedText(batch, GameUiPolish399s9.normalizeGlyphs(text),
                    x, y, w, h, color, false);
        }
    }

    private void updateDetailLines(int width) {
        if (detailCivId == civId && detailIndex == selected && detailWidth == width
                && detailTextHeight == CFG.TEXT_HEIGHT) {
            return;
        }
        driftLines = wrapDetail(PartyDrift.details(civilization, civId, state, selected), width);
        historyLines = wrapDetail(PartyHistory.detail(state, selected, turn), width);
        detailCivId = civId;
        detailIndex = selected;
        detailWidth = width;
        detailTextHeight = CFG.TEXT_HEIGHT;
    }

    private static List<String> wrapDetail(String text, int width) {
        List<String> lines = new ArrayList<>();
        if (text == null || width <= 0) {
            return lines;
        }
        String remaining = GameUiPolish399s9.normalizeGlyphs(text).trim();
        while (!remaining.isEmpty()) {
            int newline = remaining.indexOf('\n');
            int limit = newline < 0 ? remaining.length() : newline;
            int end = 0;
            while (end < limit) {
                int next = end + Character.charCount(remaining.codePointAt(end));
                if (CFG.frontTextWidth(remaining.substring(0, next)) > width) {
                    break;
                }
                end = next;
            }
            if (end == 0 && limit > 0) {
                end = Character.charCount(remaining.codePointAt(0));
            } else if (end < limit) {
                int space = remaining.lastIndexOf(' ', end);
                if (space > 0) {
                    end = space;
                }
            }
            lines.add(remaining.substring(0, end));
            remaining = remaining.substring(end == limit && newline >= 0 ? end + 1 : end).trim();
        }
        return lines;
    }

    private static final class HeaderTitle extends SliderMenuTitle {
        private final Civilization civilization;
        private final boolean own;

        private HeaderTitle(Civilization civilization, boolean own, int height) {
            super(civilization == null ? "" : civilization.getCivName() + " · 政党与内阁", height, false, false);
            this.civilization = civilization;
            this.own = own;
        }

        @Override
        protected void draw(SpriteBatch batch, int ox, int x, int y, int w, boolean active) {
            float saved = batch.getPackedColor();
            try {
                if (civilization == null) {
                    return;
                }
                int h = getHeight();
                int top = y - h;
                x += ox;
                int pad = Math.max(8, Touch399s6b.dp(8));
                int minTitleW = Math.min(Math.max(40, w * 40 / 100), Math.max(0, w - pad * 2));
                int rawBadgeW = Touch399s6b.dp(52);
                int badgeCap = w / 3;
                int badgeW = Math.min(rawBadgeW, Math.max(0, Math.min(badgeCap, w - pad * 3 - minTitleW)));
                int badgeSpace = badgeW >= 16 ? badgeW + pad : 0;
                int maxFlagW = Math.max(0, w - pad * 3 - badgeSpace - minTitleW);

                if (!GameUiPolish399s9.drawDeskHeaderPlate(batch, x, top, w, h)) {
                    AdaptiveUi$Theme.rect(batch, x + 1, top + 1, w - 2, h - 2, STEEL);
                }
                int contentH = h - pad * 2;
                int titleX = x + pad;
                if (civilization.getFlag() != null && contentH > 0) {
                    int flagH = Math.min(Touch399s6b.dp(20), contentH);
                    int rawFlagW = flagH * 3 / 2;
                    int flagW = Math.min(rawFlagW, Math.min(maxFlagW, Math.max(24, w / 5)));
                    if (flagW >= 10) {
                        batch.setColor(Color.WHITE);
                        civilization.getFlag().draw(batch, titleX, top + (h - flagH) / 2 - civilization.getFlag().getHeight(),
                                flagW, flagH);
                        titleX += flagW + pad;
                    }
                }
                int titleW = Math.max(0, x + w - pad - badgeSpace - titleX);
                label(batch, getText(), titleX, top + pad, titleW, contentH, GOLD);
                if (badgeW >= 16) {
                    int badgeX = x + w - pad - badgeW;
                    AdaptiveUi$Theme.rect(batch, badgeX, top + pad, badgeW, contentH, BLACK);
                    GameUiPolish399s9.drawBoundedText(batch, own ? "本国" : "他国", badgeX, top + pad,
                            badgeW, contentH, own ? GOLD : MUTED, true);
                }
            } finally {
                batch.setPackedColor(saved);
            }
        }
    }

    private static final class FixedBtn extends MenuElement {
        private final PartyPanel399s9 owner;
        private final String text;
        private final int baseY;
        private final boolean primary;

        private FixedBtn(PartyPanel399s9 owner, String text, int x, int y, int width, int height,
                         boolean primary) {
            this.owner = owner;
            this.text = text;
            this.primary = primary;
            baseY = y;
            setPosX(x);
            setPosY(y);
            setWidth(width);
            setHeight(height);
            setVisible(true);
            setClickable(true);
        }

        @Override
        public int getPosY() {
            return baseY + (owner.getPosY() - owner.getMenuPosY());
        }

        @Override
        protected void draw(SpriteBatch batch, int ox, int oy, boolean active, boolean scrollable) {
            float saved = batch.getPackedColor();
            try {
                int x = ox + getPosX();
                int y = oy + getPosY();
                int w = getWidth();
                int h = getHeight();
                boolean close = !primary && "关闭".equals(text);
                boolean painted = close
                        ? GameUiPolish399s9.drawHoi4CloseButton(batch, x, y, w, h, active)
                        : GameUiPolish399s9.drawHoi4SteelButton(batch, x, y, w, h, active,
                                getIsHovered(), getClickable());
                if (!painted) {
                    boolean hovered = active && getIsHovered();
                    Color fill = close ? (hovered ? CRIMSON_DOWN : CRIMSON) : (hovered ? HOVER : STEEL);
                    AdaptiveUi$Theme.rect(batch, x, y, w, h, primary ? GOLD : BRASS);
                    AdaptiveUi$Theme.rect(batch, x + 1, y + 1, w - 2, h - 2, fill);
                }
                GameUiPolish399s9.drawBoundedText(batch, text, x, y, w, h, close ? IVORY : GOLD, true);
            } finally {
                batch.setPackedColor(saved);
            }
        }
    }

    private static final class PartyRow extends MenuElement {
        private final PartyPanel399s9 owner;
        private final int index;
        private final Color color;
        private final int rowY, rowHeight;

        private PartyRow(PartyPanel399s9 owner, int index, int y, int height) {
            this.owner = owner;
            this.index = index;
            color = owner.partyColor(index);
            rowY = y;
            rowHeight = height;
            setPosX(owner.rightX);
            setPosY(y);
            setWidth(owner.rightWidth);
            setHeight(height);
            setVisible(true);
            setClickable(true);
        }

        @Override
        public int getPosY() {
            int listTop = owner.getPosY() - owner.getMenuPosY() + owner.pad;
            return Math.max(rowY, listTop);
        }

        @Override
        public int getHeight() {
            if (owner.measuringRows) return rowHeight + owner.pad;
            int listBottom = owner.getPosY() - owner.getMenuPosY() + owner.getHeight() - owner.pad;
            return Math.max(0, Math.min(rowY + rowHeight, listBottom) - getPosY());
        }

        boolean hasClickableSlice() {
            return getHeight() >= Touch399s6b.dp(16);
        }

        @Override
        protected void draw(SpriteBatch batch, int ox, int oy, boolean active, boolean scrollable) {
            float saved = batch.getPackedColor();
            try {
                int x = ox + getPosX();
                int y = oy + rowY;
                int w = getWidth();
                int h = rowHeight;
                int pad = owner.pad;
                int share = owner.shares[index];
                int stripe = 4;
                int textX = x + stripe + pad;
                int textWidth = w - stripe - 2 * pad;
                int line = h / 3;
                boolean selected = owner.selected == index;
                AdaptiveUi$Theme.rect(batch, x, y, w, h, selected ? GOLD : BRASS);
                AdaptiveUi$Theme.rect(batch, x + 1, y + 1, w - 2, h - 2,
                        active && getIsHovered() ? HOVER : STEEL);
                AdaptiveUi$Theme.rect(batch, x + 1, y + 1, stripe, h - 2, color);

                String status = PartyPolitics.banned(owner.state, index) ? "取缔"
                        : index == owner.ruling ? "执政" : index == owner.leading ? "领先" : "";
                int badgeWidth = status.isEmpty() ? 0 : Touch399s6b.dp(32);
                int shareWidth = Touch399s6b.dp(44);
                int badgeX = x + w - pad - badgeWidth;
                int shareX = badgeX - shareWidth;
                label(batch, PartyPolitics.displayName(owner.state, index) + " · "
                        + PartyChart.familyName(owner.civilization, owner.state, index),
                        textX, y + 1, shareX - textX - pad / 2, line, Color.WHITE);
                GameUiPolish399s9.drawBoundedText(batch, PartyPolitics.percent(share), shareX, y + 1,
                        shareWidth, line, GOLD, true);
                if (badgeWidth > 0) {
                    AdaptiveUi$Theme.rect(batch, badgeX, y + 2, badgeWidth, line - 2, BLACK);
                    GameUiPolish399s9.drawBoundedText(batch, status, badgeX, y + 1,
                            badgeWidth, line, GOLD, true);
                }

                String subtitle = join(owner.leaderName(index), PartyHistory.badge(owner.state, index, owner.turn));
                subtitle = join(subtitle, PartyHistory.lastReason(owner.state, index, owner.turn));
                label(batch, subtitle, textX, y + line + 1, textWidth, line, MUTED);
                int barHeight = Math.max(2, Touch399s6b.dp(4));
                int barY = y + h - pad / 2 - barHeight;
                AdaptiveUi$Theme.rect(batch, textX, barY, textWidth, barHeight, BLACK);
                int fill = Math.round(textWidth * (share / 1000f));
                if (fill > 0) {
                    AdaptiveUi$Theme.rect(batch, textX, barY, fill, barHeight, color);
                }
            } finally {
                batch.setPackedColor(saved);
            }
        }

        private static String join(String left, String right) {
            if (right == null || right.isEmpty()) {
                return left;
            }
            return left == null || left.isEmpty() ? right : left + " · " + right;
        }
    }
}
