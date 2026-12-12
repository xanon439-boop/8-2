package age.of.civilizations2.jakowski.lukasz;

import java.io.IOException;
import java.util.HashSet;
import java.util.List;

/** 外部主档统一校验，先校验再复制，缺省整表仍使用作者的常规政治配置。 */
final class PartyOpening399s9b {
    private PartyOpening399s9b() {}

    static void validate(Scenario_GameData scenario) throws IOException {
        List<?> countries = scenario.initialCountrySetup;
        if (countries == null) return;
        for (int i = 0; i < countries.size(); i++) {
            Object data = countries.get(i);
            if (data == null) continue;
            if (!(data instanceof ScenarioSetup.Data)) throw new IOException("国家槽 #" + (i + 1) + " 开局配置类型错误");
            PartyPolitics.State party = ((ScenarioSetup.Data)data).partyOpening185;
            if (party != null) check(party, "国家槽 #" + (i + 1));
        }
    }

    static void check(PartyPolitics.State party, String country) throws IOException {
        String label = country + " · 开局政党 ";
        if (party.parties == null || party.parties.length == 0) throw new IOException(label + "缺少 parties");
        if (party.shares == null) throw new IOException(label + "缺少 shares");
        if (party.parties.length != party.shares.length) throw new IOException(label + "parties 和 shares 长度不一致");
        HashSet<String> ids = new HashSet<>();
        long sum = 0;
        for (int i = 0; i < party.parties.length; i++) {
            String id = party.parties[i];
            if (id == null || id.trim().isEmpty()) throw new IOException(label + "parties[" + i + "] 缺少 ID");
            if (!ids.add(id)) throw new IOException(label + "parties[" + i + "] 重复 ID " + id);
            int support = party.shares[i];
            if (support < 0 || support > 1000) throw new IOException(label + "shares[" + i + "] 应为 0 至 1000");
            sum += support;
        }
        if (sum != 1000) throw new IOException(label + "shares 合计 " + sum + "，应为 1000");
        if (!ids.contains(party.incumbent)) throw new IOException(label + "incumbent 未指向名单内政党");
    }
}
