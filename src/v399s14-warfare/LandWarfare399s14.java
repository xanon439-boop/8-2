package age.of.civilizations2.jakowski.lukasz;

import java.util.Arrays;

import static age.of.civilizations2.jakowski.lukasz.WarfareNavalConfig399s14.*;

public final class LandWarfare399s14 {
    private static final int TEMPLATE_CAP = 32;
    private static final ThreadLocal<Integer> DEFENDER_HIT = new ThreadLocal<Integer>();

    private LandWarfare399s14() {}

    public static int scaleTerrainWidth(int baseWidth) {
        WarfareNavalConfig399s14.ensureLoaded();
        if (!landEnabled || baseWidth <= 0) return baseWidth;
        return Math.max(1, Math.round(baseWidth * terrainWidthMultiplier));
    }

    public static double scaleDefenderOrgPressure(double pressure, boolean isDefender) {
        WarfareNavalConfig399s14.ensureLoaded();
        if (!landEnabled || !isDefender || pressure <= 0.0) return pressure;
        return pressure * attackerOrgDamageMultiplier;
    }

    // Bracket only Daily398t L555. Clear in a finally block, including exceptional exits.
    public static void markDefenderHit(boolean active) {
        Integer depth = DEFENDER_HIT.get();
        if (!active) {
            if (depth == null || depth <= 1) DEFENDER_HIT.remove();
            else DEFENDER_HIT.set(depth - 1);
            return;
        }
        DEFENDER_HIT.set(depth == null ? 1 : depth + 1);
    }

    // L2672 runs once per force. Keep the marker for the entire Hit.apply call.
    public static double scaleCurrentOrgPressure(double pressure) {
        Integer depth = DEFENDER_HIT.get();
        if (depth == null || depth <= 0) {
            DEFENDER_HIT.remove();
            return pressure;
        }
        return scaleDefenderOrgPressure(pressure, true);
    }

    private static final DivisionModel$Template TEMPLATE_SHAPE = new DivisionModel$Template();

    private static boolean hasTemplateSlots(DivisionModel$Template t) {
        return t != null && t.line != null && t.support != null
                && t.line.length == TEMPLATE_SHAPE.line.length
                && t.support.length == TEMPLATE_SHAPE.support.length;
    }

    private static boolean isQualifiedWideInfantry(DivisionModel$Template t, int targetW,
                                                    int minW, int maxW, boolean exactOnly) {
        if (!(t.share(0) >= 0.5 && t.armorShare() <= 0.25)) return false;
        double width = CombatWidth.template(t);
        return width >= minW && width <= maxW && (!exactOnly || width == targetW);
    }

    public static void ensureAiWideTemplates(int civId, DivisionModel$State st) {
        WarfareNavalConfig399s14.ensureLoaded();
        if (!landEnabled || !aiLargeTemplateEnabled || st == null || st.templates == null) return;
        if (CFG.game == null || civId < 0 || civId >= CFG.game.getCivsSize()) return;
        Civilization civ = CFG.game.getCiv(civId);
        if (civ == null || civ.getControlledByPlayer() || st.templates.size() >= TEMPLATE_CAP) return;

        DivisionModel$Template candidate = null;
        long maxId = 0;
        for (Object entry : st.templates) {
            if (!(entry instanceof DivisionModel$Template)) continue;
            DivisionModel$Template tpl = (DivisionModel$Template) entry;
            maxId = Math.max(maxId, tpl.id);
            if (tpl.legacyMen > 0 || !hasTemplateSlots(tpl)) continue;
            try {
                DivisionModel$Template copy = tpl.copy();
                if (!hasTemplateSlots(copy)) continue;
                copy.validate();
                if (isQualifiedWideInfantry(copy, aiTargetWidth, aiTargetWidthMin, aiTargetWidthMax, true)) return;
                // A narrower design can still seed the target template.
                if (candidate == null && isQualifiedWideInfantry(copy, aiTargetWidth, 0, Integer.MAX_VALUE, false)) {
                    candidate = copy;
                }
            } catch (IllegalArgumentException invalid) {
                // Skip invalid designs just as DivisionAi does.
                continue;
            }
        }
        if (candidate == null || maxId == Long.MAX_VALUE) return;

        candidate.id = maxId + 1;
        candidate.revision = 1;
        candidate.name = "[AI Wide] Infantry " + candidate.id;
        candidate.battalionRoles208 = 0L;
        candidate.specialists201 = 0;
        Arrays.fill(candidate.line, -1);
        for (int i = 0; i < candidate.line.length; i++) {
            candidate.line[i] = 0;
            if (CombatWidth.template(candidate) == aiTargetWidth) break;
        }
        try {
            candidate.validate();
            if (!isQualifiedWideInfantry(candidate, aiTargetWidth, aiTargetWidthMin, aiTargetWidthMax, true)) return;
        } catch (IllegalArgumentException invalid) {
            return;
        }
        for (Object entry : st.templates) {
            if (!(entry instanceof DivisionModel$Template)) continue;
            DivisionModel$Template t = (DivisionModel$Template) entry;
            if (Arrays.equals(t.line, candidate.line)) return;
        }
        st.templates.add(candidate);
    }

    public static boolean shouldSkipDisabledAiTemplate(DivisionModel$Template tpl) {
        WarfareNavalConfig399s14.ensureLoaded();
        return (!landEnabled || !aiLargeTemplateEnabled)
                && tpl != null && tpl.name != null && tpl.name.startsWith("[AI Wide] Infantry ");
    }

    public static double templateWidthScoreBonus(int civId, DivisionModel$Template tpl) {
        WarfareNavalConfig399s14.ensureLoaded();
        if (!hasTemplateSlots(tpl) || !landEnabled || !aiLargeTemplateEnabled) return 0.0;
        double w = CombatWidth.template(tpl);
        if (!(w > 0.0)) return 0.0;
        if (w < 14.0) return -Math.min(0.75, aiWidthScoreBonus * 0.2) * (14.0 - w) / 14.0;
        int a = scaleTerrainWidth(50);
        int b = scaleTerrainWidth(60);
        int c = scaleTerrainWidth(80);
        double fillEff = 1.0 - (a % w / a + b % w / b + c % w / c) / 3.0;
        double fit = Math.max(0.0, 1.0 - Math.abs(w - aiTargetWidth) / aiTargetWidth);
        return aiWidthScoreBonus * fillEff * fit;
    }

    public static boolean isDynamicArmorEnabled() {
        WarfareNavalConfig399s14.ensureLoaded();
        return WarfareNavalConfig399s14.landEnabled && WarfareNavalConfig399s14.dynamicArmorRatioEnabled;
    }

    public static int dynamicArmorLimit(int civId, int totalDivs, double milFactories, int originalLimit) {
        WarfareNavalConfig399s14.ensureLoaded();
        if (!landEnabled || !dynamicArmorRatioEnabled) return originalLimit;
        if (totalDivs <= 0 || milFactories < armorMinMilFactories) return 0;
        int year = Game_Calendar.currentYear;
        // Interpolate unrounded counts to avoid rounding the 1941 midpoint below 20%.
        int n = totalDivs;
        double count;
        if (year <= 1936) count = n * armorRatio1936;
        else if (year == 1937) count = (n * armorRatio1936 + n * armorRatio1938) * 0.5;
        else if (year == 1938) count = n * armorRatio1938;
        else if (year == 1939) count = (n * armorRatio1938 + n * armorRatio1940) * 0.5;
        else if (year == 1940) count = n * armorRatio1940;
        else if (year == 1941) count = (n * armorRatio1940 + n * armorRatio1942) * 0.5;
        else if (year == 1942) count = n * armorRatio1942;
        else if (year == 1943) count = (n * armorRatio1942 + n * armorRatioMax) * 0.5;
        else count = n * armorRatioMax;

        double capacity = (milFactories - armorMinMilFactories)
                / Math.max(1.0, armorMajorMilFactories - armorMinMilFactories);
        double capFactor = Math.max(0.0, Math.min(1.0, capacity));
        int target = (int) Math.floor(count * capFactor);
        if (target == 0 && totalDivs >= 6 && year >= 1938 && milFactories >= armorMajorMilFactories) target = 1;
        return Math.min(target, (int) Math.ceil(totalDivs * armorRatioMax));
    }
}
