package age.of.civilizations2.jakowski.lukasz;

final class PartyView399s9c {
    private PartyView399s9c() {}

    // 保持五个百分点的估计口径。全体低于半档时，仅在有支持者的合法党之间平分。
    static int[] estimate(int[] rounded, PartyPolitics.State state) {
        boolean any = false;
        for (int i = 0; i < rounded.length; i++) {
            if (PartyPolitics.banned(state, i)) rounded[i] = 0;
            any |= rounded[i] > 0;
        }
        if (!any) {
            for (int i = 0; i < rounded.length; i++) {
                if (state.shares[i] > 0 && !PartyPolitics.banned(state, i)) rounded[i] = 1;
            }
        }
        PartyPolitics.distribute(rounded, -1, 1000, state);
        return rounded;
    }

    static int leading(PartyPolitics.State state, int[] shown, boolean own) {
        if (own) return PartyPolitics.winner(state);
        int best = -1, first = 0, second = 0;
        for (int i = 0; i < shown.length; i++) {
            if (shown[i] > first) {
                second = first;
                first = shown[i];
                best = i;
            } else {
                second = Math.max(second, shown[i]);
            }
        }
        // 归一化时分派的一个千分点余数不构成领先。
        return first - second > 1 ? best : -1;
    }

    static String summary(PartyPolitics.State state, int leading, boolean own) {
        String text;
        if (own) {
            // 执政党及派系已单列。保留原本的平票规则说明。
            text = PartyElections.standing(state);
            text = text.substring(text.indexOf('\n') + 1);
        } else {
            text = leading < 0 ? "估计支持率接近" : "估计领先 " + PartyPolitics.displayName(state, leading);
        }
        return text.replace('\n', ' ').replace('\r', ' ');
    }
}
