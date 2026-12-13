package age.of.civilizations2.jakowski.lukasz;

import age.of.civilizations2.jakowski.lukasz.CountryPanelAssets399s9.Asset;
import age.of.civilizations2.jakowski.lukasz.CountryPanelInput399s9.ScrollState;
import age.of.civilizations2.jakowski.lukasz.CountryPanelLayout399s9.Layout;
import age.of.civilizations2.jakowski.lukasz.CountryPanelLayout399s9.Rect;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.scenes.scene2d.utils.ScissorStack;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Draws the country panel in the game's top-down UI coordinates. */
public final class CountryPanelRenderer399s9 {
    private static final Color STEEL = new Color(0.12f, 0.16f, 0.20f, 1f);
    private static final Color PANEL = new Color(0.08f, 0.11f, 0.15f, 1f);
    private static final Color BRASS = new Color(0.71f, 0.56f, 0.31f, 1f);
    private static final Color PAPER = new Color(0.93f, 0.89f, 0.77f, 1f);
    private static final Color MUTED = new Color(0.65f, 0.69f, 0.71f, 1f);
    private static final Color COPPER = new Color(0.19f, 0.13f, 0.09f, 1f);
    private static final Color RED_EDGE = new Color(0.46f, 0.19f, 0.17f, 1f);
    private static final Color RED_TEXT = new Color(0.96f, 0.48f, 0.43f, 1f);
    private static final Color SHADE = new Color(0f, 0f, 0f, 0.52f);
    private static final Color GREEN = new Color(0.46f, 0.66f, 0.50f, 1f);

    private CountryPanelRenderer399s9() {}

    public static final class Model {
        public final boolean isPlayer;
        public final String countryName, leaderName, regionName, cabinetName, ideologyName;
        public final PartySlice[] parties;
        public final float stabilityPercent, warSupportPercent;
        public final FocusInfo focus;
        public final SpiritItem[] spirits;
        public final PowerStat[] powerStats;
        public final List<ActionItem> managementActions;
        public final float screenHeight;
        /** Optional borrowed portrait texture. */
        public Texture portrait;

        public Model(boolean isPlayer, String countryName, String leaderName, String regionName,
                     String cabinetName, String ideologyName, PartySlice[] parties,
                     float stabilityPercent, float warSupportPercent, FocusInfo focus,
                     SpiritItem[] spirits, PowerStat[] powerStats, ActionItem[] managementActions,
                     float screenHeight) {
            this.isPlayer = isPlayer;
            this.countryName = countryName;
            this.leaderName = leaderName;
            this.regionName = regionName;
            this.cabinetName = cabinetName;
            this.ideologyName = ideologyName;
            this.parties = parties == null ? new PartySlice[0] : parties.clone();
            this.stabilityPercent = stabilityPercent;
            this.warSupportPercent = warSupportPercent;
            this.focus = focus;
            this.spirits = spirits == null ? new SpiritItem[0] : spirits.clone();
            this.powerStats = powerStats == null ? new PowerStat[0] : powerStats.clone();
            this.managementActions = managementActions == null ? Collections.emptyList()
                    : Collections.unmodifiableList(Arrays.asList(managementActions.clone()));
            this.screenHeight = screenHeight;
        }
    }

    public static final class PartySlice {
        public final String name;
        public final float percent;
        public final Color color;

        public PartySlice(String name, float percent, Color color) {
            this.name = name;
            this.percent = percent;
            this.color = color;
        }
    }

    public static final class FocusInfo {
        public final boolean selected;
        public final String title, daysLabel;
        public final float progress01;

        public FocusInfo(boolean selected, String title, float progress01, String daysLabel) {
            this.selected = selected;
            this.title = title;
            this.progress01 = progress01;
            this.daysLabel = daysLabel;
        }
    }

    public static final class SpiritItem {
        public final String name, effectSummary, source, category;
        public final int daysLeft;
        public final boolean inactive;

        public SpiritItem(String name, String effectSummary, String source, int daysLeft,
                          boolean inactive, String category) {
            this.name = name;
            this.effectSummary = effectSummary;
            this.source = source;
            this.daysLeft = daysLeft;
            this.inactive = inactive;
            this.category = category;
        }
    }

    public static final class PowerStat {
        public final String label, value, iconKey;

        public PowerStat(String label, String value, String iconKey) {
            this.label = label;
            this.value = value;
            this.iconKey = iconKey;
        }
    }

    public static final class ActionItem {
        public final String label, iconKey;
        public final boolean danger, enabled, disabled;
        public final boolean playerOnly;

        public ActionItem(String label, String iconKey, boolean danger, boolean enabled) {
            this(label, iconKey, danger, enabled, danger || isPlayerOnlyLabel(label));
        }

        public ActionItem(String label, String iconKey, boolean danger, boolean enabled, boolean playerOnly) {
            this.label = label;
            this.iconKey = iconKey;
            this.danger = danger;
            this.enabled = enabled;
            this.disabled = !enabled;
            this.playerOnly = playerOnly;
        }
    }

    private static boolean isPlayerOnlyLabel(String label) {
        return "迁都".equals(label) || "离开阵营".equals(label) || "领土管理".equals(label)
                || "解除附属".equals(label) || "解除附属关系".equals(label)
                || "领土管理·解除附属关系".equals(label);
    }

    public static boolean isActionAllowed(Model model, ActionItem item) {
        return model != null && item != null && item.enabled && !item.disabled
                && (model.isPlayer || (!item.playerOnly && !item.danger && !isPlayerOnlyLabel(item.label)));
    }

    public static void draw(SpriteBatch batch, Layout layout, Model model, ScrollState scroll) {
        if (batch == null || layout == null || model == null || !batch.isDrawing()) {
            return;
        }
        ScrollState state = scroll == null ? new ScrollState() : scroll;
        state.clampTo(layout);
        Backend ui = new Backend(batch, model.screenHeight);
        float previous = batch.getPackedColor();
        try {
            drawHeader(ui, layout.header, model);
            drawPolitics(ui, layout, model);
            drawSpirits(ui, layout, model, state);
            drawPower(ui, layout, model);
            drawManagement(ui, layout, model, state);
            drawSpiritTooltip(ui, layout, model, state);
        } finally {
            batch.setPackedColor(previous);
        }
    }

    private static void drawHeader(Backend ui, Rect r, Model model) {
        if (!ui.asset(Asset.HEADER_PLATE, r)) {
            ui.rect(r, ui.steel);
            ui.rect(r.x, r.y, r.width, Math.min(2f, r.height), ui.brass);
            ui.rect(r.x, r.bottom() - Math.min(2f, r.height), r.width, Math.min(2f, r.height), ui.brass);
        }
        ui.line(r, "国家信息", 0.09f, 0.20f, 15, ui.brass, false);
        ui.line(r, display(model.countryName), 0.30f, 0.33f, 28, ui.paper, false);
        ui.line(r, "领袖  " + display(model.leaderName) + "    地区  " + display(model.regionName),
                0.68f, 0.23f, 17, ui.paper, false);
    }

    private static void drawPolitics(Backend ui, Layout layout, Model model) {
        if (!ui.asset(Asset.POLITICS_FRAME, layout.politics)) {
            ui.frame(layout.politics, ui.brass, ui.panel);
        }
        Rect portrait = layout.portrait;
        float side = Math.min(portrait.width, portrait.height) * 0.72f;
        ui.icon(model.portrait, model.leaderName, portrait.x + (portrait.width - side) / 2,
                portrait.y + (portrait.height - side) / 2, side);
        if (!ui.asset(Asset.HOI4_LEADER_FRAME, portrait)) {
            ui.portraitBorder(portrait);
        }
        Rect party = layout.partyIdeology;
        ui.line(party, "政治", 0.08f, 0.20f, 19, ui.brass, false);
        ui.line(party, "执政党  " + display(model.cabinetName), 0.33f, 0.21f, 17, ui.paper, false);
        ui.line(party, "意识形态  " + display(model.ideologyName), 0.56f, 0.21f, 17, ui.paper, false);
        ui.line(party, "政党支持率", 0.79f, 0.17f, 14, MUTED, false);

        drawPie(ui, layout.pieChart, model.parties);
        drawMetric(ui, layout.stability, "稳定度", model.stabilityPercent, GREEN);
        drawMetric(ui, layout.warSupport, "战争支持度", model.warSupportPercent, ui.brass);
        drawLegend(ui, layout.legendLeft, model.parties, 0);
        drawLegend(ui, layout.legendRight, model.parties, 1);
        drawFocus(ui, layout.focusStrip, model);
    }

    private static void drawMetric(Backend ui, Rect r, String label, float percent, Color fill) {
        ui.line(r, label + "  " + percentLabel(percent), 0.06f, 0.53f, 15, ui.paper, false);
        float pad = padding(r.width);
        ui.bar(r.x + pad, r.y + r.height * 0.70f, r.width - 2f * pad,
                Math.min(4f, r.height * 0.20f), fraction(percent / 100f), fill);
    }

    private static void drawLegend(Backend ui, Rect r, PartySlice[] parties, int column) {
        int rows = parties.length / 2 + parties.length % 2;
        float rowHeight = rows == 0 ? 0f : Math.min(19f, r.height / rows);
        if (rowHeight < 2f) {
            return;
        }
        float dot = Math.min(rowHeight * 0.42f, r.width * 0.08f);
        float x = r.x + padding(r.width);
        for (int i = column; i < parties.length; i += 2) {
            PartySlice party = parties[i];
            if (party != null) {
                float y = r.y + (i / 2) * rowHeight;
                ui.rect(x, y + (rowHeight - dot) / 2, dot, dot, partyColor(ui, party));
                ui.text(display(party.name) + " " + percentLabel(party.percent),
                        x + dot + 3f, y, r.x + r.width - x - dot - 5f, rowHeight, 13, ui.paper, false);
            }
        }
    }

    /** Rasterizes a small pie into horizontal runs using the same fill primitive as the cards. */
    private static void drawPie(Backend ui, Rect r, PartySlice[] parties) {
        float side = Math.min(r.width, r.height) * 0.86f;
        int samples = Math.min(48, (int) side);
        if (samples < 2) {
            return;
        }
        double[] ends = new double[parties.length];
        double total = 0d;
        for (int i = 0; i < parties.length; i++) {
            total += parties[i] == null ? 0f : fraction(parties[i].percent / 100f);
            ends[i] = total;
        }
        float step = side / samples;
        float left = r.x + (r.width - side) / 2;
        float top = r.y + (r.height - side) / 2;
        double radius = samples / 2d;
        for (int row = 0; row < samples; row++) {
            Color previous = null;
            int start = 0;
            double dy = row + 0.5d - radius;
            for (int column = 0; column <= samples; column++) {
                Color color = null;
                double dx = column + 0.5d - radius;
                if (column < samples && dx * dx + dy * dy <= radius * radius) {
                    color = ui.steel;
                    if (total > 0d) {
                        double position = (Math.atan2(dx, -dy) / (2d * Math.PI) + 1d) % 1d * total;
                        int index = 0;
                        while (index < ends.length - 1 && position >= ends[index]) {
                            index++;
                        }
                        color = partyColor(ui, parties[index]);
                    }
                }
                if (color != previous) {
                    if (previous != null) {
                        ui.rect(left + start * step, top + row * step,
                                (column - start) * step, step, previous);
                    }
                    start = column;
                    previous = color;
                }
            }
        }
    }

    private static void drawFocus(Backend ui, Rect r, Model model) {
        if (!ui.asset(Asset.FOCUS_STRIP, r)) {
            ui.frame(r, ui.brass, ui.steel);
        }
        FocusInfo focus = model.focus;
        if (focus == null || !focus.selected) {
            ui.line(r, model.isPlayer ? "未选择国策 · 点击开启国策树" : "当前无进行中国策",
                    0.16f, 0.68f, 18, model.isPlayer ? ui.brass : MUTED, true);
            return;
        }
        float pad = padding(r.width);
        float icon = Math.min(r.height * 0.66f, r.width * 0.15f);
        ui.icon(null, "策", r.x + pad, r.y + (r.height - icon) / 2, icon);
        float x = r.x + 2f * pad + icon;
        float width = r.x + r.width - pad - x;
        float dayWidth = empty(focus.daysLabel) ? 0f : Math.min(104f, width * 0.30f);
        ui.text(focus.title, x, r.y + r.height * 0.12f, width - dayWidth - 4f,
                r.height * 0.53f, 19, ui.paper, false);
        ui.text(focus.daysLabel, x + width - dayWidth, r.y + r.height * 0.12f, dayWidth,
                r.height * 0.53f, 15, ui.brass, true);
        ui.bar(x, r.y + r.height * 0.76f, width, Math.min(5f, r.height * 0.12f),
                fraction(focus.progress01), ui.brass);
    }

    private static void drawSpirits(Backend ui, Layout layout, Model model, ScrollState scroll) {
        Rect header = layout.spiritHeader;
        Rect viewport = layout.spiritViewport;
        float ruleHeight = Math.min(3f, header.height);
        if (!ui.asset(Asset.SECTION_RULE, header.x, header.bottom() - ruleHeight, header.width, ruleHeight)) {
            ui.rect(header.x, header.bottom() - ruleHeight, header.width, ruleHeight, ui.brass);
        }
        int count = Math.min(layout.spiritCount, model.spirits.length);
        boolean overflow = layout.spiritScrollMaxY > 0f;
        float titleWidth = header.width * (overflow ? 0.68f : 1f);
        float pad = padding(header.width);
        ui.text("民族精神  " + count, header.x + pad, header.y, titleWidth - 2f * pad,
                header.height - ruleHeight, 17, ui.brass, false);
        if (overflow) {
            ui.text("向下滑动", header.x + titleWidth, header.y, header.width - titleWidth,
                    header.height - ruleHeight, 13, MUTED, true);
        }
        ui.rect(viewport, ui.panel);
        if (ui.push(viewport)) {
            try {
                if (count == 0) {
                    ui.line(viewport, "暂无民族精神", 0f, 1f, 16, MUTED, true);
                } else {
                    drawSpiritSlots(ui, layout, model, scroll, count);
                }
            } finally {
                ui.pop();
            }
        }
        ui.scrollbar(viewport, scroll.spiritScrollY, layout.spiritScrollMaxY);
    }

    private static void drawSpiritSlots(Backend ui, Layout layout, Model model, ScrollState scroll, int count) {
        Rect viewport = layout.spiritViewport;
        int columns = layout.spiritColumns;
        int rows = 1 + (layout.spiritCount - 1) / columns;
        float rowHeight = layout.spiritContentHeight / rows;
        float cellWidth = viewport.width / columns;
        float size = 0.78f * Math.min(cellWidth, rowHeight);
        for (int i = 0; i < count; i++) {
            SpiritItem spirit = model.spirits[i];
            if (spirit == null || !visible(layout.spiritSlot(i, scroll.spiritScrollY).visual)) {
                continue;
            }
            // Keep the original slot size at the viewport edges. ScissorStack clips the artwork.
            float x = viewport.x + (i % columns) * cellWidth + (cellWidth - size) / 2;
            float y = viewport.y + (i / columns) * rowHeight - scroll.spiritScrollY + (rowHeight - size) / 2;
            if (!ui.asset(Asset.HOI4_SPIRIT_MEDALLION, x, y, size, size)
                    && !ui.asset(Asset.SPIRIT_SLOT, x, y, size, size)) {
                ui.frame(x, y, size, size, ui.brass, COPPER);
            }
            if (i == scroll.hoveredSpiritIndex) {
                ui.rect(x, y, size, Math.min(size, 2f), ui.brass);
            }
            ui.text(initial(spirit.name), x, y, size, size * 0.82f, 25, ui.paper, true);
            if (spirit.daysLeft > 0) {
                float badgeHeight = size * 0.30f;
                float badgeWidth = size * 0.58f;
                ui.rect(x + size - badgeWidth, y + size - badgeHeight, badgeWidth, badgeHeight, SHADE);
                ui.text(Integer.toString(spirit.daysLeft), x + size - badgeWidth, y + size - badgeHeight,
                        badgeWidth, badgeHeight, 12, ui.paper, true);
            }
            if (spirit.inactive) {
                ui.rect(x, y, size, size, SHADE);
            }
        }
    }

    private static void drawPower(Backend ui, Layout layout, Model model) {
        ui.rect(layout.power, ui.panel);
        for (int i = 0; i < Math.min(4, model.powerStats.length); i++) {
            PowerStat stat = model.powerStats[i];
            if (stat == null) {
                continue;
            }
            Rect r = layout.powerCell(i);
            float pad = padding(r.width);
            ui.frame(r.x + 2f, r.y + 2f, r.width - 4f, r.height - 4f, ui.brass, ui.steel);
            float icon = Math.min(r.height * 0.46f, r.width * 0.19f);
            ui.icon(null, iconLabel(stat.iconKey, stat.label), r.x + pad, r.y + (r.height - icon) / 2, icon);
            float x = r.x + 2f * pad + icon;
            float width = r.x + r.width - pad - x;
            ui.text(stat.label, x, r.y + r.height * 0.12f, width, r.height * 0.32f, 15, MUTED, false);
            ui.text(stat.value, x, r.y + r.height * 0.46f, width, r.height * 0.42f, 24, ui.paper, false);
        }
    }

    private static void drawManagement(Backend ui, Layout layout, Model model, ScrollState scroll) {
        Rect viewport = layout.management;
        ui.rect(viewport, ui.panel);
        boolean clipped = layout.managementScrollMaxY > 0f;
        if (clipped && !ui.push(viewport)) {
            return;
        }
        try {
            int count = Math.min(layout.managementActionCount, model.managementActions.size());
            for (int i = 0; i < count; i++) {
                ActionItem action = model.managementActions.get(i);
                if (action == null || !visible(layout.managementHit(i, 0f, scroll.managementScrollY))) {
                    continue;
                }
                Rect r = layout.managementAction(i, 0f, scroll.managementScrollY);
                boolean danger = action.danger || "迁都".equals(action.label);
                Color edge = danger ? RED_EDGE : ui.brass;
                boolean allowed = isActionAllowed(model, action);
                Color label = allowed ? (danger ? RED_TEXT : ui.paper) : MUTED;
                ui.frame(r, edge, i == 0 ? ui.steel : ui.panel);
                float pad = padding(r.width);
                float icon = Math.min(r.height * 0.55f, r.width * 0.19f);
                ui.icon(null, iconLabel(action.iconKey, action.label), r.x + pad, r.y + (r.height - icon) / 2, icon);
                float x = r.x + 2f * pad + icon;
                ui.text(action.label, x, r.y, r.x + r.width - x - pad, r.height, i == 0 ? 20 : 17, label, true);
                if (!allowed) {
                    ui.rect(r, SHADE);
                }
            }
        } finally {
            if (clipped) {
                ui.pop();
            }
        }
        ui.scrollbar(viewport, scroll.managementScrollY, layout.managementScrollMaxY);
    }

    /** Called last, after both panel-owned scissor regions have been popped. */
    private static void drawSpiritTooltip(Backend ui, Layout layout, Model model, ScrollState scroll) {
        int index = scroll.hoveredSpiritIndex;
        if (index < 0 || index >= layout.spiritCount || index >= model.spirits.length
                || model.spirits[index] == null) {
            return;
        }
        Rect slot = layout.spiritSlot(index, scroll.spiritScrollY).touch;
        if (!visible(slot) || !Float.isFinite(model.screenHeight) || model.screenHeight <= 0f) {
            return;
        }
        SpiritItem spirit = model.spirits[index];
        String details = (empty(spirit.source) ? "" : "来源  " + spirit.source)
                + (empty(spirit.category) ? "" : "   " + spirit.category);
        String status = (spirit.daysLeft > 0 ? spirit.daysLeft + " 天" : "")
                + (spirit.inactive ? "  暂未生效" : "");
        float width = Math.min(360f, layout.spirits.width);
        float pad = padding(width);
        float inner = width - 2f * pad;
        if (inner < 1f) {
            return;
        }
        List<String> effects = wrap(spirit.effectSummary, (int) inner);
        float row = Math.min(20f, model.screenHeight / 3f);
        int rows = Math.max(1, (int) ((model.screenHeight - 2f * pad) / row));
        int metadata = (empty(details) ? 0 : 1) + (empty(status) ? 0 : 1);
        int effectRows = Math.min(effects.size(), Math.max(0, rows - 1 - metadata));
        float height = Math.min(model.screenHeight, 2f * pad + row * Math.min(rows, 1 + effectRows + metadata));
        float x = Math.min(slot.x, layout.spirits.x + layout.spirits.width - width);
        float below = slot.bottom() + 4f;
        float y = below + height <= model.screenHeight ? below : Math.max(0f, slot.y - height - 4f);
        ui.frame(x, y, width, height, ui.brass, ui.panel);
        float textY = y + pad;
        ui.text(spirit.name, x + pad, textY, inner, Math.min(row, height - pad), 17, ui.brass, false);
        textY += row;
        for (int i = 0; i < effectRows; i++) {
            String line = effects.get(i);
            if (i == effectRows - 1 && effectRows < effects.size()) {
                line += "…";
            }
            ui.text(line, x + pad, textY, inner, row, 15, ui.paper, false);
            textY += row;
        }
        if (!empty(details) && textY + row <= y + height) {
            ui.text(details, x + pad, textY, inner, row, 14, MUTED, false);
            textY += row;
        }
        if (!empty(status) && textY + row <= y + height) {
            ui.text(status, x + pad, textY, inner, row, 14, spirit.inactive ? RED_TEXT : MUTED, false);
        }
    }

    private static List<String> wrap(String text, int width) {
        if (empty(text)) {
            return Collections.emptyList();
        }
        List<String> lines = new ArrayList<>();
        try {
            for (String paragraph : text.split("\\R")) {
                int start = 0;
                while (start < paragraph.length()) {
                    int end = start;
                    int next = end;
                    while (next < paragraph.length()) {
                        next = paragraph.offsetByCodePoints(next, 1);
                        if (end > start && CFG.frontTextWidth(paragraph.substring(start, next)) > width) {
                            break;
                        }
                        end = next;
                    }
                    lines.add(paragraph.substring(start, end));
                    start = end;
                }
            }
            return lines;
        } catch (RuntimeException | LinkageError unavailable) {
            return Collections.singletonList(text.replace('\n', ' ').replace('\r', ' '));
        }
    }

    private static boolean visible(Rect r) {
        return r.width > 0f && r.height > 0f;
    }

    private static float padding(float width) {
        return Math.min(10f, width * 0.05f);
    }

    private static float fraction(float value) {
        return Float.isNaN(value) ? 0f : Math.max(0f, Math.min(1f, value));
    }

    private static String percentLabel(float value) {
        return Math.round(fraction(value / 100f) * 100f) + "%";
    }

    private static Color partyColor(Backend ui, PartySlice party) {
        return party == null || party.color == null ? ui.brass : party.color;
    }

    private static boolean empty(String value) {
        return value == null || value.isEmpty();
    }

    private static String display(String value) {
        return empty(value) ? "—" : value;
    }

    private static String initial(String value) {
        return empty(value) ? "—" : value.substring(0, value.offsetByCodePoints(0, 1));
    }

    private static String iconLabel(String iconKey, String label) {
        return empty(iconKey) ? label : iconKey;
    }

    private static final class Backend {
        final SpriteBatch batch;
        final float screenHeight;
        final Color steel = tint(ShellTint.ROW, STEEL);
        final Color panel = tint(ShellTint.PANEL, PANEL);
        final Color brass = tint(ShellTint.EDGE, BRASS);
        final Color paper = tint(ShellTint.TEXT, PAPER);

        Backend(SpriteBatch batch, float screenHeight) {
            this.batch = batch;
            this.screenHeight = screenHeight;
        }

        void rect(Rect r, Color color) {
            rect(r.x, r.y, r.width, r.height, color);
        }

        void rect(float x, float y, float w, float h, Color color) {
            int left = Math.round(x);
            int top = Math.round(y);
            int width = Math.round(x + w) - left;
            int height = Math.round(y + h) - top;
            if (width > 0 && height > 0) {
                try {
                    AdaptiveUi$Theme.rect(batch, left, top, width, height, color);
                } catch (RuntimeException | LinkageError unavailable) {
                    // The game's solid-fill primitive can be unavailable during UI teardown.
                }
            }
        }

        void portraitBorder(Rect r) {
            try {
                // Theme.rect forwards Y to Image.draw, which adds the source image height.
                int offset = ImageManager.getImage(Images.pix255_255_255).getHeight();
                int left = Math.round(r.x), top = Math.round(r.y) - offset;
                int width = Math.round(r.x + r.width) - left;
                int height = Math.round(r.bottom()) - Math.round(r.y);
                rect(left, top, width, 2, brass);
                rect(left, top + height - 2, width, 2, brass);
                rect(left, top, 2, height, brass);
                rect(left + width - 2, top, 2, height, brass);
            } catch (RuntimeException | LinkageError unavailable) {
                // The pixel image can be unavailable during UI teardown.
            }
        }

        void frame(Rect r, Color edge, Color fill) {
            frame(r.x, r.y, r.width, r.height, edge, fill);
        }

        void frame(float x, float y, float w, float h, Color edge, Color fill) {
            rect(x, y, w, h, edge);
            rect(x + 1f, y + 1f, w - 2f, h - 2f, fill);
        }

        void line(Rect r, String value, float offset, float height, int size, Color color, boolean center) {
            float pad = padding(r.width);
            text(value, r.x + pad, r.y + r.height * offset, r.width - 2f * pad,
                    r.height * height, size, color, center);
        }

        void text(String value, float x, float y, float w, float h, int size, Color color, boolean center) {
            int width = (int) w;
            int height = Math.min(size, (int) h);
            if (empty(value) || width <= 0 || height <= 0) {
                return;
            }
            try {
                String line = value.replace('\n', ' ').replace('\r', ' ');
                UiLayout.text(batch, line, Math.round(x), Math.round(y + (h - height) / 2),
                        width, height, color, center);
            } catch (RuntimeException | LinkageError unavailable) {
                // The game font may not be initialized.
            }
        }

        void bar(float x, float y, float w, float h, float progress, Color fill) {
            rect(x, y, w, h, panel);
            rect(x, y, w * progress, h, fill);
        }

        void icon(Texture texture, String label, float x, float y, float size) {
            if (!texture(texture, x, y, size, size)) {
                frame(x, y, size, size, brass, panel);
                text(initial(label), x, y, size, size, 24, brass, true);
            }
        }

        boolean asset(Asset asset, Rect r) {
            return asset(asset, r.x, r.y, r.width, r.height);
        }

        boolean asset(Asset asset, float x, float y, float w, float h) {
            if (w <= 0f || h <= 0f) {
                return false;
            }
            try {
                return texture(CountryPanelAssets399s9.get(asset), x, y, w, h);
            } catch (RuntimeException | LinkageError unavailable) {
                return false;
            }
        }

        boolean texture(Texture texture, float x, float y, float w, float h) {
            if (texture == null || w <= 0f || h <= 0f) {
                return false;
            }
            float previous = batch.getPackedColor();
            try {
                batch.setColor(Color.WHITE);
                // Match Image.draw: UI y is down from zero, batch world y is up from zero.
                batch.draw(texture, x, -y - h, w, h, 0, 0,
                        texture.getWidth(), texture.getHeight(), false, false);
                return true;
            } catch (RuntimeException | LinkageError unavailable) {
                return false;
            } finally {
                batch.setPackedColor(previous);
            }
        }

        boolean push(Rect viewport) {
            if (!visible(viewport) || !Float.isFinite(screenHeight) || screenHeight <= 0f) {
                return false;
            }
            batch.flush();
            float y = CountryPanelLayout399s9.topDownToGdxY(viewport.y, viewport.height, screenHeight);
            return ScissorStack.pushScissors(new Rectangle(viewport.x, y, viewport.width, viewport.height));
        }

        void pop() {
            try {
                batch.flush();
            } finally {
                ScissorStack.popScissors();
            }
        }

        void scrollbar(Rect viewport, float offset, float max) {
            if (max <= 0f || !visible(viewport)) {
                return;
            }
            float width = Math.min(4f, viewport.width * 0.05f);
            float height = Math.min(viewport.height, Math.max(8f,
                    viewport.height * viewport.height / (viewport.height + max)));
            float x = viewport.x + viewport.width - width;
            rect(x, viewport.y, width, viewport.height, steel);
            rect(x, viewport.y + (viewport.height - height) * fraction(offset / max), width, height, brass);
        }
    }

    private enum ShellTint { ROW, PANEL, EDGE, TEXT }

    private static Color tint(ShellTint role, Color fallback) {
        try {
            Color color;
            switch (role) {
                case ROW: color = ShellSkin327.row(fallback); break;
                case PANEL: color = ShellSkin327.panel(fallback); break;
                case EDGE: color = ShellSkin327.edge(fallback); break;
                case TEXT: color = ShellSkin327.text(fallback); break;
                default: return fallback;
            }
            return color == null ? fallback : color;
        } catch (RuntimeException | LinkageError unavailable) {
            return fallback;
        }
    }
}
