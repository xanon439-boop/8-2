package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.lang.ref.WeakReference;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.ArrayList;
import java.util.Arrays;

public final class CommanderLedger399s15 {
    private CommanderLedger399s15() {}

    private static WeakReference<Game> owner;
    private static final String[] TRAITS = {"山地", "装甲", "攻坚", "阵地", "后勤"};
    // First five slots count battles, then the turn and its credited trait mask.
    private static final HashMap<String, int[]> experience = new HashMap<String, int[]>();
    private static final HashMap<Integer, CommanderLedger399s15$Losses> totals =
            new HashMap<Integer, CommanderLedger399s15$Losses>();
    private static final HashSet<Object> engagements = new HashSet<Object>();
    private static final ArrayList<WeakReference<NavalEngagement$Report>> anonymous =
            new ArrayList<WeakReference<NavalEngagement$Report>>();
    private static final ArrayDeque<CommanderLedger399s15$Entry> logs =
            new ArrayDeque<CommanderLedger399s15$Entry>();
    private static boolean open;
    private static final boolean[] capturedPointers = new boolean[16];
    private static final boolean[] closeOnRelease = new boolean[capturedPointers.length];
    private static final HashSet<Integer> attackers = new HashSet<Integer>();
    private static final HashSet<Integer> defenders = new HashSet<Integer>();

    public static boolean isLedgerEnabled() {
        CompleteConfig399s15.ensureLoaded();
        return CompleteConfig399s15.enabled && CompleteConfig399s15.warLedgerEnabled;
    }

    private static boolean ready(boolean ledger) {
        CompleteConfig399s15.ensureLoaded();
        Game game = CFG.game;
        if (owner == null ? game != null : game == null || owner.get() != game) {
            owner = game == null ? null : new WeakReference<Game>(game);
            experience.clear();
            totals.clear();
            engagements.clear();
            anonymous.clear();
            logs.clear();
            open = false;
            attackers.clear();
            defenders.clear();
            Arrays.fill(capturedPointers, false);
            Arrays.fill(closeOnRelease, false);
        }
        boolean enabled = game != null && CompleteConfig399s15.enabled;
        if (open && (!enabled || !CompleteConfig399s15.warLedgerEnabled)) {
            open = false;
            Arrays.fill(closeOnRelease, false);
        }
        return enabled && (ledger ? CompleteConfig399s15.warLedgerEnabled
                                  : CompleteConfig399s15.commanderTraitsEnabled);
    }

    private static String key(int civId, String generalKey) {
        if (!ready(false) || generalKey == null || generalKey.trim().isEmpty()) return null;
        return civId + ":" + generalKey;
    }

    private static int context(int provinceId, boolean attacking, boolean hasArmor) {
        int mask = (attacking ? 4 : 8) | 16;
        if (hasArmor) mask |= 2;
        if (provinceId >= 0 && roughTerrain(provinceId)) mask |= 1;
        return mask;
    }

    public static void recordCommanderCombat(int civId, String generalKey, boolean attacking) {
        recordCommanderCombat(civId, generalKey, -1, attacking, false);
    }

    public static void recordCommanderCombat(int civId, String generalKey, DivisionModel$Division d,
                                             boolean attacking) {
        recordCommanderCombat(civId, generalKey, d == null ? -1 : d.province, attacking,
                d != null && d.template != null && d.template.armorShare() > 0.20);
    }

    public static void recordCommanderCombat(int civId, String generalKey, int provinceId,
                                             boolean attacking, boolean hasArmor) {
        String id = key(civId, generalKey);
        if (id == null) return;
        int[] counts = experience.get(id);
        if (counts == null) {
            counts = new int[7];
            experience.put(id, counts);
        }
        int turn = Game_Calendar.currentTurn();
        if (counts[5] != turn) {
            counts[5] = turn;
            counts[6] = 0;
        }
        int fresh = context(provinceId, attacking, hasArmor) & ~counts[6];
        for (int i = 0; i < TRAITS.length; i++) {
            if ((fresh & (1 << i)) != 0) counts[i]++;
        }
        counts[6] |= fresh;
    }

    private static int unlocked(int civId, String generalKey) {
        String id = key(civId, generalKey);
        int[] counts = id == null ? null : experience.get(id);
        int mask = 0;
        if (counts != null) {
            for (int i = 0; i < TRAITS.length; i++) {
                if (counts[i] >= CompleteConfig399s15.traitUnlockBattles) mask |= 1 << i;
            }
        }
        return mask;
    }

    public static double commanderTraitBonus(int civId, String generalKey, boolean attacking) {
        return commanderTraitBonus(civId, generalKey, -1, attacking, false);
    }

    public static double commanderTraitBonus(int civId, String generalKey, DivisionModel$Division d,
                                             boolean attacking) {
        return commanderTraitBonus(civId, generalKey, d == null ? -1 : d.province, attacking,
                d != null && d.template != null && d.template.armorShare() > 0.20);
    }

    public static double commanderTraitBonus(int civId, String generalKey, int provinceId,
                                             boolean attacking, boolean hasArmor) {
        int mask = unlocked(civId, generalKey);
        if (mask == 0) return 0.0;
        int n = Integer.bitCount(mask & context(provinceId, attacking, hasArmor));
        return Math.min(n * 0.025, CompleteConfig399s15.traitMaxTotalBonus);
    }

    public static String commanderTraitsSummary(int civId, String generalKey) {
        int mask = unlocked(civId, generalKey);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < TRAITS.length; i++) {
            if ((mask & (1 << i)) == 0) continue;
            if (out.length() > 0) out.append('·');
            out.append(TRAITS[i]);
        }
        return out.toString();
    }

    private static CommanderLedger399s15$Losses losses(int civ) {
        CommanderLedger399s15$Losses result = totals.get(civ);
        if (result == null) {
            result = new CommanderLedger399s15$Losses();
            totals.put(civ, result);
        }
        return result;
    }

    private static void log(String entry, Integer... participants) {
        logs.addFirst(new CommanderLedger399s15$Entry(entry, participants));
        while (logs.size() > CompleteConfig399s15.warLedgerMaxLogs) logs.removeLast();
    }

    public static void recordLandCasualties(int victimCiv, DivisionCombat$Force force) {
        if (force == null) return;
        double eqLost = (force.d != null && force.initialGear > force.d.gear)
                ? (force.initialGear - force.d.gear) : 0.0;
        boolean hasTemplate = force.d != null && force.d.template != null;
        double armorShare = hasTemplate ? force.d.template.armorShare() : 0.0;
        double artyShare = hasTemplate ? force.d.template.share(2) : 0.0;
        double heavyShare = Math.min(1.0, Math.max(0.0, armorShare + artyShare));
        double heavyLost = eqLost > 0 && heavyShare > 0 ? eqLost * heavyShare : 0.0;
        recordLandCasualties(victimCiv, -1, force.lost, heavyLost, heavyLost > 0);
    }

    public static void recordLandCasualties(int victimCiv, int enemyCiv, int menLost,
                                            double equipLost, boolean isArmorOrArty) {
        if (!ready(true) || (menLost <= 0 && equipLost <= 0)) return;
        CommanderLedger399s15$Losses row = losses(victimCiv);
        row.men += Math.max(0, menLost);
        if (isArmorOrArty && equipLost > 0) row.equipment += equipLost;
        if (menLost >= 500) {
            String opponent = enemyCiv < 0 ? "" : " 对 国家" + enemyCiv;
            log("陆战｜国家" + victimCiv + opponent + "｜阵亡" + menLost, victimCiv, enemyCiv);
        }
    }

    public static void openWarLedgerForActiveWar() {
        Game game = CFG.game;
        int id = Menu_InGame_WarDetails.WAR_ID;
        if (game == null || id < 0) return;
        try {
            War_GameData war = game.getWar(id);
            if (war == null) return;
            HashSet<Integer> attack = new HashSet<Integer>();
            HashSet<Integer> defend = new HashSet<Integer>();
            for (int i = 0; i < war.getAggressorsSize(); i++) {
                WarCiv_GameData member = war.getAggressorID(i);
                if (member != null && member.getCivID() >= 0) attack.add(member.getCivID());
            }
            for (int i = 0; i < war.getDefendersSize(); i++) {
                WarCiv_GameData member = war.getDefenderID(i);
                if (member != null && member.getCivID() >= 0) defend.add(member.getCivID());
            }
            if (attack.isEmpty() || defend.isEmpty() || !ready(true)) return;
            attackers.clear();
            defenders.clear();
            attackers.addAll(attack);
            defenders.addAll(defend);
            Arrays.fill(closeOnRelease, false);
            open = true;
        } catch (IndexOutOfBoundsException missing) {
            // The war or one of its sides disappeared while the menu was open.
        }
    }

    public static void toggleLedger(int civA, int civB) {
        if (!ready(true)) return;
        attackers.clear();
        defenders.clear();
        attackers.add(civA);
        defenders.add(civB);
        Arrays.fill(closeOnRelease, false);
        open = !open;
    }

    public static void closeLedger() {
        ready(true);
        Arrays.fill(closeOnRelease, false);
        open = false;
    }

    public static boolean isLedgerOpen() {
        return ready(true) && open;
    }

    public static boolean handleBackKey() {
        if (!isLedgerOpen()) return false;
        closeLedger();
        return true;
    }

    private static boolean isCloseArea(int x, int y) {
        int w = width(), step = rowHeight(), h = 15 * step;
        int left = (CFG.GAME_WIDTH - w) / 2, top = (CFG.GAME_HEIGHT - h) / 2;
        return x < left || x >= left + w || y < top || y >= top + h
                || (x >= left + w * 4 / 5 && y < top + step);
    }

    public static boolean interceptDown(int x, int y, int pointer) {
        if (!isLedgerOpen()) return false;
        if (pointer >= 0 && pointer < capturedPointers.length) {
            capturedPointers[pointer] = true;
            closeOnRelease[pointer] = isCloseArea(x, y);
        }
        return true;
    }

    public static boolean interceptMove(int x, int y, int pointer) {
        boolean visible = isLedgerOpen();
        if (!isCaptured(pointer)) return visible;
        closeOnRelease[pointer] = false;
        return true;
    }

    public static boolean interceptUp(int x, int y, int pointer) {
        boolean visible = isLedgerOpen();
        if (!isCaptured(pointer)) return visible;
        boolean close = visible && closeOnRelease[pointer] && isCloseArea(x, y);
        capturedPointers[pointer] = false;
        closeOnRelease[pointer] = false;
        if (close) closeLedger();
        return true;
    }

    public static boolean interceptCancel(int pointer) {
        boolean visible = isLedgerOpen();
        if (!isCaptured(pointer)) return visible;
        capturedPointers[pointer] = false;
        closeOnRelease[pointer] = false;
        return true;
    }

    private static boolean isCaptured(int pointer) {
        return pointer >= 0 && pointer < capturedPointers.length && capturedPointers[pointer];
    }

    private static long shipCount(boolean flag) {
        return flag ? 1L : 0L;
    }

    private static long shipCount(long count) {
        return Math.max(0L, count);
    }

    public static void recordNavalReport(NavalEngagement$Report report) {
        if (!ready(true) || report == null || report.lines == null) return;
        Object id = report.engagementKey;
        boolean keyed = id != null && !id.toString().trim().isEmpty();
        if (keyed) {
            if (engagements.contains(id)) return;
        } else {
            for (int i = anonymous.size() - 1; i >= 0; i--) {
                NavalEngagement$Report previous = anonymous.get(i).get();
                if (previous == report) return;
                if (previous == null) anonymous.remove(i);
            }
        }

        long sunk = 0, detached = 0;
        double hull = 0;
        HashMap<Integer, CommanderLedger399s15$Losses> pending =
                new HashMap<Integer, CommanderLedger399s15$Losses>();
        for (Object entry : report.lines) {
            if (!(entry instanceof NavalEngagement$FleetLine)) continue;
            NavalEngagement$FleetLine line = (NavalEngagement$FleetLine) entry;
            int civ = line.civ;
            long s = shipCount(line.sunk), d = shipCount(line.detached386);
            double h = Math.max(0.0, line.hullLoss);
            CommanderLedger399s15$Losses row = pending.get(civ);
            if (row == null) {
                row = new CommanderLedger399s15$Losses();
                pending.put(civ, row);
            }
            row.sunk += s;
            row.hull += h;
            row.detached += d;
            sunk += s;
            hull += h;
            detached += d;
        }
        if (sunk == 0 && hull == 0 && detached == 0) return;
        if (keyed) engagements.add(id);
        else anonymous.add(new WeakReference<NavalEngagement$Report>(report));
        for (Integer civ : pending.keySet()) {
            CommanderLedger399s15$Losses row = losses(civ), delta = pending.get(civ);
            row.sunk += delta.sunk;
            row.hull += delta.hull;
            row.detached += delta.detached;
        }
        log("海战｜沉舰" + sunk + "·体损" + amount(hull) + "·脱离" + detached,
                pending.keySet().toArray(new Integer[pending.size()]));
    }

    private static boolean roughTerrain(int provinceId) {
        try {
            if (CFG.game.getProvince(provinceId) == null || CFG.terrainTypesManager == null) return false;
            int type = CFG.game.getProvince(provinceId).getTerrainTypeID();
            if (type < 0 || type >= CFG.terrainTypesManager.getTerrainsSize()) return false;
            String name = String.valueOf(CFG.terrainTypesManager.getName(type))
                    .toLowerCase(java.util.Locale.ROOT);
            return name.contains("mountain") || name.contains("hill") || name.contains("forest")
                    || name.contains("山地") || name.contains("丘陵") || name.contains("森林");
        } catch (IndexOutOfBoundsException invalidProvince) {
            return false;
        }
    }

    private static void text(SpriteBatch batch, String label, int x, int y, Color color) {
        batch.setColor(Color.WHITE);
        CFG.drawText(batch, label, x, y, color);
    }

    private static final Color STEEL = new Color(0.075f, 0.118f, 0.164f, 0.99f);
    private static final Color BAND = new Color(0.13f, 0.19f, 0.24f, 1f);
    private static final Color BRASS = new Color(0.76f, 0.61f, 0.35f, 1f);
    private static final Color GOLD = new Color(0.94f, 0.82f, 0.56f, 1f);
    private static final Color INK = new Color(0.87f, 0.90f, 0.92f, 1f);

    private static void rect(SpriteBatch batch, int x, int y, int w, int h, Color color) {
        batch.setColor(color);
        ImageManager.getImage(Images.pix255_255_255).draw(batch, x, y, w, h);
    }

    private static int width() {
        return Math.min(820, CFG.GAME_WIDTH * 94 / 100);
    }

    private static int rowHeight() {
        return Math.min(40, CFG.GAME_HEIGHT * 94 / 1500);
    }

    private static String amount(double value) {
        return value == Math.rint(value) ? Long.toString((long) value)
                : Double.toString(Math.round(value * 100.0) / 100.0);
    }

    private static void column(SpriteBatch batch, String label, HashSet<Integer> side,
                               int x, int y, int step) {
        CommanderLedger399s15$Losses row = new CommanderLedger399s15$Losses();
        for (Integer civ : side) {
            CommanderLedger399s15$Losses part = totals.get(civ);
            if (part == null) continue;
            row.men += part.men;
            row.equipment += part.equipment;
            row.sunk += part.sunk;
            row.hull += part.hull;
            row.detached += part.detached;
        }
        text(batch, label + "（" + side.size() + "国）", x, y, GOLD);
        text(batch, Long.toString(row.men), x, y + step, INK);
        text(batch, amount(row.equipment), x, y + step * 2, INK);
        text(batch, Long.toString(row.sunk), x, y + step * 3, INK);
        text(batch, amount(row.hull), x, y + step * 4, INK);
        text(batch, Long.toString(row.detached), x, y + step * 5, INK);
    }

    public static void drawLedgerOverlay(SpriteBatch oSB) {
        if (!isLedgerOpen() || oSB == null) return;
        Color prev = oSB.getColor();
        float pr = prev.r, pg = prev.g, pb = prev.b, pa = prev.a;
        int w = width(), step = rowHeight(), h = 15 * step;
        int x = (CFG.GAME_WIDTH - w) / 2, y = (CFG.GAME_HEIGHT - h) / 2;
        int left = x + w / 30, top = y + step / 4;
        try {
            rect(oSB, x, y, w, h, BRASS);
            rect(oSB, x + 1, y + 1, w - 2, h - 2, STEEL);
            for (int i = 0; i <= 6; i += 2) {
                rect(oSB, x + 1, y + i * step + 1, w - 2, step - 1, BAND);
            }
            rect(oSB, x + 1, y + step, w - 2, 1, BRASS);
            rect(oSB, x + 1, y + step * 7, w - 2, 1, BRASS);
            text(oSB, "最高统帅部 · 陆海战损总账", left, top, GOLD);
            text(oSB, "[关闭]", x + w * 4 / 5, top, GOLD);
            text(oSB, "本局参战阵营累计战损", left, top + step, GOLD);
            text(oSB, "陆军阵亡人力", left, top + step * 2, INK);
            text(oSB, "装甲/火炮损毁", left, top + step * 3, INK);
            text(oSB, "海军沉舰总数", left, top + step * 4, INK);
            text(oSB, "海军舰体损伤", left, top + step * 5, INK);
            text(oSB, "重创脱离数", left, top + step * 6, INK);
            column(oSB, "攻方", attackers, x + w * 2 / 5, top + step, step);
            column(oSB, "守方", defenders, x + w * 7 / 10, top + step, step);
            text(oSB, "近期关键战役", left, top + step * 7, GOLD);
            int line = 8;
            for (int priority = 2; priority >= 1 && line < 14; priority--) {
                for (CommanderLedger399s15$Entry entry : logs) {
                    if (entry.priority(attackers, defenders) != priority) continue;
                    text(oSB, entry.text, left, top + step * line, INK);
                    if (++line == 14) break;
                }
            }
            if (line == 8) text(oSB, "暂无本次战争相关战役日志", left, top + step * 8, INK);
        } finally {
            oSB.setColor(pr, pg, pb, pa);
        }
    }
}

final class CommanderLedger399s15$Entry {
    final String text;
    final Integer[] participants;

    CommanderLedger399s15$Entry(String text, Integer[] participants) {
        this.text = text;
        this.participants = participants;
    }

    int priority(HashSet<Integer> attackers, HashSet<Integer> defenders) {
        boolean attack = false, defend = false;
        for (Integer civ : participants) {
            attack |= attackers.contains(civ);
            defend |= defenders.contains(civ);
        }
        return (attack ? 1 : 0) + (defend ? 1 : 0);
    }
}

final class CommanderLedger399s15$Losses {
    long men, sunk, detached;
    double equipment, hull;
}
