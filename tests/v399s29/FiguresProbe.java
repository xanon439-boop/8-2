package age.of.civilizations2.jakowski.lukasz;

import age.of.civilizations2.jakowski.lukasz.DivisionCombat.Force;
import age.of.civilizations2.jakowski.lukasz.DivisionModel.Division;
import age.of.civilizations2.jakowski.lukasz.DivisionModel.Order;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectOutputStream;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Run with the bubble host against the candidate DEX export. */
public final class FiguresProbe {
    private static Force unit(int cell, int type, int count) {
        Division d = new Division();
        d.template = DivisionModel.standard("Line", count, 0);
        Arrays.fill(d.template.line, -1);
        Arrays.fill(d.template.line, 0, count, type);
        d.province = cell;
        d.men = d.maximum();
        d.equipment = Equipment.recipe(d.template, d.men);
        Equipment.commit(d);
        d.stability = d.cap();
        return new Force(cell == 10 ? 2 : 1, d);
    }

    private static byte[] save(List<Force> forces) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream stream = new ObjectOutputStream(bytes)) {
            for (Force f : forces) {
                stream.writeObject(f.d);
                stream.writeObject(f.order398u);
            }
        }
        return bytes.toByteArray();
    }

    private static void contains(BattleFigures399s29 f, String... fragments) {
        assert f.detail.split("\n").length <= 10 : f.detail;
        for (String text : fragments) assert f.detail.contains(text) : f.detail;
    }

    public static void main(String[] args) throws IOException {
        Force infantry = unit(8, 0, 10);
        Force tanks = unit(10, 4, 10);
        List<Force> a = Collections.singletonList(infantry);
        List<Force> d = Collections.singletonList(tanks);
        infantry.d.stability *= .5;
        infantry.d.planning = 40;
        infantry.d.readyPlan398t = 42;
        infantry.d.serviceXP = 101;
        infantry.order398u = new Order();
        infantry.order398u.from = 8;
        infantry.order398u.to = 10;
        infantry.order398u.planSource = 42;
        tanks.d.entrenchment = 50;
        tanks.d.fuel230 = new FuelLogistics.Usage();
        tanks.d.fuel230.turn = Game_Calendar.TURN_ID;
        tanks.d.fuel230.wanted = 10;

        byte[] beforeA = save(a), beforeD = save(d);
        for (boolean spectator : new boolean[]{false, true}) {
            CFG.SPECTATOR_MODE = spectator;
            BattleFigures399s29 left = BattleFigures399s29.make(a, d, 10, 10, false);
            // 30 soft and 5 hard against 90% hardness give 7.5 attacks.
            assert left.fire == 8 && left.protection == 20 : left.detail;
            assert left.org == 50 && left.strength == 100;
            contains(left, "进攻方 · 前线  敌方硬度 90%\n实装攻击 8  突破 20",
                    "主要修正 · 加权平均", "组织 -30%", "经验 +20%",
                    "渡河 -25%", "计划 +30%", "战场宽度 -64%", "非最终结算");
            BattleFigures399s29 right = BattleFigures399s29.make(a, d, 10, 10, true);
            assert right.fire == 190 && right.protection == 50 : right.detail;
            assert right.org == 100 && right.strength == 100;
            contains(right, "防守方", "防御 50", "堑壕 +35%", "燃油 -25%", "河防 +15%",
                    "战场宽度 -50%", "装甲承伤 -50%");
            assert Arrays.equals(save(a), beforeA) && Arrays.equals(save(d), beforeD);
        }

        infantry.order398u.planSource = 43;
        // Equal starting widths, but one defender has only half its personnel.
        Force second = unit(10, 0, 10);
        second.d.men /= 2;
        second.d.stability = 0;
        List<Force> mixed = Arrays.asList(tanks, second);
        BattleFigures399s29 attack = BattleFigures399s29.make(a, mixed, 10, 40, false);
        assert attack.fire == 15 : attack.detail;
        contains(attack, "敌方硬度 60%", "计划 0%", "战场宽度 0%");
        BattleFigures399s29 defense = BattleFigures399s29.make(a, mixed, 10, 40, true);
        assert defense.strength == Math.round(100.0 * (tanks.d.men + second.d.men)
                / (tanks.d.maximum() + second.d.maximum()));
        assert defense.org == Math.round(100 * tanks.d.cap() / (tanks.d.cap() + second.d.cap()));
        assert defense.protection == 150 : defense.detail;

        // Missing diplomacy after changing games must not trigger save restoration.
        Object previousGame = WarDiplomacyRules.sessionGame;
        assert previousGame != CFG.game;
        infantry.d.readyPlan398t = infantry.order398u.planSource = FrontPreparation399q.AI;
        infantry.d.readyProvince398t = infantry.d.province;
        contains(BattleFigures399s29.make(a, d, 10, 20, false), "计划 待确认");
        assert WarDiplomacyRules.sessionGame == previousGame;
        infantry.d.staged180 = 12;
        BattleFigures399s29 special = BattleFigures399s29.make(a, d, 10, 20, true);
        contains(special, "按陆战点数估算");
        assert !special.detail.contains("装甲承伤");
        infantry.d.staged180 = 0;

        // Both sides need migration. No inventory or country may be written.
        for (Force f : Arrays.asList(infantry, tanks)) {
            f.d.equipment = null;
            f.d.equipmentMark = 0;
            f.d.armorScale229 = false;
            f.d.gear = 30;
        }
        beforeA = save(a);
        beforeD = save(d);
        for (boolean spectator : new boolean[]{false, true}) {
            CFG.SPECTATOR_MODE = spectator;
            for (boolean defending : new boolean[]{false, true}) {
                BattleFigures399s29 old = BattleFigures399s29.make(a, d, 10, 20, defending);
                assert old.org >= 0 && old.org <= 100 && old.strength == 100;
                assert Arrays.equals(save(a), beforeA) && Arrays.equals(save(d), beforeD);
                assert CFG.game.getCiv(1).civGameData.divisionState == null;
                assert CFG.game.getCiv(2).civGameData.divisionState == null;
            }
        }
        tanks.d.template.legacyMen = tanks.d.men;
        beforeD = save(d);
        contains(BattleFigures399s29.make(a, d, 10, 20, true), "按陆战点数估算");
        assert Arrays.equals(save(d), beforeD);
        BattleFigures399s29 empty = BattleFigures399s29.make(Collections.<Force>emptyList(), d, 10, 20, false);
        assert empty.fire == 0 && empty.protection == 0 && empty.org == 0 && empty.strength == 0;
        System.out.println("PASS front figures, modifiers and unchanged inventories");
    }
}
