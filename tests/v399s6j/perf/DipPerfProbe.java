package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.List;

/**
 * v399s6j 外交面板性能探针（宿主沿用 tests/v399s6b/dip 的 DipHost 与 DipProbe.world/screen）：
 * (a) DipView400.fit/wrap 缓存版与原算法（本文件内的逐字副本）对一批中文长文本、多种宽度结果逐字相同，
 *     且缓存命中、返回副本可改、字体/屏幕变化后仍与原算法一致；
 * (b) 外交头部点数串与国家信息串的缓存：命中时是同一个对象，回合、本国、目标、刷新后失效，1000ms 兜底。
 */
public final class DipPerfProbe {
    private static void expect(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    // ---- v399s6b 原 fit/wrap 算法的逐字副本（只把 CFG.frontTextWidth 保留为同一个函数）
    static String refFit(String s, int width) {
        if (s == null) return "";
        if (width <= 0 || CFG.frontTextWidth(s) <= width) return s;
        int n = s.length();
        while (n > 1 && CFG.frontTextWidth(s.substring(0, n) + "…") > width) n--;
        return s.substring(0, Math.max(1, n)) + "…";
    }

    static List<String> refWrap(String s, int width, int lines) {
        List<String> out = new ArrayList<String>();
        if (s == null || s.isEmpty() || width <= 0) return out;
        String rest = s;
        while (!rest.isEmpty() && out.size() < lines) {
            if (CFG.frontTextWidth(rest) <= width) {
                out.add(rest);
                rest = "";
                break;
            }
            int n = rest.length();
            while (n > 1 && CFG.frontTextWidth(rest.substring(0, n)) > width) n--;
            if (out.size() == lines - 1) {
                out.add(refFit(rest, width));
                rest = "";
                break;
            }
            out.add(rest.substring(0, n));
            rest = rest.substring(n);
        }
        return out;
    }

    static final String[] TEXTS = {
        null, "", "我", "外交", "政治点 12.3 · 外交点 2.0 · 世界紧张度 42% · 志愿军 1/3",
        "再点一次确认：向邻国甲提供步兵武器 3 批，花费 外交点 1.5；点别处取消",
        "放不下时截断并补省略号，不靠压扁字形。按宽度折成最多若干行，超出的部分截断。",
        "一个名字特别特别长的远方联合王国 · 关系 +35 · 同盟 · 武官驻在 · 保障 12 回合",
        "Kaiserreich 国策 ABC-xyz 0123456789 混排 English and 中文 mixed text for wrapping tests",
        "…………………………", "一二三四五六七八九十一二三四五六七八九十一二三四五六七八九十一二三四五六七八九十一二三四五六七八九十",
    };

    static void checkText(String tag) {
        int th = CFG.TEXT_HEIGHT;
        int count = 0;
        for (int pass = 0; pass < 2; pass++) { // 第二遍全部是缓存命中
            for (String s : TEXTS) {
                for (int w = -3; w <= th * 40; w += Math.max(1, th / 3 + (w % 7 + 7) % 7)) {
                    String a = DipView400.fit(s, w);
                    String b = refFit(s, w);
                    expect(a.equals(b), tag + " fit 不一致 w=" + w + " s=" + s + "：" + a + " / " + b);
                    for (int lines = 1; lines <= 4; lines++) {
                        List<String> x = DipView400.wrap(s, w, lines);
                        List<String> y = refWrap(s, w, lines);
                        expect(x.equals(y), tag + " wrap 不一致 w=" + w + " lines=" + lines + " s=" + s + "：" + x + " / " + y);
                        count++;
                    }
                }
            }
        }
        System.out.println("ok " + tag + " fit/wrap 与原算法逐字一致，比较 " + count + " 组");
    }

    static void textSuite() {
        DipView400.clearTextCache();
        DipProbe.screen(2400, 1080, 2.75f, 0, 0);
        checkText("2400x1080@2.75");
        // 返回的 wrap 列表是副本：调用方改它不影响后续命中
        List<String> w1 = DipView400.wrap(TEXTS[5], CFG.TEXT_HEIGHT * 12, 3);
        String first = w1.get(0);
        w1.clear();
        w1.add("被改动");
        List<String> w2 = DipView400.wrap(TEXTS[5], CFG.TEXT_HEIGHT * 12, 3);
        expect(w2.size() > 0 && w2.get(0).equals(first), "wrap 返回的列表应是副本");
        expect(DipView400.wrap(null, 100, 2).isEmpty() && DipView400.wrap("", 100, 2).isEmpty()
                && DipView400.wrap("字", 0, 2).isEmpty(), "空文本/宽度 0 返回空列表");
        // 屏幕尺寸、密度、文字高度变化：缓存必须作废，仍与原算法一致（不手动清缓存）
        DipProbe.screen(1280, 720, 2f, 0, 0);
        checkText("1280x720@2");
        DipProbe.screen(1920, 1080, 2.63f, 0, 0);
        checkText("1920x1080@2.63");
        int saved = CFG.TEXT_HEIGHT;
        String before = DipView400.fit("一二三四五六七八九十", saved * 6);
        CFG.TEXT_HEIGHT = saved * 2; // 字体变大，同一 (文本, 宽度) 的结果必须变
        String after = DipView400.fit("一二三四五六七八九十", saved * 6);
        expect(after.equals(refFit("一二三四五六七八九十", saved * 6)) && !after.equals(before),
                "文字高度变化后 fit 缓存应作废：" + before + " -> " + after);
        CFG.TEXT_HEIGHT = saved;
        // 有界：塞入远多于 512 个不同的键，结果仍正确
        for (int i = 0; i < 3000; i++) {
            String s = "条目" + i + "：一二三四五六七八九十一二三四五六七八九十";
            expect(DipView400.fit(s, saved * 9).equals(refFit(s, saved * 9)), "大量键下 fit 一致 " + i);
            expect(DipView400.wrap(s, saved * 9, 2).equals(refWrap(s, saved * 9, 2)), "大量键下 wrap 一致 " + i);
        }
        System.out.println("ok 缓存副本、环境变化作废、有界淘汰");
    }

    static void headerSuite() throws Exception {
        DipProbe.world();
        DipProbe.screen(2400, 1080, 2.75f, 0, 0);
        expect(DipDesk400.open(2), "面板应能打开");
        String s1 = Perf400s6j.stats();
        expect(s1.equals(DipData400.points(DipDesk400.me)), "头部缓存串与 points() 相同：" + s1);
        expect(Perf400s6j.stats() == s1, "命中时返回同一个对象（不重算 points）");
        String i1 = Perf400s6j.info();
        expect(i1.equals(DipData400.info(DipDesk400.me, DipDesk400.target)), "信息缓存串与 info() 相同：" + i1);
        expect(Perf400s6j.info() == i1, "信息串命中时同一个对象");
        // 绘制不影响缓存命中
        for (int k = 0; k < 10; k++) DipDesk400.draw(new com.badlogic.gdx.graphics.g2d.SpriteBatch());
        expect(Perf400s6j.stats() == s1 && Perf400s6j.info() == i1, "连续绘制后仍命中缓存");
        // refreshAll 作废，并且显示新数据
        Vol340.abroadValue = 2;
        DipDesk400.refreshAll();
        String s2 = Perf400s6j.stats();
        expect(s2 != s1 && s2.contains("2/3"), "refreshAll 后重算并读到新数据：" + s2);
        expect(Perf400s6j.info() != i1, "refreshAll 后信息串重算");
        // 回合变化
        String s3 = Perf400s6j.stats();
        Game_Calendar.TURN_ID++;
        expect(Perf400s6j.stats() != s3, "TURN_ID 变化后点数串失效");
        String i3 = Perf400s6j.info();
        Game_Calendar.TURN_ID--;
        expect(Perf400s6j.info() != i3, "TURN_ID 变回也重算（键是相等比较）");
        // 本国变化
        String s4 = Perf400s6j.stats();
        int me = DipDesk400.me;
        DipDesk400.me = 2;
        String s5 = Perf400s6j.stats();
        expect(s5 != s4 && s5.equals(DipData400.points(2)), "me 变化后点数串失效");
        DipDesk400.me = me;
        // 目标变化
        String i4 = Perf400s6j.info();
        int target = DipDesk400.target;
        DipDesk400.target = 3;
        String i5 = Perf400s6j.info();
        expect(i5 != i4 && i5.equals(DipData400.info(me, 3)), "target 变化后信息串失效");
        DipDesk400.target = target;
        // 存档对象换了（新开局）
        String s6 = Perf400s6j.stats();
        CFG.game = new Game();
        expect(Perf400s6j.stats() != s6, "CFG.game 换对象后失效");
        // 1000ms 时间兜底：外部状态变了、没有任何刷新调用，超过 1 秒也要跟上
        Vol340.abroadValue = 3;
        String s7 = Perf400s6j.stats();
        Thread.sleep(1100);
        String s8 = Perf400s6j.stats();
        expect(s8 != s7 && s8.contains("3/3"), "超过 1000ms 自动重算：" + s8);
        System.out.println("ok 外交头部缓存：命中同对象；回合/本国/目标/存档对象/刷新/1000ms 都能失效");
    }

    public static void main(String[] args) throws Exception {
        textSuite();
        headerSuite();
        System.out.println("PASS DipPerfProbe");
    }
}
