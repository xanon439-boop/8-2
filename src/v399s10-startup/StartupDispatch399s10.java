package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.List;

public final class StartupDispatch399s10 {
    private StartupDispatch399s10() {}

    private static boolean visible = false;
    private static boolean suppressSession = false;
    private static final Color SHADE = new Color(.02f, .03f, .04f, .66f);
    private static final Color STEEL = new Color(0x1A232DFF);
    private static final Color INK = new Color(.15f, .11f, .07f, 1f);
    private static final Color RULE = new Color(.39f, .26f, .13f, .78f);
    private static final Color WASH = new Color(.32f, .19f, .06f, .13f);
    private static final Color GOLD = new Color(1f, .88f, .59f, 1f);
    private static final Color GREEN = new Color(.06f, .31f, .21f, 1f);
    private static final int BODY = 1, CHECK = 2, ACCEPT = 3;
    private static Civilization civ;
    private static String dateText, country, leader, summary, first, second;
    private static String report;
    private static int lastWrapW, screenW, screenH, bodyX, bodyW;
    private static String[] lines;
    private static int left, top, width, height, paperY, footer, bodyY, rowH, rows;
    private static int buttonX, buttonW, capture, startY, startRow, scroll;

    public static void onEnterGame() {
        boolean isNew = StartupSave399s10.pendingNewGameDispatch;
        StartupSave399s10.pendingNewGameDispatch = false;
        dismiss();
        if (CFG.SPECTATOR_MODE || !isNew || suppressSession || CFG.game == null
                || CFG.game.getPlayersSize() <= 0 || CFG.game.getPlayer(0) == null) return;
        int civId = CFG.game.getPlayer(0).getCivID();
        if (civId <= 0 || civId >= CFG.game.getCivsSize()) return;
        civ = CFG.game.getCiv(civId);
        if (civ == null) return;
        StartupLobbyData399s10.ensure(civId);
        dateText = Game_Calendar.getCurrentDate();
        country = StartupLobbyData399s10.civName;
        leader = "领袖  " + StartupLobbyData399s10.leaderName;
        String civil = StartupLobbyData399s10.civFactoriesStr;
        String military = StartupLobbyData399s10.milFactoriesStr;
        String stability = StartupLobbyData399s10.stabilityStr;
        summary = "民用工厂 " + civil + "    军用工厂 " + military + "    稳定度 " + stability
                + "    战争支持度 " + StartupLobbyData399s10.warSupportStr;
        String focus = StartupLobbyData399s10.focusCount > 0 ? StartupLobbyData399s10.focusNames[0] : null;
        String spirit = StartupLobbyData399s10.spiritCount > 0 ? StartupLobbyData399s10.spiritNames[0] : null;
        first = focus != null ? "一、优先审议开局国策《" + focus + "》。"
                : "一、核对民用工厂排期，优先补足工业缺口。";
        second = "二、核查军工生产线，安排首批工业科研。";
        report = situation(country);
        if (report == null) {
            report = country + "统帅部致电" + StartupLobbyData399s10.leaderName + "：全国现有民用工厂"
                    + civil + "座、军用工厂" + military + "座，稳定度为" + stability + "。";
            if (spirit != null) report += "请评估民族精神「" + spirit + "」对动员的影响。";
            if (focus != null) report += "内阁已将《" + focus + "》列入开局国策议程。";
            if (spirit == null && focus == null) report += "请各部核实物资储备，据此拟定首期工业计划。";
        }
        report = GameUiPolish399s9.normalizeGlyphs(report);
        layout();
        visible = true;
    }

    private static void rewrap() {
        lastWrapW = bodyW;
        screenW = CFG.GAME_WIDTH;
        screenH = CFG.GAME_HEIGHT;
        capture = 0;
        // Match Pick368.wrapAll's fallback for a single telegram paragraph.
        try {
            List<String> wrapped = OrderMenu.wrap(report, lastWrapW);
            lines = wrapped == null || wrapped.isEmpty() ? new String[] { report }
                    : wrapped.toArray(new String[wrapped.size()]);
        } catch (RuntimeException ex) {
            lines = new String[] { report };
        }
    }

    private static String situation(String name) {
        if (name.contains("德意志帝国") || name.contains("德意志第二帝国") || name.contains("German Empire"))
            return "柏林急电：黑色星期一的金融风暴已从交易所蔓延至鲁尔工业区。西线须严密监视莱茵河，东线各部保持警戒。请先稳住国内信贷，确保两线铁路运输畅通。";
        if (name.contains("法兰西公社") || name.contains("法国公社") || name.contains("Commune of France"))
            return "巴黎急电：第三国际各成员正协调动员日程，莱茵复仇的呼声响彻各地公社。请统一北部铁路与工业区的调度，等待盟友确认集结日期。";
        if (name.contains("不列颠联盟") || name.contains("英国联盟") || name.contains("Union of Britain"))
            return "伦敦急电：大舰队已接到北大西洋护航任务。本土防务委员会报告沿海港口人手不足，请协调船厂排期，保障粮食运输与本土防务。";
        if (name.contains("加拿大") || name.contains("Canada"))
            return "渥太华急电：王室召集协约国代表，商议重返不列颠的筹备工作。哈利法克斯港正清点船舶，请核实跨洋运力，并争取议会支持远征预算。";
        if (name.contains("奥地利帝国") || name.contains("Austrian Empire"))
            return "维也纳急电：多瑙河联邦整编方案即将交付各邦审议。布达佩斯仍对财政分摊持有异议，请协调各邦代表，先行统一铁路与工业统计。";
        if (name.contains("俄罗斯共和国") || name.contains("俄国共和国") || name.contains("Russian Republic"))
            return "莫斯科急电：政府已将重整东欧疆域列入议程。西部各省铁路运力吃紧，议会仍在争论预算。请先稳定政局，再协调边境各省的动员计划。";
        if (name.contains("美利坚合众国") || name.equals("美国") || name.contains("United States of America"))
            return "华盛顿急电：失业潮席卷工业带，各州与联邦的分歧日益加深。请以铁路枢纽和主要城市为支点巩固危机防线，协调各州工业动员，维持民生供应。";
        if (name.contains("大日本帝国") || name.contains("日本帝国") || name.contains("Empire of Japan"))
            return "东京急电：内阁正审议太平洋扩张战略，海运燃料储备成为首要制约。请核对南方资源航线与本土船厂产能，再确定各阶段行动日程。";
        return null;
    }

    private static void layout() {
        width = Math.max(420, Math.min(760, (int)(CFG.GAME_WIDTH * .64f)));
        height = Math.max(340, Math.min(560, (int)(CFG.GAME_HEIGHT * .76f)));
        left = (CFG.GAME_WIDTH - width) / 2;
        top = (CFG.GAME_HEIGHT - height) / 2;
        paperY = top + height / 6;
        footer = top + height - 56;
        buttonW = width * 2 / 5;
        buttonX = left + width - buttonW - 16;
        bodyX = left + 30;
        bodyW = width - 72;
        bodyY = paperY + 78;
        rowH = height >= 440 ? 25 : 20;
        rows = (footer - 84 - bodyY) / rowH;
        if (lines == null || lastWrapW != bodyW || screenW != CFG.GAME_WIDTH || screenH != CFG.GAME_HEIGHT)
            rewrap();
    }

    public static boolean isVisible() { return visible; }

    public static void dismiss() {
        visible = false;
        capture = scroll = startRow = startY = 0;
        civ = null;
        lines = null;
        report = dateText = country = leader = summary = first = second = null;
    }

    private static void fill(SpriteBatch b, int x, int y, int w, int h, Color color) {
        Image pixel = ImageManager.getImage(Images.pix255_255_255);
        AdaptiveUi$Theme.rect(b, x, y - (pixel != null ? pixel.getHeight() : 0), w, h, color);
    }

    private static void ink(SpriteBatch b, String text, int x, int y, int w, int h) {
        StartupAssets399s10.drawFittedText(b, text, x, y, w, h, 1f, INK, false);
    }

    public static void draw(SpriteBatch oSB) {
        if (!visible) return;
        float saved = oSB.getPackedColor();
        try {
            layout();
            if (lines == null) return;
            scroll = Math.min(scroll, Math.max(0, lines.length - rows));
            fill(oSB, 0, 0, CFG.GAME_WIDTH, CFG.GAME_HEIGHT, SHADE);
            StartupAssets399s10.drawVignette(oSB, CFG.GAME_WIDTH, CFG.GAME_HEIGHT, .85f);
            StartupAssets399s10.drawMenuPanel(oSB, left, top, width, height);
            StartupAssets399s10.drawStartupCrest(oSB, left, top - height / 25, width,
                    height / 3, "最高统帅部开局简报", dateText);
            StartupAssets399s10.drawDispatchPaper(oSB, left + 14, paperY, width - 28, footer - paperY - 5);
            int x = left + 30, w = width - 60;
            if (civ != null && !civ.getFlag_IsNull() && civ.getFlag() != null) {
                Image flag = civ.getFlag();
                flag.draw(oSB, x, paperY + 12 - flag.getHeight(), 58, 38);
            } else {
                fill(oSB, x, paperY + 12, 58, 38, STEEL);
            }
            GameUiPolish399s9.drawTopFlagFrameOverlay(oSB, x, paperY + 12, 58, 38);
            ink(oSB, country, x + 68, paperY + 10, w - 146, 22);
            ink(oSB, leader, x + 68, paperY + 33, w - 146, 17);
            fill(oSB, x, paperY + 54, w - 64, 21, WASH);
            ink(oSB, summary, x + 4, paperY + 55, w - 72, 19);
            for (int i = 0; i < rows && i + scroll < lines.length; i++)
                ink(oSB, lines[scroll + i], bodyX, bodyY + i * rowH, bodyW, rowH - 2);
            if (lines.length > rows) {
                int track = rows * rowH, thumb = Math.max(6, track * rows / lines.length);
                fill(oSB, x + w - 3, bodyY, 3, track, WASH);
                fill(oSB, x + w - 3, bodyY + scroll * (track - thumb) / (lines.length - rows), 3, thumb, RULE);
            }
            int y = footer - 81;
            fill(oSB, x, y, w, 1, RULE);
            fill(oSB, x, y + 61, w, 1, RULE);
            fill(oSB, x, y, 1, 61, RULE);
            fill(oSB, x + w - 1, y, 1, 61, RULE);
            ink(oSB, "首步指令建议", x + 8, y + 2, w - 16, 18);
            ink(oSB, first, x + 8, y + 21, w - 16, 18);
            ink(oSB, second, x + 8, y + 40, w - 16, 18);
            StartupAssets399s10.drawBrassBox(oSB, left + 20, footer + 9, 24, 24, suppressSession, capture == CHECK);
            if (suppressSession) {
                for (int i = 0; i < 5; i++) fill(oSB, left + 25 + i, footer + 20 + i, 3, 3, GOLD);
                for (int i = 0; i < 10; i++) fill(oSB, left + 29 + i, footer + 24 - i, 3, 3, GOLD);
            }
            StartupAssets399s10.drawFittedText(oSB, "本次运行不再提示", left + 50, footer,
                    buttonX - left - 60, 42, 1f, GOLD, false);
            if (!GameUiPolish399s9.drawHoi4AcceptButton(oSB, buttonX, footer, buttonW, 44, capture == ACCEPT, true))
                fill(oSB, buttonX, footer, buttonW, 44, GREEN);
            StartupAssets399s10.drawFittedText(oSB, "遵命，元帅！", buttonX + 8, footer + 4,
                    buttonW - 16, 36, 1.2f, GOLD, true);
        } finally {
            oSB.setPackedColor(saved);
        }
    }

    private static int hit(int x, int y) {
        if (y >= footer && y < footer + 44) {
            if (x >= buttonX && x < buttonX + buttonW) return ACCEPT;
            if (x >= left + 16 && x < buttonX - 10) return CHECK;
        }
        if (x >= bodyX && x < bodyX + bodyW && y >= bodyY && y < bodyY + rows * rowH) return BODY;
        return 0;
    }

    public static void cancelTouch() {
        capture = 0;
    }

    public static boolean touchDown(int x, int y) {
        if (!visible) return false;
        capture = hit(x, y);
        startY = y;
        startRow = scroll;
        return true;
    }

    public static boolean touchDragged(int x, int y) {
        if (!visible) return false;
        if (capture == BODY && lines != null) {
            int target = startRow + Math.round((startY - y) / (float)rowH);
            scroll = Math.max(0, Math.min(lines.length - rows, target));
        } else if (hit(x, y) != capture) capture = 0;
        return true;
    }

    public static boolean touchUp(int x, int y) {
        if (!visible) return false;
        int action = capture;
        capture = 0;
        if (action == hit(x, y)) {
            if (action == CHECK) suppressSession = !suppressSession;
            if (action == ACCEPT) {
                StartupMusic399s10.playClick();
                dismiss();
            }
        }
        return true;
    }

    public static boolean handleBackKey() {
        if (!visible) return false;
        dismiss();
        return true;
    }
}
