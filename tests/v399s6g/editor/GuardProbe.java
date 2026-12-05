package age.of.civilizations2.jakowski.lukasz;

import java.util.List;

/**
 * v399s6g 剧本体检 ScenarioGuard400.issues() 离线纯逻辑探针：
 * 覆盖空名/空白名、零省国家忽略、无首都、首都归属错位、正常剧本与 30 条上限截断。
 */
public final class GuardProbe {
    private static void check(boolean ok, String msg) {
        if (!ok) {
            throw new AssertionError("GuardProbe 断言失败：" + msg);
        }
    }

    private static void testCleanScenario() {
        // civ 0 为无主占位，civ 1、2 均正常
        int[] pCount = {0, 5, 3};
        int[] cap = {-1, 10, 20};
        int[] capOwner = {-1, 1, 2};
        List<String> list = ScenarioGuard400.issues(3, pCount, cap, capOwner, "1936年剧本");
        check(list.isEmpty(), "正常剧本应无问题，实际：" + list);
    }

    private static void testEmptyAndBlankName() {
        int[] pCount = {0, 2};
        int[] cap = {-1, 5};
        int[] capOwner = {-1, 1};

        List<String> rNull = ScenarioGuard400.issues(2, pCount, cap, capOwner, null);
        check(rNull.size() == 1 && "剧本名称为空".equals(rNull.get(0)), "null 剧本名断言失败：" + rNull);

        List<String> rEmpty = ScenarioGuard400.issues(2, pCount, cap, capOwner, "");
        check(rEmpty.size() == 1 && "剧本名称为空".equals(rEmpty.get(0)), "空串剧本名断言失败：" + rEmpty);

        List<String> rBlank = ScenarioGuard400.issues(2, pCount, cap, capOwner, "   \t\n ");
        check(rBlank.size() == 1 && "剧本名称为空".equals(rBlank.get(0)), "全空白剧本名断言失败：" + rBlank);
    }

    private static void testAllCivBranches() {
        // civ 1: 0 省 -> 不产生问题（可释放/可成立国家）
        // civ 2: 3 省，首都 -1 -> 没有首都
        // civ 3: 4 省，首都 12，首都归属 2 (!=3) -> 首都不在本国领土内
        // civ 4: 2 省，首都 15，首都归属 4 -> 正常
        int[] pCount = {0, 0, 3, 4, 2};
        int[] cap = {-1, -1, -1, 12, 15};
        int[] capOwner = {-1, -1, -1, 2, 4};
        List<String> list = ScenarioGuard400.issues(5, pCount, cap, capOwner, "测试剧本");
        check(list.size() == 2, "应有 2 条问题（零省国家不报告），实际：" + list);
        check("#2 没有首都".equals(list.get(0)), "第 1 条应为无首都，实际：" + list.get(0));
        check("#3 的首都不在本国领土内".equals(list.get(1)), "第 2 条应为首都错位，实际：" + list.get(1));
    }

    private static void testExact30AndOverflow() {
        // 恰好 30 条：空剧本名 (1) + 29 个有省无首都国家 (29) = 30，不应出现“……另有”
        int civCount30 = 30; // i = 1..29
        int[] pCount30 = new int[civCount30];
        int[] cap30 = new int[civCount30];
        int[] owner30 = new int[civCount30];
        for (int i = 1; i < civCount30; i++) {
            pCount30[i] = 1;
            cap30[i] = -1;
            owner30[i] = -1;
        }
        List<String> exact = ScenarioGuard400.issues(civCount30, pCount30, cap30, owner30, " ");
        check(exact.size() == 30, "恰好 30 条时长度应为 30，实际：" + exact.size());
        check("剧本名称为空".equals(exact.get(0)), "首条应为剧本名称为空：" + exact.get(0));
        check("#29 没有首都".equals(exact.get(29)), "末条应为 #29：" + exact.get(29));

        // 超过 30 条：35 个有省无首都国家 -> 前 30 条 + “……另有 5 项”
        int civCount36 = 36; // i = 1..35
        int[] pCount36 = new int[civCount36];
        int[] cap36 = new int[civCount36];
        int[] owner36 = new int[civCount36];
        for (int i = 1; i < civCount36; i++) {
            pCount36[i] = 1;
            cap36[i] = -1;
            owner36[i] = -1;
        }
        List<String> over = ScenarioGuard400.issues(civCount36, pCount36, cap36, owner36, "正常剧本");
        check(over.size() == 31, "超出 30 条时长度应为 31，实际：" + over.size());
        check("#1 没有首都".equals(over.get(0)), "首条应为 #1：" + over.get(0));
        check("#30 没有首都".equals(over.get(29)), "第 30 条应为 #30：" + over.get(29));
        check("……另有 5 项".equals(over.get(30)), "末条应为“……另有 5 项”，实际：" + over.get(30));
    }

    public static void main(String[] args) {
        testCleanScenario();
        testEmptyAndBlankName();
        testAllCivBranches();
        testExact30AndOverflow();
        System.out.println("PASS: GuardProbe 全部断言通过");
    }
}
