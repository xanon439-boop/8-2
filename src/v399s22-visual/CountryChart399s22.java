package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.ArrayList;
import java.util.List;

/** A continuous, read-only chart in the original flag menu's scroll viewport. */
final class CountryChart399s22 extends MenuElement {
    private static final TextColor GOLD = new TextColor(0xE4C784FF);
    private static final TextColor IVORY = new TextColor(0xF4ECD8FF);
    private static final TextColor MUTED = new TextColor(0xB4C3CDFF);
    private static final TextColor WATCH = new TextColor(0x9CDDB9FF);
    private static final TextColor BELOW = new TextColor(0xE2AB86FF);
    private static final TextColor READY = new TextColor(0x91B5B1FF);
    private static final TextColor GOVERNMENT = new TextColor(0x74C5ABFF);
    private static final TextColor OPPOSITION = new TextColor(0xE08F79FF);
    private static final TextColor OTHER = new TextColor(0x879BACFF);
    private static final TextColor SCIENCE = new TextColor(0x80B4DEFF);
    private static final Color RULE = new Color(0x475660FF);
    private static final Color TRACK = new Color(0x36444EFF);
    private static final Color[] INK = {
            new Color(0x84B6CEFF), new Color(0xCAB276FF), new Color(0x7ABAA2FF)
    };
    private static final Color SAVED_FONT = new Color();
    private static final Color SAVED_BATCH = new Color();
    private static final String HINT = "上下滑动";

    private static final String[] LABELS = {
            "兵员到位", "装备达标", "补给正常", "储备覆盖", "民厂完好", "军厂完好"
    };
    private static final String[] SHORT = {"兵员", "装备", "补给", "储备", "民厂", "军厂"};
    private static final String[] ITEMS = {"步兵装备", "火炮", "运输车辆", "装甲车辆", "支援器材"};
    private static final TextColor SHORTAGE = new TextColor(0xE2B690FF);

    private final String text;
    private final int left, right, column, barY, barH;
    private final Label[] labels;
    private Color ink, marker;
    private int id, flagW, flagH, flagY, ruleY = -1;
    private boolean wide;
    private int govEnd = -1, oppEnd;
    private int first = -1, second = -1, split = -1;

    CountryChart399s22(int pad, int width, int y, int height, String text, int count) {
        typeOfElement = MenuElement$TypeOfElement.TEXT;
        // Native dragging must cover both gutters, the separators and any empty tail.
        setPosX(0);
        setPosY(y);
        setWidth(width + 2 * pad);
        setHeight(height);
        setVisible(true);
        setClickable(false);
        this.text = text;
        labels = new Label[count];
        left = pad * 2;
        right = width;
        column = (right - left - 3 * pad) / 2;
        barH = Math.max(1, CFG.TEXT_HEIGHT / 5);
        barY = height - barH - Math.max(1, pad / 2);
    }

    // Same foreground and shadow treatment as CFG.drawTextWithShadow, allocated once.
    private static final class TextColor {
        final Color foreground, shadow;

        TextColor(int rgba) {
            foreground = new Color(rgba);
            shadow = new Color(foreground.r * 0.2f, foreground.g * 0.2f,
                    foreground.b * 0.2f, foreground.a * 0.7f);
        }
    }

    /** Positions and scales are measured once, including the right-aligned numbers. */
    private static final class Label {
        final String value;
        final TextColor color;
        final float scale;
        final int x, y;

        Label(String value, TextColor color, float scale, int x, int cy, int room, boolean alignRight) {
            this.value = GameUiPolish399s9.normalizeGlyphs(value);
            this.color = color;
            int width = Math.max(1, CFG.frontTextWidth(this.value));
            this.scale = Math.min(scale, Math.max(1, room) / (float) width);
            this.x = alignRight ? x - Math.round(width * this.scale) : x;
            y = cy - Math.round(CFG.TEXT_HEIGHT * this.scale / 2f);
        }

        void draw(BitmapFont font, SpriteBatch batch, int ox, int oy) {
            int dx = ox + x, dy = -oy - y;
            try {
                font.setColor(color.shadow);
                font.draw(batch, value, dx - 1, dy - 1);
                font.setColor(color.foreground);
                font.draw(batch, value, dx, dy);
            } catch (NullPointerException | IndexOutOfBoundsException missingGlyph) {
                // Same transient missing font/glyph handling as CFG.drawTextWithShadow.
            }
        }
    }

    static List<MenuElement> build(CountryData399s22 data, int pad, int width,
                                   int rowHeight, int panelHeight) {
        // The menu can open while another label has scaled the shared font.
        BitmapFont font = CFG.fontMain;
        if (font == null || font.getData() == null
                || (font.getData().scaleX == 1f && font.getData().scaleY == 1f))
            return layout(data, pad, width, rowHeight, panelHeight);
        float sx = font.getData().scaleX, sy = font.getData().scaleY;
        try {
            font.getData().setScale(1f);
            return layout(data, pad, width, rowHeight, panelHeight);
        } finally {
            font.getData().setScale(sx, sy);
        }
    }

    private static List<MenuElement> layout(CountryData399s22 c, int pad, int width, int rowHeight,
                                             int panelHeight) {
        Layout chart = new Layout(pad, width, rowHeight);
        if (c == null) {
            String prompt = "请先在地图上选择国家";
            CountryChart399s22 only = chart.row(chart.head, prompt, 1);
            only.labels[0] = new Label(prompt, GOLD, 0.90f, only.left, chart.head / 2,
                    only.right - only.left, false);
            // SliderMenu culls rows whose two edges coincide with the viewport.
            // MenuManager includes the bottom pixel in its hit test.
            only.setHeight(Math.max(1, panelHeight - 1));
            return chart.rows;
        }
        // Reserve the first row until the content height (and hence the hint) is known.
        chart.y = chart.head;
        chart.politics(c);
        chart.regions(c);
        chart.research(c);
        chart.industry(c);
        chart.section("工业受损", c.civilDamaged < 0 && c.militaryDamaged < 0 ? "无记录" : "", null);
        chart.ratios(4, c.civilIntact, c.militaryIntact);
        if (c.civilDamaged >= 0 || c.militaryDamaged >= 0)
            chart.detail("民厂受损", "民厂", number(c.civilDamaged), "军厂受损", "军厂", number(c.militaryDamaged));

        chart.foreign(c);
        if (c.tradeTurn >= 0 || c.importCost >= 0 || c.exportGain >= 0 || c.voyages >= 0
                || c.homeward >= 0 || c.waitingFuel >= 0 || c.shipReserve >= 0
                || c.dockProjects >= 0 || c.pausedDocks >= 0) {
            String turn = c.tradeTurn < 0 ? "-" : "第 " + c.tradeTurn + " 回合";
            chart.section("贸易与海运", "贸易结算 · " + turn, turn);
            chart.detail("进口占用民厂", "进口", number(c.importCost), "出口获得民厂", "出口", number(c.exportGain));
            chart.detail("航行记录", "航行", number(c.voyages), "其中返航", "返航", number(c.homeward));
            chart.detail("等待燃油", "等油", number(c.waitingFuel), "预备舰艇", "预备", number(c.shipReserve));
            chart.detail("船坞扩建", "扩建", number(c.dockProjects), "其中暂停", "暂停", number(c.pausedDocks));
        }

        chart.section("陆军战备", "装备达标线 85%", "达标线 85%");
        chart.ratios(0, c.staffing, c.equipped);
        chart.ratios(2, c.supplied, c.reserve);
        chart.shortage(c);

        if (c.absentMen >= 0 || c.meanOrg10 >= 0 || c.understaffed >= 0 || c.halfStrength >= 0
                || c.underEquipped >= 0 || c.training >= 0 || c.shortSupply >= 0 || c.prolonged >= 0) {
            chart.section("兵员与补给", "按现役师统计", "现役师");
            chart.detail("待补兵员", "待补", number(c.absentMen), "平均组织度", "组织", decimal(c.meanOrg10));
            chart.detail("缺编师", "缺编", number(c.understaffed), "不足半编", "半编", number(c.halfStrength));
            chart.detail("装备未达标", "缺装", number(c.underEquipped), "演训中", "演训", number(c.training));
            chart.detail("缺补给师", "缺补", number(c.shortSupply), "连续缺补3次以上", "连缺3+", number(c.prolonged));
        } else {
            chart.line("兵员与补给", "无记录", MUTED);
        }
        if (c.moving >= 0 || c.recruiting >= 0 || c.orders >= 0 || c.suspended >= 0
                || c.enabledPlans >= 0 || c.waitingPlans >= 0) {
            chart.section("行动与计划", "", "");
            chart.detail("移动中", "移动", number(c.moving), "招募批次", "招募", number(c.recruiting));
            chart.detail("当前命令", "命令", number(c.orders), "战斗暂停", "暂停", number(c.suspended));
            chart.detail("启用计划", "启用", number(c.enabledPlans), "等待开战", "待战", number(c.waitingPlans));
        }
        boolean available = false;
        for (int i = 0; i < ITEMS.length; i++)
            if (c.coverage[i] >= 0 || c.using[i] >= 0 || c.below[i] >= 0 || c.gap[i] >= 0
                    || c.target[i] >= 0 || c.stock[i] >= 0 || c.output[i] >= 0) available = true;
        if (available) {
            chart.section("装备调配", "补齐缺口 + 28% 储备", "缺口 + 28%");
            for (int i = 0; i < ITEMS.length; i++) {
                chart.equipment(ITEMS[i], c.coverage[i], c.using[i]);
                chart.detail("缺额", "缺额", number(c.gap[i]), "库存", "库存", number(c.stock[i]));
                chart.detail("目标", "目标", number(c.target[i]), "近期产量", "产量", number(c.output[i]));
                chart.divisions(c.below[i], c.using[i]);
            }
        } else {
            chart.section("装备调配", "无记录", "无记录");
        }

        boolean scrolling = chart.y > panelHeight;
        String title = c.name + (scrolling ? "  " + HINT : "");
        CountryChart399s22 header = new CountryChart399s22(pad, width, 0, chart.head, title, 2);
        header.heading(c, scrolling, pad);
        chart.rows.add(0, header);
        if (chart.y < panelHeight) {
            MenuElement last = chart.rows.get(chart.rows.size() - 1);
            last.setHeight(panelHeight - last.getPosY());
        }
        return chart.rows;
    }

    /** Keep the measured content height independent of the touchable panel filler. */
    private static final class Layout {
        final List<MenuElement> rows = new ArrayList<MenuElement>();
        final int pad, width, head, detail, graph;
        int y;

        Layout(int pad, int width, int rowHeight) {
            this.pad = pad;
            this.width = width;
            head = Math.min(rowHeight, CFG.TEXT_HEIGHT + 3 * pad);
            graph = Math.min(rowHeight, CFG.TEXT_HEIGHT + 2 * pad);
            detail = Math.min(rowHeight, CFG.TEXT_HEIGHT + pad);
        }

        CountryChart399s22 row(int height, String text, int count) {
            CountryChart399s22 row = new CountryChart399s22(pad, width, y, height, text, count);
            rows.add(row);
            y += height;
            return row;
        }

        void politics(CountryData399s22 c) {
            int gov = c.government, opp = c.opposition;
            if (gov < 0) return;
            if (opp < 0 || gov + opp > 1000) {
                section("朝野支持", "", "");
                progress("执政党", gov, GOVERNMENT);
                return;
            }
            int delta = gov - opp;
            String lead = delta == 0 ? "持平" : (delta > 0 ? "领先 " : "落后 ")
                    + decimal(Math.abs(delta)) + " 个百分点";
            section("朝野支持", "执政党" + lead, lead.replace(" ", "").replace("个百分点", "百分点"),
                    delta > 0 ? GOVERNMENT : delta < 0 ? OPPOSITION : IVORY);
            int other = 1000 - gov - opp;
            String text = "执政党 " + percent(gov) + "  最大在野 " + percent(opp) + "  其余 " + percent(other);
            boolean stacked = width - 2 * pad < 14 * CFG.TEXT_HEIGHT;
            CountryChart399s22 r = row(stacked ? detail + CFG.TEXT_HEIGHT : head, text, stacked ? 6 : 3);
            int span = r.right - r.left;
            // Partition once at the two cumulative boundaries. Keep each non-empty share visible.
            r.govEnd = Math.min(length(gov, span), span - (opp > 0 ? 1 : 0) - (other > 0 ? 1 : 0));
            r.oppEnd = Math.max(r.govEnd + (opp > 0 ? 1 : 0), length(gov + opp, span));
            if (opp == 0) r.oppEnd = r.govEnd;
            r.party(0, "执政党", gov, GOVERNMENT, stacked, pad);
            r.party(1, "最大在野", opp, OPPOSITION, stacked, pad);
            r.party(2, "其余", other, OTHER, stacked, pad);
        }

        void regions(CountryData399s22 c) {
            if (c.unhappyAreas < 0 && c.unhappyShare < 0 && c.lowestHappiness < 0 && c.peakRisk < 0) return;
            String areas = number(c.unhappyAreas);
            section("地方民情", areas + " 地幸福度低于 50%", areas + "地幸福度<50%");
            if (c.unhappyShare >= 0) {
                String value = percent(c.unhappyShare);
                CountryChart399s22 r = row(graph, "低幸福地区居民占比  " + value, 2);
                String caption = r.column < 6 * CFG.TEXT_HEIGHT ? "居民占比" : "低幸福地区居民占比";
                r.caption(caption, value, MUTED, IVORY, graph / 2, pad, 0.82f);
            }
            if (c.lowestHappiness >= 0)
                named("幸福度最低", "最低幸福度", c.unhappyPlace, c.lowestHappiness, BELOW, false);
            if (c.peakRisk >= 0)
                named("叛乱风险最高", "最高叛乱风险", c.riskPlace, c.peakRisk, OPPOSITION, false);
        }

        void research(CountryData399s22 c) {
            if (c.researchActive < 0 && c.researchProgress < 0 && c.leadingProgress < 0 && c.researchHalf < 0) return;
            if (c.researchActive == 0) {
                section("科研进展", "暂无在研课题", null);
                return;
            }
            String active = number(c.researchActive), half = number(c.researchHalf);
            section("科研进展", "在研 " + active + " 项  达到一半 " + half + " 项",
                    "在研" + active + " 达半" + half, SCIENCE);
            if (c.leadingProgress >= 0 || c.leadingProject != null)
                named("进度最高", "最快", c.leadingProject, c.leadingProgress, SCIENCE, true);
            if (c.researchProgress >= 0) progress("在研总进度", c.researchProgress, SCIENCE);
        }

        void industry(CountryData399s22 c) {
            if (c.buildCivil >= 0 || c.buildMilitary >= 0 || c.convertCivil >= 0
                    || c.convertMilitary >= 0 || c.blockedSites >= 0) {
                section("工厂建设", "缺槽待建 " + number(c.blockedSites), null);
                comparison("新建民厂", "民厂", c.buildCivil, "新建军厂", "军厂", c.buildMilitary, false);
                detail("民转军", "民转军", number(c.convertMilitary), "军转民", "军转民", number(c.convertCivil));
            }
            if (c.shortageTurns >= 0 || c.consumerPenalty >= 0 || c.rationTurns >= 0 || c.overtimeTurns >= 0) {
                section("消费与生产", "消费品与军工", "消费品");
                detail("连续短缺", "短缺", unit(c.shortageTurns, "次"), "军工减产", "减产", percent(c.consumerPenalty));
                detail("配给剩余", "配给", unit(c.rationTurns, "回合"), "加班剩余", "加班", unit(c.overtimeTurns, "回合"));
            }
        }

        void foreign(CountryData399s22 c) {
            boolean losses = c.armyLosses >= 0 && c.civilianDeaths >= 0 && (c.armyLosses > 0 || c.civilianDeaths > 0);
            if (losses || c.warRecords > 0) {
                String turn = c.warTurn < 0 ? "-" : "第 " + c.warTurn + " 回合";
                section("战争代价", "战报 · " + turn, turn);
                if (losses) {
                    line("军民损失构成", "战报记录 " + number(c.warRecords), MUTED);
                    comparison("军队伤亡", "军队", c.armyLosses, "平民死亡", "平民", c.civilianDeaths, true);
                } else {
                    line("战报记录", number(c.warRecords), MUTED);
                }
            }
            boolean prisoners = c.prisoners > 0 || c.captured > 0;
            if (!losses && c.warRecords <= 0 && (prisoners || c.peaceTurns > 0))
                section("战争代价", "", "");
            if (c.peaceTurns > 0)
                line("战后影响消退", "持续和平约 " + c.peaceTurns + " 回合", WATCH);
            if (prisoners) {
                if (c.prisoners >= 0 && c.captured >= 0) {
                    long diff = c.prisoners - c.captured;
                    String sign = diff > 0 ? "俘敌多 " : "被俘多 ";
                    String text = diff == 0 ? "持平" : sign + Math.abs(diff) + " 人";
                    CountryChart399s22 r = row(graph, "累计俘虏  " + text, 2);
                    if (diff != 0 && CFG.frontTextWidth(text) * 0.72f > r.column)
                        text = sign + compact(number(Math.abs(diff))) + " 人";
                    r.caption("累计俘虏", text, MUTED, diff < 0 ? BELOW : IVORY, graph / 2, pad, 0.82f);
                } else {
                    detail("累计俘敌", "俘敌", number(c.prisoners), "累计被俘", "被俘", number(c.captured));
                }
            }
            if (c.embargoes >= 0 || c.attaches >= 0) {
                section("对外行动", "涉及国家数", null);
                detail("对外禁运", "禁运", number(c.embargoes), "派驻武官", "武官", number(c.attaches));
            }
        }

        void shortage(CountryData399s22 c) {
            int item = c.criticalItem;
            if (item >= 0 && item < ITEMS.length && c.unmet > 0) {
                String title = ITEMS[item] + "告急";
                String need = "用完库存仍缺 " + c.unmet + " 件";
                CountryChart399s22 r = row(graph, title + "  " + need, 2);
                if (CFG.frontTextWidth(need) * 0.72f > r.column)
                    need = "仍缺 " + compact(number(c.unmet)) + " 件";
                r.caption(title, need, OPPOSITION, SHORTAGE, graph / 2, pad, 0.87f);
            } else if (c.bottleneck >= 0 && c.bottleneck < ITEMS.length) {
                line(ITEMS[c.bottleneck] + "储备不足", "覆盖 " + percent(c.coverage[c.bottleneck]), SHORTAGE);
            }
        }

        void progress(String title, int value, TextColor tint) {
            CountryChart399s22 r = row(graph, title + "  " + percent(value), 2);
            r.wide = true;
            r.ink = tint.foreground;
            r.first = length(value, r.right - r.left);
            r.caption(title, percent(value), MUTED, tint, r.barY / 2, pad, 0.82f);
        }

        void named(String caption, String brief, String name, int value, TextColor tint, boolean progress) {
            String place = name == null ? "" : name.replace('\n', ' ').replace('\r', ' ').trim();
            if (place.isEmpty()) place = "-";
            String reading = percent(value);
            boolean narrow = width - 2 * pad < 12 * CFG.TEXT_HEIGHT;
            int height = progress ? graph : detail;
            CountryChart399s22 r = row(height + (narrow ? detail : 0),
                    caption + "  " + place + "  " + reading, 3);
            if (progress) {
                r.wide = true;
                r.ink = tint.foreground;
                r.first = length(value, r.right - r.left);
            }
            int cy = (progress ? r.barY : r.getHeight()) / 2;
            if (narrow) {
                r.caption(brief, reading, MUTED, tint, detail / 2, pad, 0.76f);
                int room = r.right - r.left;
                r.labels[2] = new Label(UiLayout.fit(place, room, 0.78f), IVORY, 0.89f,
                        r.left, cy + detail / 2, room, false);
                return;
            }
            int span = r.right - r.left;
            int prefix = Math.min(span * 2 / 5, Math.round(CFG.TEXT_HEIGHT * 4.9f));
            int suffix = Math.min(span / 4, Math.round(CFG.frontTextWidth(reading) * 0.90f));
            int room = span - prefix - suffix - pad * 2;
            r.labels[0] = new Label(caption, MUTED, 0.78f, r.left, cy, prefix, false);
            r.labels[1] = new Label(UiLayout.fit(place, room, 0.78f), IVORY, 0.88f,
                    r.left + prefix + pad, cy, room, false);
            r.labels[2] = new Label(reading, tint, 0.88f, r.right, cy, suffix, true);
        }

        void comparison(String left, String shortLeft, long a, String right, String shortRight, long b,
                        boolean shares) {
            double total = (double) a + b;
            boolean valid = a >= 0 && b >= 0 && total > 0;
            int tenths = shares && valid ? (int) Math.round(1000.0 * a / total) : 0;
            String first = shares ? share(tenths, a, b) : number(a);
            String second = shares ? share(1000 - tenths, b, a) : number(b);
            CountryChart399s22 r = row(valid ? graph + pad : detail,
                    left + " " + first + "  " + right + " " + second, 4);
            if (valid) {
                int span = r.right - r.left;
                int pixels = (int) Math.round((double) a * span / total);
                r.split = a == 0 || b == 0 ? pixels : Math.max(1, Math.min(span - 1, pixels));
            }
            r.cell(0, left, shortLeft, first, pad);
            r.cell(1, right, shortRight, second, pad);
        }

        void section(String name, String note, String compact) {
            section(name, note, compact, MUTED);
        }

        void section(String name, String note, String compact, TextColor color) {
            CountryChart399s22 r = row(head, note.isEmpty() ? name : name + "  " + note, 2);
            r.ruleY = pad / 2;
            if (r.column < 6 * CFG.TEXT_HEIGHT && compact != null) note = compact;
            r.caption(name, note, GOLD, color, (head + r.ruleY) / 2, pad, 0.94f);
        }

        void line(String name, String value, TextColor color) {
            CountryChart399s22 r = row(graph, name + "  " + value, 2);
            r.caption(name, value, color, color, graph / 2, pad, 0.82f);
        }

        void ratios(int index, int a, int b) {
            String text = LABELS[index] + " " + percent(a) + "  " + LABELS[index + 1] + " " + percent(b);
            CountryChart399s22 r = row(graph, text, 4);
            r.ink = INK[index / 2];
            r.first = r.metric(0, index, a, pad);
            r.second = r.metric(1, index + 1, b, pad);
        }

        void detail(String left, String shortLeft, String a, String right, String shortRight, String b) {
            CountryChart399s22 r = row(detail, left + " " + a + "  " + right + " " + b, 4);
            r.cell(0, left, shortLeft, a, pad);
            r.cell(1, right, shortRight, b, pad);
        }

        void divisions(int below, int using) {
            int ready = below >= 0 && below <= using ? using - below : -1;
            comparison("未达标师", "未达", below, "达标师", "达标", ready, false);
        }

        void equipment(String item, int ratio, int using) {
            String coverage = using == 0 ? "无主装需求" : "覆盖 " + percent(ratio);
            String text = item + "  需用师数 " + number(using) + "  " + coverage;
            CountryChart399s22 r = row(head, text, 2);
            r.wide = true;
            r.ink = INK[1];
            r.first = using == 0 ? -1 : length(ratio, r.right - r.left);
            String title = item + " · " + number(using) + " 师";
            if (using < 0 || CFG.frontTextWidth(title) * 0.79f > r.column) title = item;
            r.caption(title, coverage, IVORY, ratio < 0 ? MUTED : GOLD,
                    (r.barY + pad) / 2, pad, 0.88f);
        }
    }

    private void party(int i, String name, int value, TextColor color, boolean stacked, int pad) {
        int span = (right - left - 2 * pad) / 3;
        int x = left + i * (span + pad);
        if (stacked) {
            labels[2 * i] = new Label(name, color, 0.73f, x, barY / 4, span, false);
            labels[2 * i + 1] = new Label(percent(value), color, 0.81f, x, barY * 3 / 4, span, false);
        } else {
            String text = name + " " + percent(value);
            int size = Math.min(span, Math.round(CFG.frontTextWidth(text) * 0.85f));
            labels[i] = new Label(text, color, 0.85f, x + i * (span - size) / 2, barY / 2, span, false);
        }
    }

    private static String share(int ratio, long value, long rest) {
        if (value > 0 && ratio == 0) return "<0.1%";
        if (rest > 0 && ratio == 1000) return ">99.9%";
        return percent(ratio);
    }

    private void caption(String name, String note, TextColor color, TextColor tint, int cy, int pad, float scale) {
        int room = right - left;
        if (!note.isEmpty()) {
            int width = Math.min(Math.round(CFG.frontTextWidth(name) * scale), (room - pad) / 2);
            labels[1] = new Label(note, tint, 0.79f, right, cy, room - width - pad, true);
            room = width;
        }
        labels[0] = new Label(name, color, scale, left, cy, room, false);
    }

    private void heading(CountryData399s22 country, boolean scrolling, int pad) {
        id = country.id;
        marker = new Color(country.color);
        int cy = getHeight() / 2;
        flagH = Math.max(1, Math.round(CFG.TEXT_HEIGHT * 0.80f));
        flagW = Math.max(1, Math.round(CFG.TEXT_HEIGHT * 1.30f));
        flagY = cy - flagH / 2;
        int x = left + flagW + pad * 2;
        int room = right - x;
        int hint = Math.round(CFG.frontTextWidth(HINT) * 0.75f);
        if (scrolling && room - hint - 2 * pad >= 4 * CFG.TEXT_HEIGHT) {
            labels[1] = new Label(HINT, MUTED, 0.75f, right, cy, hint, true);
            room -= hint + 2 * pad;
        }
        String name = UiLayout.fit(country.name, room, 0.80f);
        labels[0] = new Label(name, WATCH, 1.04f, x, cy, room, false);
    }

    private static String unit(int value, String suffix) {
        return value < 0 ? "-" : value + suffix;
    }

    private static String number(long value) {
        return value < 0 ? "-" : Long.toString(value);
    }

    private static String decimal(int value) {
        if (value < 0) return "-";
        return value % 10 == 0 ? Integer.toString(value / 10) : value / 10 + "." + value % 10;
    }

    private static String percent(int value) {
        return value < 0 ? "-" : decimal(value) + "%";
    }

    private static String compact(String value) {
        if (value.length() < 5) return value;
        for (int i = 0; i < value.length(); i++)
            if (value.charAt(i) < '0' || value.charAt(i) > '9') return value;
        long n;
        try {
            n = Long.parseLong(value);
        } catch (NumberFormatException outOfRange) {
            return value;
        }
        long unit = 10000;
        String suffix = "万";
        if (n >= 10000000000000000L) {
            unit = 10000000000000000L;
            suffix = "京";
        } else if (n >= 1000000000000L) {
            unit = 1000000000000L;
            suffix = "万亿";
        } else if (n >= 100000000L) {
            unit = 100000000L;
            suffix = "亿";
        }
        int digit = (int) (n % unit / (unit / 10));
        return n / unit + (digit == 0 ? "" : "." + digit) + suffix;
    }

    private void cell(int side, String name, String shortName, String value, int pad) {
        int x = side == 0 ? left : right - column;
        int cy = (split < 0 ? getHeight() : barY) / 2;
        if (column < 6 * CFG.TEXT_HEIGHT) name = shortName;
        int cap = Math.min(Math.round(CFG.frontTextWidth(name) * 0.79f), (column - pad) * 2 / 3);
        int room = column - cap - pad;
        if (CFG.frontTextWidth(value) * 0.74f > room) value = compact(value);
        labels[side * 2] = new Label(name, MUTED, 0.79f, x, cy, cap, false);
        TextColor color = split < 0 ? IVORY : side == 0 ? BELOW : READY;
        labels[side * 2 + 1] = new Label(value, color, 0.87f, x + column, cy, room, true);
    }

    private static int length(int value, int width) {
        if (value <= 0) return value;
        if (value == 1000) return width;
        return Math.max(1, Math.min(width - 1, Math.round(value * width / 1000f)));
    }

    private int metric(int side, int index, int value, int gap) {
        int x = side == 0 ? left : right - column;
        String caption = column >= 7 * CFG.TEXT_HEIGHT ? LABELS[index] : SHORT[index];
        int cap = Math.min(column / 2, Math.round(CFG.frontTextWidth(caption) * 0.81f));
        int room = column - cap - gap;
        int cy = barY / 2;
        String reading = percent(value);
        // Rounding in a narrow viewport must not turn partial coverage into 0% or 100%.
        if (value >= 10 && value <= 990 && CFG.frontTextWidth(reading) * 0.72f > room)
            reading = (value + 5) / 10 + "%";
        labels[2 * side] = new Label(caption, MUTED, 0.81f, x, cy, cap, false);
        labels[2 * side + 1] = new Label(reading, value < 0 ? MUTED : IVORY,
                0.88f, x + column, cy, room, true);
        // Missing observations have no track. A reported zero has an empty track.
        return length(value, column);
    }

    @Override
    protected String getText() {
        return text;
    }

    private void flag(SpriteBatch batch, int x, int y) {
        // Never retain a texture or request a flag load. getFlag alone can return a random flag.
        Game game = CFG.game;
        Civilization civ = game != null && id < game.getCivsSize() ? game.getCiv(id) : null;
        if (civ != null && civ.getCivID() == id && !civ.getFlag_IsNull()) {
            Image flag = civ.getFlag();
            if (flag != null) {
                batch.setColor(Color.WHITE);
                flag.draw(batch, x, y - flag.getHeight(), flagW, flagH);
                return;
            }
        }
        AdaptiveUi$Theme.rect(batch, x, y, flagW, flagH, marker);
    }

    private void bar(SpriteBatch batch, int x, int y, int length) {
        if (length < 0) return;
        AdaptiveUi$Theme.rect(batch, x, y, wide ? right - left : column, barH, TRACK);
        if (length > 0) AdaptiveUi$Theme.rect(batch, x, y, length, barH, ink);
    }

    @Override
    protected void draw(SpriteBatch batch, int ox, int oy, boolean active, boolean scrollable) {
        int x = ox + getPosX(), y = oy + getPosY();
        BitmapFont font = CFG.fontMain;
        if (font == null || batch == null || !batch.isDrawing()) return;
        if (font.getData() == null || font.getColor() == null) return;
        float sx = font.getData().scaleX, sy = font.getData().scaleY;
        float saved = batch.getPackedColor();
        SAVED_BATCH.set(batch.getColor());
        SAVED_FONT.set(font.getColor());
        try {
            if (ruleY >= 0) AdaptiveUi$Theme.rect(batch, x + left, y + ruleY, right - left, 1, RULE);
            if (marker != null) {
                flag(batch, x + left, y + flagY);
            } else if (ink != null) {
                bar(batch, x + left, y + barY, first);
                bar(batch, x + right - column, y + barY, second);
            }
            if (govEnd >= 0) {
                int h = barH + Math.max(1, barH / 2);
                int top = y + barY + barH - h;
                AdaptiveUi$Theme.rect(batch, x + left, top, govEnd, h, GOVERNMENT.foreground);
                AdaptiveUi$Theme.rect(batch, x + left + govEnd, top, oppEnd - govEnd, h, OPPOSITION.foreground);
                AdaptiveUi$Theme.rect(batch, x + left + oppEnd, top, right - left - oppEnd, h, OTHER.foreground);
            }
            if (split >= 0) {
                int h = Math.max(1, barH / 2);
                AdaptiveUi$Theme.rect(batch, x + left, y + barY, split, h, BELOW.foreground);
                AdaptiveUi$Theme.rect(batch, x + left + split, y + barY, right - left - split, h, READY.foreground);
            }
            for (Label label : labels) {
                if (label == null) continue;
                font.getData().setScale(label.scale);
                label.draw(font, batch, x, y);
            }
        } finally {
            batch.setPackedColor(saved);
            batch.getColor().set(SAVED_BATCH);
            font.getData().setScale(sx, sy);
            font.setColor(SAVED_FONT);
        }
    }
}
