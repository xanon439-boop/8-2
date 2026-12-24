package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * v399s6g 离线探针：只测试 AssignTools400 的纯函数（BFS 连通区 region 与笔划/撤销计数逻辑）。
 */
public final class FillProbe {
    private static void check(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError("失败：" + msg);
        }
    }

    /** 构建 rows x cols 四邻接网格的邻省回调。 */
    private static AssignTools400.IntNeighbors gridNeighbors(final int rows, final int cols) {
        return new AssignTools400.IntNeighbors() {
            public int[] get(int id) {
                int r = id / cols;
                int c = id % cols;
                int[] buf = new int[4];
                int n = 0;
                if (r > 0) buf[n++] = (r - 1) * cols + c;
                if (r + 1 < rows) buf[n++] = (r + 1) * cols + c;
                if (c > 0) buf[n++] = r * cols + (c - 1);
                if (c + 1 < cols) buf[n++] = r * cols + (c + 1);
                return Arrays.copyOf(buf, n);
            }
        };
    }

    private static Set<Integer> toSet(int[] arr) {
        Set<Integer> s = new HashSet<Integer>();
        for (int v : arr) s.add(v);
        return s;
    }

    /** 1. 网格连通块：3x3 网格中只有左侧与底行属于目标 civ。 */
    private static void testGridComponent() {
        // 0 1 2
        // 3 4 5
        // 6 7 8
        final int[] civ = {
            1, 2, 1,
            1, 2, 2,
            1, 1, 1
        };
        int[] res = AssignTools400.region(
                0,
                new AssignTools400.IntCheck() {
                    public boolean test(int id) { return civ[id] == 1; }
                },
                gridNeighbors(3, 3),
                100
        );
        Set<Integer> s = toSet(res);
        // 2 号省被 civ=2 隔开，不应被包含；其余 5 个 civ=1 连通。
        check(res.length == 5 && s.size() == 5, "网格连通块数量应为 5，实际 " + res.length);
        for (int id : new int[]{0, 3, 6, 7, 8}) {
            check(s.contains(id), "缺少连通省 " + id);
        }
        check(!s.contains(2), "不连通的 2 号省不应被包含");
    }

    /** 2. 隔海不连通：中间列全部为海，左右陆地虽然同 civ 也不连通。 */
    private static void testSeaBarrier() {
        final boolean[] sea = {
            false, true, false,
            false, true, false,
            false, true, false
        };
        int[] res = AssignTools400.region(
                0,
                new AssignTools400.IntCheck() {
                    public boolean test(int id) { return !sea[id]; }
                },
                gridNeighbors(3, 3),
                100
        );
        Set<Integer> s = toSet(res);
        check(res.length == 3 && s.contains(0) && s.contains(3) && s.contains(6),
                "隔海阻断应只含左列 3 省，实际 " + Arrays.toString(res));
        check(!s.contains(2) && !s.contains(5) && !s.contains(8), "隔海右侧陆地不应被填充");
    }

    /** 3. 首都/荒地阻断：中行由首都与荒地阻隔，无法越过且本身不被包含。 */
    private static void testCapitalAndWastelandBarrier() {
        final boolean[] capital = new boolean[9];
        final boolean[] wasteland = new boolean[9];
        capital[3] = true;
        wasteland[4] = true;
        wasteland[5] = true;
        int[] res = AssignTools400.region(
                0,
                new AssignTools400.IntCheck() {
                    public boolean test(int id) { return !capital[id] && !wasteland[id]; }
                },
                gridNeighbors(3, 3),
                100
        );
        Set<Integer> s = toSet(res);
        check(res.length == 3 && s.contains(0) && s.contains(1) && s.contains(2),
                "首都/荒地阻断后应只含顶行 3 省，实际 " + Arrays.toString(res));
        check(!s.contains(3) && !s.contains(4) && !s.contains(6), "首都、荒地及被阻隔省不应被包含");
    }

    /** 4. 上限截断：10x10 全连通块，limit=5 时精确截断为 5 个不重复省。 */
    private static void testLimitCap() {
        int[] res = AssignTools400.region(
                0,
                new AssignTools400.IntCheck() {
                    public boolean test(int id) { return true; }
                },
                gridNeighbors(10, 10),
                5
        );
        check(res.length == 5 && toSet(res).size() == 5, "上限截断应返回 5 个不重复省，实际 " + res.length);
        check(res[0] == 0, "首个元素应为起点 0");
    }

    /** 5. 起点即不合格：返回空数组。 */
    private static void testInvalidStart() {
        int[] res = AssignTools400.region(
                4,
                new AssignTools400.IntCheck() {
                    public boolean test(int id) { return id != 4; }
                },
                gridNeighbors(3, 3),
                100
        );
        check(res.length == 0, "起点不合格应返回空数组，实际长度 " + res.length);
    }

    /** 6. 笔划计数：多笔累计、500 上限截断后 n=min(计数,表长)、重做在新笔划后清空。 */
    private static void testStrokesAndRedoClear() {
        ArrayList<Integer> strokes = new ArrayList<Integer>();
        ArrayList<int[]> redo = new ArrayList<int[]>();
        redo.add(new int[]{1, 2, 3});

        // 第一笔：涂 3 个省（开启新笔时清空重做栈）
        boolean pending = true;
        pending = AssignTools400.recordPaint(strokes, redo, pending);
        check(!pending, "recordPaint 后 pending 应为 false");
        check(redo.isEmpty(), "开启新笔划时重做栈必须清空");
        pending = AssignTools400.recordPaint(strokes, redo, pending);
        pending = AssignTools400.recordPaint(strokes, redo, pending);
        check(strokes.size() == 1 && strokes.get(0) == 3, "第一笔计数应为 3");

        // 模拟中间有重做项，但同一笔继续涂不应清空（实际场景中拖动过程无撤销），新按下再涂必须清空
        redo.add(new int[]{9, 1, 0});
        pending = true; // 新按下
        pending = AssignTools400.recordPaint(strokes, redo, pending);
        pending = AssignTools400.recordPaint(strokes, redo, pending);
        check(redo.isEmpty(), "第二笔开始时重做栈必须清空");
        check(strokes.size() == 2 && strokes.get(1) == 2, "第二笔计数应为 2");

        // 正常按笔弹出
        check(AssignTools400.popStrokeCount(strokes, 5) == 2, "弹出第二笔应撤 2 条");
        check(AssignTools400.popStrokeCount(strokes, 3) == 3, "弹出第一笔应撤 3 条");
        check(AssignTools400.popStrokeCount(strokes, 10) == 0, "空笔划栈应返回 0");

        // 500 上限截断：两笔各 300，共 600，但原版撤销表最多保留 500 条
        strokes.add(300);
        strokes.add(300);
        int undoSize = 500;
        int n1 = AssignTools400.popStrokeCount(strokes, undoSize);
        check(n1 == 300, "第一次弹出应为 300，实际 " + n1);
        undoSize -= n1; // 剩余 200 条
        int n2 = AssignTools400.popStrokeCount(strokes, undoSize);
        check(n2 == 200, "原版表截断后第二次弹出应取 min(300, 200)=200，实际 " + n2);

        // 单笔超过 500 上限
        strokes.add(620);
        check(AssignTools400.popStrokeCount(strokes, 500) == 500, "单笔 620 在表长 500 时应取 500");
    }

    public static void main(String[] args) {
        testGridComponent();
        testSeaBarrier();
        testCapitalAndWastelandBarrier();
        testLimitCap();
        testInvalidStart();
        testStrokesAndRedoClear();
        System.out.println("PASS: FillProbe 全部纯逻辑用例通过");
    }
}
