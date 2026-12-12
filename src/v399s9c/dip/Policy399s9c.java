package age.of.civilizations2.jakowski.lukasz;

import java.io.InvalidObjectException;
import java.math.BigDecimal;
import java.math.MathContext;

final class Policy399s9c {
    private Policy399s9c() {}

    /** 仅中途改法需要快照。顺序与 Law341 五个插值入口一致。 */
    static double[] snapshot(int country) {
        if (Law341.progress(country) >= 1.0) return null;
        return new double[]{Law341.occComply(country), Law341.occGarrison(country),
                Law341.occManpower(country), Law341.occOutput(country), Law341.occResist(country)};
    }

    static void validate(double[] snapshot) throws InvalidObjectException {
        if (snapshot != null) {
            if (snapshot.length != 5) throw new InvalidObjectException("占领政策过渡记录长度错误");
            for (double value : snapshot) {
                if (Double.isNaN(value) || Double.isInfinite(value))
                    throw new InvalidObjectException("占领政策过渡记录不是有限数值");
            }
        }
    }

    private static final MathContext DIGITS = new MathContext(4);

    static String signed(double value) {
        if (value == 0) return "0%";
        return (value > 0 ? "+" : "") + BigDecimal.valueOf(value).movePointRight(2)
                .round(DIGITS).stripTrailingZeros().toPlainString() + "%";
    }

    private static void effect(StringBuilder text, String name, double value) {
        if (value == 0) return;
        if (text.length() != 0) text.append(" · ");
        text.append(name).append(' ').append(signed(value));
    }

    static String effects(Advisors.Advisor advisor) {
        if (advisor == null) return "空缺席位 · 点击下方顾问任命";
        StringBuilder text = new StringBuilder();
        effect(text, "PP", advisor.ppGain);
        effect(text, "支持度", advisor.warSupport);
        effect(text, "建造", advisor.factorySpeed);
        effect(text, "军工", advisor.militaryOutput);
        effect(text, "进攻", advisor.attack);
        effect(text, "防御", advisor.defense);
        return text.length() == 0 ? advisor.role : text.toString();
    }

    static void metrics(int country, String[] values) {
        values[2] = signed(Advisors.ppGainBonus(country)) + " / " + signed(Advisors.factorySpeedBonus(country));
        values[3] = signed(Advisors.militaryOutputBonus(country)) + " / " + signed(Advisors.combatBonus(country, true));
    }
}
