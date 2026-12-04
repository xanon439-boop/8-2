package age.of.civilizations2.jakowski.lukasz;

import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import static age.of.civilizations2.jakowski.lukasz.RuntimeFiles.*;

final class CampaignGenerationProbe {
    private static String rulingPartyName() {
        var party = PartyPolitics.definition("kr_ger_social_conservative");
        return party == null ? "<missing>" : party.name;
    }

    private static int electionYears() {
        Object value = ((Map<?, ?>) PoliticsFilesAuthority.rules().get("defaults")).get("electionYears");
        return ((Number) value).intValue();
    }

    public static void main(String[] args) throws Exception {
        Path root = Paths.get(args[0]);
        prepare(root.resolve("local"), root.resolve("internal"));
        expect(apply(root.resolve("kr-initial-real-studio-update.zip"), TAG, true).equals(TAG), "Install as local");
        select(TAG);
        expect(recordStart(CFG.game), "original campaign failed to start");
        expect(ScenarioRules399s.catalog("parties").asBoolean(), "Baseline does not enable parties");
        expect(rulingPartyName().equals("三月联盟·迪尔克森内阁"), "official party catalog absent");
        int years = electionYears();
        Save_GameData original = new Save_GameData();
        var states = new ArrayList<Save_Provinces_GameData>();
        for (int i = 0; i < CFG.game.getProvincesSize(); i++) states.add(CFG.game.getProvince(i).saveProvinceData);
        original.lProvincesData = states;
        CampaignIdentity399s.capture(original);
        Path saveFile = root.resolve("old-campaign.bin");
        try (var out = new ObjectOutputStream(Files.newOutputStream(saveFile))) { out.writeObject(original); }
        expect(original.scenarioSource399s == CampaignIdentity399s.LOCAL, "did not capture a local campaign");
        expect(get(original, "scenarioRules399s") != null, "save did not capture versioned scenario rules");
        System.out.println("BEFORE source=" + original.scenarioSource399s + " tag=" + original.sActiveScenarioTag
                + " catalog=" + ScenarioRules399s.catalog("parties") + " name=" + rulingPartyName());

        Path localFrontline = root.resolve("local/frontline");
        Files.createDirectories(localFrontline);
        String changedParties = new String(Files.readAllBytes(root.resolve("internal/frontline/parties.json")), StandardCharsets.UTF_8)
                .replace("三月联盟·迪尔克森内阁", "作者的新版党名");
        String changedRules = new String(Files.readAllBytes(root.resolve("internal/frontline/political_rules.json")), StandardCharsets.UTF_8)
                .replace("\"electionYears\": " + years, "\"electionYears\": 9");
        Files.write(localFrontline.resolve("parties.json"), changedParties.getBytes(StandardCharsets.UTF_8));
        Files.write(localFrontline.resolve("political_rules.json"), changedRules.getBytes(StandardCharsets.UTF_8));
        expect(rulingPartyName().equals("三月联盟·迪尔克森内阁") && electionYears() == years,
                "active campaign adopted changes to shared catalogs");
        select(TAG);
        expect(recordStart(CFG.game), "new campaign failed to start");
        expect(rulingPartyName().equals("作者的新版党名") && electionYears() == 9, "new campaign ignored the new shared catalogs");

        expect(apply(root.resolve("kr-update-rules.zip"), TAG, false).equals(TAG), "Same-tag local edit did not install");
        expect(ScenarioRules399s.catalog("parties").asBoolean(), "active campaign adopted new scenario rule declarations");
        select(TAG);
        expect(recordStart(CFG.game), "edited campaign failed to start");
        expect(!ScenarioRules399s.catalog("parties").asBoolean(), "Current-generation edit lost");
        expect(rulingPartyName().equals("<missing>"), "Catalog disabling not effective");
        System.out.println("NEW local launch catalog=" + ScenarioRules399s.catalog("parties") + " name=" + rulingPartyName());

        Save_GameData recovered;
        try (var in = new ObjectInputStream(Files.newInputStream(saveFile))) { recovered = (Save_GameData) in.readObject(); }
        CampaignIdentity399s.restore(CFG.game, recovered);
        expect(CFG.game.campaignIdentity399s.restored && CampaignIdentity399s.tag(CFG.game).equals(TAG), "wrong save identity");
        expect(ScenarioRules399s.catalog("parties").asBoolean() && rulingPartyName().equals("三月联盟·迪尔克森内阁")
                && electionYears() == years, "restored campaign lost the original rules or shared catalogs");
        System.out.println("PASS restored source=" + CFG.game.campaignIdentity399s.source
                + " tag=" + CampaignIdentity399s.tag(CFG.game) + " catalog=" + ScenarioRules399s.catalog("parties")
                + " name=" + rulingPartyName() + " electionYears=" + electionYears());
        var restoredIdentity = CFG.game.campaignIdentity399s;
        var snapshot = get(recovered, "scenarioRules399s");
        var checksum = (byte[]) get(snapshot, "checksum");
        checksum[0] ^= 1;
        try {
            CampaignIdentity399s.restore(CFG.game, recovered);
            throw new AssertionError("restore accepted a damaged rules checksum");
        } catch (java.io.IOException expected) {
            expect(CFG.game.campaignIdentity399s == restoredIdentity, "checksum rejection changed the active campaign");
        } finally {
            checksum[0] ^= 1;
        }

        var rows = CFG.game.getGameScenarios();
        int current = CFG.game.getScenarioID();
        var tags = new ArrayList<String>(rows.lScenarios_TagsList);
        var sources = new ArrayList<Boolean>(rows.isInternal);
        tags.add("blank");
        sources.add(true);
        set(rows, "lScenarios_TagsList", tags);
        set(rows, "isInternal", sources);
        CFG.game.setScenarioID(tags.size() - 1);
        expect(ScenarioRules399s.catalog("parties") == null && rulingPartyName().equals("<missing>"),
                "selecting another scenario picked up the active campaign snapshot");
        CFG.game.setScenarioID(current);

        set(recovered, "scenarioRules399s", null);
        CampaignIdentity399s.restore(CFG.game, recovered);
        expect(get(CFG.game.campaignIdentity399s, "rules") != null && !ScenarioRules399s.catalog("parties").asBoolean(),
                "legacy header did not freeze the available scenario rules");

        var identity = CFG.game.campaignIdentity399s;
        Path rules = root.resolve("local").resolve(DIR + TAG + "/" + TAG + "_RULES.json");
        byte[] validRules = Files.readAllBytes(rules);
        try {
            Files.write(rules, "{ malformed".getBytes(StandardCharsets.UTF_8));
            expect(!recordStart(CFG.game) && CFG.game.campaignIdentity399s == identity,
                    "bad authored rules replaced the active campaign");
            try {
                CampaignIdentity399s.restore(CFG.game, recovered);
                throw new AssertionError("legacy load accepted malformed current rules");
            } catch (java.io.IOException expected) {
                expect(CFG.game.campaignIdentity399s == identity, "restore changed identity before rejecting malformed rules");
            }
        } finally {
            Files.write(rules, validRules);
        }
        System.out.println("PASS legacy migration, unrelated scenario scope and malformed rules rejection");
    }
}
