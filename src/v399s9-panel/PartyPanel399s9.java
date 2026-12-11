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
    private static final Color BLACK = new Color(.065f, .080f, .091f, 1f);
    private static final Color STEEL = new Color(.125f, .157f, .174f, 1f);
    private static final Color HOVER = new Color(.175f, .207f, .223f, 1f);
    private static final Color BRASS = new Color(.34f, .30f, .21f, 1f);
    private static final Color GOLD = new Color(.86f, .73f, .43f, 1f);
    private static final Color COPPER = new Color(.38f, .16f, .12f, 1f);
    private static final Color COPPER_HOVER = new Color(.51f, .24f, .17f, 1f);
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
        detailIndex = -1;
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
        int height = Math.min(Touch399s6b.dp(535), CFG.GAME_HEIGHT - 2 * pad);
        header = new HeaderTitle(civilization, own, Touch399s6b.dp(34));
        contentHeight = height - header.getHeight();
        rightX = width * 38 / 100 + pad;
        rightWidth = width - rightX - 2 * pad;
        elements = new ArrayList<>();
        int rowHeight = Touch399s6b.dp(48);
        for (int i = 0; i < state.parties.length; i++) {
            elements.add(new PartyRow(this, i, pad + i * (rowHeight + pad), rowHeight));
        }
        int buttonHeight = Touch399s6b.dp(36);
        int buttonY = contentHeight - pad - buttonHeight;
        int leftWidth = rightX - 3 * pad;
        if (own) {
            int decisionWidth = leftWidth * 2 / 3;
            elements.add(new FixedBtn(this, "打开该党决议 >", pad, buttonY, decisionWidth, buttonHeight, true));
            elements.add(new FixedBtn(this, "关闭", 2 * pad + decisionWidth, buttonY,
                    leftWidth - decisionWidth - pad, buttonHeight, false));
        } else {
            elements.add(new FixedBtn(this, "关闭", pad, buttonY, leftWidth, buttonHeight, false));
        }
        initMenu(header, (CFG.GAME_WIDTH - width) / 2,
                (CFG.GAME_HEIGHT - height) / 2 + header.getHeight(),
                width, contentHeight, elements, true, true);
        setVisible(true);
        updateMenuElements_IsInView();
    }

    @Override
    protected void actionElement(int index) {
        if (state == null || state.parties == null || index < 0 || index >= elements.size()) {
            return;
        }
        if (index < state.parties.length) {
            selected = index;
            return;
        }
        actionClose();
        if (own && index == state.parties.length && selected >= 0 && selected < state.parties.length) {
            PartyDecisions.openParty(state.parties[selected]);
        }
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

    @Override
    protected void updateMenuElements_IsInView() {
        for (MenuElement e : elements) {
            if (e instanceof FixedBtn) {
                e.setIsInView(true);
            } else if (e instanceof PartyRow) {
                e.setIsInView(((PartyRow) e).isRowInClip());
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
            drawLeft(batch, x + pad, y + pad, y + height - 2 * pad - Touch399s6b.dp(36));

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
                elements.get(i).draw(batch, ox + getMenuPosX(), oy + getMenuPosY(), active, false);
            }
        } finally {
            batch.setPackedColor(saved);
        }
    }

    private void drawLeft(SpriteBatch batch, int x, int y, int bottom) {
        int width = rightX - 3 * pad;
        int line = Math.max(CFG.TEXT_HEIGHT + 2, Touch399s6b.dp(15));
        int size = Math.min(width, Math.min(Touch399s6b.dp(190), contentHeight / 3));
        Texture chart = PartyChart.texture(batch, state, shares);
        if (chart != null && size > 0) {
            batch.setColor(Color.WHITE);
            batch.draw(chart, x + (width - size) / 2, -(y + size), size, size);
        }
        y += size + pad;
        if (ruling >= 0 && ruling < state.parties.length) {
            AdaptiveUi$Theme.rect(batch, x, y + 2, pad, line - 4, partyColor(ruling));
            label(batch, PartyPolitics.displayName(state, ruling) + " · "
                    + PartyChart.familyName(civilization, state, ruling), x + 2 * pad, y,
                    width - 2 * pad, line, GOLD);
            y += line;
        }
        label(batch, standing, x, y, width, line, Color.WHITE);
        y += line;
        label(batch, schedule, x, y, width, line, MUTED);
        y += line;
        if (own) {
            label(batch, stability, x, y, width, line, MUTED);
            y += line;
        }
        y += pad;
        int available = bottom - y;
        if (available < line + 2 * pad) {
            return;
        }
        AdaptiveUi$Theme.rect(batch, x, y, width, available, BRASS);
        AdaptiveUi$Theme.rect(batch, x + 1, y + 1, width - 2, available - 2, STEEL);
        int textWidth = width - 2 * pad;
        int textX = x + pad;
        y += pad;
        label(batch, leaderName(selected), textX, y, textWidth, line, GOLD);
        y += line;
        if (own) {
            int lastY = bottom - pad;
            int driftBottom = y + Math.max(0, (lastY - y) / (2 * line)) * line;
            updateDetailLines(textWidth);
            y = drawWrapped(batch, driftLines, textX, y, textWidth, line, driftBottom);
            drawWrapped(batch, historyLines,
                    textX, y, textWidth, line, lastY);
        } else {
            label(batch, "他国政党支持度为估计值", textX, y, textWidth, line, MUTED);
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

    private static int drawWrapped(SpriteBatch batch, List<String> lines, int x, int y,
                                   int width, int lineHeight, int bottom) {
        for (int i = 0; i < lines.size() && y + lineHeight <= bottom; i++) {
            String line = lines.get(i);
            if (!line.isEmpty()) {
                GameUiPolish399s9.drawBoundedText(batch, line, x, y, width, lineHeight, MUTED, false);
            }
            y += lineHeight;
        }
        return y;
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
                int top = y - getHeight();
                x += ox;
                int pad = Touch399s6b.dp(8);
                int flagWidth = Touch399s6b.dp(30);
                int flagHeight = Touch399s6b.dp(20);
                int badgeWidth = Touch399s6b.dp(52);
                AdaptiveUi$Theme.rect(batch, x + 1, top + 1, w - 2, getHeight() - 2, STEEL);
                if (civilization.getFlag() != null) {
                    batch.setColor(Color.WHITE);
                    civilization.getFlag().draw(batch, x + pad,
                            top + (getHeight() - flagHeight) / 2 - civilization.getFlag().getHeight(),
                            flagWidth, flagHeight);
                }
                label(batch, getText(), x + flagWidth + 2 * pad, top,
                        w - flagWidth - badgeWidth - 4 * pad, getHeight(), GOLD);
                int badgeX = x + w - pad - badgeWidth;
                AdaptiveUi$Theme.rect(batch, badgeX, top + pad / 2, badgeWidth, getHeight() - pad, BLACK);
                GameUiPolish399s9.drawBoundedText(batch, own ? "本国" : "他国", badgeX, top,
                        badgeWidth, getHeight(), own ? GOLD : MUTED, true);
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
                boolean hovered = active && getIsHovered();
                Color fill = primary ? (hovered ? BRASS : STEEL) : (hovered ? COPPER_HOVER : COPPER);
                AdaptiveUi$Theme.rect(batch, x, y, getWidth(), getHeight(), primary ? GOLD : BRASS);
                AdaptiveUi$Theme.rect(batch, x + 1, y + 1, getWidth() - 2, getHeight() - 2, fill);
                GameUiPolish399s9.drawBoundedText(batch, text, x, y, getWidth(), getHeight(), GOLD, true);
            } finally {
                batch.setPackedColor(saved);
            }
        }
    }

    private static final class PartyRow extends MenuElement {
        private final PartyPanel399s9 owner;
        private final int index;
        private final Color color;

        private PartyRow(PartyPanel399s9 owner, int index, int y, int height) {
            this.owner = owner;
            this.index = index;
            color = owner.partyColor(index);
            setPosX(owner.rightX);
            setPosY(y);
            setWidth(owner.rightWidth);
            setHeight(height);
            setVisible(true);
            setClickable(true);
        }

        boolean isRowInClip() {
            int y = owner.getMenuPosY() + getPosY();
            return y + getHeight() > owner.getPosY() + owner.pad
                    && y < owner.getPosY() + owner.getHeight() - owner.pad;
        }

        @Override
        protected void draw(SpriteBatch batch, int ox, int oy, boolean active, boolean scrollable) {
            float saved = batch.getPackedColor();
            try {
                int x = ox + getPosX();
                int y = oy + getPosY();
                int w = getWidth();
                int h = getHeight();
                int pad = owner.pad;
                int share = owner.shares == null || index < 0 || index >= owner.shares.length
                        ? 0 : owner.shares[index];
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
                GameUiPolish399s9.drawBoundedText(batch, share + "%", shareX, y + 1,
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
                int fill = textWidth * Math.max(0, Math.min(100, share)) / 100;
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
