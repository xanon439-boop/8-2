package age.of.civilizations2.jakowski.lukasz;

import java.util.List;

/**
 * v399s6j 法律面板性能探针（宿主沿用 tests/v399s6b/law/ui 的 LawHost 与 LawUiProbe.world/screen）：
 * 随 LawDesk400.layout() 缓存的 details / effectInline 结果，与绘制时逐帧重算（LawView400.detail / effectInline）完全一致。
 */
public final class LawPerfProbe {
    private static void expect(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    static int check(String tag) {
        DipLayout400.Layout l = LawDesk400.layout();
        DipView400.Cols c = LawDesk400.columns();
        List<LawData400.Item> rows = LawDesk400.rows;
        int n = 0;
        for (int i = 0; i < rows.size(); i++) {
            LawView400.Detail fresh = LawView400.detail(l, c, i, rows.get(i));
            LawView400.Detail cached = LawDesk400.detailOf(i);
            expect(cached != null, tag + " 第 " + i + " 行应有缓存详情");
            expect(fresh.lines.equals(cached.lines) && fresh.kinds.equals(cached.kinds) && fresh.clipped == cached.clipped,
                    tag + " 第 " + i + " 行详情与逐帧计算不一致：" + fresh.lines + " / " + cached.lines);
            Boolean inline = LawDesk400.effectInlineOf(i);
            expect(inline != null && inline.booleanValue() == LawView400.effectInline(l, c, i, rows.get(i)),
                    tag + " 第 " + i + " 行 effectInline 与逐帧计算不一致");
            n++;
        }
        expect(LawDesk400.detailOf(rows.size()) == null && LawDesk400.detailOf(-1) == null, tag + " 越界行返回 null");
        expect(LawDesk400.detailOf(0) == LawDesk400.detailOf(0), tag + " 同一布局下详情对象复用（不重算）");
        return n;
    }

    public static void main(String[] args) {
        int total = 0;
        int withDetail = 0;
        for (int[] s : LawUiProbe.SCREENS) {
            for (int cat = 0; cat < Law400.CATEGORIES; cat++) {
                LawUiProbe.world();
                LawUiProbe.screen(s[0], s[1], s[2] / 100f, s[3], s[4]);
                String tag = s[0] + "x" + s[1] + "@" + s[2] + " 类别" + cat;
                expect(LawDesk400.openParties(), tag + " 面板应能打开");
                LawDesk400.select(cat);
                int max = LawDesk400.maxScroll();
                for (int rs = 0; rs <= max; rs++) {
                    LawDesk400.rowScroll = rs;
                    total += check(tag + " 滚动 " + rs);
                    for (int i = 0; i < LawDesk400.rows.size(); i++) {
                        LawView400.Detail d = LawDesk400.detailOf(i);
                        if (d != null && !d.lines.isEmpty()) withDetail++;
                    }
                    // 绘制一帧不应改变缓存
                    LawDesk400.draw(new com.badlogic.gdx.graphics.g2d.SpriteBatch());
                    check(tag + " 绘制后");
                }
                // 数据重建（refreshAll）后缓存随新布局更新，仍一致
                LawDesk400.refreshAll();
                total += check(tag + " 刷新后");
            }
        }
        expect(withDetail > 0, "样本里应有带详情区的行，否则没有测到缓存的有效内容");
        System.out.println("ok 法律面板 details/effectInline 缓存与逐帧计算一致，比较 " + total + " 行，其中带详情 " + withDetail);
        System.out.println("PASS LawPerfProbe");
    }
}
