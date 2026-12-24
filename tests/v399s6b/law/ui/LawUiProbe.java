package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.Arrays;
import java.util.List;

/**
 * v400 法律与政党整屏面板界面回归（JVM 离线，LawDesk400、LawData400、Law400、DipDesk400 等为候选 DEX 里的真实类，
 * 世界对象与规则类为替身；规则本身由 LawRuleProbe 用真实类逐项核对）：
 *  1. 四种屏幕下三个类别的所有可点区域不小于 48 dp、互不重叠、间距不小于 8 dp、不出安全区，名称与代价不被截断，放不下时回落旧菜单；
 *  2. 与外交面板、贸易面板互斥，打开时触控、滚轮、返回键全部被拦截，返回动作只在用户关闭时运行；
 *  3. 贸易法、占领法、政党决议的二次确认、3 秒过期、点别处与拖动取消、SLOT_MS 防连点；
 *  4. 预览变化后拒绝执行、回合或存档变化后关闭；
 *  5. 路线类与提前换届只交给旧确认菜单，旧菜单回调 open() 时不递归；
 *  6. 绘制、点按与滚动从不构造预览。
 */
public final class LawUiProbe {
    private static final SpriteBatch BATCH = new SpriteBatch();
    static final int[][] SCREENS = {{1280, 720, 200, 0, 0}, {1920, 1080, 263, 0, 0}, {2400, 1080, 275, 0, 0},
            {2340, 1080, 300, 132, 66}};

    private static void expect(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static void eq(Object expected, Object actual, String message) {
        if (!expected.equals(actual)) throw new AssertionError(message + "：期望 " + expected + "，实际 " + actual);
    }

    // ------------------------------------------------------------------ 夹具

    static void screen(int w, int h, float density, int left, int top) {
        CFG.GAME_WIDTH = w;
        CFG.GAME_HEIGHT = h;
        CFG.DENSITY = density;
        CFG.TEXT_HEIGHT = Math.round(14 * density);
        CFG.PADDING = Math.round(2.5f * density);
        AoCGame.LEFT = left;
        AoCGame.RIGHT = left / 2;
        AoCGame.TOP = top;
        AoCGame.BOTTOM = top / 2;
    }

    static void world() {
        LawDesk400.dispose();
        DipDesk400.dispose();
        TradeDesk400.open = false;
        TradeDesk400.failEnter = false;
        Game.WAR.clear();
        Game.ALLY.clear();
        Game.GUARANTEE.clear();
        Game.REL.clear();
        Game.met.clear();
        CFG.SPECTATOR_MODE = false;
        CFG.FOG_OF_WAR = 0;
        CFG.game = new Game();
        CFG.activeCiv = 3;
        FrontRoster.player = 1;
        Game_Calendar.TURN_ID = 100;
        Law341.tradeLaw = 0;
        Law341.occLaw = 0;
        Law341.occPrev = 0;
        Law341.progress = 1.0;
        Law341.occSets = 0;
        TradeLaw399s.war = true;
        TradeLaw399s.mobilization = 3;
        PoliticalPower.PP.clear();
        PoliticalPower.set(1, 5000);
        PartyDecisions.applied = 0;
        PartyDecisions.ready = 2;
        PartyDecisions$Preview.created = 0;
        PartyRoutes.confirmed.clear();
        PartyRoutes.reenter = false;
        PartyRoutes.longPreview = null;
        TradeDesk400.onClose = null;
        PartyElections.confirmed.clear();
        PartyElections.blocked = "";
        FieldTouch.notes.clear();
        DivisionTouch.ready = true;
        Equipment.STOCK.clear();
        for (int id = 1; id < 8; id++) CFG.game.getCiv(id).party = new PartyPolitics$State();
        Draw.clear();
    }

    static int row(String key) {
        for (int i = 0; i < LawDesk400.rows.size(); i++) if (LawDesk400.rows.get(i).key.equals(key)) return i;
        return -1;
    }

    static int btn(String key, int code) {
        int r = row(key);
        expect(r >= 0, "缺少行 " + key);
        List<LawData400.Btn> list = LawDesk400.rows.get(r).buttons;
        for (int i = 0; i < list.size(); i++) if (list.get(i).code == code) return i;
        throw new AssertionError("行 " + key + " 缺少按钮 " + code);
    }

    static LawData400.Btn button(String key, int code) {
        return LawDesk400.rows.get(row(key)).buttons.get(btn(key, code));
    }

    static DipLayout400.Hot hot(int id, int arg, int arg2) {
        for (DipLayout400.Hot h : LawDesk400.layout().hots) if (h.id == id && h.arg == arg && h.arg2 == arg2) return h;
        return null;
    }

    static DipLayout400.Hot reveal(String key, int code) {
        int r = row(key);
        int b = btn(key, code);
        DipLayout400.Layout l = LawDesk400.layout();
        LawDesk400.rowScroll = Math.max(0, Math.min(r, LawDesk400.maxScroll()));
        DipLayout400.Hot h = hot(LawLayout400.HOT_BUTTON, r, b);
        expect(h != null, "按钮不可见 " + key + ":" + code);
        return h;
    }

    /** 模拟有意的第二下：确认态里连续两次点按之间让时间过去一点（快速连点的保护另有专门用例 doubleTap）。 */
    static void settle() {
        if (LawDesk400.confirmLive()) LawDesk400.confirmAt -= LawDesk400.CONFIRM_GUARD_MS + 10;
    }

    static void tap(DipLayout400.Hot h) {
        settle();
        int x = h.x + h.w / 2;
        int y = h.y + h.h / 2;
        expect(LawDesk400.down(x, y, 0, 0), "面板打开时按下必须被吞");
        expect(LawDesk400.up(x, y, 0, 0), "面板打开时抬起必须被吞");
    }

    static void tapBtn(String key, int code) {
        tap(reveal(key, code));
    }

    static void select(int cat) {
        tap(hot(LawLayout400.HOT_CATEGORY, cat, 0));
        eq(cat, LawDesk400.category, "切换类别");
    }

    static void unslot() {
        LawDesk400.slotAt -= LawDesk400.SLOT_MS + 10;
    }

    // ------------------------------------------------------------------ 1. 布局

    static void checkGeometry(DipLayout400.Layout l, String tag) {
        int d8 = l.dp8;
        int d48 = l.dp48;
        List<DipLayout400.Hot> hs = l.hots;
        expect(!hs.isEmpty(), tag + " 没有可点区域");
        for (DipLayout400.Hot h : hs) {
            expect(h.w >= d48 && h.h >= d48, tag + " 可点区域不足 48 dp：" + h.id + " " + h.w + "x" + h.h + " < " + d48);
            expect(h.x >= l.x0 && h.y >= l.y0 && h.x + h.w <= l.x1 && h.y + h.h <= l.y1, tag + " 可点区域出了安全区 " + h.id);
            expect(h.x >= AoCGame.LEFT && h.x + h.w <= CFG.GAME_WIDTH - AoCGame.RIGHT, tag + " 压到左右安全区");
            expect(h.y >= AoCGame.TOP && h.y + h.h <= CFG.GAME_HEIGHT - AoCGame.BOTTOM, tag + " 压到上下安全区");
        }
        for (int i = 0; i < hs.size(); i++) {
            for (int j = i + 1; j < hs.size(); j++) {
                DipLayout400.Hot a = hs.get(i);
                DipLayout400.Hot b = hs.get(j);
                int dx = Math.max(b.x - (a.x + a.w), a.x - (b.x + b.w));
                int dy = Math.max(b.y - (a.y + a.h), a.y - (b.y + b.h));
                expect(Math.max(dx, dy) >= d8, tag + " 相邻目标间距不足 8 dp：" + a.id + "/" + a.arg + "/" + a.arg2 + " 与 "
                        + b.id + "/" + b.arg + "/" + b.arg2 + " dx=" + dx + " dy=" + dy + " dp8=" + d8);
            }
        }
    }

    static void checkDraw(String tag) {
        Draw.clear();
        LawDesk400.draw(BATCH);
        expect(LawDesk400.open, tag + " 绘制后面板被关闭");
        DipLayout400.Layout l = LawDesk400.layout();
        expect(Draw.rects.size() > 5, tag + " 没有绘制矩形");
        for (int i = 1; i < Draw.rects.size(); i++) {
            int[] r = Draw.rects.get(i);
            expect(r[0] >= l.x0 - 1 && r[1] >= l.y0 - 1 && r[0] + r[2] <= l.x1 + 1 && r[1] + r[3] <= l.y1 + 1,
                    tag + " 绘制矩形出了安全区 " + Arrays.toString(r));
        }
        for (Object[] t : Draw.texts) {
            int x = (Integer) t[1];
            int y = (Integer) t[2];
            int w = (Integer) t[3];
            int h = (Integer) t[4];
            expect(x >= l.x0 - 1 && y >= l.y0 - 1 && x + w <= l.x1 + 1 && y + h <= l.y1 + 1,
                    tag + " 文字框出了安全区 " + t[0] + " " + x + "," + y + "," + w + "," + h);
        }
    }

    /** 文字 text 是否被完整画出：恰好是某一次绘制的内容，或由连续几次绘制（折行）依次拼成；带省略号的截断不算。 */
    static boolean drawnFull(String text) {
        if (text == null || text.isEmpty()) return true;
        for (int i = 0; i < Draw.texts.size(); i++) {
            StringBuilder sb = new StringBuilder();
            for (int k = i; k < Draw.texts.size() && sb.length() < text.length(); k++) sb.append((String) Draw.texts.get(k)[0]);
            if (sb.toString().equals(text)) return true;
        }
        return false;
    }

    static void checkFit(String tag) {
        DipLayout400.Layout l = LawDesk400.layout();
        List<LawData400.Item> rows = LawDesk400.rows;
        DipView400.Cols c = LawView400.columns(l, rows);
        eq(c.aW + "/" + c.bW + "/" + c.cx, LawDesk400.columns().aW + "/" + LawDesk400.columns().bW + "/" + LawDesk400.columns().cx,
                tag + " 缓存的列位置与重新计算一致");
        int shown = Math.min(l.visibleRows, rows.size() - l.rowFirst);
        expect(shown >= 1 || rows.isEmpty(), tag + " 至少上屏一行");
        int prevBottom = Integer.MIN_VALUE;
        for (int k = 0; k < shown; k++) {
            int index = l.rowFirst + k;
            LawData400.Item it = rows.get(index);
            int limit = DipView400.limit(l, index);
            int top = LawLayout400.rowTop(l, index);
            int height = LawLayout400.rowHeight(l, index);
            expect(top >= l.rowsY && top + height <= l.rowsY + l.rowsH, tag + " 行出了选项表 " + it.key);
            expect(top >= prevBottom, tag + " 行与上一行重叠 " + it.key);
            prevBottom = top + height + l.dp8;
            expect(c.tx + c.aW <= c.bx && c.bx + c.bW <= limit, tag + " 文字列越过本行按钮 " + it.key);
            expect(CFG.frontTextWidth(it.name) <= c.aW, tag + " 名称被截断 " + it.key + " " + it.name);
            expect(drawnFull(it.name), tag + " 名称没有完整绘制 " + it.key);
            // 状态、代价、冷却、效果：要么完整放进列里，要么整段移到行下方，两种都必须完整画出，不允许省略号截断。
            boolean statusIn = LawView400.statusInline(c, it);
            boolean costIn = LawView400.costInline(c, it);
            expect(drawnFull(it.status) && drawnFull(costIn ? it.cost : "代价 " + it.cost) && drawnFull(it.cool),
                    tag + " 状态、代价或冷却没有完整绘制 " + it.key + " 状态=" + it.status + " 代价=" + it.cost + " 冷却=" + it.cool
                            + " inline=" + statusIn + "/" + costIn);
            expect(!statusIn || CFG.frontTextWidth(it.status) <= c.aW, tag + " 列内状态被截断 " + it.key);
            expect(!costIn || CFG.frontTextWidth(it.cost) <= c.bW, tag + " 列内代价被截断 " + it.key);
            expect(drawnFull(it.effect), tag + " 效果没有完整绘制（被静默丢弃或截断） " + it.key + " " + it.effect);
            LawView400.Detail d = LawView400.detail(l, c, index, it);
            expect(!d.clipped, tag + " 详情区被截断 " + it.key);
            for (Object[] t : Draw.texts) {
                int ty = (Integer) t[2];
                if (ty < l.rowsY || ty >= l.rowsY + l.rowsH) continue; // 概况条与提示条另有规则
                expect(!((String) t[0]).endsWith("…") || it.effect.endsWith("…"), tag + " 选项表出现省略号截断：" + t[0]);
            }
        }
    }

    static void layoutSuite() {
        for (int[] s : SCREENS) {
            for (int cat = 0; cat < Law400.CATEGORIES; cat++) {
                world();
                screen(s[0], s[1], s[2] / 100f, s[3], s[4]);
                String tag = s[0] + "x" + s[1] + "@" + s[2] + " 类别" + cat;
                expect(LawDesk400.openParties(), tag + " 面板应能打开");
                LawDesk400.select(cat);
                DipLayout400.Layout l = LawDesk400.layout();
                int maxRow = LawDesk400.maxScroll();
                for (int rs = 0; rs <= maxRow; rs++) {
                    LawDesk400.rowScroll = rs;
                    checkGeometry(LawDesk400.layout(), tag + " 滚动 " + rs);
                    checkDraw(tag + " 滚动 " + rs);
                    checkFit(tag + " 滚动 " + rs);
                }
                // usable() 按基础行高要求至少 3 行；行下方有详情区的行更高，实际上屏行数可以更少，但至少 1 行。
                expect(LawDesk400.layout().visibleRows >= 1, tag + " 选项表至少 1 行");
                eq(3, LawDesk400.layout().visibleCountries >= 3 ? 3 : 0, tag + " 三个类别都可见");
            }
        }
        world();
        screen(640, 360, 2f, 0, 0);
        expect(!LawDesk400.openParties() && !LawDesk400.open, "小屏上面板应拒绝打开，回落到原菜单");
        expect(!LawDesk400.openOcc(1, null) && !LawDesk400.openParty("工党"), "小屏上其余入口也回落");
        world();
        screen(1280, 720, 2f, 0, 0);
        expect(LawDesk400.openParties(), "先能打开");
        screen(640, 360, 2f, 0, 0);
        expect(LawDesk400.down(10, 10, 0, 0) && !LawDesk400.open, "屏幕变小后面板自动关闭并吞掉这次按下");
        expect(LawDesk400.up(10, 10, 0, 0), "关闭后同一指针的抬起仍被吞");
        expect(!LawDesk400.down(10, 10, 0, 0), "关闭后触控放行给地图");
        System.out.println("ok 四种屏幕三个类别：≥48dp、不重叠、间距≥8dp、不出安全区、名称代价不截断，小屏回落");
    }

    // ------------------------------------------------------------------ 2. 入口与互斥

    static void entries() {
        screen(2400, 1080, 2.75f, 0, 0);
        world();
        expect(LawDesk400.openParties() && LawDesk400.open, "openParties 打开");
        eq(Law400.PARTY, LawDesk400.category, "默认政党类别");
        int before = PartyDecisions$Preview.created;
        expect(LawDesk400.openParties() && LawDesk400.open, "已打开时再调只刷新");
        expect(PartyDecisions$Preview.created > before, "刷新重新取数");
        // 选定某党
        expect(LawDesk400.openParty("自由党") && LawDesk400.open, "openParty");
        eq(Law400.PARTY, LawDesk400.category, "openParty 在政党类别");
        expect(LawDesk400.rows.get(LawDesk400.rowScroll).key.equals("party2") || LawDesk400.layout().visibleRows >= LawDesk400.rows.size()
                || LawDesk400.rowScroll == LawDesk400.rows.size() - LawDesk400.layout().visibleRows, "把该党滚进视野");
        expect(!LawDesk400.openParty("不存在的党") || LawDesk400.open, "未知党名不崩溃");
        world();
        expect(!LawDesk400.openParty("不存在的党") && !LawDesk400.open, "未知党名回落旧菜单");
        // 占领法入口
        world();
        expect(!LawDesk400.openOcc(2, null) && !LawDesk400.open, "非本国回落旧菜单");
        expect(LawDesk400.openOcc(1, null) && LawDesk400.open, "本国占领法入口");
        eq(Law400.OCC, LawDesk400.category, "占领法类别");
        // 非下令阶段
        world();
        FrontRoster.player = -1;
        expect(!LawDesk400.openParties() && !LawDesk400.openOcc(1, null) && !LawDesk400.open, "非下令阶段回落旧菜单");
        // 没有政党数据
        world();
        CFG.game.getCiv(1).party = null;
        expect(LawDesk400.openParty("工党") == false, "没有政党数据时 openParty 回落");
        System.out.println("ok 入口：openParties / openParty / openOcc，已打开时只刷新，放不下与非下令阶段回落");
    }

    static void exclusive() {
        screen(2400, 1080, 2.75f, 0, 0);
        world();
        // 贸易面板打开 → 法律面板关闭贸易面板
        TradeDesk400.open = true;
        expect(LawDesk400.openParties() && !TradeDesk400.open, "打开法律面板时关闭贸易面板");
        // 法律面板打开 → 外交面板打开时关闭法律面板
        expect(DipDesk400.open(3), "外交面板应能打开");
        expect(!LawDesk400.open && DipDesk400.open, "外交面板打开时关闭法律面板");
        // 外交面板打开 → 法律面板打开时关闭外交面板
        expect(LawDesk400.openParties(), "法律面板应能打开");
        expect(LawDesk400.open && !DipDesk400.open, "法律面板打开时关闭外交面板");
        // 贸易面板进入
        TradeDesk400.enter(new CampaignTrade$Desk((IndustryUi$Panel) null));
        LawDesk400.exclusive();
        expect(!LawDesk400.open, "exclusive 关闭法律面板");
        // 贸易面板入口：关闭法律面板，从贸易返回时回到这个类别
        world();
        LawDesk400.openParties();
        LawDesk400.select(Law400.TRADE);
        tapBtn("tradeDesk", LawData400.ACT_OPEN_TRADE);
        expect(!LawDesk400.open && TradeDesk400.open, "贸易面板入口：法律面板关闭、贸易面板打开");
        Runnable ret = Top397w.origins.get(TradeDesk400.desk);
        expect(ret != null, "登记了贸易返回动作");
        TradeDesk400.open = false;
        ret.run();
        expect(LawDesk400.open && LawDesk400.category == Law400.TRADE, "从贸易返回时回到贸易法类别");
        // 贸易面板打不开：不把玩家丢在地图上
        world();
        LawDesk400.openParties();
        LawDesk400.select(Law400.TRADE);
        TradeDesk400.failEnter = true;
        tapBtn("tradeDesk", LawData400.ACT_OPEN_TRADE);
        expect(LawDesk400.open, "贸易面板没能打开时回到法律面板");
        TradeDesk400.failEnter = false;
        // 不能贸易
        world();
        LawDesk400.openParties();
        LawDesk400.select(Law400.TRADE);
        DivisionTouch.ready = false;
        LawDesk400.refreshAll();
        tapBtn("tradeDesk", LawData400.ACT_OPEN_TRADE);
        expect(LawDesk400.open && !TradeDesk400.open && LawDesk400.liveNotice() != null, "不能贸易时只提示");
        System.out.println("ok 与外交面板、贸易面板互斥，贸易入口与返回");
    }

    static void modal() {
        screen(2400, 1080, 2.75f, 0, 0);
        world();
        expect(!LawDesk400.down(100, 100, 0, 0) && !LawDesk400.move(100, 100, 0) && !LawDesk400.up(100, 100, 0, 0)
                && !LawDesk400.scrolled(1f) && !LawDesk400.keyDown(29) && !LawDesk400.keyUp(29) && !LawDesk400.modal(),
                "关闭时全部放行");
        LawDesk400.openParties();
        expect(LawDesk400.modal(), "打开时 modal");
        expect(LawDesk400.down(100, 100, 0, 0) && LawDesk400.move(120, 120, 0) && LawDesk400.up(120, 120, 0, 0), "地图区域触控被吞");
        expect(LawDesk400.down(100, 100, 1, 0) && LawDesk400.up(100, 100, 1, 0), "第二指也被吞");
        expect(LawDesk400.down(100, 100, 0, 1) && LawDesk400.up(100, 100, 0, 1), "鼠标右键也被吞");
        expect(LawDesk400.scrolled(1f) && LawDesk400.scrolled(-1f), "滚轮被吞");
        expect(LawDesk400.keyDown(29) && LawDesk400.keyUp(29), "普通按键被吞");
        expect(!LawDesk400.keyDown(24) && !LawDesk400.keyUp(25) && !LawDesk400.keyDown(26), "音量键与电源键放行");
        expect(LawDesk400.cancel(1), "第二指取消被吞");
        LawDesk400.down(100, 100, 0, 0);
        LawDesk400.close();
        expect(LawDesk400.up(100, 100, 0, 0) && !LawDesk400.up(100, 100, 0, 0), "关闭后抬起只吞一次");
        // 返回键
        LawDesk400.openParties();
        expect(LawDesk400.keyDown(4), "返回键按下被吞");
        expect(LawDesk400.keyUp(4) && !LawDesk400.open, "返回键抬起关闭面板");
        LawDesk400.openParties();
        LawDesk400.keyDown(111);
        LawDesk400.keyUp(111);
        expect(!LawDesk400.open, "Esc 关闭面板");
        // 关闭按钮
        LawDesk400.openParties();
        tap(hot(LawLayout400.HOT_CLOSE, 0, 0));
        expect(!LawDesk400.open, "关闭按钮");
        // 返回动作：用户关闭才运行，程序性关闭不运行
        final int[] ran = {0};
        Runnable back = new Runnable() {
            public void run() {
                ran[0]++;
            }
        };
        world();
        LawDesk400.openOcc(1, back);
        LawDesk400.keyDown(4);
        LawDesk400.keyUp(4);
        eq(1, ran[0], "返回键关闭运行一次返回动作");
        LawDesk400.openOcc(1, back);
        tap(hot(LawLayout400.HOT_CLOSE, 0, 0));
        eq(2, ran[0], "关闭按钮运行返回动作");
        LawDesk400.openOcc(1, back);
        DipDesk400.open(3);
        expect(!LawDesk400.open, "外交面板顶掉法律面板");
        eq(2, ran[0], "被其它面板顶掉不运行返回动作");
        LawDesk400.openOcc(1, back);
        LawDesk400.dispose();
        eq(2, ran[0], "dispose 不运行返回动作");
        LawDesk400.openOcc(1, back);
        Game_Calendar.TURN_ID++;
        LawDesk400.down(100, 100, 0, 0);
        expect(!LawDesk400.open, "回合变化后面板关闭");
        eq(2, ran[0], "回合变化关闭不运行返回动作");
        // 存档对象变了、下令国家变了
        world();
        LawDesk400.openParties();
        CFG.game = new Game();
        LawDesk400.draw(BATCH);
        expect(!LawDesk400.open, "存档对象变化后面板关闭");
        world();
        LawDesk400.openParties();
        FrontRoster.player = 2;
        LawDesk400.draw(BATCH);
        expect(!LawDesk400.open, "当前下令国家变了面板关闭");
        // 取消链：打开面板时清地图手势
        world();
        int cancels = TradeDesk400.cancels;
        LawDesk400.openParties();
        expect(TradeDesk400.cancels > cancels, "打开面板清掉进行中的地图手势");
        // 类别点击、滚动
        select(Law400.TRADE);
        select(Law400.OCC);
        select(Law400.PARTY);
        LawDesk400.rowScroll = 0;
        LawDesk400.scrolled(1f);
        eq(1, LawDesk400.rowScroll, "滚轮向下滚一行");
        LawDesk400.scrolled(-1f);
        eq(0, LawDesk400.rowScroll, "滚轮向上滚回");
        System.out.println("ok 拦截：触控、滚轮、按键、第二指；返回键、Esc、关闭键；返回动作只在用户关闭时运行；回合与存档变化");
    }

    // ------------------------------------------------------------------ 3. 二次确认与防连点

    /** 快速双击不会跳过二次确认：第二下与第一下间隔不到 CONFIRM_GUARD_MS 被忽略，确认态保留。 */
    static void doubleTap() {
        screen(2400, 1080, 2.75f, 0, 0);
        world();
        LawDesk400.openParties();
        select(Law400.TRADE);
        DipLayout400.Hot h = reveal("trade1", LawData400.ACT_TRADE_SET);
        int x = h.x + h.w / 2;
        int y = h.y + h.h / 2;
        int pp = PoliticalPower.get(1);
        for (int i = 0; i < 2; i++) {
            LawDesk400.down(x, y, 0, 0);
            LawDesk400.up(x, y, 0, 0);
        }
        eq(0, Law341.tradeLaw, "快速双击：第二下被忽略，没有换法");
        eq(pp, PoliticalPower.get(1), "快速双击不扣点数");
        expect(LawDesk400.confirmLive() && LawDesk400.confirming("trade1", button("trade1", LawData400.ACT_TRADE_SET)), "快速双击后确认态仍在");
        LawDesk400.confirmAt -= LawDesk400.CONFIRM_GUARD_MS - 100;
        LawDesk400.down(x, y, 0, 0);
        LawDesk400.up(x, y, 0, 0);
        eq(0, Law341.tradeLaw, "间隔不到 350 ms 的第二下仍被忽略");
        LawDesk400.confirmAt -= 200;
        LawDesk400.down(x, y, 0, 0);
        LawDesk400.up(x, y, 0, 0);
        eq(1, Law341.tradeLaw, "间隔足够的第二下才执行");
        System.out.println("ok 快速双击不跳过二次确认");
    }

    static void confirmation() {
        screen(2400, 1080, 2.75f, 0, 0);
        world();
        LawDesk400.openParties();
        select(Law400.TRADE);
        // 贸易法
        tapBtn("trade1", LawData400.ACT_TRADE_SET);
        eq(5000, PoliticalPower.get(1), "第一次点按不扣点数");
        eq(0, Law341.tradeLaw, "第一次点按不换法");
        expect(LawDesk400.confirmLive() && LawDesk400.confirming("trade1", button("trade1", LawData400.ACT_TRADE_SET)), "进入确认态");
        Draw.clear();
        LawDesk400.draw(BATCH);
        boolean sure = false;
        for (Object[] t : Draw.texts) sure |= ((String) t[0]).startsWith("再点一次确认");
        expect(sure, "按钮变成“再点一次确认”");
        String sentence = LawView400.confirmSentence(button("trade1", LawData400.ACT_TRADE_SET));
        expect(sentence.contains("自由贸易") && sentence.contains("150.0 PP"), "底部确认句含法名与代价：" + sentence);
        // 3 秒过期
        LawDesk400.confirmAt -= LawDesk400.CONFIRM_MS + 10;
        expect(!LawDesk400.confirmLive(), "3 秒后确认过期");
        tapBtn("trade1", LawData400.ACT_TRADE_SET);
        eq(0, Law341.tradeLaw, "过期后再点只是重新进入确认");
        expect(LawDesk400.confirmLive(), "重新进入确认");
        // 点别处取消
        tap(hot(LawLayout400.HOT_CATEGORY, Law400.OCC, 0));
        expect(!LawDesk400.confirmLive(), "点别处取消确认");
        select(Law400.TRADE);
        // 拖动取消
        DipLayout400.Hot h = reveal("trade1", LawData400.ACT_TRADE_SET);
        tap(h);
        int x = h.x + h.w / 2, y = h.y + h.h / 2;
        LawDesk400.down(x, y, 0, 0);
        LawDesk400.move(x, y - 4 * LawDesk400.layout().dp8, 0);
        LawDesk400.up(x, y - 4 * LawDesk400.layout().dp8, 0, 0);
        eq(0, Law341.tradeLaw, "拖动不执行");
        expect(!LawDesk400.confirmLive(), "拖动取消确认");
        // 系统取消
        tapBtn("trade1", LawData400.ACT_TRADE_SET);
        expect(LawDesk400.cancel(0) && !LawDesk400.confirmLive(), "系统取消清掉确认");
        // 确认后执行一次，PP 只扣一次
        tapBtn("trade1", LawData400.ACT_TRADE_SET);
        tapBtn("trade1", LawData400.ACT_TRADE_SET);
        eq(1, Law341.tradeLaw, "确认后换法");
        eq(3500, PoliticalPower.get(1), "扣 150 PP");
        expect(LawDesk400.liveNotice() != null && LawDesk400.liveNotice().contains("自由贸易"), "成功提示：" + LawDesk400.liveNotice());
        // SLOT_MS：同一位置紧接着再点，被忽略（不出现“已是当前”提示）
        DipLayout400.Hot same = reveal("trade1", LawData400.ACT_TRADE_SET);
        LawDesk400.notice = null;
        tap(same);
        expect(LawDesk400.liveNotice() == null && !LawDesk400.confirmLive(), "0.7 秒内同一位置的点击被忽略 notice=" + LawDesk400.liveNotice() + " confirm=" + LawDesk400.confirmLive() + " slot=" + LawDesk400.slotLocked + " " + LawDesk400.slotRow + "," + LawDesk400.slotY + " hot=" + same.x + "," + same.y);
        unslot();
        tap(same);
        expect(LawDesk400.liveNotice() != null && LawDesk400.liveNotice().contains("已是当前"), "过了 0.7 秒才响应：" + LawDesk400.liveNotice());
        // 不可用按钮只提示原因
        TradeLaw399s.mobilization = 0;
        LawDesk400.refreshAll();
        LawDesk400.notice = null;
        tapBtn("trade3", LawData400.ACT_TRADE_SET);
        expect(!LawDesk400.confirmLive() && LawDesk400.liveNotice() != null, "不可用按钮不进入确认，只提示原因");
        eq(1, Law341.tradeLaw, "不可用不换法");
        TradeLaw399s.mobilization = 3;
        // PP 不足
        world();
        PoliticalPower.set(1, 100);
        LawDesk400.openParties();
        select(Law400.TRADE);
        expect(!button("trade1", LawData400.ACT_TRADE_SET).enabled, "PP 不足时按钮不可用");
        tapBtn("trade1", LawData400.ACT_TRADE_SET);
        eq(0, Law341.tradeLaw, "PP 不足不换法");
        eq(100, PoliticalPower.get(1), "PP 不足不扣点");
        // 占领法
        world();
        LawDesk400.openParties();
        select(Law400.OCC);
        tapBtn("occ1", LawData400.ACT_OCC_SET);
        eq(0, Law341.occSets, "占领法第一次点按不执行");
        tapBtn("occ1", LawData400.ACT_OCC_SET);
        eq(1, Law341.occSets, "占领法确认后换法一次");
        eq(1, Law341.occLaw, "占领法已换");
        eq(5000, PoliticalPower.get(1), "占领法不扣点");
        expect(LawDesk400.liveNotice().contains("宽松占领") && LawDesk400.liveNotice().contains("10 回合"), "占领法提示：" + LawDesk400.liveNotice());
        expect(LawDesk400.rows.get(row("occ1")).status.startsWith("过渡中"), "当前法显示过渡中");
        unslot();
        tapBtn("occ0", LawData400.ACT_OCC_SET);
        tapBtn("occ0", LawData400.ACT_OCC_SET);
        eq(2, Law341.occSets, "再换一次");
        eq(0, Law341.occLaw, "换回标准占领");
        System.out.println("ok 二次确认：首次不执行、3 秒过期、点别处/拖动/系统取消清除，SLOT_MS 防连点，不可用与 PP 不足");
    }

    // ------------------------------------------------------------------ 4. 政党决议与失效

    static void party() {
        screen(2400, 1080, 2.75f, 0, 0);
        world();
        LawDesk400.openParties();
        PartyPolitics$State st = CFG.game.getCiv(1).party;
        expect(row("early") >= 0 && row("stability") >= 0 && row("party0") >= 0, "政党类别有换届、政局与各党行");
        expect(row("p0a0") >= 0 && row("p0a1") >= 0 && row("p0a2") < 0 && row("p0a4") < 0 && row("p0a5") < 0 && row("p0a6") < 0,
                "执政党只有宣传与削弱，没有封禁与路线行");
        expect(row("p1a2") >= 0 && row("p1a4") >= 0 && row("p1a5") >= 0 && row("p1a6") >= 0, "非执政党有封禁与三种路线");
        int campaign = PartyDecisions$Action.CAMPAIGN.ordinal();
        // 宣传：二次确认后执行，扣点、改支持率、冷却
        int share = st.shares[1];
        tapBtn("p1a" + campaign, LawData400.ACT_PARTY_DO);
        eq(0, PartyDecisions.applied, "第一次点按不执行");
        eq(5000, PoliticalPower.get(1), "第一次点按不扣点");
        tapBtn("p1a" + campaign, LawData400.ACT_PARTY_DO);
        eq(1, PartyDecisions.applied, "确认后执行一次");
        eq(4250, PoliticalPower.get(1), "扣 75 PP");
        expect(st.shares[1] != share, "支持率已改");
        expect(LawDesk400.liveNotice() != null, "成功提示");
        expect(!button("p1a" + campaign, LawData400.ACT_PARTY_DO).enabled, "冷却中按钮不可用");
        LawDesk400.notice = null;
        unslot();
        tapBtn("p1a" + campaign, LawData400.ACT_PARTY_DO);
        expect(LawDesk400.liveNotice().contains("冷却"), "冷却中只提示原因：" + LawDesk400.liveNotice());
        eq(1, PartyDecisions.applied, "冷却中不执行");
        // 预览之后状态变了：拒绝执行，不扣点
        world();
        LawDesk400.openParties();
        st = CFG.game.getCiv(1).party;
        int oppose = PartyDecisions$Action.OPPOSE.ordinal();
        tapBtn("p2a" + oppose, LawData400.ACT_PARTY_DO);
        st.shares[3] += 10;
        tapBtn("p2a" + oppose, LawData400.ACT_PARTY_DO);
        eq(0, PartyDecisions.applied, "预览后支持率变了拒绝执行");
        eq(5000, PoliticalPower.get(1), "拒绝执行不扣点");
        expect(LawDesk400.liveNotice().contains("已变化"), "提示数据已变化：" + LawDesk400.liveNotice());
        // 封禁、解除封禁
        world();
        LawDesk400.openParties();
        st = CFG.game.getCiv(1).party;
        int ban = PartyDecisions$Action.BAN.ordinal();
        tapBtn("p3a" + ban, LawData400.ACT_PARTY_DO);
        eq(0, PartyDecisions.applied, "封禁第一次不执行");
        tapBtn("p3a" + ban, LawData400.ACT_PARTY_DO);
        eq(1, PartyDecisions.applied, "封禁执行");
        eq(3000, PoliticalPower.get(1), "封禁扣 200 PP");
        // 路线与提前换届：关面板交回旧菜单，一次点按直接交接
        world();
        LawDesk400.openParties();
        int ref = PartyDecisions$Action.REFERENDUM.ordinal();
        tapBtn("p1a" + ref, LawData400.ACT_PARTY_ROUTE);
        expect(!LawDesk400.open, "路线类先关面板");
        eq(1, PartyRoutes.confirmed.size(), "只调一次 PartyRoutes.confirm");
        eq("1/100/1", PartyRoutes.confirmed.get(0), "交接参数");
        eq(0, PartyElections.confirmed.size(), "不碰换届确认");
        eq(0, PartyDecisions.applied, "面板不自己执行路线");
        eq(5000, PoliticalPower.get(1), "面板不扣点");
        // 旧菜单返回时重开面板：不递归
        world();
        PartyRoutes.reenter = true;
        LawDesk400.openParties();
        int war = PartyDecisions$Action.WAR.ordinal();
        tapBtn("p2a" + war, LawData400.ACT_PARTY_ROUTE);
        eq(1, PartyRoutes.confirmed.size(), "旧菜单回调 open() 时不递归");
        expect(LawDesk400.open && LawDesk400.category == Law400.PARTY, "旧菜单返回后面板重开");
        // 党名变了：拒绝交接
        world();
        LawDesk400.openParties();
        st = CFG.game.getCiv(1).party;
        st.parties[1] = "改名党";
        tapBtn("p1a" + ref, LawData400.ACT_PARTY_ROUTE);
        eq(0, PartyRoutes.confirmed.size(), "政党数据变了拒绝交接");
        expect(LawDesk400.open && LawDesk400.liveNotice().contains("已更新"), "提示数据已更新：" + LawDesk400.liveNotice());
        // 提前换届
        world();
        LawDesk400.openParties();
        tapBtn("early", LawData400.ACT_EARLY);
        expect(!LawDesk400.open, "提前换届先关面板");
        eq(1, PartyElections.confirmed.size(), "调一次 PartyElections.confirm");
        eq(0, PartyRoutes.confirmed.size(), "不碰路线确认");
        // 提前换届被挡：只提示原因
        world();
        PartyElections.blocked = "任期未满";
        LawDesk400.openParties();
        tapBtn("early", LawData400.ACT_EARLY);
        expect(LawDesk400.open && LawDesk400.liveNotice().contains("任期未满") && PartyElections.confirmed.isEmpty(), "被挡时只提示原因");
        // 回合变化后不能执行
        world();
        LawDesk400.openParties();
        DipLayout400.Hot h = reveal("p1a" + campaign, LawData400.ACT_PARTY_DO);
        Game_Calendar.TURN_ID++;
        tap(h);
        expect(!LawDesk400.open && PartyDecisions.applied == 0, "回合变化后点按关闭面板且不执行");
        // 没有预览外的重建：绘制、点非动作区、滚动不构造预览
        world();
        LawDesk400.openParties();
        int made = PartyDecisions$Preview.created;
        for (int i = 0; i < 20; i++) {
            Draw.clear();
            LawDesk400.draw(BATCH);
        }
        LawDesk400.scrolled(1f);
        LawDesk400.scrolled(-1f);
        LawDesk400.down(5, 5, 0, 0);
        LawDesk400.move(5, 9, 0);
        LawDesk400.up(5, 9, 0, 0);
        eq(made, PartyDecisions$Preview.created, "绘制、滚动与拖动不构造预览");
        System.out.println("ok 政党决议：二次确认与冷却、预览失效、封禁，路线与换届交接且不递归，不在每帧构造预览");
    }


    // ------------------------------------------------------------------ 5. 窄屏：原因与效果读得全

    /** 逐个滚动位置检查：绘制不出安全区，状态、代价、冷却、效果都完整画出（列内或行下方详情区）。 */
    static void sweep(String tag) {
        DipLayout400.Layout l = LawDesk400.layout();
        int max = LawDesk400.maxScroll();
        for (int rs = 0; rs <= max; rs++) {
            LawDesk400.rowScroll = rs;
            checkGeometry(LawDesk400.layout(), tag + " 滚动 " + rs);
            checkDraw(tag + " 滚动 " + rs);
            checkFit(tag + " 滚动 " + rs);
        }
        LawDesk400.rowScroll = 0;
    }

    static boolean hasDigit(String s) {
        return s.matches(".*\\d.*");
    }

    static void narrow() {
        int[][] widths = {{1280, 720, 200, 0, 0}, {1920, 1080, 263, 0, 0}};
        for (int[] s : widths) {
            String tag = s[0] + "x" + s[1] + "@" + s[2];
            // 贸易：和平、没有动员、点数不足，三种原因都要完整留在状态里（含金额与动员条件）。
            world();
            screen(s[0], s[1], s[2] / 100f, s[3], s[4]);
            TradeLaw399s.war = false;
            TradeLaw399s.mobilization = 0;
            PoliticalPower.set(1, 100);
            expect(LawDesk400.openParties(), tag + " 打开");
            select(Law400.TRADE);
            eq("不能：政治点数不足，需要 150 PP", LawDesk400.rows.get(row("trade1")).status, tag + " 点数不足的原因完整");
            eq("不能：需要部分动员、战时动员或总动员", LawDesk400.rows.get(row("trade2")).status, tag + " 动员条件完整");
            eq("不能：需要处于战争", LawDesk400.rows.get(row("trade3")).status, tag + " 战争条件完整");
            expect(hasDigit(LawDesk400.rows.get(row("trade1")).status), tag + " 状态含金额数字");
            expect(LawDesk400.rows.get(row("trade2")).status.indexOf('…') < 0, tag + " 状态不带省略号");
            sweep(tag + " 贸易原因");
            // 政党：冷却回合、封禁冷却、民选政体保留两党、提前换届的原因。
            world();
            screen(s[0], s[1], s[2] / 100f, s[3], s[4]);
            PartyPolitics$State st = CFG.game.getCiv(1).party;
            st.nextDecision = Game_Calendar.TURN_ID + 3;
            st.nextBan = Game_Calendar.TURN_ID + 9;
            PartyElections.blocked = "支持率还差 3.5 个百分点";
            LawDesk400.openParties();
            eq("不能：宣传冷却还剩 3 回合", LawDesk400.rows.get(row("p1a" + PartyDecisions$Action.CAMPAIGN.ordinal())).status, tag + " 宣传冷却");
            eq("不能：封禁冷却还剩 9 回合", LawDesk400.rows.get(row("p3a" + PartyDecisions$Action.BAN.ordinal())).status, tag + " 封禁冷却");
            eq("不能：支持率还差 3.5 个百分点", LawDesk400.rows.get(row("early")).status, tag + " 提前换届原因");
            expect(hasDigit(LawDesk400.rows.get(row("early")).status), tag + " 换届原因含数字");
            sweep(tag + " 政党冷却原因");
            world();
            screen(s[0], s[1], s[2] / 100f, s[3], s[4]);
            st = CFG.game.getCiv(1).party;
            st.banned.add(2);
            st.banned.add(3);
            LawDesk400.openParties();
            eq("不能：民选政体须保留两个合法政党", LawDesk400.rows.get(row("p1a" + PartyDecisions$Action.BAN.ordinal())).status, tag + " 保留两党");
            sweep(tag + " 保留两党");
            // 窄屏效果：较长的路线预览整段移到行下方，完整画出；极端长文字才会以省略号收尾。
            world();
            screen(s[0], s[1], s[2] / 100f, s[3], s[4]);
            PartyRoutes.longPreview = "支持率 31.0% → 52.0% · 公投成功后立即就任，重新计算任期；失败时在野党支持率减半，政府稳定度下降 5 点，"
                    + "且 20 回合内不得再次发起；公投期间暂停提前换届。";
            LawDesk400.openParties();
            DipLayout400.Layout l = LawDesk400.layout();
            DipView400.Cols c = LawDesk400.columns();
            LawData400.Item ref = LawDesk400.rows.get(row("p1a" + PartyDecisions$Action.REFERENDUM.ordinal()));
            expect(!LawView400.effectInline(l, c, row("p1a" + PartyDecisions$Action.REFERENDUM.ordinal()), ref),
                    tag + " 长效果不能挤在窄效果列里");
            sweep(tag + " 长路线预览");
            PartyRoutes.longPreview = new String(new char[800]).replace('\0', '甲');
            LawDesk400.refreshAll();
            l = LawDesk400.layout();
            c = LawDesk400.columns();
            int rr = row("p1a" + PartyDecisions$Action.REFERENDUM.ordinal());
            LawView400.Detail d = LawView400.detail(l, c, rr, LawDesk400.rows.get(rr));
            expect(d.clipped && d.lines.get(d.lines.size() - 1).endsWith("…"), tag + " 超长文字以省略号收尾");
            LawDesk400.rowScroll = rr;
            checkGeometry(LawDesk400.layout(), tag + " 超长文字");
            checkDraw(tag + " 超长文字");
            expect(LawLayout400.rowHeight(LawDesk400.layout(), rr) <= LawDesk400.layout().rowsH, tag + " 超长行不超过选项表高度");
        }
        System.out.println("ok 窄屏：不可用原因完整（金额、回合数、动员条件），效果移到行下方完整画出，超长文字以省略号收尾且不出界");
    }

    // ------------------------------------------------------------------ 6. 防连点、交接、重开与文案

    static int centerX(DipLayout400.Hot h) {
        return h.x + h.w / 2;
    }

    static int centerY(DipLayout400.Hot h) {
        return h.y + h.h / 2;
    }

    static void execTrade1() {
        tapBtn("trade1", LawData400.ACT_TRADE_SET);
        tapBtn("trade1", LawData400.ACT_TRADE_SET);
        eq(1, Law341.tradeLaw, "换到自由贸易");
    }

    static void slots() {
        screen(2400, 1080, 2.75f, 0, 0);
        // 同一行同一位置被忽略，别的行不受影响。
        world();
        LawDesk400.openParties();
        select(Law400.TRADE);
        execTrade1();
        expect(LawDesk400.slotLocked && LawDesk400.slotCat == Law400.TRADE && LawDesk400.slotRow == row("trade1"),
                "记下的是（类别、数据行号）：" + LawDesk400.slotCat + "/" + LawDesk400.slotRow);
        DipLayout400.Hot same = hot(LawLayout400.HOT_BUTTON, row("trade1"), 0);
        DipLayout400.Hot other = hot(LawLayout400.HOT_BUTTON, row("trade2"), 0);
        expect(same != null && other != null && same.y != other.y, "两行都可见且 y 不同");
        // 被忽略的点击没有按下态；别的行有按下态。
        LawDesk400.down(centerX(same), centerY(same), 0, 0);
        expect(LawDesk400.pressed == null, "被防连点忽略的按钮不显示按下态");
        LawDesk400.up(centerX(same), centerY(same), 0, 0);
        expect(!LawDesk400.confirmLive() && LawDesk400.liveNotice() != null && !LawDesk400.liveNotice().contains("已是当前"),
                "被忽略的点击没有任何效果：" + LawDesk400.liveNotice());
        LawDesk400.down(centerX(other), centerY(other), 0, 0);
        expect(LawDesk400.pressed != null, "别的行的按钮有按下态");
        LawDesk400.up(centerX(other), centerY(other), 0, 0);
        expect(LawDesk400.confirmLive() && LawDesk400.confirming("trade2", button("trade2", LawData400.ACT_TRADE_SET)),
                "别的行不被 SLOT_MS 误伤，直接进入确认");
        // 滚动、拖动、切类别都清除锁。
        world();
        LawDesk400.openParties();
        select(Law400.TRADE);
        execTrade1();
        LawDesk400.scrolled(1f);
        expect(!LawDesk400.slotLocked, "滚动清除防连点锁");
        world();
        LawDesk400.openParties();
        select(Law400.TRADE);
        execTrade1();
        DipLayout400.Hot h = hot(LawLayout400.HOT_BUTTON, row("trade1"), 0);
        LawDesk400.down(centerX(h), centerY(h), 0, 0);
        LawDesk400.move(centerX(h), centerY(h) - 4 * LawDesk400.layout().dp8, 0);
        expect(!LawDesk400.slotLocked, "拖动清除防连点锁");
        LawDesk400.up(centerX(h), centerY(h) - 4 * LawDesk400.layout().dp8, 0, 0);
        world();
        LawDesk400.openParties();
        select(Law400.TRADE);
        execTrade1();
        select(Law400.OCC);
        expect(!LawDesk400.slotLocked, "切类别清除防连点锁");
        // 类别不同则不拦：伪造锁在贸易类别，占领法同一行同一 y 的按钮不被忽略。
        world();
        LawDesk400.openParties();
        select(Law400.OCC);
        DipLayout400.Hot occBtn = hot(LawLayout400.HOT_BUTTON, row("occ1"), 0);
        LawDesk400.slotLocked = true;
        LawDesk400.slotCat = Law400.TRADE;
        LawDesk400.slotRow = row("occ1");
        LawDesk400.slotY = occBtn.y;
        LawDesk400.slotAt = System.nanoTime() / 1000000L;
        tap(occBtn);
        expect(LawDesk400.confirmLive(), "类别不同的锁不拦截");
        System.out.println("ok 防连点：按（类别、数据行号、y）判断，别的行不误伤，被忽略的点击无按下态，滚动、拖动、切类别清锁");
    }

    static void handoff() {
        screen(2400, 1080, 2.75f, 0, 0);
        final int[] ran = {0};
        Runnable back = new Runnable() {
            public void run() {
                ran[0]++;
            }
        };
        // 交接前存下返回动作与滚动位置，重开时取回一次。
        world();
        LawDesk400.openOcc(1, back);
        select(Law400.PARTY);
        int ref = PartyDecisions$Action.REFERENDUM.ordinal();
        DipLayout400.Hot go = reveal("p1a" + ref, LawData400.ACT_PARTY_ROUTE);
        int scroll = LawDesk400.rowScroll;
        tap(go);
        expect(!LawDesk400.open, "交接关面板");
        eq(0, ran[0], "交接不运行返回动作");
        expect(LawDesk400.openParties() && LawDesk400.open && LawDesk400.category == Law400.PARTY, "旧菜单返回后重开");
        eq(scroll, LawDesk400.rowScroll, "重开后恢复滚动位置");
        LawDesk400.close();
        eq(1, ran[0], "重开后用户关闭仍运行原来的返回动作");
        LawDesk400.openParties();
        LawDesk400.close();
        eq(1, ran[0], "返回动作只取回一次");
        // 回合变了：不取回。
        world();
        LawDesk400.openOcc(1, back);
        select(Law400.PARTY);
        tap(reveal("p1a" + ref, LawData400.ACT_PARTY_ROUTE));
        Game_Calendar.TURN_ID++;
        LawDesk400.openParties();
        LawDesk400.close();
        eq(1, ran[0], "跨回合不取回过期的返回动作");
        // 提前换届同样保存。
        world();
        LawDesk400.openOcc(1, back);
        select(Law400.PARTY);
        tap(reveal("early", LawData400.ACT_EARLY));
        expect(!LawDesk400.open, "换届交接关面板");
        LawDesk400.openParties();
        LawDesk400.close();
        eq(2, ran[0], "换届交接后重开也取回返回动作");
        // 别的入口会清掉待取回的内容。
        world();
        LawDesk400.openOcc(1, back);
        select(Law400.PARTY);
        tap(reveal("p1a" + ref, LawData400.ACT_PARTY_ROUTE));
        LawDesk400.openParty("工党");
        LawDesk400.close();
        eq(2, ran[0], "openParty 重开不取回旧返回动作");
        // 面板已打开时再调 openParties：切到政党类别并清除确认态。
        world();
        LawDesk400.openParties();
        select(Law400.TRADE);
        tapBtn("trade1", LawData400.ACT_TRADE_SET);
        expect(LawDesk400.confirmLive(), "先进入确认态");
        expect(LawDesk400.openParties() && LawDesk400.open, "已打开时返回 true");
        eq(Law400.PARTY, LawDesk400.category, "切到政党类别");
        expect(!LawDesk400.confirmLive(), "清除确认态");
        eq(0, Law341.tradeLaw, "不执行任何写入");
        // 没有政党数据：openParties / openParty 返回 false（静默），占领法入口不受影响。
        world();
        CFG.game.getCiv(1).party = null;
        expect(!LawDesk400.openParties() && !LawDesk400.open, "没有政党数据时 openParties 返回 false");
        expect(!LawDesk400.openParty("工党") && !LawDesk400.open, "没有政党数据时 openParty 返回 false");
        eq(0, FieldTouch.notes.size(), "回落旧菜单时面板自己不弹提示");
        expect(LawDesk400.openOcc(1, null), "占领法入口不受影响");
        // show() 重入：关闭贸易面板时经返回入口重开了面板，外层按重入后的 open 状态保留已登记的返回动作。
        world();
        TradeDesk400.open = true;
        TradeDesk400.onClose = new Runnable() {
            public void run() {
                LawDesk400.openOcc(1, back);
            }
        };
        expect(LawDesk400.openParties() && LawDesk400.open && LawDesk400.category == Law400.PARTY, "重入后外层仍打开政党类别");
        int before = ran[0];
        LawDesk400.close();
        eq(before + 1, ran[0], "重入登记的返回动作没有被外层覆盖");
        System.out.println("ok 交接与重开：返回动作和滚动位置取回一次，跨回合与别的入口不取回，已打开时切类别清确认，没有政党数据回落，show 重入");
    }

    static void texts() {
        screen(2400, 1080, 2.75f, 0, 0);
        int camp = PartyDecisions$Action.CAMPAIGN.ordinal();
        int opp = PartyDecisions$Action.OPPOSE.ordinal();
        int ban = PartyDecisions$Action.BAN.ordinal();
        int rep = PartyDecisions$Action.REPEAL.ordinal();
        int maj = PartyDecisions$Action.MAJORITY_WAR.ordinal();
        world();
        LawDesk400.openParties();
        eq("冷却 20 回合", LawDesk400.rows.get(row("p3a" + ban)).cool, "封禁冷却文案");
        eq("共用冷却 10 回合", LawDesk400.rows.get(row("p1a" + camp)).cool, "宣传冷却文案");
        eq("共用冷却 10 回合", LawDesk400.rows.get(row("p1a" + opp)).cool, "削弱冷却文案");
        eq("300.0 PP · 需支持率过半", LawDesk400.rows.get(row("p1a" + maj)).cost, "多数派内战代价栏带点数");
        eq(PartyDecisions.price(1, CFG.game.getCiv(1).party, 1, PartyDecisions$Action.MAJORITY_WAR) / 10 + ".0 PP · 需支持率过半",
                LawDesk400.rows.get(row("p1a" + maj)).cost, "代价栏与价格一致");
        // 党头冷却：只在有宣传行时显示。
        PartyPolitics$State st = CFG.game.getCiv(1).party;
        st.nextDecision = Game_Calendar.TURN_ID + 3;
        st.nextBan = Game_Calendar.TURN_ID + 9;
        LawDesk400.refreshAll();
        String head1 = LawDesk400.rows.get(row("party1")).effect;
        expect(head1.contains("宣传冷却 3 回合") && head1.contains("封禁冷却 9 回合"), "有宣传行与封禁行时显示两种冷却：" + head1);
        String head0 = LawDesk400.rows.get(row("party0")).effect;
        expect(head0.contains("宣传冷却 3 回合") && !head0.contains("封禁冷却"), "执政党没有封禁行，不显示封禁冷却：" + head0);
        st.banned.add(1);
        st.banned.add(2);
        st.banned.add(3);
        LawDesk400.refreshAll();
        head0 = LawDesk400.rows.get(row("party0")).effect;
        expect(!head0.contains("冷却"), "只剩一个合法党、没有宣传行时党头不显示宣传冷却：" + head0);
        // 封禁、解除封禁的固定说明与稳定度。
        world();
        LawDesk400.openParties();
        String banEffect = LawDesk400.rows.get(row("p3a" + ban)).effect;
        expect(banEffect.contains("暂停参选") && banEffect.contains("可花 60.0 PP 解除") && banEffect.contains("再次封禁需等 20 回合"),
                "封禁预览有固定说明：" + banEffect);
        expect(banEffect.contains("稳定度不变"), "预览含稳定度变化一行：" + banEffect);
        expect(banEffect.contains("→ 0%"), "封禁后本党支持率取实际结果：" + banEffect);
        st = CFG.game.getCiv(1).party;
        st.banned.add(3);
        LawDesk400.refreshAll();
        String repEffect = LawDesk400.rows.get(row("p3a" + rep)).effect;
        expect(repEffect.contains("恢复参选") && repEffect.contains("支持率从 0% 起") && repEffect.contains("稳定度"),
                "解除封禁预览：" + repEffect);
        String sentence = LawView400.confirmSentence(button("p3a" + rep, LawData400.ACT_PARTY_DO));
        expect(sentence.contains("稳定度") && sentence.contains("支持率从 0% 起") && sentence.contains("花费 60.0 PP"), "确认句含关键后果：" + sentence);
        world();
        LawDesk400.openParties();
        sentence = LawView400.confirmSentence(button("p3a" + ban, LawData400.ACT_PARTY_DO));
        expect(sentence.contains("→") && sentence.contains("再次封禁需等 20 回合"), "封禁确认句含后果：" + sentence);
        // 占领法：说明、过渡插值与确认句。
        world();
        LawDesk400.openOcc(1, null);
        expect(LawDesk400.hint.contains("重新计时") && LawDesk400.hint.contains("上一部法为起点"), "占领法说明：" + LawDesk400.hint);
        Law341.occLaw = 1;
        Law341.occPrev = 0;
        Law341.progress = 0.5;
        LawDesk400.refreshAll();
        String cur = LawDesk400.rows.get(row("occ1")).effect;
        expect(cur.contains("现行") && cur.contains("抵抗 +5") && cur.contains("顺从增长 ×1.25") && cur.contains("驻军 ×0.75"),
                "过渡一半时当前行追加现行插值：" + cur);
        Law341.progress = 0.0;
        LawDesk400.refreshAll();
        cur = LawDesk400.rows.get(row("occ1")).effect;
        expect(cur.contains("现行") && cur.contains("抵抗 0 ") && cur.contains("顺从增长 ×1.0 "), "进度 0 时现行就是上一部法：" + cur);
        Law341.progress = 1.0;
        LawDesk400.refreshAll();
        expect(!LawDesk400.rows.get(row("occ1")).effect.contains("现行"), "过渡完成后不再显示现行");
        expect(!LawDesk400.rows.get(row("occ0")).effect.contains("现行"), "非当前行不显示现行");
        Law341.progress = 0.3;
        LawDesk400.refreshAll();
        String ask = button("occ2", LawData400.ACT_OCC_SET).after;
        expect(ask.contains("重新计时") && ask.contains("「标准占领」"), "进度未过半时以上一部法为起点：" + ask);
        Law341.progress = 0.6;
        LawDesk400.refreshAll();
        ask = button("occ2", LawData400.ACT_OCC_SET).after;
        expect(ask.contains("「宽松占领」"), "进度过半时以当前法为起点：" + ask);
        // notice 只进底部提示条，不同时写 FieldTouch.note。
        world();
        PoliticalPower.set(1, 100);
        LawDesk400.openParties();
        select(Law400.TRADE);
        FieldTouch.notes.clear();
        tapBtn("trade1", LawData400.ACT_TRADE_SET);
        expect(LawDesk400.liveNotice() != null && FieldTouch.notes.isEmpty(), "提示只进底部提示条：" + FieldTouch.notes);
        System.out.println("ok 文案：冷却去重、MAJORITY_WAR 代价、党头冷却、封禁与解封说明、占领法说明与过渡插值、确认句后果、notice 不重复");
    }

    public static void main(String[] args) throws Exception {
        screen(2400, 1080, 2.75f, 0, 0);
        layoutSuite();
        entries();
        exclusive();
        modal();
        doubleTap();
        confirmation();
        party();
        narrow();
        slots();
        handoff();
        texts();
        System.out.println("PASS LawUiProbe");
    }
}
