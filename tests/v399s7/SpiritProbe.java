package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.scenes.scene2d.utils.ScissorStack;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;

/**
 * v399s7 JVM 探针：用离线宿主（SpiritHost）跑被测的真实代码——CountrySpirits/View、SpiritLayout400s7、SpiritIcons400s7、
 * SpiritTile400s7、SpiritHover400s7——核对 3 种屏幕的布局、图标查找顺序、说明框文案；可选把栏与说明框渲染成 PNG 预览。
 * 用法：SpiritProbe 仓库根目录 [预览输出目录]
 */
public class SpiritProbe {
    static int pass, fail;

    static void ok(boolean cond, String message) {
        if (cond) {
            pass++;
        } else {
            fail++;
            System.out.println("失败：" + message);
        }
    }

    static void eq(Object expected, Object actual, String message) {
        ok(expected.equals(actual), message + "（期望 " + expected + "，实际 " + actual + "）");
    }

    // ------------------------------------------------------------------ 屏幕

    static final class Screen {
        final String name;
        final int w, h, buttonHeight;
        final float density;

        /** buttonHeight：按钮底图高（AoCGame 里 BUTTON_HEIGHT = btn_menu_h 图高，随资源档位 H/XH/XXH 为约 68/91/121，档位是按 dpi 的假设）。 */
        Screen(String name, int w, int h, float density, int buttonHeight) {
            this.name = name;
            this.w = w;
            this.h = h;
            this.density = density;
            this.buttonHeight = buttonHeight;
        }

        /** AoCGame：GUI_SCALE = BUTTON_HEIGHT*100/68/100，PADDING = int(5*GUI_SCALE)，CIV_INFO_MENU_WIDTH = int(280*GUI_SCALE)。 */
        void apply() {
            float scale = buttonHeight * 100f / 68f / 100f;
            CFG.GAME_WIDTH = w;
            CFG.GAME_HEIGHT = h;
            CFG.DENSITY = density;
            CFG.TEXT_HEIGHT = Math.round(9 * density);
            CFG.BUTTON_HEIGHT = buttonHeight;
            CFG.PADDING = (int) (5 * scale);
            CFG.CIV_INFO_MENU_WIDTH = (int) (280 * scale);
            Touch399s6b.densityOverride = density;
            SpiritLayout400s7.shown = null;
        }

        int dp(int n) {
            return Math.round(n * density);
        }

        /** 栏的可用宽度（面板宽 - 2*inset）。 */
        int viewWidth() {
            apply();
            return CFG.CIV_INFO_MENU_WIDTH - 2 * SpiritLayout400s7.inset();
        }
    }

    static final Screen[] SCREENS = {
        new Screen("2400x1080@2.75", 2400, 1080, 2.75f, 121),
        new Screen("1280x720@2", 1280, 720, 2f, 91),
        new Screen("1920x1080@2.63", 1920, 1080, 2.63f, 121),
    };
    static final Screen TABLET = new Screen("2560x1600@2", 2560, 1600, 2f, 91);
    static final Screen SMALL = new Screen("800x360@1.5", 800, 360, 1.5f, 68);
    /** 极矮屏：0.3 * 270 = 81 放不下 1 行新版式（87），用来覆盖回退旧版式。 */
    static final Screen TINY = new Screen("800x270@1.5", 800, 270, 1.5f, 68);

    // ------------------------------------------------------------------ 夹具

    static CivBonus_GameData make(String name, String tag, String icon) {
        CivBonus_GameData b = new CivBonus_GameData();
        b.BONUS_TYPE = CivBonus_Type.BONUS;
        b.sName = name;
        b.sTag = tag;
        b.sIconName = icon;
        b.sDescription = "";
        return b;
    }

    static List<Map<String, String>> blocks(String path) throws Exception {
        List<Map<String, String>> out = new ArrayList<Map<String, String>>();
        Map<String, String> cur = null;
        for (String line : Files.readAllLines(new File(path).toPath(), StandardCharsets.UTF_8)) {
            if (line.equals("@spirit")) {
                cur = new HashMap<String, String>();
                out.add(cur);
            } else if (cur != null && line.contains("=")) {
                int i = line.indexOf('=');
                cur.put(line.substring(0, i), line.substring(i + 1));
            }
        }
        return out;
    }

    static CivBonus_GameData fromBlock(Map<String, String> block) throws Exception {
        CivBonus_GameData b = new CivBonus_GameData();
        b.BONUS_TYPE = CivBonus_Type.BONUS;
        for (Map.Entry<String, String> e : block.entrySet()) {
            Field f = CivBonus_GameData.class.getDeclaredField(e.getKey());
            f.setAccessible(true);
            Class<?> t = f.getType();
            if (t == String.class) f.set(b, e.getValue().replace("\\n", "\n"));
            else if (t == int.class) f.setInt(b, Integer.parseInt(e.getValue()));
            else if (t == float.class) f.setFloat(b, Float.parseFloat(e.getValue()));
            else if (t == boolean.class) f.setBoolean(b, e.getValue().equals("1"));
            else throw new IllegalStateException("未处理的字段类型 " + f);
        }
        return b;
    }

    // ------------------------------------------------------------------ A 布局与触控

    static void testLayout() {
        System.out.println("== A 布局（3 种屏幕 + 平板 + 小屏）");
        List<Screen> all = new ArrayList<Screen>();
        for (Screen s : SCREENS) all.add(s);
        all.add(TABLET);
        all.add(SMALL);
        all.add(TINY);
        for (Screen s : all) {
            s.apply();
            int w = s.viewWidth();
            String tag = s.name + " W=" + w + " ";
            int gap = SpiritLayout400s7.gap();
            ok(gap >= s.dp(3) && gap >= SpiritLayout400s7.inset(), tag + "间距 = max(inset, 3dp)");
            if (SpiritLayout400s7.wideEnough(w)) {
                int cols = SpiritLayout400s7.cols(w);
                int tile = SpiritLayout400s7.tile(w);
                eq(Math.max(1, (w - gap) / (s.dp(32) + gap)), cols, tag + "列数公式");
                ok(tile >= s.dp(28), tag + "方块边长不小于 28dp（" + tile + " >= " + s.dp(28) + "）");
                ok(tile <= s.dp(40), tag + "方块边长不大于 40dp");
                ok(cols * tile + (cols + 1) * gap <= w, tag + "一行放得下");
                ok(w - (cols * tile + (cols + 1) * gap) < cols + 1 || tile == s.dp(40), tag + "行内均匀铺满（余数小于列数）");
                eq(2, SpiritLayout400s7.maxRows(), tag + "maxRows = 2");
            }
            for (int n : new int[] {0, 1, 3, 7, 20}) {
                int strip = SpiritLayout400s7.modernFits(n) ? SpiritLayout400s7.modernStrip(n) : SpiritLayout400s7.legacyStrip();
                if (SpiritLayout400s7.modernFits(n)) {
                    ok(strip <= s.h * 3 / 10, tag + "n=" + n + " 栏高不超过 GAME_HEIGHT*0.3（" + strip + " <= " + s.h * 3 / 10 + "）");
                } else {
                    ok(strip >= 44 && strip <= 88, tag + "n=" + n + " 回退旧公式范围 44~88");
                }
            }
            ok(SpiritLayout400s7.modernStrip(0) < SpiritLayout400s7.modernStrip(7) || !SpiritLayout400s7.wideEnough(w),
                    tag + "0 个精神的栏比有精神的矮");
            eq(2 * SpiritLayout400s7.inset() + SpiritLayout400s7.header() + CFG.TEXT_HEIGHT + gap,
                    SpiritLayout400s7.modernStrip(0), tag + "0 个精神 = 栏头 + 一行暂无");
            System.out.println("   " + tag + "CIV_INFO_MENU_WIDTH=" + CFG.CIV_INFO_MENU_WIDTH + " PADDING=" + CFG.PADDING
                    + " cols=" + SpiritLayout400s7.cols(w) + " T=" + SpiritLayout400s7.tile(w) + " 栏高(0/3/7/20)="
                    + SpiritLayout400s7.modernStrip(0) + "/" + SpiritLayout400s7.modernStrip(3) + "/"
                    + SpiritLayout400s7.modernStrip(7) + "/" + SpiritLayout400s7.modernStrip(20)
                    + " 新版式(7)=" + SpiritLayout400s7.modernFits(7));
        }
        for (Screen s : SCREENS) {
            s.apply();
            ok(SpiritLayout400s7.modernFits(7), s.name + " 7 个精神放得下新版式");
            ok(SpiritLayout400s7.cols(s.viewWidth()) >= 4, s.name + " 一行至少 4 个（HOI4 式小图标）");
        }
        TABLET.apply();
        eq(2, SpiritLayout400s7.rowsFor(TABLET.viewWidth(), 20), "平板 20 个精神显示 2 行");
        SMALL.apply();
        ok(SpiritLayout400s7.modernFits(7), "800x360 小屏 7 个精神仍是新版式（1 行 + 滚动）");
        eq(1, SpiritLayout400s7.rowsFor(SMALL.viewWidth(), 7), "800x360 7 个精神可视 1 行");
        TINY.apply();
        ok(!SpiritLayout400s7.modernFits(7), "极矮屏回退旧版式");
        for (Screen s : SCREENS) {
            s.apply();
            eq(5, SpiritLayout400s7.cols(s.viewWidth()), s.name + " 每行 5 列");
            eq(2, SpiritLayout400s7.rowsFor(s.viewWidth(), 7), s.name + " 7 个精神两行全可见");
            ok(SpiritLayout400s7.compute(s.viewWidth(), SpiritLayout400s7.box(s.viewWidth(), 7), 7).scrollable() == false, s.name + " 7 个精神不滚动");
            ok(CountrySpirits.listHeight(s.h - 80) >= 3 * CFG.BUTTON_HEIGHT, s.name + " 下方列表至少 3 行");
        }
        // 0 / 1 / 7 / 20 个精神的行数与滚动。
        for (Screen s : new Screen[] {SCREENS[0], SCREENS[1], SCREENS[2], TABLET}) {
            int w = s.viewWidth();
            for (int n : new int[] {0, 1, 7, 20}) {
                int h = SpiritLayout400s7.box(w, n);
                SpiritLayout400s7.Layout l = SpiritLayout400s7.compute(w, h, n);
                ok(l.modern, s.name + " n=" + n + " 新版式");
                eq((n + l.cols - 1) / l.cols, l.contentRows, s.name + " n=" + n + " 内容行数");
                eq(SpiritLayout400s7.rowsFor(w, n), l.rows, s.name + " n=" + n + " 可视行数");
                ok(l.rows <= 2 && l.rows <= Math.max(l.contentRows, 0) && (n == 0 || l.rows >= 1), s.name + " n=" + n + " 可视行数 <= 2");
                if (n > 0 && l.contentRows >= 2 && s.h * 3 / 10 >= SpiritLayout400s7.modernStrip(n) ) ok(l.rows >= 1, s.name + " 行数合理");
                ok(2 * SpiritLayout400s7.inset() + h <= s.h * 3 / 10, s.name + " n=" + n + " 栏高不超过 GAME_HEIGHT*0.3");
                eq(l.contentRows > l.rows, l.scrollable(), s.name + " n=" + n + " 滚动");
                if (n <= l.cols) ok(!l.scrollable(), s.name + " n=" + n + " 一行放得下不滚动");
                System.out.println("   " + s.name + " n=" + n + " 列=" + l.cols + " T=" + l.tile + " 内容行=" + l.contentRows
                        + " 可视行=" + l.rows + " 滚动=" + l.scrollable());
            }
        }
        // 缓存：同样输入复用同一对象，环境变化后重算。
        SCREENS[0].apply();
        SpiritLayout400s7.Layout a = SpiritLayout400s7.get(480, SpiritLayout400s7.box(480, 3), 3);
        ok(a == SpiritLayout400s7.get(480, SpiritLayout400s7.box(480, 3), 3), "布局缓存复用");
        SCREENS[1].apply();
        ok(a != SpiritLayout400s7.get(480, SpiritLayout400s7.box(480, 3), 3), "换屏后缓存失效");
    }

    // ------------------------------------------------------------------ B 图标查找顺序

    static final class MockLoader implements SpiritIcons400s7.Loader {
        final Set<String> national = new HashSet<String>();
        final Set<String> ui = new HashSet<String>();
        final List<String> calls = new ArrayList<String>();

        @Override
        public Object national(String path) {
            calls.add("N:" + path);
            return national.contains(path) ? "IMG:" + path : null;
        }

        @Override
        public Object ui(String name) {
            calls.add("U:" + name);
            return ui.contains(name) ? "UIIMG:" + name : null;
        }
    }

    static void testIcons() {
        System.out.println("== B 图标查找顺序与缓存");
        SpiritIcons400s7.Loader saved = SpiritIcons400s7.loader;
        MockLoader m = new MockLoader();
        SpiritIcons400s7.loader = m;
        try {
            String d = SpiritIcons400s7.DIR;
            // 1. national_spirits 直接命中
            SpiritIcons400s7.clear();
            m.national.add(d + "a.png");
            eq("IMG:" + d + "a.png", String.valueOf(SpiritIcons400s7.resolve(make("甲", "t1", "a.png"))), "national_spirits 直接命中");
            eq("[N:" + d + "a.png]", m.calls.toString(), "直接命中只查一次");
            // 2. 没有扩展名：先试原名再试加 .png
            SpiritIcons400s7.clear();
            m.calls.clear();
            m.national.add(d + "b.png");
            eq("IMG:" + d + "b.png", String.valueOf(SpiritIcons400s7.resolve(make("乙", "t2", "b"))), "加 .png 命中");
            SpiritIcons400s7.clear();
            m.calls.clear();
            SpiritIcons400s7.resolve(make("乙", "t2", "b"));
            eq("[N:" + d + "b, N:" + d + "b.png]", m.calls.toString(), "无扩展名：先原名再加 .png");
            // 3. sTag.png
            SpiritIcons400s7.clear();
            m.calls.clear();
            m.national.add(d + "T3.png");
            eq("IMG:" + d + "T3.png", String.valueOf(SpiritIcons400s7.resolve(make("丙", "T3", "zzz"))), "sTag.png 命中");
            eq("[N:" + d + "zzz, N:" + d + "zzz.png, N:" + d + "T3.png]", m.calls.toString(), "名字、名字.png、标签.png 的顺序");
            // 4. uiIcon 命中（national 全不中）
            SpiritIcons400s7.clear();
            m.calls.clear();
            m.ui.add("eco.png");
            eq("UIIMG:eco.png", String.valueOf(SpiritIcons400s7.resolve(make("丁", "T4", "eco.png"))), "uiIcon 命中");
            eq("[N:" + d + "eco.png, N:" + d + "T4.png, U:eco.png]", m.calls.toString(), "national 全未中才查 uiIcon");
            // 5. uiIcon 无扩展名加 .png
            SpiritIcons400s7.clear();
            m.calls.clear();
            m.ui.add("war.png");
            eq("UIIMG:war.png", String.valueOf(SpiritIcons400s7.resolve(make("戊", "T5", "war"))), "uiIcon 无扩展名加 .png");
            // 6. 都找不到：null，不请求 default.png，缓存后不再查
            SpiritIcons400s7.clear();
            m.calls.clear();
            CivBonus_GameData none = make("己", "T6", "kr_GER_march_to_april");
            ok(SpiritIcons400s7.resolve(none) == null, "都找不到返回 null（画首字方块）");
            int first = m.calls.size();
            ok(SpiritIcons400s7.resolve(none) == null && m.calls.size() == first, "查找结果按精神缓存，第二次不再访问文件系统");
            for (String c : m.calls) ok(!c.contains("default.png") && !c.contains("goldenage"), "不请求 default.png/goldenage：" + c);
            // 7. 空名空标签：不访问任何文件
            SpiritIcons400s7.clear();
            m.calls.clear();
            ok(SpiritIcons400s7.resolve(make("庚", "", "")) == null && m.calls.isEmpty(), "空图标名空标签不访问文件系统");
            // 8. 路径穿越被拒绝
            SpiritIcons400s7.clear();
            m.calls.clear();
            ok(SpiritIcons400s7.resolve(make("辛", "", "../x.png")) == null && m.calls.isEmpty(), "含 .. 的图标名被拒绝");
            // 首字、底色、类别
            CivBonus_GameData g = make("三月通往四月", "kr_GER_march_to_april", "");
            eq("三", SpiritIcons400s7.letter(g), "首字");
            eq("𠮷", SpiritIcons400s7.letter(make("𠮷野家", "x", "")), "首字按码点（代理对）");
            eq("民", SpiritIcons400s7.letter(make("  ", "x", "")), "空名首字用“民”");
            Set<Integer> seen = new HashSet<Integer>();
            for (int i = 0; i < 400; i++) {
                int idx = SpiritIcons400s7.baseIndex(make("n", "kr_tag_" + i, ""));
                ok(idx >= 0 && idx < 8, "底色序号在 0..7");
                seen.add(idx);
            }
            eq(8, seen.size(), "8 种底色都会用到");
            eq(SpiritIcons400s7.baseIndex(g), SpiritIcons400s7.baseIndex(make("别名", "kr_GER_march_to_april", "q")), "同 sTag 同底色");
            for (float[] c : SpiritIcons400s7.BASE) {
                float max = Math.max(c[0], Math.max(c[1], c[2])), min = Math.min(c[0], Math.min(c[1], c[2]));
                ok(max <= 0.35f && (max - min) <= 0.15f, "底色低饱和深色");
            }
            CivBonus_GameData k = make("x", "k", "");
            ok(SpiritIcons400s7.category(k) == null, "无修饰没有角标");
            k.fModifier_Research = 0.1f;
            eq("research.png", SpiritIcons400s7.category(k), "科研 -> research");
            k.fModifier_Research = 0f;
            k.systemStability = -0.1f;
            eq("happiness.png", SpiritIcons400s7.category(k), "稳定度 -> happiness");
            k.systemStability = 0f;
            k.fModifier_PopGrowth = 0.05f;
            eq("population_growth.png", SpiritIcons400s7.category(k), "人口增长 -> population_growth");
            k.fModifier_PopGrowth = 0f;
            k.systemSupplyUse = -0.06f;
            eq("supply.png", SpiritIcons400s7.category(k), "补给 -> supply");
            k.systemSupplyUse = 0f;
            k.systemWarSupport = 0.02f;
            eq("war_support.png", SpiritIcons400s7.category(k), "战争支持度 -> war_support");
            k.systemWarSupport = 0f;
            k.fModifier_AttackBonus = 0.06f;
            k.fModifier_DefenseBonus = 0.06f;
            eq("military.png", SpiritIcons400s7.category(k), "攻防 -> military");
            k.fModifier_AttackBonus = 0f;
            k.fModifier_DefenseBonus = 0f;
            k.systemConsumerGoods = 0.02f;
            k.systemFactorySpeed = -0.05f;
            eq("economy.png", SpiritIcons400s7.category(k), "消费品/工厂 -> economy");
            k.fModifier_Research = 0.2f;
            eq("research.png", SpiritIcons400s7.category(k), "取数值最大的类别");
        } finally {
            SpiritIcons400s7.loader = saved;
            SpiritIcons400s7.clear();
        }
    }

    // ------------------------------------------------------------------ C 说明框文案

    static final Pattern TAG = Pattern.compile("(#([A-Fa-f0-9]{6}([A-Fa-f0-9]{2})?))/|(%stop)");

    static void testHover(String root) throws Exception {
        System.out.println("== C 说明框文案（KR 真实精神 + 合成变体）");
        List<Map<String, String>> blocks = blocks(root + "/tests/v399s7/kr_spirits.txt");
        List<String> expect = new ArrayList<String>();
        for (String chunk : new String(Files.readAllBytes(new File(root + "/tests/v399s7/kr_spirits.expect").toPath()),
                StandardCharsets.UTF_8).split("(?m)^@spirit ")) {
            if (!chunk.trim().isEmpty()) expect.add(chunk.substring(chunk.indexOf('\n') + 1).replaceAll("\n$", ""));
        }
        eq(blocks.size(), expect.size(), "夹具与期望数量一致");
        int real = 0;
        for (int i = 0; i < blocks.size(); i++) {
            CivBonus_GameData b = fromBlock(blocks.get(i));
            String tag = blocks.get(i).get("sTag");
            String text = SpiritHover400s7.text(b);
            eq(expect.get(i), text, tag + " 文案与独立实现的期望一致");
            if (!tag.startsWith("syn_")) real++;
            String[] lines = text.split("\n");
            // 着色语法：每行恰好一个 #RRGGBB/ 开头与一个 %stop 结尾，用游戏同款正则解析。
            for (String line : lines) {
                Matcher mt = TAG.matcher(line);
                int colors = 0, stops = 0;
                while (mt.find()) {
                    if (mt.group(1) != null) colors++;
                    else stops++;
                }
                ok(colors == 1 && stops == 1 && line.startsWith("#") && line.endsWith("%stop"), tag + " 每行一个颜色段：" + line);
            }
            // 顺序：标题金 -> 描述灰 -> 分隔 -> 修饰 -> 分隔 -> 来源/回合/年份/未生效。
            ok(lines[0].startsWith("#D9B55A/"), tag + " 第一行是金色标题");
            int sep = 0;
            for (String line : lines) if (line.startsWith("#7A6A3E/")) sep++;
            ok(sep <= 2, tag + " 分隔线不超过两条");
            for (String line : lines) {
                if (line.startsWith("#6FCF5F/") || line.startsWith("#E0574A/")) {
                    boolean good = line.startsWith("#6FCF5F/");
                    boolean lower = line.contains("/维护 ") || line.contains("消费品系数") || line.contains("部队补给消耗");
                    boolean plus = line.contains(" +");
                    ok(good == (lower ? !plus : plus), tag + " 好坏着色与符号一致（越低越好反转）：" + line);
                }
            }
            if (tag.equals("syn_inactive")) {
                ok(lines[lines.length - 1].equals("#F0A030/暂未生效%stop"), tag + " 暂未生效在最后且为橙色");
            }
            if (tag.equals("syn_upkeep_bad")) {
                int iSource = -1, iTurns = -1, iYear = -1;
                for (int j = 0; j < lines.length; j++) {
                    if (lines[j].contains("来源：")) iSource = j;
                    if (lines[j].contains("剩余：")) iTurns = j;
                    if (lines[j].contains("截止年份：")) iYear = j;
                }
                ok(iSource > 0 && iSource < iTurns && iTurns < iYear, tag + " 来源 < 剩余 < 截止的顺序");
                ok(text.contains("#E0574A/维护 +12.0%%stop"), tag + " 维护上升为红色并显示（旧 detail 不显示）");
            }
            if (tag.equals("syn_upkeep_good")) {
                ok(text.contains("#6FCF5F/维护 -8.0%%stop"), tag + " 维护下降为绿色并显示");
            }
            if (tag.equals("syn_plain")) {
                ok(!text.contains("#7A6A3E/"), tag + " 没有修饰时不出现分隔线");
            }
        }
        ok(real >= 8, "真实 KR 精神至少 8 个（" + real + "）");
        // 旧 SpiritRules.detail 的缺陷：军队维护永远不显示（对照；不改 detail 本身）。
        try {
            CivBonus_GameData u = make("对照", "cmp", "");
            u.fModifier_MilitaryUpkeep = 0.12f;
            String old = SpiritRules.detail(u);
            ok(!old.contains("维护"), "旧 SpiritRules.detail 确实不显示维护（缺陷对照）：" + old.replace("\n", "|"));
            ok(SpiritHover400s7.text(u).contains("维护 +12.0%"), "新说明框显示军队维护");
        } catch (Throwable e) {
            System.out.println("   （旧 detail 对照跳过：" + e + "）");
        }
        // 非有限数不显示。
        CivBonus_GameData nan = make("x", "nan", "");
        nan.fModifier_Research = Float.NaN;
        nan.fModifier_PopGrowth = Float.POSITIVE_INFINITY;
        ok(!SpiritHover400s7.text(nan).contains("NaN") && !SpiritHover400s7.text(nan).contains("Infinity"), "NaN/Infinity 不显示");
        // 空名字用默认标题。
        eq("#D9B55A/民族精神%stop", SpiritHover400s7.text(make("  ", "e", "")), "空名称用“民族精神”");
    }

    // ------------------------------------------------------------------ D 栏（真实 CountrySpirits/View）集成

    static CountrySpirits.View current() throws Exception {
        Field f = CountrySpirits.class.getDeclaredField("current");
        f.setAccessible(true);
        return (CountrySpirits.View) f.get(null);
    }

    static void resetCurrent() throws Exception {
        Field f = CountrySpirits.class.getDeclaredField("current");
        f.setAccessible(true);
        f.set(null, null);
    }

    static CivBonus_GameData spirit(int i) {
        String[] names = {"三月通往四月", "投资匮乏", "八省联军", "大规模文盲", "南美工团主义的故乡", "大阿富汗", "联合果品公司的影响"};
        String name = names[i % names.length] + (i >= names.length ? "·" + i : "");
        CivBonus_GameData b = make(name, "kr_probe_" + i, i % 5 == 0 ? "probe_icon_" + i + ".png" : "");
        switch (i % 7) {
            case 0: b.systemStability = -0.10f; b.fModifier_MovementPoints = -0.15f; break;
            case 1: b.systemConsumerGoods = 0.02f; b.systemFactorySpeed = -0.05f; break;
            case 2: b.systemSupplyUse = -0.06f; break;
            case 3: b.fModifier_Research = -0.08f; break;
            case 4: b.fModifier_AttackBonus = 0.06f; b.fModifier_DefenseBonus = 0.06f; break;
            case 5: b.systemWarSupport = 0.02f; break;
            default: b.fModifier_PopGrowth = 0.05f; break;
        }
        if (i % 4 == 1) b.iTurnsLeft = 12 + i;
        if (i % 6 == 2) b.systemSpiritInactive = true;
        return b;
    }

    /** 搭好一个国家总览面板并让真实 CountrySpirits 同步、锚定出栏；返回 View。 */
    static CountrySpirits.View mount(Screen s, int count) throws Exception {
        s.apply();
        resetCurrent();
        MenuManager mm = new MenuManager();
        CFG.menuManager = mm;
        Game game = new Game();
        game.civs.add(new Civilization());
        Civilization civ = new Civilization();
        for (int i = 0; i < count; i++) civ.bonuses.add(spirit(i));
        // 一个不是民族精神的奖励，必须被忽略。
        CivBonus_GameData other = make("其他奖励", "other", "");
        other.BONUS_TYPE = null;
        civ.bonuses.add(other);
        game.civs.add(civ);
        CFG.game = game;
        CFG.activeCiv = 1;
        int panelW = CFG.CIV_INFO_MENU_WIDTH;
        mm.root.initMenu(null, 0, 0, s.w, s.h, new ArrayList<MenuElement>(), true, false, false);
        mm.stats.initMenu(null, s.w - panelW, 40, panelW, s.h - 80, new ArrayList<MenuElement>(), true, false, false);
        mm.active.clear();
        CountrySpirits.sync(true);
        CountrySpirits.anchor(mm.stats, 0, 0);
        return current();
    }

    static void testView() throws Exception {
        System.out.println("== D 栏集成（真实 CountrySpirits / View + 宿主）");
        SpiritIcons400s7.loader = new MockLoader();
        SpiritIcons400s7.clear();
        List<Screen> all = new ArrayList<Screen>();
        for (Screen s : SCREENS) all.add(s);
        all.add(TABLET);
        all.add(SMALL);
        all.add(TINY);
        for (Screen s : all) {
            for (int n : new int[] {0, 1, 7, 20}) {
                String tag = s.name + " n=" + n + " ";
                CountrySpirits.View v = mount(s, n);
                SpiritLayout400s7.Layout l = SpiritLayout400s7.shown;
                ok(v != null && v.getVisible(), tag + "栏可见");
                if (v == null || l == null) continue;
                eq(n, v.getMenuElementsSize(), tag + "方块个数（忽略非民族精神奖励）");
                int strip = CountrySpirits.stripHeight();
                ok(CountrySpirits.belowStrip(10) == 10 + strip, tag + "belowStrip = 原高 + 栏高");
                eq(Math.max(Math.min(500, CFG.BUTTON_HEIGHT * 2), 500 - strip), CountrySpirits.listHeight(500), tag + "listHeight");
                boolean modern = s != TINY || n == 0;
                eq(modern, l.modern, tag + "版式");
                int inset = SpiritLayout400s7.inset();
                // 栏占位 = 栏高：View 区 + 栏头 + 上下外边距。
                eq(strip, v.getHeight() + l.header + 2 * inset, tag + "栏占位 = stripHeight");
                if (modern) {
                    ok(strip <= CFG.GAME_HEIGHT * 3 / 10, tag + "栏高不超过 GAME_HEIGHT*0.3");
                    eq(SpiritLayout400s7.tile(v.getWidth()), l.tile, tag + "T 按栏宽均分");
                    ok(l.tile >= s.dp(28) && l.tile <= s.dp(40), tag + "T 在 28~40dp");
                    eq(SpiritLayout400s7.rowsFor(v.getWidth(), n), l.rows, tag + "可视行数 = min(需要行数, maxRows)");
                    eq(n == 0 ? CFG.TEXT_HEIGHT + l.gap : l.rows * (l.tile + l.gap) + l.gap, v.getHeight(),
                            tag + "方块区高度（0 个精神只留一行暂无）");
                }
                // 每个方块：格子（判定区）首尾相接、互不重叠、覆盖到间距中线；方块画在格子中央；行优先排列。
                for (int i = 0; i < n; i++) {
                    MenuElement e = v.getMenuElement(i);
                    int col = i % l.cols, row = i / l.cols;
                    if (modern) {
                        int lo = l.gap / 2;
                        int[] c = SpiritLayout400s7.cell(e);
                        ok(c != null && c[0] == lo && c[1] == l.tile, tag + "方块 " + i + " 已登记格子");
                        eq(l.tile + l.gap, e.getWidth(), tag + "格子 " + i + " 宽 = T + gap");
                        eq(l.tile + l.gap, e.getHeight(), tag + "格子 " + i + " 高 = T + gap");
                        eq(l.padX + col * l.step() - lo, e.getPosX(), tag + "格子 " + i + " 列位置");
                        eq(l.padY + row * l.step() - lo, e.getPosY(), tag + "格子 " + i + " 行位置");
                        ok(e.getPosX() >= 0 && e.getPosX() + e.getWidth() <= v.getWidth(), tag + "格子 " + i + " 不越边界");
                        ok(e.getPosY() >= 0, tag + "格子 " + i + " 不越上边界");
                        if (col > 0) {
                            MenuElement p = v.getMenuElement(i - 1);
                            eq(p.getPosX() + p.getWidth(), e.getPosX(), tag + "同行相邻格子无缝（不重叠）");
                        }
                        if (row > 0) {
                            MenuElement p = v.getMenuElement(i - l.cols);
                            eq(p.getPosY() + p.getHeight(), e.getPosY(), tag + "上下相邻格子无缝（不重叠）");
                        }
                        // 方块完全落在格子内，四周各留出间距的一半。
                        ok(lo >= 0 && lo + l.tile <= e.getWidth() && l.gap - lo >= lo, tag + "方块在格子中央");
                    } else {
                        eq(l.padX + col * l.step(), e.getPosX(), tag + "方块 " + i + " 列位置");
                        eq(l.padY + row * l.step(), e.getPosY(), tag + "方块 " + i + " 行位置");
                    }
                }
                eq(l.scrollable(), modern ? v.getScrollableY() : v.getScrollableY(), tag + "滚动状态与布局一致");
                if (modern) {
                    eq((n + l.cols - 1) / l.cols > l.rows, v.getScrollableY(), tag + "超过可视行数才滚动");
                }
                // 点按：根据点击的方块打开整屏面板。
                if (n > 0) {
                    CFG.menuManager.opened = 0;
                    v.actionElement(0);
                    eq(1, CFG.menuManager.opened, tag + "点按方块 -> showNationalSpirits(当前国家)");
                }
                // 位置变化时不重建（同一批 SpiritIcon 对象），数量变化时重建。
                MenuElement first = n > 0 ? v.getMenuElement(0) : null;
                CountrySpirits.anchor(CFG.menuManager.stats, 0, 0);
                if (first != null) ok(first == v.getMenuElement(0), tag + "再次 anchor 不重建方块");
                // 说明框一律不为 null（hover 在悬停时才建，这里只检查 text）。
                if (n > 0) ok(SpiritHover400s7.text(((AdaptiveUi$SpiritIcon) v.getMenuElement(0)).bonus).length() > 0, tag + "说明框文案非空");
                System.out.println("   " + tag + "栏高=" + strip + " 列=" + l.cols + " 内容行=" + l.contentRows + " 可视行=" + l.rows
                        + " T=" + l.tile + " 滚动=" + v.getScrollableY() + (modern ? "" : "（回退旧版式）")
                        + " 下方列表高=" + CountrySpirits.listHeight(s.h - 80) + "(=" + (CountrySpirits.listHeight(s.h - 80) / CFG.BUTTON_HEIGHT) + "行@BUTTON_HEIGHT " + CFG.BUTTON_HEIGHT + ")");
            }
        }
        // 数量变化重建；滚动位置保留。
        CountrySpirits.View v = mount(SCREENS[1], 20);
        MenuManager mm = CFG.menuManager;
        ok(v.getScrollableY(), "1280x720 20 个可滚动");
        v.scrollTo(v.maxScroll());
        int scrolled = v.getPosY() - v.getMenuPosY();
        ok(scrolled > 0, "滚动后偏移 > 0：" + scrolled);
        CountrySpirits.anchor(mm.stats, 0, 0);
        eq(scrolled, v.getPosY() - v.getMenuPosY(), "再次 anchor 保留滚动偏移");
        CFG.game.getCiv(1).bonuses.add(spirit(20));
        CountrySpirits.anchor(mm.stats, 0, 0);
        eq(21, v.getMenuElementsSize(), "新增精神后重建为 21 个");
        eq(scrolled, v.getPosY() - v.getMenuPosY(), "重建后保留滚动偏移");
        // 画出一帧（滚动状态）：裁剪矩形必须正好是方块区；栏头带不能被方块盖住。
        SpiritLayout400s7.Layout l = SpiritLayout400s7.shown;
        List<Rectangle> clips = new ArrayList<Rectangle>();
        Canvas.begin(SCREENS[1].w, SCREENS[1].h);
        ScissorStack.listener = new java.util.function.Consumer<Rectangle>() {
            @Override
            public void accept(Rectangle r) {
                if (r != null) clips.add(new Rectangle(r));
            }
        };
        v.draw(new com.badlogic.gdx.graphics.g2d.SpriteBatch(), 0, 0, false);
        ok(clips.size() == 1, "绘制只压入一个裁剪矩形");
        if (!clips.isEmpty()) {
            Rectangle r = clips.get(0);
            eq((float) (v.getPosX()), r.x, "裁剪左边界 = 方块区左边界");
            eq((float) (CFG.GAME_HEIGHT - v.getPosY() - v.getHeight() + 1), r.y, "裁剪下边界（GL 坐标）");
            eq((float) (v.getHeight() - 2), r.height, "裁剪高度 = 方块区高度 - 2");
        }
        // 未生效遮罩与回合数文字都画了。
        ok(Canvas.texts.contains("民族精神  21"), "栏头文字“民族精神  21”：" + Canvas.texts);
        ok(Canvas.texts.contains("13"), "剩余回合数小字：" + Canvas.texts);
        // 栏头带不应出现方块内底色 (20,23,20)。
        int headTop = v.getPosY() - l.header + 1, headBottom = v.getPosY() - 2;
        int bad = 0;
        for (int yy = headTop; yy <= headBottom; yy++) {
            for (int xx = v.getPosX() + 1; xx < v.getPosX() + v.getWidth() - 1; xx++) {
                int argb = Canvas.img.getRGB(xx, yy);
                if (((argb >> 16) & 255) == 20 && ((argb >> 8) & 255) == 23 && (argb & 255) == 20) bad++;
            }
        }
        eq(0, bad, "滚动时栏头带内没有被方块盖住的像素");
    }

    // ------------------------------------------------------------------ 入口

    public static void main(String[] args) throws Exception {
        String root = args[0];
        testLayout();
        testIcons();
        testHover(root);
        testView();
        if (args.length > 1) SpiritPreview.render(args[1]);
        System.out.println("通过 " + pass + " 项，失败 " + fail + " 项");
        System.exit(fail == 0 ? 0 : 1);
    }
}
