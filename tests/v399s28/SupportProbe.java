package age.of.civilizations2.jakowski.lukasz;

import age.of.civilizations2.jakowski.lukasz.DivisionModel.Division;
import age.of.civilizations2.jakowski.lukasz.DivisionModel.Template;
import java.io.ByteArrayOutputStream;
import java.io.ObjectOutputStream;
import java.lang.reflect.Method;
import java.util.Arrays;

// Hold terrain constant to isolate the rifle-dependent part of specialist effects.
class TerrainSpecialists {
    static void load(com.badlogic.gdx.utils.JsonValue v) {}
    static int at(int province) { return 1; }
    static double combat(int terrain) { return .4; }
    static double organization(int terrain) { return .2; }
}

public final class SupportProbe {
    private static final double[] LEVELS = {0, .5, 1};

    private static byte[] save(Division d) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ObjectOutputStream stream = new ObjectOutputStream(out)) {
            stream.writeObject(d);
        }
        return out.toByteArray();
    }

    private static void near(String label, double actual, double expected) {
        if (!(Math.abs(actual - expected) < 1e-9))
            throw new AssertionError(label + " expected " + expected + " got " + actual);
    }

    private static Template template(int... types) {
        Template t = new Template();
        for (int i = 0; i < types.length; i++) TemplateSpecialties.setLine(t, i, types[i]);
        return t;
    }

    private static void support() {
        Template seven = template(0,0,0,0,0,0,0,2,2);
        near("7/2 cap", DivisionTactics.full(seven).cap(), 420. / 9);
        near("7/2 designer", Designer398s.stats(seven)[0], 420. / 9);
        ArmyStats399s26 stats = new ArmyStats399s26();
        for (int mask = 0; mask < 4; mask++) {
            Template t = template(0, 2, 4);
            t.support[1] = (mask & 1) != 0;
            t.support[2] = (mask & 2) != 0;
            TemplateSpecialties.setAntitank(t, true);
            double guns = t.support[2] ? 39 : 26;
            double nominal = 3 + 19 + 2.4 + (t.support[1] ? .3 + 1.1 * guns : guns);
            for (int divisor : new int[]{1, 2}) for (double kit : LEVELS) for (double pieces : LEVELS) {
                Division d = DivisionTactics.full(t);
                d.men /= divisor;
                d.equipment = Equipment.recipe(t, d.men);
                d.equipment[1] *= pieces;
                d.equipment[4] *= kit;
                Equipment.commit(d);
                stats.read(d);
                // Recon benefits the two artillery types but excludes armor and AT.
                double recon = t.support[1] ? kit : 0;
                double soft = 3 + 19 + .3 * recon + pieces * (2.4 + guns * (1 + .1 * recon));
                near("recon soft", stats.soft, soft / divisor);
                near("recon designer", Designer398s.stats(t)[1], nominal);
            }
        }
        Template all = template(0,1,2,3,4,5,6);
        all.support[3] = true;
        double eligible = 25 + 27.5 + 20 + 20;
        double base = eligible + 25 + 1.6 + 2 + 2; // cavalry, guns, tank and hospital
        for (double truck : LEVELS) for (double kit : LEVELS) {
            Division d = DivisionTactics.full(all);
            d.equipment[2] *= truck;
            d.equipment[4] *= kit;
            Equipment.commit(d);
            stats.read(d);
            near("hospital HP", stats.hp, base + .1 * eligible * Math.min(truck, kit));
        }
    }

    private static void fuel(Method landNeed, int mask, int motors, int tanks) throws Exception {
        Division d = new Division();
        Template t = d.template = template(0);
        for (int i = 1; i <= motors; i++) t.line[i] = 3;
        if (tanks > 0) t.line[4] = 4;
        t.support[3] = (mask & 1) != 0;
        t.support[4] = (mask & 2) != 0;
        t.support[0] = (mask & 4) != 0;
        double full = (.35 * motors + 2.5 * tanks) * (t.support[4] ? .95 : 1);
        for (int divisor : new int[]{1, 2}) {
            d.men = t.manpower() / divisor;
            d.armorScale229 = false;
            d.equipment = null;
            byte[] initial = save(d);
            near("unmigrated", FuelLogistics.estimatedLandNeed(d), full / divisor);
            near("nominal", FuelLogistics.nominal(t), full);
            assert Arrays.equals(initial, save(d));
            for (double truck : new double[]{0, .25, 1}) for (double kit : LEVELS) {
                d.armorScale229 = false;
                d.equipment = Equipment.recipe(t, d.men);
                d.equipment[2] *= truck;
                d.equipment[4] *= kit;
                d.gear = d.equipmentMark = Equipment.total(d.equipment);
                double discount = t.support[4] ? .05 * Math.min(truck, kit) : 0;
                double expected = (.35 * motors * truck + 2.5 * tanks) * (1 - discount) / divisor;
                byte[] before = save(d);
                double estimate = FuelLogistics.estimatedLandNeed(d);
                near("estimate", estimate, expected);
                assert Arrays.equals(before, save(d));
                if ((mask & 3) == 0)
                    assert Double.compare(estimate, FuelLogistics.fuelForVehicles(d.equipment)) == 0;
                d.armorScale229 = true;
                near("field fuel", (Double) landNeed.invoke(null, d), expected);
            }
        }
    }

    private static void specialists() throws Exception {
        for (int type : new int[]{5, 6}) for (double rifles : LEVELS) for (double kit : LEVELS) {
            Template t = template(type);
            t.support[4] = true;
            Division d = DivisionTactics.full(t);
            d.equipment[0] *= rifles;
            d.equipment[4] *= kit;
            Equipment.commit(d);
            if (type == 5) {
                near("mountain attack", FormationTraits.mountainPower(d, 1, 100), 100 * (1 + .4 * rifles));
                d.stability = 15;
                double base = Math.min(d.stability, d.cap());
                FormationTraits.battlePressure(d, 5, 1);
                near("mountain pressure", d.stability, Math.max(0, base - 5 * (1 - .2 * rifles)));
            } else {
                near("landing", FormationTraits.landingExtra(d),
                        .5 - FormationConfig.rules().marineLandingReduction * rifles);
            }
        }
        Template legacy = template(0);
        legacy.support[4] = true;
        Division d = DivisionTactics.full(legacy);
        legacy.legacyMen = 1000;
        byte[] before = save(d);
        near("legacy nominal", FuelLogistics.nominal(legacy), 0);
        near("legacy estimate", FuelLogistics.estimatedLandNeed(d), 0);
        assert Arrays.equals(before, save(d));
    }

    public static void main(String[] args) throws Exception {
        support();
        specialists();
        Method need = FuelLogistics.class.getDeclaredMethod("landNeed", Division.class);
        need.setAccessible(true);
        for (int mask = 0; mask < 8; mask++) for (int motors = 0; motors < 4; motors++)
            for (int tanks = 0; tanks < 2; tanks++) fuel(need, mask, motors, tanks);
        System.out.println("s28 7/2, recon, hospital, specialists and 64 fuel combinations passed");
    }
}
