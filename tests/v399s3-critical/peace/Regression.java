package age.of.civilizations2.jakowski.lukasz;

import java.util.Arrays;
import java.util.concurrent.CountDownLatch;

public final class Regression {
    static final String PROPOSAL = "target-offer";
    static final String OTHER = "parallel-offer";
    static final String TARGET = "war-b";
    static final String PARALLEL = "war-c";

    static void require(boolean ok, String reason) {
        if (!ok) throw new AssertionError(reason);
    }

    static Game game() {
        Game game = new Game();
        CFG.game = game;
        game.wars.add(new War_GameData("war-a", Arrays.asList(1), Arrays.asList(2)));
        game.wars.add(new War_GameData(TARGET, Arrays.asList(3, 5), Arrays.asList(4)));
        game.wars.add(new War_GameData(PARALLEL, Arrays.asList(7), Arrays.asList(8)));
        game.provinces.add(new Province(4, 3));
        game.provinces.add(new Province(4, 3));
        CFG.peaceTreatyData = null;
        Fixture.settlements = 0;
        Fixture.lastWar = null;
        Fixture.equipment = 0;
        Fixture.dmz = 0;
        Fixture.sync = 0;
        Fixture.reenter = false;
        Fixture.viewed = -1;
        Fixture.queued = 0;
        Fixture.fault = 0;
        Fixture.failures.clear();
        Fixture.notices.clear();
        Fixture.noticeTime = 0;
        CFG.PLAYER_TURNID = 0;
        CFG.SPECTATOR_MODE = false;
        return game;
    }

    static PeaceTreaty_GameData proposal(Game game, int snapshotIndex, String tag, String warTag,
            int attacker, int defender, boolean land, boolean attackerAlreadyAnswer) {
        PeaceTreaty_GameData treaty = new PeaceTreaty_GameData();
        treaty.iWarID = snapshotIndex;
        treaty.WAR_TAG = warTag;
        PeaceTreaty_Demands demand = new PeaceTreaty_Demands(attacker);
        treaty.lCivsDemands_Aggressors.add(demand);
        treaty.lCivsDemands_Defenders.add(new PeaceTreaty_Demands(defender));
        treaty.lCivsData_Aggressors.add(new PeaceTreaty_Civs(attacker));
        treaty.lCivsData_Defenders.add(land ? new PeaceTreaty_Civs(defender, 0) : new PeaceTreaty_Civs(defender));
        if (land) demand.lDemands.add(0);
        demand.peaceTreatyAccepted = attackerAlreadyAnswer;
        game.lPeaceTreaties.add(new PeaceTreaty_GameData_MessageData(tag, treaty));
        return treaty;
    }

    static void shift() {
        // Deliberately omit the new cache maintenance to simulate an old loaded save.
        CFG.game.wars.remove(0);
    }

    static void direct() {
        Game game = game();
        PeaceTreaty_GameData treaty = proposal(game, 1, PROPOSAL, TARGET, 3, 4, true, true);
        shift();
        Fixture.reenter = true;
        require(WarRepair195.pendingTreaty(0), "target pending treaty followed old index");
        require(!WarRepair195.pendingTreaty(1), "pending treaty hit the wrong parallel war");
        DiplomacyManager.acceptPeaceTreaty(7, PROPOSAL);
        require(Fixture.settlements == 0 && game.lPeaceTreaties.size() == 1, "nonparticipant could approve");
        new Message_PeaceTreaty(PROPOSAL).onAccept(4);
        require(Fixture.settlements == 1 && TARGET.equals(Fixture.lastWar) && game.getProvince(0).owner == 3
                && treaty.iWarID == 0 && game.lPeaceTreaties.isEmpty(), "direct native accept did not use target");
        DiplomacyManager.acceptPeaceTreaty(4, PROPOSAL);
        DiplomacyManager.acceptPeaceTreaty(3, PROPOSAL);
        require(Fixture.settlements == 1, "same or other-side retry repeated effects");
    }

    static void viewAndAi() {
        Game game = game();
        PeaceTreaty_GameData treaty = proposal(game, 1, PROPOSAL, TARGET, 3, 4, true, false);
        shift();
        new Message_PeaceTreaty(PROPOSAL).onAction(0);
        require(Fixture.viewed == 0 && treaty.iWarID == 0, "view lost target");
        require(PeaceIdentity399.alreadySent(game, 0, 3, 4), "AI queue did not recognize stable pending proposal");
        require(!PeaceIdentity399.alreadySent(game, 1, 3, 4), "AI queue suppressed another war");
        DiplomacyManager.acceptPeaceTreaty(4, PROPOSAL);
        require(Fixture.settlements == 0 && treaty.lCivsDemands_Defenders.get(0).peaceTreatyAccepted, "first side should only record an answer");
        DiplomacyManager.acceptPeaceTreaty(3, PROPOSAL);
        require(Fixture.settlements == 1 && game.getProvince(0).owner == 3, "AI using same native accept failed");
    }

    static void stale() {
        Game game = game();
        proposal(game, 1, PROPOSAL, TARGET, 3, 4, true, true);
        game.wars.remove(1);
        new Message_PeaceTreaty(PROPOSAL).onAction(0);
        require(Fixture.viewed < 0, "ended war can be viewed");
        DiplomacyManager.acceptPeaceTreaty(4, PROPOSAL);
        require(Fixture.settlements == 0 && game.getProvince(0).owner == 4, "ended war changed land");

        game = game();
        proposal(game, 1, PROPOSAL, TARGET, 3, 4, true, true);
        game.getProvince(0).controller = 7;
        require(!WarRepair195.pendingTreaty(1), "invalid land term still blocks capitulation");
        DiplomacyManager.acceptPeaceTreaty(4, PROPOSAL);
        require(Fixture.settlements == 0 && game.getProvince(0).owner == 4, "third-party occupation changed land");

        game = game();
        proposal(game, 1, PROPOSAL, TARGET, 3, 4, true, true);
        game.getProvince(0).owner = 8;
        DiplomacyManager.acceptPeaceTreaty(4, PROPOSAL);
        require(Fixture.settlements == 0 && game.getProvince(0).owner == 8, "stale province ownership changed land");

        game = game();
        PeaceTreaty_GameData treaty = proposal(game, 1, PROPOSAL, TARGET, 3, 4, false, true);
        treaty.lCivsDemands_Aggressors.get(0).lWillVassalizeCivsID.add(4);
        game.getCiv(4).puppetOf = 7;
        DiplomacyManager.acceptPeaceTreaty(4, PROPOSAL);
        require(Fixture.settlements == 0 && game.getCiv(4).puppetOf == 7, "unrelated overlord was overwritten");

        game = game();
        treaty = proposal(game, 1, PROPOSAL, TARGET, 3, 4, false, true);
        treaty.lCivsDemands_Aggressors.get(0).lWillVassalizeCivsID.add(4);
        DiplomacyManager.acceptPeaceTreaty(4, PROPOSAL);
        require(Fixture.settlements == 1 && game.getCiv(4).puppetOf == 3, "legal vassal clause was blocked");

        game = game();
        proposal(game, 1, PROPOSAL, TARGET, 3, 4, false, true);
        game.endedPairs.add("3:4");
        DiplomacyManager.acceptPeaceTreaty(4, PROPOSAL);
        require(Fixture.settlements == 0, "inactive hostilities were treated as a live proposal");
    }

    static void releasedVassal() {
        Game game = game();
        PeaceTreaty_GameData treaty = proposal(game, 1, PROPOSAL, TARGET, 3, 4, false, true);
        PeaceTreaty_ReleaseableVassals release = new PeaceTreaty_ReleaseableVassals();
        release.iCivID = 9;
        release.iReleasesToCivID = 3;
        release.lProvinces.add(1);
        treaty.lCivsDemands_Defenders.get(0).lReleasableCivs.add(release);
        PeaceTreaty_ReleaseableVassals_TakeConrol take = new PeaceTreaty_ReleaseableVassals_TakeConrol();
        take.iFromCivID = 4;
        take.iVassalCivID = 9;
        treaty.lCivsDemands_Aggressors.get(0).lReleasableCivs_TakeControl.add(take);
        DiplomacyManager.acceptPeaceTreaty(4, PROPOSAL);
        require(Fixture.settlements == 1 && game.getCiv(9).puppetOf == 3 && game.getProvince(1).owner == 9,
                "legal releasable vassal and territory were blocked");

        game = game();
        treaty = proposal(game, 1, PROPOSAL, TARGET, 3, 4, false, true);
        treaty.lCivsDemands_Defenders.get(0).lReleasableCivs.add(release);
        treaty.lCivsDemands_Aggressors.get(0).lReleasableCivs_TakeControl.add(take);
        game.getProvince(1).controller = 7;
        DiplomacyManager.acceptPeaceTreaty(4, PROPOSAL);
        require(Fixture.settlements == 0 && game.getProvince(1).owner == 4,
                "release overwritten territory in a parallel war");
    }

    static void forced() {
        Game game = game();
        PeaceTreaty_GameData treaty = proposal(game, 1, PROPOSAL, TARGET, 3, 4, true, false);
        proposal(game, 2, OTHER, PARALLEL, 7, 8, false, false);
        shift();
        WarDiplomacyRules.FORCED_PEACE.set(true);
        try {
            WarDiplomacyRules.onPeaceTreatySent(treaty);
            WarDiplomacyRules.onPeaceTreatySent(treaty);
        } finally {
            WarDiplomacyRules.FORCED_PEACE.remove();
        }
        require(Fixture.settlements == 1 && TARGET.equals(Fixture.lastWar) && game.lPeaceTreaties.size() == 1
                && OTHER.equals(game.lPeaceTreaties.get(0).PEACE_TREATY_TAG), "AI forced peace picked queue tail");
        require(Fixture.equipment == 1 && Fixture.dmz == 1 && Fixture.sync == 1, "forced side effects repeated or missing");

        game = game();
        treaty = proposal(game, 1, PROPOSAL, TARGET, 3, 4, true, false);
        game.getProvince(0).controller = 7;
        WarDiplomacyRules.FORCED_PEACE.set(true);
        try {
            WarDiplomacyRules.onPeaceTreatySent(treaty);
        } finally {
            WarDiplomacyRules.FORCED_PEACE.remove();
        }
        require(Fixture.settlements == 0 && Fixture.equipment == 0 && Fixture.dmz == 0 && Fixture.sync == 0,
                "invalid forced proposal applied side effects");
    }

    static void sendAndRefresh() {
        Game game = game();
        PeaceTreaty_GameData treaty = proposal(game, 1, PROPOSAL, TARGET, 3, 4, true, false);
        game.lPeaceTreaties.clear();
        CFG.peaceTreatyData = new PeaceTreaty_Data(treaty);
        game.removeWarData(0);
        require(treaty.iWarID == 0, "native war removal did not refresh open conference");
        DiplomacyManager.sendPeaceTreaty(true, 3, treaty);
        DiplomacyManager.sendPeaceTreaty(true, 3, treaty);
        require(Fixture.queued == 1 && game.lPeaceTreaties.size() == 1, "native send queued duplicate");
        require(treaty.pending359e, "native on-sent marker missed target");
        DiplomacyManager.acceptPeaceTreaty(4, "sent-" + TARGET);
        require(Fixture.settlements == 1 && game.getProvince(0).owner == 3, "fresh proposal could not settle");

        game = game();
        treaty = proposal(game, 1, PROPOSAL, TARGET, 3, 4, true, false);
        game.lPeaceTreaties.clear();
        CFG.peaceTreatyData = new PeaceTreaty_Data(treaty);
        game.getProvince(0).controller = 7;
        DiplomacyManager.sendPeaceTreaty(true, 3, treaty);
        require(Fixture.queued == 0 && game.lPeaceTreaties.isEmpty(), "invalid native send reached queue insertion");
    }

    static void interruptedSettlement() {
        Game game = game();
        PeaceTreaty_GameData treaty = proposal(game, 1, PROPOSAL, TARGET, 3, 4, true, true);
        Fixture.fault = 1;
        DiplomacyManager.acceptPeaceTreaty(4, PROPOSAL);
        require(Fixture.settlements == 0 && game.lPeaceTreaties.size() == 1 && Fixture.failures.size() == 1
                && !treaty.lCivsDemands_Defenders.get(0).peaceTreatyAccepted, "rejected direct answer consumed proposal or vote");
        require(Fixture.notices.equals(Arrays.asList("和约尚未执行，可以重试。")) && Fixture.noticeTime == 3500,
                "player was not told the proposal can retry");
        Fixture.fault = 0;
        DiplomacyManager.acceptPeaceTreaty(4, PROPOSAL);
        require(Fixture.settlements == 1 && game.lPeaceTreaties.isEmpty(), "pre-commit rejection could not retry");

        game = game();
        treaty = proposal(game, 1, PROPOSAL, TARGET, 3, 4, true, true);
        Fixture.fault = 1;
        PeaceIdentity399.force(treaty);
        require(Fixture.equipment == 0 && Fixture.dmz == 0 && game.lPeaceTreaties.size() == 1
                && !treaty.lCivsDemands_Defenders.get(0).peaceTreatyAccepted, "forced native refusal consumed proposal or transferred effects");
        Fixture.fault = 0;
        PeaceIdentity399.force(treaty);
        require(Fixture.settlements == 1 && Fixture.equipment == 1 && Fixture.dmz == 1, "forced retry after rejection did not settle");

        for (int fault : new int[] {2, 3}) {
            game = game();
            treaty = proposal(game, 1, PROPOSAL, TARGET, 3, 4, true, true);
            Fixture.fault = fault;
            PeaceIdentity399.force(treaty);
            require(Fixture.settlements == 1 && Fixture.equipment == 0 && Fixture.dmz == 0
                    && game.lPeaceTreaties.size() == 1 && Fixture.failures.size() == 1
                    && treaty.lCivsDemands_Defenders.get(0).peaceTreatyAccepted, "partially applied native result was reported as a success");
            require(Fixture.notices.equals(Arrays.asList("和约执行已中断，系统不会自动重试。")),
                    "player was not told the partial settlement will not replay");
            Fixture.fault = 0;
            PeaceIdentity399.force(treaty);
            DiplomacyManager.acceptPeaceTreaty(4, PROPOSAL);
            require(Fixture.settlements == 1 && Fixture.equipment == 0 && game.lPeaceTreaties.size() == 1,
                    "partially applied result automatically replayed or consumed");
        }

        game = game();
        treaty = proposal(game, 1, PROPOSAL, TARGET, 3, 4, true, true);
        Fixture.fault = 4;
        PeaceIdentity399.force(treaty);
        require(Fixture.settlements == 1 && Fixture.equipment == 1 && game.lPeaceTreaties.isEmpty()
                && Fixture.failures.size() == 1, "completed treaty or failure reporting was lost after equipment exception");
        Fixture.fault = 0;
        PeaceIdentity399.force(treaty);
        require(Fixture.settlements == 1 && Fixture.equipment == 1, "post-commit equipment failure debited again");

        game = game();
        game.activePlayer.civ = 7;
        treaty = proposal(game, 1, PROPOSAL, TARGET, 3, 4, true, true);
        Fixture.fault = 1;
        PeaceIdentity399.force(treaty);
        require(Fixture.failures.size() == 1 && Fixture.notices.isEmpty(), "unrelated AI failure showed a player toast");
    }

    static void concurrent() throws Exception {
        Game game = game();
        proposal(game, 1, PROPOSAL, TARGET, 3, 4, false, false);
        CountDownLatch start = new CountDownLatch(1);
        Thread a = new Thread(() -> reply(start, 3));
        Thread b = new Thread(() -> reply(start, 4));
        a.start();
        b.start();
        start.countDown();
        a.join();
        b.join();
        require(Fixture.settlements == 1 && game.lPeaceTreaties.isEmpty(), "simultaneous replies did not settle exactly once");
    }

    static void reply(CountDownLatch start, int civ) {
        try { start.await(); } catch (InterruptedException failure) { throw new AssertionError(failure); }
        DiplomacyManager.acceptPeaceTreaty(civ, PROPOSAL);
    }

    static void baseline() {
        Game game = game();
        proposal(game, 1, PROPOSAL, TARGET, 3, 4, true, true);
        shift();
        require(!WarRepair195.pendingTreaty(0) && WarRepair195.pendingTreaty(1),
                "baseline no longer shows cached-index misrouting");
        game.wars.remove(0);
        DiplomacyManager.acceptPeaceTreaty(4, PROPOSAL);
        require(Fixture.settlements == 1 && game.getProvince(0).owner == 3,
                "baseline no longer enters property changes for an ended war");
        System.out.println("Baseline reproduces mismatched pending war after index shift and enters settlement for a closed WAR_TAG");
    }

    public static void main(String[] args) throws Exception {
        for (int i = 1; i < args.length; i++) Class.forName(args[i]);
        if (args.length > 0 && args[0].equals("baseline")) {
            baseline();
            return;
        }
        direct();
        viewAndAi();
        stale();
        releasedVassal();
        forced();
        sendAndRefresh();
        interruptedSettlement();
        concurrent();
        System.out.println("Direct, viewed and AI responses, shifted/ended wars, ownership and vassal checks, forced equipment/DMZ, both-side reentry, concurrency and injected native/post-commit failures passed");
    }
}
