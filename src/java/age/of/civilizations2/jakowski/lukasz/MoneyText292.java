package age.of.civilizations2.jakowski.lukasz;

/**
 * v292：金钱文本清理（纯字符串逻辑，不依赖游戏类，便于隔离测试）。
 * 只删除金币/资金数值，保留 PP、人力、民工、行动点、回合等非金钱数值。
 */
final class MoneyText292 {
    private MoneyText292() {}

    private static final String SEP = "(?:[\u00b7\uff0c,\uff1b;]\\s*)?";
    private static final String NUM = "[0-9][0-9.,KMkm\u4e07\u4ebf]*";
    /** 数值后面紧跟的是结尾或分隔符，说明是“无单位的旧金币价格” */
    private static final String BARE_END = "(?=\\s*(?:$|[\u00b7\uff0c,\uff1b;\\n]))";

    private static final String MONEY_FIRST =
            SEP + "(?:\u91d1\u5e01|\u8d44\u91d1|\u91d1\u94b1)[\uff1a:\\s]*[+-]?" + NUM
                    + "(?: / " + NUM + ")?";
    private static final String MONEY_UNIT =
            SEP + "(?:\u5efa\u9020\u8d39\u7528|\u5f00\u5de5\u8d39|\u91d1\u5e01\u8d39\u7528|\u9020\u4ef7|\u8d39\u7528|\u9000\u6b3e|\u8fd4\u8fd8|\u9000\u56de|\u652f\u4ed8)?"
                    + "[\uff1a:\\s]*[+-]?" + NUM + "\\s*(?:\u91d1\u5e01|\u91d1\u94b1|gold|Gold)";
    private static final String MONEY_BARE =
            SEP + "(?:\u5efa\u9020\u8d39\u7528|\u5f00\u5de5\u8d39|\u91d1\u5e01\u8d39\u7528|\u9020\u4ef7|\u9000\u6b3e)[\uff1a:\\s]*[+-]?" + NUM + BARE_END;
    private static final String EMPTY_LABEL =
            SEP + "(?:\u5efa\u9020\u8d39\u7528|\u5f00\u5de5\u8d39|\u91d1\u5e01\u8d39\u7528|\u9020\u4ef7)[\uff1a:]\\s*" + BARE_END;

    static boolean mentionsMoney(String s) {
        return s != null && (s.contains("\u91d1\u5e01") || s.contains("\u91d1\u94b1") || s.contains("\u8d44\u91d1")
                || s.contains("\u8d39\u7528") || s.contains("\u5f00\u5de5\u8d39") || s.contains("\u9020\u4ef7")
                || s.contains("\u9000\u6b3e") || s.contains("gold") || s.contains("Gold"));
    }

    static String price(String s) {
        if (s == null) return null;
        if (!mentionsMoney(s)) return s;
        String r = s.replaceAll(MONEY_FIRST, "");
        r = r.replaceAll(MONEY_UNIT, "");
        r = r.replaceAll(MONEY_BARE, "");
        r = r.replaceAll(EMPTY_LABEL, "");
        r = r.replaceAll("[ \t]{2,}", " ");
        // 删除后可能残留的首尾分隔符
        r = r.replaceAll("^[\\s\u00b7\uff0c,\uff1b;]+", "");
        r = r.replaceAll("[\\s\u00b7\uff0c,\uff1b;]+$", "");
        // 行首残留分隔符（多行说明）
        r = r.replaceAll("(?m)^[ \t]*[\u00b7\uff0c,\uff1b;][ \t]*", "");
        return r;
    }

    static boolean financialLabel(String s) {
        if (s == null) return false;
        return s.trim().matches("^(?:\u91d1\u94b1|\u56fd\u5bb6\u8d44\u91d1|\u56fd\u5e93|\u8d22\u653f\u9884\u7b97|\u521d\u59cb\u8d44\u91d1|\u8d77\u59cb\u8d44\u91d1|\u8d37\u6b3e|\u501f\u6b3e|\u8fd8\u6b3e|\u507f\u8fd8\u8d37\u6b3e|\u9001\u793c|\u8d60\u9001\u91d1\u5e01|\u7ecf\u6d4e\u6295\u8d44|\u53d1\u5c55\u6295\u8d44|StartingMoney|Treasury|Money|Gold|TakeLoan|RepayLoan|SendGift)(?:[\uff1a: ].*)?$");
    }

    /** 纯金币标签（贸易请求里的“金币”按钮等） */
    static boolean goldWord(String s) {
        if (s == null) return false;
        String t = s.trim();
        return t.equals("\u91d1\u5e01") || t.equals("Gold") || t.equals("gold");
    }
}
