package age.of.civilizations2.jakowski.lukasz;

/**
 * v399s6f 贸易瓶颈纯函数探针：覆盖 TradeLimit400s6f.diagnose 判定顺序的每一个分支。
 */
public final class LimitProbe {
    private static void expect(String actual, String expected, String label) {
        if (!expected.equals(actual)) {
            throw new AssertionError(label + "：期望 [" + expected + "]，实际 [" + actual + "]");
        }
    }

    private static void expectDouble(double actual, double expected, String label) {
        if (Math.abs(actual - expected) > 1e-12) {
            throw new AssertionError(label + "：期望 [" + expected + "]，实际 [" + actual + "]");
        }
    }

    private static void expectTrue(boolean ok, String label) {
        if (!ok) {
            throw new AssertionError(label);
        }
    }

    public static void main(String[] args) {
        // 1. !hasOrder || forecast || fullyArrived -> ""
        expect(TradeLimit400s6f.diagnose(false, false, false, false, true, "战争中", true, true, false, false, 0, true, false, true),
                "", "无订单不显示");
        expect(TradeLimit400s6f.diagnose(true, true, false, false, true, "战争中", true, true, false, false, 0, true, false, true),
                "", "预测账页不显示");
        expect(TradeLimit400s6f.diagnose(true, false, true, false, true, "战争中", true, true, false, false, 0, true, false, true),
                "", "已满额到货不显示");

        // 2. !tradable && hardBlock -> reason（高于暂停与待下次结算）
        expect(TradeLimit400s6f.diagnose(true, false, false, false, true, "战争中", true, true, false, false, 0, true, false, true),
                "战争中", "硬阻断优先返回 reason");

        // 3. importsPaused -> "进口已暂停"
        expect(TradeLimit400s6f.diagnose(true, false, false, true, false, "", true, true, false, false, 0, true, false, true),
                "进口已暂停", "进口总开关暂停优先");

        // 4. orderPaused -> "本单已暂停"
        expect(TradeLimit400s6f.diagnose(true, false, false, true, false, "", false, true, false, false, 0, true, false, true),
                "本单已暂停", "单笔订单暂停优先于待下次结算");

        // 5. !hasRecord && !settledLastTurn -> tradable ? "待下次结算" : reason
        expect(TradeLimit400s6f.diagnose(true, false, false, true, false, "可预约", false, false, false, false, 0, true, false, true),
                "待下次结算", "上期未结算、无记录且可交易显示待下次结算");
        expect(TradeLimit400s6f.diagnose(true, false, false, false, false, "可预约", false, false, false, false, 0, true, false, true),
                "可预约", "上期未结算、无记录且不可交易显示 reason");

        // 6. offered <= 0 -> "现：出口不足"（含 !tradable 且 !hardBlock、有记录时落到此分支）
        expect(TradeLimit400s6f.diagnose(true, false, false, true, false, "", false, false, true, false, 0, true, false, true),
                "现：出口不足", "出口不足");
        expect(TradeLimit400s6f.diagnose(true, false, false, false, false, "无出口", false, false, true, true, 0, true, false, true),
                "现：出口不足", "非硬阻断不可交易且无出口时显示出口不足");

        // 7. gapFull -> "~现：缺口已满"（优先于船位不足与民工用尽）
        expect(TradeLimit400s6f.diagnose(true, false, false, true, false, "", false, false, true, false, 16, true, false, true),
                "~现：缺口已满", "缺口已满与船位不足/民工用尽同时成立时优先报缺口已满");
        expect(TradeLimit400s6f.diagnose(true, false, false, true, false, "", false, false, true, false, 16, false, false, true),
                "~现：缺口已满", "gapFull 与 !affordable 同时成立时优先报缺口已满");
        expect(TradeLimit400s6f.diagnose(true, false, false, true, false, "", false, false, true, false, 16, false, true, true),
                "~现：缺口已满", "缺口已满软提示");

        // 8. shipsShort -> "现：船位不足"
        expect(TradeLimit400s6f.diagnose(true, false, false, true, false, "", false, false, true, false, 16, true, false, false),
                "现：船位不足", "船位不足");

        // 9. !affordable -> "现：民工用尽"（上期已结算且无记录时不再被“待下次结算”遮住）
        expect(TradeLimit400s6f.diagnose(true, false, false, true, false, "", false, false, true, false, 16, false, false, false),
                "现：民工用尽", "上期已结算无记录且民工用尽");

        // 10. !hasRecord (settledLastTurn=true 且其他条件均正常) -> "~上回合未成交"
        expect(TradeLimit400s6f.diagnose(true, false, false, true, false, "", false, false, true, false, 16, false, true, false),
                "~上回合未成交", "上期已结算无记录且当前正常显示上回合未成交");

        // 11. 其余（有记录且其他条件正常）-> ""
        expect(TradeLimit400s6f.diagnose(true, false, false, true, false, "", false, false, true, true, 16, false, true, false),
                "", "有记录且当前条件正常不显示瓶颈");

        // 12. TradeScore400s6f.score 单元测试
        expectDouble(TradeScore400s6f.score(12.0, 3), 4.0, "work>0 返回 gain/work");
        expectDouble(TradeScore400s6f.score(5e-9, 0), 5e-9, "work=0 且 gain<=1e-8 不优先");
        double sHalf = TradeScore400s6f.score(0.5, 0);
        double sTwo = TradeScore400s6f.score(2.0, 0);
        double sPaid = TradeScore400s6f.score(1000.0, 1);
        expectTrue(sTwo > sHalf, "work=0 同为正增益时按增益比较");
        expectTrue(sHalf > sPaid && sTwo > sPaid, "work=0 正增益大于任何付费单 gain/work");
        expectDouble(TradeScore400s6f.score(0.0, 0), 0.0, "work=0 且 gain=0 返回原值");
        expectDouble(TradeScore400s6f.score(-3.5, 0), -3.5, "work=0 且 gain<0 返回原值");

        System.out.println("PASS: TradeLimit400s6f.diagnose 与 TradeScore400s6f.score 全分支核对通过");
    }
}
