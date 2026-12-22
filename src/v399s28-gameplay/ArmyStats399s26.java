package age.of.civilizations2.jakowski.lukasz;

/** One division's combat points, before readiness, training, fuel and terrain.
 * No template or equipment references survive a query. */
final class ArmyStats399s26 {
    // Selected basic equipment values from the HOI4 Wiki "Land units".
    // Personnel, recipes and combat width still come from the mobile game.
    private static final int HP = 0, ORG = 1, REC = 2, SOFT = 3, HARD = 4, DEF = 5,
            BREAK = 6, ARMOR = 7, PIERCE = 8, HARDNESS = 9;
    private static final double[][] LINE = {
        // HP   org  rec    SA   HA  def   brk  arm  pen  hardness
        {25,     60, .3,    3,   .5, 20,    2,   0,   1,   0}, // infantry
        {25,     70, .3,    3,   .5, 20,  2.4,   0,   1,   0}, // cavalry
        {1.6,     0, .1,   26,    2, 11,   10,   0,   5,   0}, // artillery
        {27.5,   60, .3,    3,   .5, 20,    7,   0,   1,  .1}, // motorized
        {2,      10, .3,   19,   14,  5, 41.4,  60,  61,  .9}, // medium armor
        {20,     70, .4,    3,   .5, 20,  2.6,   0,   1,   0}, // mountain
        {20,     70, .4,    3,   .5, 20,  2.6,   0,   1,   0}  // marine
    };
    private static final double[][] SUPPORT = {
        {2,      20, .3,  1.5,   .5, 22,    3,   0,   1,   0}, // engineers
        {2,      20, .3,   .3,  .05, 10,    1,   0,   1,   0}, // recon
        {.2,      0, .1,   13,    1,5.5,    5,   0,   5,   0}, // support artillery
        {2,      20, .3,    0,    0,  0,    5,   0,   0,   0}, // field hospital
        {1,      10, .3,    0,    0,  0,    5,   0,   0,   0}, // logistics
        {.2,      0, .1,  2.4,   10,2.4,    0,   0,  92,   0}  // anti-tank
    };

    double soft, hard, defense, breakthrough, armor, piercing, hardness, hp;
    boolean legacy;
    private double maxArmor, maxPiercing, readyMen, missingMen;
    private int lines;
    private static final ThreadLocal<ArmyStats399s26> LOCAL = new ThreadLocal<>();

    private static ArmyStats399s26 scratch() {
        ArmyStats399s26 p = LOCAL.get();
        if (p == null) {
            p = new ArmyStats399s26();
            LOCAL.set(p);
        }
        return p;
    }

    static boolean legacy(DivisionModel$Template t) {
        if (t == null || t.legacyMen > 0 || t.line == null) return true;
        for (int id : t.line) if (id >= 0 && id <= 4) return false;
        return true;
    }

    static boolean legacy(DivisionModel$Division d) {
        return d == null || legacy(d.template);
    }

    private static int infantryType(DivisionModel$Template t, int i, int ordinal) {
        if (t.battalionRoles208 != 0) return TemplateSpecialties.lineType(t, i);
        // The old count-only format assigns mountains first, then marines
        // in infantry slot order. Track that order during this scan instead
        // of reconstructing the entire role mask once for each occupied slot.
        int code = t.specialists201;
        if ((code & 1023) == 0) return 0;
        int mountain = FormationTraits.mountain(code);
        if (ordinal < mountain) return 5;
        return ordinal < mountain + FormationTraits.marines(code) ? 6 : 0;
    }

    private static boolean has(DivisionModel$Template t, int i) {
        if (i == 5) return TemplateSpecialties.hasAntitank(t);
        return t.support != null && i < t.support.length && t.support[i];
    }

    // Organization is queried even outside combat. Avoid inventory sync,
    // full profile evaluation and any mutation of old templates here.
    private static double average(DivisionModel$Template t, int column) {
        double total = 0;
        int count = 0, infantry = 0;
        for (int i = 0; i < t.line.length; i++) {
            int id = t.line[i];
            if (id == 0) id = infantryType(t, i, infantry++);
            if (id < 0 || id >= LINE.length) continue;
            total += LINE[id][column];
            count++;
        }
        for (int i = 0; i < SUPPORT.length; i++) {
            if (!has(t, i)) continue;
            total += SUPPORT[i][column];
            count++;
        }
        return total / Math.max(1, count);
    }

    static double stabilityCap(DivisionModel$Template t) {
        // One vote for each line battalion and each active support company.
        // Vehicle and artillery formations need marching infantry to sustain them.
        return average(t, ORG);
    }

    static double recovery(DivisionModel$Template t) {
        // A three-day turn at .3 recovers 4.5 before campaign modifiers.
        // Recovery399s25.normal still supplies the quarter-rate multiplier.
        return average(t, REC) * 60;
    }

    private void clear() {
        soft = hard = defense = breakthrough = armor = piercing = hardness = hp = 0;
        maxArmor = maxPiercing = readyMen = missingMen = 0;
        lines = 0;
        legacy = false;
    }

    void read(DivisionModel$Division d) {
        clear();
        if (legacy(d)) {
            legacy = true;
            // Old divisions have no line composition. Standalone calls stay
            // on the native path. Supply an infantry equivalent for mixed stacks.
            if (d != null && d.template != null && d.template.legacyMen > 0) {
                readyMen = Equipment.loadedPower(d, true);
                soft = readyMen * .003;
                hard = readyMen * .0005;
                defense = readyMen * .02;
                breakthrough = readyMen * .002;
                piercing = readyMen / d.template.legacyMen;
                hp = d.template.legacyMen * .025;
            }
            return;
        }
        collect(d.template, d);
    }

    // Use the same per-category minima as Equipment.supportReady without
    // repeatedly synchronizing the same inventory inside a single snapshot.
    private static double companyReady(DivisionModel$Division d, Equipment$Recipe recipe, int i) {
        if (i == 5) return Equipment.category380i(d, 1, recipe);
        double[] needs = Equipment.SUPPORT[i];
        double ready = 1;
        for (int k = 0; k < needs.length; k++) {
            if (needs[k] > 0) ready = Math.min(ready, Equipment.category380i(d, k, recipe));
        }
        return ready;
    }

    private void add(double[] row, int men, double staff, double gear, int company) {
        double strength = staff * gear;
        readyMen += men * strength;
        missingMen += men * staff * (1 - gear);
        hp += row[HP];
        // Rebase configurable company effects at their original defaults.
        // Their contributions enter the division totals exactly once.
        double sa = row[SOFT], pen = row[PIERCE];
        if (company == 2) sa *= FormationConfig.rules().supportArtilleryBonus / .10;
        if (company == 5) pen *= FormationConfig.rules().antiTankPiercing / .34;
        soft += sa * strength;
        hard += row[HARD] * strength;
        defense += row[DEF] * strength;
        breakthrough += row[BREAK] * strength;
        double plate = row[ARMOR] * strength;
        pen *= strength;
        // Ordinary support companies do not enter either battalion average.
        if (company < 0 || row[ARMOR] > 0) armor += plate;
        if (company < 0 || company == 5) piercing += pen;
        maxArmor = Math.max(maxArmor, plate);
        maxPiercing = Math.max(maxPiercing, pen);
        if (company < 0) {
            hardness += row[HARDNESS] * gear;
            lines++;
        }
    }

    // A null division requests a full, nominal design without creating a unit.
    private void collect(DivisionModel$Template t, DivisionModel$Division d) {
        Equipment$Recipe recipe = d == null ? null : Equipment.syncRecipe380i(d);
        double staff = d == null ? 1 : Math.max(0, Math.min(1, (double) d.men / Math.max(1, recipe.men)));
        double guns = 0, infantryHealth = 0, recon = 0, hospital = 0;
        int infantry = 0;
        for (int i = 0; i < t.line.length; i++) {
            int base = t.line[i];
            if (base < 0 || base > 4) continue;
            double gear = d == null ? 1 : Equipment.branch380i(d, base, recipe);
            int id = base == 0 ? infantryType(t, i, infantry++) : base;
            add(LINE[id], DivisionModel.MEN[base], staff, gear, -1);
            if (id == 2) guns += LINE[id][SOFT] * staff * gear;
            if (base == 0 || base == 3) infantryHealth += LINE[id][HP];
        }
        int armorCount = lines, piercingCount = lines;
        for (int i = 0; i < SUPPORT.length; i++) {
            if (!has(t, i)) continue;
            double gear = d == null ? 1 : companyReady(d, recipe, i);
            double before = soft;
            add(SUPPORT[i], i == 5 ? 300 : Works398o.companyMen(i), staff, gear, i);
            if (i == 1) recon = gear;
            if (i == 2) guns += soft - before;
            if (i == 3) hospital = gear;
            if (SUPPORT[i][ARMOR] > 0) armorCount++;
            if (i == 5) piercingCount++;
        }
        if (lines == 0) return;
        // Only apply the synergy to its own category. Soft attack already
        // includes manpower and weapons. The health denominator stays nominal.
        soft += .10 * guns * recon;
        hp += .10 * infantryHealth * hospital;
        armor = .3 * maxArmor + .7 * armor / armorCount;
        piercing = .4 * maxPiercing + .6 * piercing / piercingCount;
        hardness = staff > 0 ? hardness / lines : 0;
    }

    private static ArmyStats399s26 full(DivisionModel$Template t) {
        ArmyStats399s26 p = scratch();
        p.clear();
        p.collect(t, null);
        return p;
    }

    // Keep the per-man scale expected by planning, screening and AI scoring.
    // One infantry battalion gives 1050/1550. Unarmed personnel contribute
    // only to this old estimate, never to the actual combat points.
    double loaded(boolean attack) {
        if (legacy) return readyMen;
        double score = attack ? .835 * readyMen + 60 * soft + 30 * hard + 10 * breakthrough
                              : .55 * readyMen + 50 * defense;
        return score + .10 * missingMen;
    }

    static double modifier(DivisionModel$Template t, boolean attack) {
        return full(t).loaded(attack) / Math.max(1, t.manpower());
    }

    static double loadedPower(DivisionModel$Division d, boolean attack) {
        ArmyStats399s26 p = scratch();
        p.read(d);
        return p.loaded(attack);
    }

    // Existing previews and tactics consume normalized ratios. Combat and
    // the designer use raw points directly from the profile.
    static double piercing(DivisionModel$Division d) {
        ArmyStats399s26 p = scratch();
        p.read(d);
        return Math.min(.9, p.piercing / 60);
    }

    static double breakthrough(DivisionModel$Division d, double screen) {
        if (screen < 0) screen = Equipment.ownScreen(d);
        ArmyStats399s26 p = scratch();
        p.read(d);
        return Math.min(6, p.breakthrough / (6.9 * p.lines)) * (.2 + .8 * screen);
    }

    static double[] stats(DivisionModel$Template t) {
        double width = CombatWidth.template(t);
        double supply = DivisionBalance.upkeep(DivisionTactics.full(t));
        ArmyStats399s26 p = full(t);
        return new double[] {stabilityCap(t), p.soft, p.defense, p.breakthrough,
                             width, supply, p.hard, p.piercing};
    }

    static boolean details(DivisionUi$Panel panel, DivisionModel$Template t) {
        if (legacy(t)) return false;
        ArmyStats399s26 p = full(t);
        panel.text("满装硬攻 " + Designer398s.rate(p.hard) + " · 穿甲 " + Designer398s.rate(p.piercing));
        panel.text("装甲 " + Designer398s.rate(p.armor) + " · 硬度 " + Designer398s.rate(100 * p.hardness)
                + "% · HP " + Designer398s.rate(p.hp));
        return true;
    }

    // The native comparison has separate cells, units and delta formatting.
    // Replace only the new point values, leaving width, supply, gear, shock,
    // personnel and armor share in their existing slots.
    static void snapshot(DivisionModel$Template t, double[] values) {
        if (legacy(t)) return;
        ArmyStats399s26 p = full(t);
        values[0] = p.soft;
        values[1] = p.defense;
        values[4] = p.piercing;
        values[7] = p.breakthrough;
        values[8] = Recovery399s25.normal(values[8]);
    }

    static DivisionModel$Template prior(DivisionModel$Template current, DivisionModel$Template saved) {
        // Never subtract legacy power from points after converting an old design.
        return saved != null && legacy(current) == legacy(saved) ? saved : null;
    }

    private static boolean converted(Designer398s$Session session) {
        // An empty new draft still has a valid zero baseline. Only a change
        // between legacy power and points invalidates the cached comparison.
        return (session.baseline.legacyMen > 0) != (session.draft.legacyMen > 0);
    }

    static String editorTitle(Designer398s$Session session) {
        return converted(session) ? "满装 · 当前" : "满装 · 编辑前 → 当前";
    }

    static String currentOnly(Designer398s$Session session, double[] values, int index) {
        // null keeps the original comparison path, including after undo.
        return converted(session) ? Designer398s.rate(values[index]) : null;
    }

    static String label(DivisionUi$Panel panel, int id, String original) {
        if (legacy(panel.working)) return original;
        if (id == 0) return "软攻";
        if (id == 7) return "突破";
        if (id == 8) return "每回合恢复";
        return original;
    }

    static int format(DivisionUi$Panel panel, int id) {
        // Slot 2 is plain points with one decimal, without % or a multiplier.
        if ((id == 0 || id == 1 || id == 4 || id == 7) && !legacy(panel.working)) return 2;
        return id;
    }
}
