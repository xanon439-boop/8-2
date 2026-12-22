package age.of.civilizations2.jakowski.lukasz;

import java.util.Arrays;

import static age.of.civilizations2.jakowski.lukasz.CompleteConfig399s15.*;

public final class AiForceProd399s15 {
    private static final int TEMPLATE_CAP = 32;
    private static final String INF_ARTY = "[AI Wide] Inf-Arty ";
    private static final String ARMOR = "[AI Wide] Armor ";

    private AiForceProd399s15() {}

    private static boolean isAi(int civId) {
        if (CFG.game == null || civId < 0 || civId >= CFG.game.getCivsSize()) return false;
        Civilization civ = CFG.game.getCiv(civId);
        return civ != null && !civ.getControlledByPlayer();
    }

    private static int armorLimit(int civId, DivisionModel$State st, double mil) {
        int totalDivs = st.divisions != null ? st.divisions.size() : 0;
        int originalLimit = DivisionAi.armorLimit(civId, totalDivs);
        return LandWarfare399s14.dynamicArmorLimit(civId, totalDivs, mil, originalLimit);
    }

    public static void ensureUpgradedAiTemplates(int civId, DivisionModel$State st) {
        CompleteConfig399s15.ensureLoaded();
        if (!aiForceAndProdEnabled || st == null || st.templates == null
                || !isAi(civId) || st.templates.size() >= TEMPLATE_CAP) return;
        double mil = IndustryRules.factories(civId, true);
        if (infArtyTemplateEnabled && mil >= infArtyMinMilFactories) {
            addMissingTemplate(st, false);
        }
        if (armorTemplateEnabled && mil >= armorTemplateMinMilFactories
                && st.templates.size() < TEMPLATE_CAP && armorLimit(civId, st, mil) > 0) {
            addMissingTemplate(st, true);
        }
    }

    private static boolean qualifies(DivisionModel$Template t, boolean armor) {
        if (CombatWidth.template(t) != 30) return false;
        if (armor) return t.armorShare() > 0.25;
        if (!(t.share(0) >= 0.5 && t.armorShare() <= 0.25)) return false;
        int guns = 0;
        for (int type : t.line) {
            if (type == 2 && ++guns >= 2) return true;
        }
        return false;
    }

    private static void addMissingTemplate(DivisionModel$State st, boolean armor) {
        long maxId = 0;
        int split = armor ? 8 : 12;
        int count = armor ? 15 : 14;
        DivisionModel$Template candidate = null;
        for (Object entry : st.templates) {
            if (!(entry instanceof DivisionModel$Template)) continue;
            DivisionModel$Template t = (DivisionModel$Template) entry;
            maxId = Math.max(maxId, t.id);
            if (t.legacyMen > 0 || t.line == null || t.support == null) continue;
            try {
                DivisionModel$Template copy = t.copy();
                if (copy == t || copy.line == t.line) continue;
                copy.validate();
                if (qualifies(copy, armor)) return;
                if (candidate != null || copy.line.length < count) continue;
                copy.revision = 1;
                copy.battalionRoles208 = 0L;
                copy.specialists201 = 0;
                Arrays.fill(copy.line, -1);
                Arrays.fill(copy.line, 0, split, armor ? 4 : 0);
                Arrays.fill(copy.line, split, count, armor ? 3 : 2);
                copy.validate();
                if (qualifies(copy, armor)) candidate = copy;
            } catch (IllegalArgumentException invalid) {
                // Another seed may have compatible support companies.
                continue;
            }
        }
        if (candidate == null || maxId == Long.MAX_VALUE) return;
        candidate.id = maxId + 1;
        candidate.name = (armor ? ARMOR : INF_ARTY) + candidate.id;
        try {
            candidate.validate();
        } catch (IllegalArgumentException invalid) {
            return;
        }
        for (Object entry : st.templates) {
            if (entry instanceof DivisionModel$Template
                    && Arrays.equals(((DivisionModel$Template) entry).line, candidate.line)) return;
        }
        if (st.templates.size() < TEMPLATE_CAP) st.templates.add(candidate);
    }

    private static final int RIFLE = 0, GUN = 1, TRUCK = 2, TANK = 3, SUPPORT = 4;
    private static final int RESERVE = 2;

    // Resolve only an unambiguous embedded template. An unknown division is not infantry.
    private static int countArmor(DivisionModel$State st) {
        int count = 0;
        java.lang.reflect.Field template = null;
        try {
            for (Object division : st.divisions) {
                if (division == null) return -1;
                if (template == null) {
                    for (java.lang.reflect.Field field : division.getClass().getDeclaredFields()) {
                        if (field.getType() != DivisionModel$Template.class
                                || java.lang.reflect.Modifier.isStatic(field.getModifiers())) continue;
                        if (template != null) return -1;
                        template = field;
                    }
                }
                if (template == null || template.getDeclaringClass() != division.getClass()) return -1;
                DivisionModel$Template t = (DivisionModel$Template) template.get(division);
                if (t == null || t.line == null) return -1;
                if (t.armorShare() > 0.25) count++;
            }
        } catch (IllegalAccessException inaccessible) {
            return -1;
        } catch (SecurityException restricted) {
            return -1;
        }
        return count;
    }

    // Pass Need.stage before allocate, and Country.equipmentStock, never projected output.
    public static void injectPlannedEquipmentDemand(int civId, double[][] demand, double[] stock) {
        CompleteConfig399s15.ensureLoaded();
        if (!aiForceAndProdEnabled || !prodLinkageEnabled || demand == null
                || Equipment.N <= SUPPORT || demand.length != RESERVE + 1 || stock == null || stock.length < Equipment.N
                || !isAi(civId)) return;
        double[] reserve = demand[RESERVE];
        if (reserve == stock || reserve == demand[0] || reserve == demand[1]) return;
        double[] total = new double[Equipment.N];
        for (double[] row : demand) {
            if (row == null || row.length <= SUPPORT || row.length < Equipment.N) return;
            for (int i = RIFLE; i < Equipment.N; i++) {
                if (!(row[i] >= 0.0) || !(stock[i] >= 0.0 && stock[i] < Double.POSITIVE_INFINITY)) return;
                total[i] += row[i];
                if (Double.isInfinite(total[i])) return;
            }
        }

        double mil = IndustryRules.factories(civId, true);
        double netRifles = total[RIFLE] - stock[RIFLE];
        double floor = netRifles > 0.0 ? prodRifleReserveFloor : 0.0;
        double factories = Math.floor(mil);
        int shiftLimit = productionShiftBudget((int) factories);
        double budget = Math.min(shiftLimit, factories - Math.ceil(factories * floor));
        if (!(budget > 0.0) || !(mil >= infArtyMinMilFactories)) return;
        double netRoom = Double.POSITIVE_INFINITY;
        if (floor > 0.0) {
            double netTotal = 0.0;
            for (int i = RIFLE; i < Equipment.N; i++) {
                netTotal += Math.max(0.0, total[i] - stock[i]);
            }
            netRoom = netRifles / floor - netTotal;
            if (!(netRoom > 0.0)) return;
        }

        double[] goal = new double[SUPPORT + 1];
        if (infArtyTemplateEnabled) {
            goal[GUN] = 2.0;
            goal[SUPPORT] = 1.0;
        }
        if (armorTemplateEnabled && mil >= armorTemplateMinMilFactories) {
            DivisionModel$State st = DivisionRuntime.state(civId);
            if (st != null && st.divisions != null) {
                int target = armorLimit(civId, st, mil);
                int current = target > 0 ? countArmor(st) : -1;
                if (current >= 0 && current < target) {
                    goal[TANK] = 8.0 * (target - current);
                    goal[TRUCK] = 7.0 * (target - current);
                }
            }
        }

        // One forecast unit per battalion. Share one budget across all shortages.
        // Need.stage is gross. allocate consumes stock after higher priority orders.
        // Set a reserve floor so repeated forecasts on the same Need do not stack.
        double sum = 0.0;
        for (int i = GUN; i <= SUPPORT; i++) {
            double orders = demand[0][i] + demand[1][i];
            double uncovered = goal[i] - Math.max(orders, stock[i]);
            goal[i] = uncovered > 0.0 ? uncovered : 0.0;
            sum += goal[i];
        }
        if (!(sum > 0.0)) return;
        double scale = Math.min(1.0, budget / sum);
        double base = 0.0;
        double fixed = 0.0;
        double added = 0.0;
        double existing = 0.0;
        for (int i = RIFLE; i < Equipment.N; i++) {
            base += total[i];
            if (i <= SUPPORT && goal[i] > 0.0) {
                double orders = demand[0][i] + demand[1][i];
                double spare = Math.max(0.0, stock[i] - orders);
                double netExisting = Math.max(0.0, reserve[i] - spare);
                goal[i] = Math.max(0.0, goal[i] * scale - netExisting);
                added += goal[i];
                existing += netExisting;
                fixed += orders;
            } else {
                fixed += total[i];
            }
        }
        if (!(added > 0.0) || Double.isInfinite(base)) return;

        // Charge existing forecast slots against the same stable shift budget on re-entry.
        double shiftRatio = shiftLimit / Math.max(1.0, mil);
        // Only unmet reserve demand consumes room.
        double room = netRifles <= 0.0 ? budget - existing
                : Math.min(fixed * shiftRatio - existing, netRoom);
        // Leave rounding headroom at the boundary. Only the new orders may shrink.
        double tolerance = (Equipment.N + 2) * Math.ulp(base + Math.min(added, room));
        if (!(room > tolerance * 2.0) || added <= tolerance) return;
        double fraction = Math.min(1.0, (room - tolerance) / added);
        for (int i = GUN; i <= SUPPORT; i++) {
            double increment = goal[i] * fraction;
            if (increment <= 0.0) continue;
            double orders = demand[0][i] + demand[1][i];
            reserve[i] = Math.max(reserve[i], stock[i] - orders) + increment;
        }
    }

    public static boolean shouldSkipDisabledAiTemplate(DivisionModel$Template tpl) {
        CompleteConfig399s15.ensureLoaded();
        if (tpl == null || tpl.name == null) return false;
        if (tpl.name.startsWith(INF_ARTY) || tpl.name.equals("[AI Wide] Inf-Arty")) {
            return !aiForceAndProdEnabled || !infArtyTemplateEnabled;
        }
        return (tpl.name.startsWith(ARMOR) || tpl.name.equals("[AI Wide] Armor"))
                && (!aiForceAndProdEnabled || !armorTemplateEnabled);
    }
}
