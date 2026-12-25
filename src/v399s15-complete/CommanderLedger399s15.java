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
    private static boolean open, dirty;
    private static int activeTab, page, leadA, leadB;
    private static final int[] pressed = new int[16];
    private static final String[] tabs = {"战局总览","战损详情","将领特质"};
    private static final String[] filters = {"陆战","海战"};
    private static int lossFilter;
    private static final String[] labels = {"陆军阵亡人力","装甲/火炮损毁","海军沉舰总数","海军舰体损伤","重创脱离数"};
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
        dirty = true;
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
        dirty = true;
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
            int firstA = -1, firstB = -1;
            HashSet<Integer> attack = new HashSet<Integer>();
            HashSet<Integer> defend = new HashSet<Integer>();
            for (int i = 0; i < war.getAggressorsSize(); i++) {
                WarCiv_GameData member = war.getAggressorID(i);
                if (member != null && member.getCivID() >= 0) {
                    if (attack.isEmpty()) firstA = member.getCivID();
                    attack.add(member.getCivID());
                }
            }
            for (int i = 0; i < war.getDefendersSize(); i++) {
                WarCiv_GameData member = war.getDefenderID(i);
                if (member != null && member.getCivID() >= 0) {
                    if (defend.isEmpty()) firstB = member.getCivID();
                    defend.add(member.getCivID());
                }
            }
            if (attack.isEmpty() || defend.isEmpty() || !ready(true)) return;
            attackers.clear();
            defenders.clear();
            attackers.addAll(attack);
            defenders.addAll(defend);
            Arrays.fill(closeOnRelease, false);
            leadA = firstA;
            leadB = firstB;
            resetView();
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
        leadA = civA;
        leadB = civB;
        resetView();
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
                || (x >= left + w - step - 8 && x < left + w - 8 && y >= top + 6 && y < top + step + 6);
    }

    public static boolean interceptDown(int x, int y, int pointer) {
        if (!isLedgerOpen()) return false;
        if (pointer >= 0 && pointer < capturedPointers.length) {
            pressed[pointer] = hit(x, y);
            capturedPointers[pointer] = true;
            closeOnRelease[pointer] = isCloseArea(x, y);
        }
        return true;
    }

    public static boolean interceptMove(int x, int y, int pointer) {
        boolean visible = isLedgerOpen();
        if (!isCaptured(pointer)) return visible;
        if (!isCloseArea(x, y)) closeOnRelease[pointer] = false;
        if (pressed[pointer] != hit(x, y)) pressed[pointer] = -1;
        return true;
    }

    public static boolean interceptUp(int x, int y, int pointer) {
        boolean visible = isLedgerOpen();
        if (!isCaptured(pointer)) return visible;
        int action = pressed[pointer];
        if (visible && action >= 0 && action == hit(x, y)) {
            if (action < tabs.length) {
                activeTab = action;
                page = 0;
            } else if (action < tabs.length + filters.length) {
                lossFilter = action - tabs.length;
            } else page = (page + 1) % ((cards.size() + 4) / 5);
        }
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

    private static final Color STEEL = CompleteConfig399s15.deepSteel,
            BAND = CompleteConfig399s15.gunmetalSteel, BRASS = CompleteConfig399s15.matteBrass,
            GOLD = CompleteConfig399s15.paleGold, INK = CompleteConfig399s15.ivoryText;

    private static void resetView() {
        dirty = true;
        activeTab = page = lossFilter = 0;
        Arrays.fill(pressed, -1);
    }

    private static int hit(int x, int y) {
        if (!CompleteConfig399s15.ledgerEnhancedUi) return -1;
        int w = width(), s = rowHeight(), u = x - (CFG.GAME_WIDTH - w) / 2 - 8;
        int v = y - (CFG.GAME_HEIGHT - 15 * s) / 2;
        if (u < 0 || u >= w - 16) return -1;
        if (v >= s + 8 && v < 2 * s + 8) return segment(u, w - 16, tabs.length);
        if (activeTab == 1 && v >= 2 * s + 8 && v < 3 * s + 8) {
            int index = segment(u, w - 16, filters.length);
            return index < 0 ? -1 : tabs.length + index;
        }
        return activeTab == 2 && cards.size() > 5 && v >= 13 * s && v < 14 * s
                ? tabs.length + filters.length : -1;
    }

    private static int segment(int u, int width, int count) {
        int index = ((u + 1) * count - 1) / width;
        return u < width * (index + 1) / count - 2 ? index : -1;
    }

    private static void drawChoices(SpriteBatch b, String[] choices, int selected,
                                    int left, int top, int width, int s) {
        for (int i = 0; i < choices.length; i++) {
            int offset = width * i / choices.length;
            int x = left + offset, size = width * (i + 1) / choices.length - offset - 2;
            rect(b,x,top,size,s,i == selected ? GOLD : BRASS);
            if (i != selected) rect(b,x+1,top+1,size-2,s-2,STEEL);
            text(b,choices[i],x+(size-choices[i].length()*CFG.TEXT_HEIGHT)/2,
                    top+s/4,i == selected ? STEEL : BRASS);
        }
    }

    private static void rect(SpriteBatch batch, int x, int y, int w, int h, Color color) {
        Image pixel = ImageManager.getImage(Images.pix255_255_255);
        if (pixel == null) return;
        batch.setColor(color);
        pixel.draw(batch, x, y, w, h);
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

    private static final String[][] cachedSummary = new String[2][6];
    private static final Image[] flags = new Image[2];
    private static final String[][] recent = new String[3][9];
    private static final ArrayList<String> cards = new ArrayList<String>();
    private static final ArrayList<Integer> scores = new ArrayList<Integer>();

    private static void column(int n, int id, HashSet<Integer> side) {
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
        String[] a = cachedSummary[n];
        a[0] = "国家" + id;
        flags[n] = null;
        if (id >= 0 && id < CFG.game.getCivsSize() && CFG.game.getCiv(id) != null) {
            a[0] = CFG.game.getCiv(id).getCivName();
            flags[n] = CFG.game.getCiv(id).getFlag();
        }
        a[1] = Long.toString(row.men);
        a[2] = amount(row.equipment);
        a[3] = Long.toString(row.sunk);
        a[4] = amount(row.hull);
        a[5] = Long.toString(row.detached);
    }

    private static void refresh() {
        int player = -1;
        try {
            if (CFG.game.getPlayer(CFG.PLAYER_TURNID) != null) player = CFG.game.getPlayer(CFG.PLAYER_TURNID).getCivID();
        } catch (IndexOutOfBoundsException ignored) { }
        boolean reverse = defenders.contains(player);
        column(0, reverse || attackers.contains(player) ? player : leadA, reverse ? defenders : attackers);
        column(1, reverse ? leadA : leadB, reverse ? attackers : defenders);
        for (int t = 0; t < 3; t++) {
            Arrays.fill(recent[t], null);
            int k = 0;
            for (int p = 2; p > 0; p--) {
                for (CommanderLedger399s15$Entry e : logs) {
                    if (k == 9) break;
                    if (e.priority(attackers, defenders) == p &&
                            (t == 0 || e.text.startsWith(t == 1 ? "陆战" : "海战"))) recent[t][k++] = e.text;
                }
            }
        }
        cards.clear();
        scores.clear();
        for (String key : experience.keySet()) {
            int[] xp = experience.get(key);
            int best = 0;
            for (int i = 1; i < 5; i++) if (xp[i] > xp[best]) best = i;
            int pos = scores.size();
            while (pos > 0 && scores.get(pos - 1) < xp[best]) pos--;
            scores.add(pos, xp[best]);
            cards.add(pos, key + "    " + TRAITS[best] + "    XP " + xp[best] + "/" + CompleteConfig399s15.traitUnlockBattles);
        }
        dirty = false;
    }

    public static void drawLedgerOverlay(SpriteBatch b) {
        if (!isLedgerOpen() || b == null) return;
        if (dirty) refresh();
        Color c = b.getColor();
        float r = c.r, g = c.g, blue = c.b, a = c.a;
        boolean enhanced = CompleteConfig399s15.ledgerEnhancedUi;
        int w = width(), s = rowHeight(), h = 15*s;
        boolean details = enhanced && activeTab == 1;
        boolean traits = enhanced && activeTab == 2;
        int t = details ? lossFilter + 1 : 0;
        int x = (CFG.GAME_WIDTH-w)/2, y = (CFG.GAME_HEIGHT-h)/2;
        int l = x+8, d = w-16, pad = s/4;
        try {
            rect(b,x,y,w,h,enhanced ? BAND : STEEL);
            rect(b,l,y+6,d,s,STEEL);
            text(b,"最高统帅部 · 陆海战损总账",l+pad,y+6+pad,GOLD);
            rect(b,l+d-s,y+6,s,s,BRASS);
            rect(b,l+d-s+1,y+7,s-2,s-2,STEEL);
            text(b,"×",l+d-s+s/3,y+6+pad,GOLD);
            if (enhanced) drawChoices(b,tabs,activeTab,l,y+s+8,d,s);
            if (details) drawChoices(b,filters,lossFilter,l,y+2*s+8,d,s);
            if (!traits) {
                int line = details ? 4 : 3;
                int v = y+line++*s;
                for (int i = 0; i < 2; i++) {
                    int u = l+i*d*7/10;
                    b.setColor(Color.WHITE);
                    if (flags[i] != null) flags[i].draw(b,u,v,s,s*2/3);
                    text(b,cachedSummary[i][0],u+s+6,v,INK);
                }
                for (int i = t == 2 ? 2 : 0; i < (t == 1 ? 2 : 5); i++) {
                    v = y+line*s;
                    rect(b,l,v,d,s,(line++&1)==0 ? STEEL : BAND);
                    text(b,labels[i],l+pad,v+pad,INK);
                    text(b,cachedSummary[0][i+1],l+d*2/5,v+pad,GOLD);
                    text(b,cachedSummary[1][i+1],l+d*7/10,v+pad,INK);
                }
                text(b,"近期关键战役",l+pad,y+line++*s+pad,GOLD);
                for (int i = 0; line < (enhanced ? 15 : 11) && recent[t][i] != null; i++)
                    text(b,recent[t][i],l+pad,y+line++*s+pad,INK);
            }
            if (!enhanced || traits) {
                int start = traits ? page*5 : 0, v = y+(traits ? 3 : 11)*s;
                if (cards.isEmpty()) text(b,"暂无将领记录",l+pad,v,INK);
                for (int i = start; i < cards.size() && i < start+(traits ? 5 : 2); i++, v += 2*s) {
                    rect(b,l,v,d,2*s-pad,STEEL);
                    text(b,cards.get(i),l+pad,v+pad,INK);
                    int len = d-2*pad;
                    rect(b,l+pad,v+s+pad,len,pad,BAND);
                    int fill = (int)(len*Math.min(1.0,scores.get(i)/(double)Math.max(1,CompleteConfig399s15.traitUnlockBattles)));
                    if (fill > 0) rect(b,l+pad,v+s+pad,fill,pad,BRASS);
                }
                if (traits && cards.size() > 5) text(b,"下一页 ›",l+pad,y+13*s+pad,GOLD);
            }
        } finally {
            b.setColor(r,g,blue,a);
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
