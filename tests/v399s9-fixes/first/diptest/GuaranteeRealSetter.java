package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.Arrays;
import sun.misc.Unsafe;

public final class GuaranteeRealSetter {
    private static void set(Object obj, String name, Object value) throws Exception {
        var field = obj.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(obj, value);
    }

    private static Civilization civ(Unsafe unsafe, int id) throws Exception {
        Civilization nation = (Civilization) unsafe.allocateInstance(Civilization.class);
        nation.lGuarantee = new ArrayList(Arrays.asList((byte) 0, (byte) 0));
        nation.lOpt_Guarantee = new ArrayList();
        set(nation, "iNumOfProvinces", 1);
        nation.civGameData = (Save_Civ_GameData) unsafe.allocateInstance(Save_Civ_GameData.class);
        set(nation.civGameData, "iDiplomacyPoints", 20);
        set(nation.civGameData, "iPuppetOfCivID", id);
        set(nation.civGameData, "lRelation", new ArrayList<>(Arrays.asList(0f, 0f)));
        return nation;
    }

    public static void main(String[] args) throws Exception {
        var field = Unsafe.class.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        Unsafe unsafe = (Unsafe) field.get(null);
        Civilization nation = civ(unsafe, 1);
        Civilization target = civ(unsafe, 2);
        Game game = (Game) unsafe.allocateInstance(Game.class);
        set(game, "lCivs", new ArrayList<>(Arrays.asList(null, nation, target)));
        set(game, "iCivsSize", 3);
        boolean inserted = game.setGuarantee(1, 2, 50);
        boolean renewed = game.setGuarantee(1, 2, 120);
        int after = game.getGuarantee(1, 2);
        System.out.println("发布版真实 Game→Civilization：新建返回=" + inserted + "，续保返回=" + renewed + "，实际剩 " + after + " 回合，索引=" + nation.lOpt_Guarantee);
        if (inserted || renewed || after != 120 || !nation.lOpt_Guarantee.equals(Arrays.asList(1))) {
            throw new AssertionError("未复现发布版 setter 的返回值契约");
        }

        CFG.game = game;
        CFG.FOG_OF_WAR = 0;
        CFG.gameAges = null;
        game.setGuarantee(1, 2, 0);
        String start = Dip400.doGuarantee(1, 2);
        int started = game.getGuarantee(1, 2);
        int startPoints = nation.getDiplomacyPoints();
        game.setGuarantee(1, 2, 50);
        String renew = Dip400.doGuarantee(1, 2);
        int renewedTo = game.getGuarantee(1, 2);
        int renewedPoints = nation.getDiplomacyPoints();
        System.out.println("全真实规则首次保障：写入 " + started + " 回合，外交点十分位=20→" + startPoints + "，返回=" + start);
        System.out.println("全真实规则续保：剩 " + renewedTo + " 回合，外交点十分位=" + startPoints + "→" + renewedPoints + "，返回=" + renew);
        if (start != null || renew != null || started != 120 || renewedTo != 120
                || startPoints != 15 || renewedPoints != 10) {
            throw new AssertionError("保障扣费错误");
        }
    }
}
