package age.of.civilizations2.jakowski.lukasz;

import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class WarSettlement399s9c {
    private WarSettlement399s9c() {}

    // 外部存档边界。使用档内国家数，不能拿当前局的文明表校验候选局。
    private static void side(List<?> side, Set<Integer> members, int count, String field) throws IOException {
        if (side == null || side.isEmpty()) throw new IOException(field + " 为空");
        for (Object row : side) {
            if (!(row instanceof WarCiv_GameData)) throw new IOException(field + " 成员无效");
            int id = ((WarCiv_GameData) row).getCivID();
            if (id < 1 || id > count || !members.add(id)) {
                throw new IOException(field + " 国家越界或重复 " + id);
            }
        }
    }

    static void validate(List<?> attack, List<?> defend, War_GameData war, Set<String> tags, int count, String file)
            throws IOException {
        String tag = war.WAR_TAG;
        String where = file + " · 战争 " + (tags.size() + 1);
        if (tag == null || tag.trim().isEmpty() || !tags.add(tag)) {
            throw new IOException(where + " · 战争标签为空或重复 " + tag);
        }
        where += " (" + tag + ") · ";
        Set<Integer> members = new HashSet<>();
        side(attack, members, count, where + "进攻方");
        side(defend, members, count, where + "防守方");

        // 旧档没有占领明细。已退战国家可以保留历史战分，但不能再获得占领奖励。
        Map<?, ?> occupied = war.occupationBy399s9b;
        if (occupied != null) {
            for (Map.Entry<?, ?> loss : occupied.entrySet()) {
                Object owner = loss.getKey();
                if (!(owner instanceof Integer) || (Integer) owner < 1 || (Integer) owner > count
                        || !(loss.getValue() instanceof Map)) {
                    throw new IOException(where + "失地国或占领明细无效 " + owner);
                }
                Map<?, ?> credits = (Map<?, ?>) loss.getValue();
                for (Map.Entry<?, ?> entry : credits.entrySet()) {
                    Object civ = entry.getKey();
                    Object value = entry.getValue();
                    if (!(civ instanceof Integer) || (Integer) civ < 1 || (Integer) civ > count || owner.equals(civ)
                            || !(value instanceof Double) || !((Double) value >= 0) || Double.isInfinite((Double) value)) {
                        throw new IOException(where + "占领贡献无效 " + owner + " → " + civ);
                    }
                }
                credits.keySet().retainAll(members);
            }
            occupied.keySet().retainAll(members);
        }
    }

    // 只处理该场战争的当前资格。并国沿用原来的承继方向，普通退战没有继承者。
    static void leave(War_GameData war, int old, int heir) {
        if (heir != 0 && (old == heir || !(war.getIsAggressor(old) && !war.getIsDefender(heir)
                || war.getIsDefender(old) && !war.getIsAggressor(heir)))) return;
        WarDiplomacyRules.WarLedger ledger = WarDiplomacyRules.ledger(war);
        ledger.majors.remove(old);
        ledger.capitulated.remove(old);
        Map<Integer, Map<Integer, Double>> occupation = ledger.occupationBy;
        Map<Integer, Double> lost = occupation.remove(old);
        if (heir != 0 && lost != null) {
            Map<Integer, Double> inherited = occupation.get(heir);
            if (inherited == null) {
                occupation.put(heir, lost);
            } else {
                for (Map.Entry<Integer, Double> row : lost.entrySet()) {
                    add(inherited, row.getKey(), row.getValue());
                }
            }
        }
        for (Map<Integer, Double> row : occupation.values()) {
            Double credit = row.remove(old);
            if (heir != 0 && credit != null) add(row, heir, credit);
        }
    }

    private static void add(Map<Integer, Double> table, int id, double value) {
        Double before = table.get(id);
        table.put(id, before == null ? value : before + value);
    }

    // 全国胜利点投降在所有战场同时记账。随盟主被迫参会只影响本场战争。
    static int recipient(War_GameData source, int loser, boolean national, WarDiplomacyRules.WarLedger current) {
        Game game = CFG.game;
        Map<Integer, Double> credits = new HashMap<>();
        int leader = 0;
        boolean settled = false;
        for (int i = 0; i < game.getWarsSize(); i++) {
            War_GameData war = game.getWar(i);
            boolean defend = war.getIsDefender(loser);
            if (!defend && !war.getIsAggressor(loser)) continue;
            WarDiplomacyRules.WarLedger ledger = war == source ? current : WarDiplomacyRules.ledger(war);
            if (ledger.capitulated.contains(loser)) settled = true;
            if (!national && war != source) continue;
            ledger.capitulated.add(loser);
            int size = defend ? war.getAggressorsSize() : war.getDefendersSize();
            Map<Integer, Double> by = ledger.occupationBy.get(loser);
            boolean first = true;
            for (int j = 0; j < size; j++) {
                int id = (defend ? war.getAggressorID(j) : war.getDefenderID(j)).getCivID();
                if (!FrontlineRules.valid(id) || !game.getCivsAtWar(loser, id)
                        || ledger.capitulated.contains(id)) continue;
                if (first && (leader == 0 || id < leader)) leader = id;
                first = false;
                if (by != null && by.containsKey(id)) add(credits, id, by.get(id));
            }
        }
        // 已有投降记录时只补齐其他战场。重复读档或战争顺序变化不能再分一次库存。
        if (settled) return -1;
        double best = 0;
        int recipient = leader;
        for (Map.Entry<Integer, Double> entry : credits.entrySet()) {
            double value = entry.getValue();
            int id = entry.getKey();
            if (value > best || value == best && best > 0 && id < recipient) {
                best = value;
                recipient = id;
            }
        }
        return recipient;
    }
}
