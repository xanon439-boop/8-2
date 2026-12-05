package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.List;

/**
 * 看板 BoardLayout400 离线版式探针：只依赖 java.util 与 BoardLayout400，不依赖游戏类。
 * 覆盖 8 组常见屏幕参数、安全区留白、三页样例卡片与多种滚动位置，核对全部版式与触控约束。
 */
public final class LayoutProbe {
    private static final int T = BoardLayout400.TONE_TEXT;
    private static final int DIM = BoardLayout400.TONE_DIM;
    private static final int GOOD = BoardLayout400.TONE_GOOD;
    private static final int BAD = BoardLayout400.TONE_BAD;
    private static final int GOLD = BoardLayout400.TONE_GOLD;

    private static final class Screen {
        final int w;
        final int h;
        final float density;
        final int left;
        final int top;
        final int right;
        final int bottom;

        Screen(int w, int h, float density, int left, int top, int right, int bottom) {
            this.w = w;
            this.h = h;
            this.density = density;
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
        }

        BoardLayout400.Params params(int page, int scroll) {
            BoardLayout400.Params p = new BoardLayout400.Params();
            p.width = w;
            p.height = h;
            p.density = density;
            p.left = left;
            p.top = top;
            p.right = right;
            p.bottom = bottom;
            p.textHeight = Math.round(14f * density);
            p.padding = Math.round(2.5f * density);
            p.page = page;
            p.scroll = scroll;
            return p;
        }

        String label() {
            return w + "x" + h + "@" + density + "(" + left + "," + top + "," + right + "," + bottom + ")";
        }
    }

    private static final Screen[] SCREENS = new Screen[] {
            new Screen(1280, 720, 2.0f, 0, 0, 0, 0),
            new Screen(1920, 1080, 2.63f, 0, 0, 0, 0),
            new Screen(2400, 1080, 2.75f, 0, 0, 0, 0),
            new Screen(2340, 1080, 3.0f, 132, 66, 0, 0),
            new Screen(2400, 1080, 2.75f, 0, 0, 132, 66),
            new Screen(1600, 720, 2.0f, 0, 0, 0, 0),
            new Screen(2048, 1536, 2.0f, 0, 0, 0, 0),
            new Screen(2560, 1600, 2.5f, 0, 40, 0, 0)
    };

    private static BoardLayout400.Measure measureFor(final int th) {
        return new BoardLayout400.Measure() {
            @Override
            public int width(String s) {
                if (s == null || s.isEmpty()) return 0;
                int w = 0;
                for (int i = 0; i < s.length(); ) {
                    int cp = s.codePointAt(i);
                    w += cp < 128 ? th / 2 : th;
                    i += Character.charCount(cp);
                }
                return w;
            }
        };
    }

    private static List<List<BoardLayout400.Card>> samplePages() {
        List<List<BoardLayout400.Card>> pages = new ArrayList<List<BoardLayout400.Card>>();
        pages.add(politicsCards());
        pages.add(industryCards());
        pages.add(navyCards());
        return pages;
    }

    private static List<BoardLayout400.Card> politicsCards() {
        List<BoardLayout400.Card> list = new ArrayList<BoardLayout400.Card>();

        // 卡片 1：带按钮 + 4 行（1 行 bar，1 行长 detail 约 60 个汉字，2 行 action>=0）
        BoardLayout400.Card c1 = new BoardLayout400.Card("国策与长期规划").button("国策树 ›", 1);
        c1.add("当前国策", "四年工业重整计划").tone(GOLD).bar(0.65f, GOLD);
        c1.add("预期效果", "民工与基建加速").tone(T)
                .detail("完成此项国策后可提升全国工业动员能力与铁路运输效率，缩短新建民用工厂与军用工厂的施工周期，并为后续重整军备解锁关键国家精神与改革决议。");
        c1.add("切换研究方向", "可选 6 项").tone(GOOD).action(2);
        c1.add("查看前置条件", "已满足 3 / 4").tone(DIM).action(3);
        list.add(c1);

        // 卡片 2：政府（3 行，含 segs 4 段与很长 value 约 30 个汉字）
        BoardLayout400.Card c2 = new BoardLayout400.Card("政府");
        BoardLayout400.Line seats = c2.add("议会席位分布", "执政联盟");
        seats.segs = new float[] {0.42f, 0.28f, 0.18f, 0.12f};
        seats.segTones = new int[] {GOLD, GOOD, DIM, BAD};
        seats.detail("金：执政党 42% · 绿：温和派 28% · 灰：中立派 18% · 红：反对派 12%");
        c2.add("执政纲领", "全国工业动员与战时统制经济委员会联合特别执行总署第一期试点方案").tone(GOLD);
        c2.add("政治点", "145 · +2.4").tone(T);
        list.add(c2);

        // 卡片 3：法案（4 行，含很长 label 约 25 个汉字、短 value、长 value、action>=0）
        BoardLayout400.Card c3 = new BoardLayout400.Card("国家法案与动员体制");
        c3.add("跨海作战与战略物资统配最高协同委员会战时特别指令", "生效").tone(GOLD).action(4);
        c3.add("经济法案", "部分动员").tone(GOLD).action(5).detail("消费品占用 20% · 军工建造速度 +10%");
        c3.add("征兵法案", "有限征兵制度与地方预备役常备动员补充条例长期施行标准").tone(T).action(6);
        c3.add("贸易法案", "出口导向").tone(DIM);
        list.add(c3);

        // 卡片 4：内阁顾问（带按钮，5 行）
        BoardLayout400.Card c4 = new BoardLayout400.Card("内阁顾问").button("顾问 ›", 7);
        c4.add("工业部长", "沈明远").tone(GOLD).detail("民用工厂施工速度 +10% · 基础设施建造速度 +10%");
        c4.add("军需总监", "周振华").tone(GOLD).action(8);
        c4.add("外交顾问", "林致远").tone(T);
        c4.add("槽位 4", "空缺").tone(DIM).action(9);
        c4.add("槽位 5", "空缺").tone(DIM);
        list.add(c4);

        // 卡片 5：决议（带按钮，2 行）
        BoardLayout400.Card c5 = new BoardLayout400.Card("决议").button("决议 ›", 10);
        c5.add("可执行的决议", "3 项").tone(GOOD);
        c5.add("本国政党决议", "可办 2 项").tone(GOOD).action(11);
        list.add(c5);

        return list;
    }

    private static List<BoardLayout400.Card> industryCards() {
        List<BoardLayout400.Card> list = new ArrayList<BoardLayout400.Card>();

        // 卡片 1：民用工厂（含 4 段 segs、bar、detail、按钮）
        BoardLayout400.Card c1 = new BoardLayout400.Card("民用工厂（民工）").button("建造 ›", 11);
        BoardLayout400.Line seg = c1.add("民工去向", "48 座");
        seg.segs = new float[] {0.25f, 0.45f, 0.10f, 0.20f};
        seg.segTones = new int[] {DIM, GOLD, BAD, GOOD};
        seg.detail("灰：消费品 12 · 金：施工 22 · 红：修复 5 · 绿：空闲 9");
        c1.add("消费品占用", "25.0%").tone(DIM).detail("维持民生要占用一部分民工，经济法案越偏战时占用越少。");
        c1.add("空闲民工", "9 / 36").tone(GOOD).bar(0.25f, GOOD);
        c1.add("工厂施工速度", "115.0%").tone(T);
        list.add(c1);

        // 卡片 2：军工与船坞
        BoardLayout400.Card c2 = new BoardLayout400.Card("军工与船坞").button("生产 ›", 12);
        c2.add("军用工厂", "28 / 30").bar(28f / 30f, GOLD).detail("生产装备，在“生产”里安排生产线。");
        c2.add("船坞", "14 / 16").bar(14f / 16f, GOLD).action(13).detail("造军舰和运输船，点这一行打开造舰。");
        list.add(c2);

        // 卡片 3：库存与产出
        BoardLayout400.Card c3 = new BoardLayout400.Card("库存与产出").button("贸易 ›", 14);
        c3.add("装备总库存", "18.4k");
        c3.add("燃油", "64.2k");
        c3.add("上回合产量", "1.9k");
        c3.add("占领区产能", "40%").tone(DIM);
        list.add(c3);

        // 卡片 4：建造队列（40 行，每行 action>=0 并带 detail）
        BoardLayout400.Card c4 = new BoardLayout400.Card("建造队列 · 40 项").button("建造 ›", 15);
        String[] kinds = new String[] {"民用工厂", "军用工厂", "海军船坞", "铁路干线", "防空阵地"};
        for (int i = 0; i < 40; i++) {
            int alloc = (i % 15) + 1;
            int limit = 15;
            String label = kinds[i % kinds.length] + " #" + (i + 1);
            String value = "产能 " + alloc + " / " + limit;
            c4.add(label, value)
                    .tone(alloc > 3 ? T : BAD)
                    .bar(alloc / (float) limit, alloc > 3 ? GOLD : BAD)
                    .action(200 + i)
                    .detail("第 " + (i + 1) + " 号工业省 · 预计剩余 " + ((i % 9) + 2) + " 回合完工");
        }
        list.add(c4);

        return list;
    }

    private static List<BoardLayout400.Card> navyCards() {
        List<BoardLayout400.Card> list = new ArrayList<BoardLayout400.Card>();

        // 卡片 1：海军概况
        BoardLayout400.Card c1 = new BoardLayout400.Card("海军概况").button("舰队界面 ›", 23);
        c1.add("在役舰队", "12 支 · 96 艘");
        c1.add("预备舰", "14 艘").tone(GOLD);
        c1.add("船坞", "14 / 16 座").action(13).detail("点这一行打开造舰。");
        c1.add("预备舰出航", "14 艘").action(21).detail("编成新舰队出港。");
        c1.add("预备舰补入现有舰队", "14 艘").action(22);
        list.add(c1);

        // 卡片 2：舰队（12 行，每行 action>=0）
        BoardLayout400.Card c2 = new BoardLayout400.Card("舰队 · 12 支");
        String[] areas = new String[] {"北海巡逻区", "大西洋护航线", "地中海封锁区", "海峡主力锚地"};
        for (int i = 0; i < 12; i++) {
            int ships = 6 + (i % 5) * 2;
            c2.add("第 " + (i + 1) + " 远洋主力打击舰队", ships + " 艘")
                    .tone(GOLD)
                    .action(100 + i)
                    .detail(areas[i % areas.length] + " · 战列舰 2 · 巡洋舰 3 · 驱逐舰 " + (ships - 5));
        }
        list.add(c2);

        // 卡片 3：按钮文字很长（约 12 个汉字），验证按钮文字被截断并补省略号
        BoardLayout400.Card c3 = new BoardLayout400.Card("联合司令部").button("远洋主力舰队联合打击指挥总署 ›", 24);
        c3.add("状态", "待命").tone(DIM);
        list.add(c3);

        return list;
    }

    private static void fail(String screen, String page, int scroll, String rule, String detail) {
        System.err.println("看板版式断言失败 | 屏幕=" + screen + " | 页=" + page + " | scroll=" + scroll
                + " | 断言=" + rule + " | 详情=" + detail);
        System.exit(1);
    }

    private static void checkLayout(Screen sc, int pageIdx, int reqScroll,
            BoardLayout400.Params p, List<BoardLayout400.Card> cards,
            BoardLayout400.Layout l, BoardLayout400.Measure m) {
        String sLabel = sc.label();
        String pName = BoardLayout400.TABS[pageIdx];

        // 断言 4：scroll 被夹在 [0, maxScroll]；maxScroll == max(0, contentH - bodyH)
        int expectedMaxScroll = Math.max(0, l.contentH - l.bodyH);
        if (l.maxScroll != expectedMaxScroll) {
            fail(sLabel, pName, reqScroll, "4.maxScroll",
                    "maxScroll=" + l.maxScroll + " expected=" + expectedMaxScroll
                            + " (contentH=" + l.contentH + ", bodyH=" + l.bodyH + ")");
        }
        int expectedScroll = Math.max(0, Math.min(reqScroll, l.maxScroll));
        if (l.scroll < 0 || l.scroll > l.maxScroll || l.scroll != expectedScroll) {
            fail(sLabel, pName, reqScroll, "4.scroll夹紧",
                    "scroll=" + l.scroll + " expected=" + expectedScroll + " maxScroll=" + l.maxScroll);
        }

        // 断言 1、2、5：逐个 Hot 检查安全区、最小触控尺寸、正文范围
        int safeX0 = p.left;
        int safeY0 = p.top;
        int safeX1 = p.width - p.right;
        int safeY1 = p.height - p.bottom;
        for (int i = 0; i < l.hots.size(); i++) {
            BoardLayout400.Hot h = l.hots.get(i);
            if (h.x < safeX0 || h.y < safeY0 || h.x + h.w > safeX1 || h.y + h.h > safeY1) {
                fail(sLabel, pName, reqScroll, "1.安全区",
                        "hot[" + i + "] id=" + h.id + " rect=[" + h.x + "," + h.y + "," + (h.x + h.w) + "," + (h.y + h.h)
                                + "] safe=[" + safeX0 + "," + safeY0 + "," + safeX1 + "," + safeY1 + "]");
            }
            if (h.w < l.touch || h.h < l.touch) {
                fail(sLabel, pName, reqScroll, "2.最小触控尺寸",
                        "hot[" + i + "] id=" + h.id + " w=" + h.w + " h=" + h.h + " touch=" + l.touch);
            }
            if (h.id == BoardLayout400.HOT_CARD || h.id == BoardLayout400.HOT_LINE) {
                if (h.y < l.bodyY || h.y + h.h > l.bodyY + l.bodyH) {
                    fail(sLabel, pName, reqScroll, "5.正文范围",
                            "hot[" + i + "] id=" + h.id + " arg=" + h.arg + "," + h.arg2
                                    + " y=[" + h.y + "," + (h.y + h.h) + ") bodyY=[" + l.bodyY + "," + (l.bodyY + l.bodyH) + ")");
                }
            }
        }

        // 断言 3：任意两 Hot 不重叠，且水平重叠时竖直间距 >= gap、竖直重叠时水平间距 >= gap（等价于外扩 gap/2 矩形不相交）
        for (int i = 0; i < l.hots.size(); i++) {
            BoardLayout400.Hot a = l.hots.get(i);
            for (int j = i + 1; j < l.hots.size(); j++) {
                BoardLayout400.Hot b = l.hots.get(j);
                int dx = Math.max(b.x - (a.x + a.w), a.x - (b.x + b.w));
                int dy = Math.max(b.y - (a.y + a.h), a.y - (b.y + b.h));
                if (dx < 0 && dy < 0) {
                    fail(sLabel, pName, reqScroll, "3.Hot重叠",
                            "hot[" + i + "](id=" + a.id + "," + a.arg + "," + a.arg2 + ") 与 hot[" + j + "](id=" + b.id
                                    + "," + b.arg + "," + b.arg2 + ") 重叠");
                }
                if (dx < l.gap && dy < l.gap) {
                    fail(sLabel, pName, reqScroll, "3.Hot间距不足",
                            "hot[" + i + "](id=" + a.id + "," + a.arg + "," + a.arg2 + ") 与 hot[" + j + "](id=" + b.id
                                    + "," + b.arg + "," + b.arg2 + ") dx=" + dx + " dy=" + dy + " gap=" + l.gap);
                }
            }
        }

        // 断言 6：PlacedCard 横向范围、同列不重叠且间距 >= gap、异列横向不重叠
        for (int i = 0; i < l.cards.size(); i++) {
            BoardLayout400.PlacedCard a = l.cards.get(i);
            if (a.x < l.bodyX || a.x + a.w > l.bodyX + l.bodyW) {
                fail(sLabel, pName, reqScroll, "6.卡片横向越界",
                        "card[" + i + "] x=[" + a.x + "," + (a.x + a.w) + "] bodyX=[" + l.bodyX + "," + (l.bodyX + l.bodyW) + "]");
            }
            for (int j = i + 1; j < l.cards.size(); j++) {
                BoardLayout400.PlacedCard b = l.cards.get(j);
                if (a.x == b.x) {
                    int dy = Math.max(b.y - (a.y + a.h), a.y - (b.y + b.h));
                    if (dy < l.gap) {
                        fail(sLabel, pName, reqScroll, "6.同列卡片间距",
                                "card[" + i + "] 与 card[" + j + "] dy=" + dy + " gap=" + l.gap);
                    }
                } else {
                    if (a.x < b.x + b.w && b.x < a.x + a.w) {
                        fail(sLabel, pName, reqScroll, "6.不同列卡片横向重叠",
                                "card[" + i + "] x=[" + a.x + "," + (a.x + a.w) + "] card[" + j + "] x=[" + b.x + "," + (b.x + b.w) + "]");
                    }
                }
            }
        }

        // 断言 7：文字宽度与截断省略号
        for (int i = 0; i < cards.size(); i++) {
            BoardLayout400.Card card = cards.get(i);
            BoardLayout400.PlacedCard pc = l.cards.get(i);
            int inner = pc.w - l.pad * 4;
            int titleW = (pc.buttonW > 0 ? pc.buttonX - l.pad : pc.x + pc.w - l.pad * 2) - (pc.x + l.pad * 2);
            if (m.width(pc.title) > titleW) {
                fail(sLabel, pName, reqScroll, "7.标题超宽",
                        "card[" + i + "] title=\"" + pc.title + "\" w=" + m.width(pc.title) + " titleW=" + titleW);
            }
            if (!pc.title.equals(card.title) && !pc.title.endsWith("…")) {
                fail(sLabel, pName, reqScroll, "7.标题截断缺省略号",
                        "card[" + i + "] title=\"" + pc.title + "\" orig=\"" + card.title + "\"");
            }
            if (pc.buttonW > 0) {
                int btnInner = pc.buttonW - l.pad * 2;
                if (m.width(pc.button) > btnInner) {
                    fail(sLabel, pName, reqScroll, "7.按钮文字超宽",
                            "card[" + i + "] button=\"" + pc.button + "\" w=" + m.width(pc.button) + " btnInner=" + btnInner);
                }
                if (card.button != null && !pc.button.equals(card.button) && !pc.button.endsWith("…")) {
                    fail(sLabel, pName, reqScroll, "7.按钮截断缺省略号",
                            "card[" + i + "] button=\"" + pc.button + "\" orig=\"" + card.button + "\"");
                }
            }
            for (int k = 0; k < card.lines.size(); k++) {
                BoardLayout400.Line line = card.lines.get(k);
                BoardLayout400.PlacedLine pl = pc.lines.get(k);
                int lw = m.width(pl.label);
                int vw = m.width(pl.value);
                if (lw + vw > inner) {
                    fail(sLabel, pName, reqScroll, "7.行文字超宽",
                            "card[" + i + "].line[" + k + "] lw=" + lw + " vw=" + vw + " inner=" + inner);
                }
                if (!pl.label.equals(line.label) && !pl.label.endsWith("…")) {
                    fail(sLabel, pName, reqScroll, "7.label截断缺省略号",
                            "card[" + i + "].line[" + k + "] label=\"" + pl.label + "\"");
                }
                if (!pl.value.equals(line.value) && !pl.value.endsWith("…")) {
                    fail(sLabel, pName, reqScroll, "7.value截断缺省略号",
                            "card[" + i + "].line[" + k + "] value=\"" + pl.value + "\"");
                }
                int detailH = pl.detail.size() * (l.th + l.pad / 2);
                if (detailH > l.bodyH) {
                    fail(sLabel, pName, reqScroll, "7.detail超正文高",
                            "card[" + i + "].line[" + k + "] detailH=" + detailH + " bodyH=" + l.bodyH);
                }
                for (int d = 0; d < pl.detail.size(); d++) {
                    String ds = pl.detail.get(d);
                    int dw = m.width(ds);
                    if (dw > inner) {
                        fail(sLabel, pName, reqScroll, "7.detail折行超宽",
                                "card[" + i + "].line[" + k + "].detail[" + d + "] w=" + dw + " inner=" + inner);
                    }
                }
            }
        }
    }

    private static boolean hasHotLine(BoardLayout400.Layout l, int cardIdx, int lineIdx) {
        for (int i = 0; i < l.hots.size(); i++) {
            BoardLayout400.Hot h = l.hots.get(i);
            if (h.id == BoardLayout400.HOT_LINE && h.arg == cardIdx && h.arg2 == lineIdx) return true;
        }
        return false;
    }

    private static void checkReachability(Screen sc, int pageIdx, List<BoardLayout400.Card> cards,
            BoardLayout400.Layout base, BoardLayout400.Measure m) {
        String sLabel = sc.label();
        String pName = BoardLayout400.TABS[pageIdx];
        for (int i = 0; i < cards.size(); i++) {
            BoardLayout400.Card card = cards.get(i);
            BoardLayout400.PlacedCard pc = base.cards.get(i);
            for (int k = 0; k < card.lines.size(); k++) {
                BoardLayout400.Line line = card.lines.get(k);
                if (line.action < 0) continue;
                BoardLayout400.PlacedLine pl = pc.lines.get(k);
                int low = Math.max(0, pc.y + pl.y + pl.h - base.bodyH);
                int high = Math.min(base.maxScroll, pc.y + pl.y);
                boolean reachable = false;
                if (low <= high) {
                    int candidate = low;
                    BoardLayout400.Params p = sc.params(pageIdx, candidate);
                    BoardLayout400.Layout l = BoardLayout400.compute(p, cards, m);
                    reachable = hasHotLine(l, i, k);
                }
                if (!reachable) {
                    // 兜底按 1 像素步长确认，避免直接计算遗漏
                    for (int s = 0; s <= base.maxScroll; s++) {
                        BoardLayout400.Params p = sc.params(pageIdx, s);
                        BoardLayout400.Layout l = BoardLayout400.compute(p, cards, m);
                        if (hasHotLine(l, i, k)) {
                            reachable = true;
                            break;
                        }
                    }
                }
                if (!reachable) {
                    fail(sLabel, pName, -1, "8.可点行可达性",
                            "card[" + i + "].line[" + k + "] y=" + (pc.y + pl.y) + " h=" + pl.h
                                    + " bodyH=" + base.bodyH + " maxScroll=" + base.maxScroll);
                }
            }
        }
    }

    private static void checkFit() {
        BoardLayout400.Measure m = measureFor(20);
        String sample = "测试文字";
        int ell = m.width("…");
        int oneEll = m.width(sample.substring(0, 1) + "…");
        int full = m.width(sample);
        String r0 = BoardLayout400.fit(sample, 0, m);
        if (!"".equals(r0)) {
            fail("-", "-", 0, "fit.宽度0", "期望 \"\" 实际 \"" + r0 + "\"");
        }
        String rTiny = BoardLayout400.fit(sample, ell - 1, m);
        if (!"".equals(rTiny)) {
            fail("-", "-", 0, "fit.小于省略号", "期望 \"\" 实际 \"" + rTiny + "\"");
        }
        String rEll = BoardLayout400.fit(sample, ell, m);
        if (!"…".equals(rEll)) {
            fail("-", "-", 0, "fit.只够省略号", "期望 \"…\" 实际 \"" + rEll + "\"");
        }
        String rNarrow = BoardLayout400.fit(sample, oneEll - 1, m);
        if (!"…".equals(rNarrow)) {
            fail("-", "-", 0, "fit.比1字+省略号窄", "期望 \"…\" 实际 \"" + rNarrow + "\"");
        }
        String rFull = BoardLayout400.fit(sample, full, m);
        if (!sample.equals(rFull)) {
            fail("-", "-", 0, "fit.正好够全文", "期望 \"" + sample + "\" 实际 \"" + rFull + "\"");
        }
    }

    public static void main(String[] args) {
        checkFit();
        List<List<BoardLayout400.Card>> pages = samplePages();
        boolean sawButtonTruncated = false;

        for (int si = 0; si < SCREENS.length; si++) {
            Screen sc = SCREENS[si];
            StringBuilder summary = new StringBuilder();
            summary.append(sc.label());

            for (int page = 0; page < pages.size(); page++) {
                List<BoardLayout400.Card> cards = pages.get(page);
                BoardLayout400.Params p0 = sc.params(page, 0);
                if (!BoardLayout400.usable(p0)) {
                    fail(sc.label(), BoardLayout400.TABS[page], 0, "usable为真", "BoardLayout400.usable 返回 false");
                }
                BoardLayout400.Measure m = measureFor(p0.textHeight);
                BoardLayout400.Layout l0 = BoardLayout400.compute(p0, cards, m);
                for (int ci = 0; ci < cards.size(); ci++) {
                    BoardLayout400.Card card = cards.get(ci);
                    BoardLayout400.PlacedCard pc = l0.cards.get(ci);
                    if (card.button != null && pc.buttonW > 0 && !pc.button.equals(card.button) && pc.button.endsWith("…")) {
                        sawButtonTruncated = true;
                    }
                }
                int maxScroll = l0.maxScroll;

                int[] scrolls = new int[] {0, maxScroll / 2, maxScroll, -50, maxScroll + 500};
                for (int k = 0; k < scrolls.length; k++) {
                    int s = scrolls[k];
                    BoardLayout400.Params ps = sc.params(page, s);
                    BoardLayout400.Layout ls = (s == 0) ? l0 : BoardLayout400.compute(ps, cards, m);
                    checkLayout(sc, page, s, ps, cards, ls, m);
                }
                checkReachability(sc, page, cards, l0, m);

                summary.append(" | ")
                        .append(BoardLayout400.TABS[page])
                        .append(": cols=").append(l0.columns)
                        .append(" contentH=").append(l0.contentH)
                        .append(" maxScroll=").append(l0.maxScroll);
            }
            System.out.println(summary.toString());
        }

        if (!sawButtonTruncated) {
            fail("-", "-", 0, "长按钮截断", "未在任何屏幕触发长按钮文字截断");
        }

        // 另断言：640x360 density 2 时 usable 为假
        Screen small = new Screen(640, 360, 2.0f, 0, 0, 0, 0);
        if (BoardLayout400.usable(small.params(0, 0))) {
            fail(small.label(), "-", 0, "小屏usable为假", "640x360@2.0 预期 usable=false 但返回了 true");
        }

        System.out.println("看板版式：全部通过");
    }
}
