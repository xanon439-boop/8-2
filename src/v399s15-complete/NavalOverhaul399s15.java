package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.WeakHashMap;

public final class NavalOverhaul399s15 {
    private NavalOverhaul399s15() {}

    public static double enhanceShoreBombardment(double rawBonus) {
        CompleteConfig399s15.ensureLoaded();
        if (!CompleteConfig399s15.navalOverhaulEnabled
                || !CompleteConfig399s15.shoreBombardmentEnabled || rawBonus <= 0.0) {
            return rawBonus;
        }
        return Math.min(CompleteConfig399s15.shoreBombardmentCap,
                rawBonus * CompleteConfig399s15.shoreBombardmentMult);
    }

    public static double adjustConvoyEfficiency(int civId, int seaZone, double baseRate,
            double enemyRaidPressure, double friendlyEscortPower) {
        CompleteConfig399s15.ensureLoaded();
        if (!CompleteConfig399s15.navalOverhaulEnabled
                || !CompleteConfig399s15.subRaidingEnabled || baseRate <= 0.0) {
            return baseRate;
        }
        double netRaid = Math.max(0.0, enemyRaidPressure
                - friendlyEscortPower * CompleteConfig399s15.escortAswRecoveryWeight);
        double cut = Math.min(CompleteConfig399s15.subRaidingMaxSupplyCut,
                netRaid * CompleteConfig399s15.subRaidingMaxSupplyCut);
        return Math.max(0.0, baseRate * (1.0 - cut));
    }

    private static final class TradeOwners {
        static final WeakHashMap<Game, WeakHashMap<CampaignTrade$Result, Integer>> MAP =
                new WeakHashMap<Game, WeakHashMap<CampaignTrade$Result, Integer>>();
    }

    public static void rememberTradeResult(int civId, CampaignTrade$Result result) {
        CompleteConfig399s15.ensureLoaded();
        if (!CompleteConfig399s15.navalOverhaulEnabled || !CompleteConfig399s15.subRaidingEnabled) return;
        Game game = CFG.game;
        if (game == null || result == null) return;
        synchronized (TradeOwners.MAP) {
            WeakHashMap<CampaignTrade$Result, Integer> owners = TradeOwners.MAP.get(game);
            if (owners == null) {
                owners = new WeakHashMap<CampaignTrade$Result, Integer>();
                TradeOwners.MAP.put(game, owners);
            }
            owners.put(result, civId);
        }
    }

    public static double adjustConvoyTradeRate(CampaignTrade$Result result, double baseRate) {
        CompleteConfig399s15.ensureLoaded();
        if (!CompleteConfig399s15.navalOverhaulEnabled || !CompleteConfig399s15.subRaidingEnabled
                || baseRate <= 0.0 || result == null) return baseRate;
        Integer civId;
        synchronized (TradeOwners.MAP) {
            WeakHashMap<CampaignTrade$Result, Integer> owners = TradeOwners.MAP.get(CFG.game);
            if (owners == null) return baseRate;
            civId = owners.get(result);
        }
        if (civId == null) return baseRate;

        double weightedNet = 0.0;
        double totalWeight = 0.0;
        for (Object entry : NavalRules.allZones()) {
            NavalRules$SeaZone zone = (NavalRules$SeaZone) entry;
            if (zone == null) continue;
            double raid = Math.max(0.0, NavalRules.enemyRaidPressure(civId, zone.id));
            double escort = Math.max(0.0, NavalRules.supremacy(civId, zone.id));
            if (escort <= 0.0 && raid <= 0.0) continue;

            // Count each active zone once, with extra weight for friendly presence.
            double weight = 1.0 + Math.min(1.0, escort);
            double net = Math.max(0.0, raid - escort * CompleteConfig399s15.escortAswRecoveryWeight);
            weightedNet += weight * net;
            totalWeight += weight;
        }
        if (totalWeight <= 0.0 || weightedNet <= 0.0) return baseRate;
        // Escort recovery was applied separately in each zone.
        return adjustConvoyEfficiency(civId, -1, baseRate, weightedNet / totalWeight, 0.0);
    }

    public static double adjustConvoyRateForZone(int civId, int zoneId, double baseRate) {
        CompleteConfig399s15.ensureLoaded();
        if (!CompleteConfig399s15.navalOverhaulEnabled
                || !CompleteConfig399s15.subRaidingEnabled || baseRate <= 0.0 || zoneId < 0) {
            return baseRate;
        }
        double control = NavalRules.supremacy(civId, zoneId);
        if (NavalSupply.blockedByControl(control)) return 0.0;
        double pressure = NavalRules.enemyRaidPressure(civId, zoneId);
        if (!NavalSupply.allows(control, pressure)) return 0.0;
        // Zone control is the available escort proxy. Apply recovery only after hard gates.
        return adjustConvoyEfficiency(civId, zoneId, baseRate, pressure, control);
    }

    public static String missionTag(int missionCode) {
        CompleteConfig399s15.ensureLoaded();
        if (missionCode == NavalRules.MISSION_SUPREMACY) {
            return "[巡]";
        } else if (missionCode == NavalRules.MISSION_RAID) {
            return "[破]";
        } else if (missionCode == NavalRules.MISSION_ESCORT) {
            return "[护]";
        }
        return "";
    }

    public static void drawBadgeOverlay(SpriteBatch batch, int x, int y, int width, int height,
            int civId, int province, NavalRules$Fleet fleet) {
        CompleteConfig399s15.ensureLoaded();
        if (!CompleteConfig399s15.navalOverhaulEnabled
                || !CompleteConfig399s15.navalUiBadgesEnabled || fleet == null) return;
        int zone = NavalRules.zoneOf(province);
        if (zone < 0) return;
        drawBadgeOverlay(batch, x, y, width, height,
                (float) NavalRules.supremacy(civId, zone), fleet.mission);
    }

    public static void drawBadgeOverlay(SpriteBatch oSB, int x, int y, int width, int height,
            float controlRatio, int missionCode) {
        CompleteConfig399s15.ensureLoaded();
        if (!CompleteConfig399s15.navalOverhaulEnabled
                || !CompleteConfig399s15.navalUiBadgesEnabled || oSB == null
                || width <= 0 || height < 4) return;
        int bottom = y + height;
        boolean marked = missionCode == NavalRules.MISSION_SUPREMACY
                || missionCode == NavalRules.MISSION_RAID || missionCode == NavalRules.MISSION_ESCORT;
        int marker = marked ? Math.min(6, Math.min(width, height)) : 0;
        int bar = marked ? Math.max(0, width - marker - 1) : width;
        int fill = Math.round(bar * Math.max(0f, Math.min(1f, controlRatio)));
        Color prev = oSB.getColor();
        float pr = prev.r, pg = prev.g, pb = prev.b, pa = prev.a;
        try {
            oSB.setColor(0.05f, 0.07f, 0.10f, 0.95f);
            ImageManager.getImage(Images.pix255_255_255).draw(oSB, x, bottom - 4, width, 4);
            if (fill > 0) {
                if (controlRatio >= 0.5f) {
                    oSB.setColor(0.20f, 0.90f, 0.42f, 1f);
                } else if (controlRatio >= 0.2f) {
                    oSB.setColor(1f, 0.72f, 0.10f, 1f);
                } else {
                    oSB.setColor(1f, 0.22f, 0.18f, 1f);
                }
                ImageManager.getImage(Images.pix255_255_255).draw(oSB, x, bottom - 3, fill, 3);
            }
            if (marked) {
                if (missionCode == NavalRules.MISSION_SUPREMACY) {
                    oSB.setColor(0f, 0.80f, 1f, 1f);
                } else if (missionCode == NavalRules.MISSION_RAID) {
                    oSB.setColor(0.92f, 0.22f, 0.03f, 1f);
                } else {
                    oSB.setColor(0f, 0.95f, 0.52f, 1f);
                }
                ImageManager.getImage(Images.pix255_255_255).draw(oSB,
                        x + width - marker, bottom - marker, marker, marker);
            }
        } finally {
            oSB.setColor(pr, pg, pb, pa);
        }
    }

    public static String enhanceFleetOwnLabel(String original, NavalRules$Fleet fleet) {
        CompleteConfig399s15.ensureLoaded();
        if (!CompleteConfig399s15.navalOverhaulEnabled
                || !CompleteConfig399s15.navalUiBadgesEnabled || fleet == null
                || fleet.ships == null) {
            return original;
        }
        long total = 0;
        for (int ships : fleet.ships) {
            total += Math.max(0, ships);
        }
        return label(original, total, fleet.mission, false);
    }

    public static String enhanceFleetOwnLabel(String original, NavalEngagement$FleetLine fleet) {
        CompleteConfig399s15.ensureLoaded();
        if (!CompleteConfig399s15.navalOverhaulEnabled
                || !CompleteConfig399s15.navalUiBadgesEnabled || fleet == null) {
            return original;
        }
        // The battle line records losses and pre-battle organization, not surviving ships.
        return label(original, fleet.sunk, fleet.orgBefore, true);
    }

    // Reuse unchanged panel text even when own supplies an equivalent new String.
    private static final String[] originals = new String[64];
    private static final String[] labels = new String[64];
    private static final long[] counts = new long[64];
    private static final int[] states = new int[64];
    private static final boolean[] battles = new boolean[64];
    private static int nextLabel;

    private static String label(String original, long count, int state, boolean battle) {
        String text = original == null ? "" : original;
        for (int i = 0; i < labels.length; i++) {
            if (counts[i] == count && states[i] == state && battles[i] == battle
                    && text.equals(originals[i])) {
                return labels[i];
            }
        }
        String result;
        if (battle) {
            result = text + " · 战前组织度 " + state + "% · 沉没 " + count + " 艘";
        } else {
            result = text + " · 现役 " + count + " 艘" + (state == 0 ? " · 无任务" : " · 执行任务中");
        }
        int slot = nextLabel;
        nextLabel = (slot + 1) % labels.length;
        originals[slot] = text;
        battles[slot] = battle;
        counts[slot] = count;
        states[slot] = state;
        labels[slot] = result;
        return result;
    }
}