package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;

/** Drafts go through the normal designer. No edits to saved templates or deployed units. */
final class Presets399s26 implements Runnable, OrderMenu$Pick {
    private static final String[] NAMES = {
        "守备步兵师", "加强步兵师", "炮兵步兵师", "摩托化师", "轻装甲师", "装甲突击师", "重步兵师"
    };
    private static final String[] OPTIONS = {
        "18宽  守备  9步 · 无支援", "21宽  加强  9步1炮 · 工兵",
        "20宽  火力  7步2炮 · 工兵、支援炮兵", "18宽  机动  9摩 · 侦察、后勤",
        "16宽  轻装甲  4坦4摩 · 工兵、后勤", "30宽  突击  8坦7摩 · 工兵、侦察、后勤",
        "30宽  重步兵  12步2炮 · 工兵、支援炮兵、后勤"
    };
    // Infantry, cavalry, artillery, motorized, armor. Company types use Designer398s.SUPPORT.
    private static final int[][] COUNTS = {
        {9,0,0,0,0}, {9,0,1,0,0}, {7,0,2,0,0}, {0,0,0,9,0},
        {0,0,0,4,4}, {0,0,0,7,8}, {12,0,2,0,0}
    };
    private static final int[][] COMPANIES = {
        {}, {0}, {0,2}, {1,4}, {0,4}, {0,1,4}, {0,2,4}
    };

    private final DivisionUi$Panel panel;
    private final int civ;

    private Presets399s26(DivisionUi$Panel panel) {
        this.panel = panel;
        civ = panel.c;
    }

    static void button(DivisionUi$Panel panel) {
        panel.button("从预设创建编制", new Presets399s26(panel));
    }

    public void run() {
        if (panel.kind != 1 || panel.c != civ) return;
        OrderMenu.show("选择编制预设\n可继续编辑，保存后生效",
                new ArrayList<String>(Arrays.asList(OPTIONS)), this, new Runnable() {
                    public void run() { choose(-1); }
                });
    }

    public void choose(int index) {
        if (panel.kind != 1 || panel.c != civ) return;
        if (index >= 0 && index < COUNTS.length) {
            DivisionModel$Template t = draft(panel.data(), index);
            if (t != null) {
                panel.working = t;
                panel.kind = 2;
            } else {
                panel.message = "无法分配编制编号";
            }
        }
        panel.rebuild();
    }

    // Only the temporary display array is reordered. Old saves with six active companies
    // retain all six until the player removes one. Type 5 (anti-tank) remains selectable.
    static void visible(int[] slots) {
        if (slots[5] < 0) return;
        for (int i = 0; i < 5; i++) {
            if (slots[i] >= 0) continue;
            slots[i] = slots[5];
            slots[5] = -1;
            break;
        }
    }

    // Earlier wide designs could consume the next native ID without reserving it.
    // Check only on allocation. The normal path neither writes nor allocates.
    static void skipTaken(DivisionModel$State state) {
        long next = state.sequence;
        if (next <= 0 || next == Long.MAX_VALUE || state.templates == null) return;
        for (int i = 0, n = state.templates.size(); i < n; i++) {
            Object item = state.templates.get(i);
            if (item instanceof DivisionModel$Template && ((DivisionModel$Template) item).id == next) {
                if (++next == Long.MAX_VALUE) throw new IllegalArgumentException("部队编号已达上限");
                i = -1; // Old catalogs can be in arbitrary order.
            }
        }
        if (next != state.sequence) state.sequence = next;
    }

    // Some older AI templates were assigned max(template IDs) + 1 independently
    // of State.next(). Reconcile the two counters only when making a new design.
    static long freeId(DivisionModel$State state) {
        long id = state.sequence;
        if (id <= 0) return 0;
        for (Object item : state.templates) {
            if (!(item instanceof DivisionModel$Template)) return 0;
            long taken = ((DivisionModel$Template) item).id;
            if (taken == Long.MAX_VALUE) return 0;
            if (taken >= id) id = taken + 1;
        }
        while (id < Long.MAX_VALUE && (state.garrisonTemplate348 == id
                || (state.refitOrders201 != null && state.refitOrders201.containsKey(Long.valueOf(id))))) id++;
        return id < Long.MAX_VALUE ? id : 0;
    }

    static DivisionModel$Template draft(DivisionModel$State state, int index) {
        DivisionModel$Template t = create(state, index);
        if (t == null) return null;
        HashSet<String> used = new HashSet<String>();
        for (Object item : state.templates) {
            String name = ((DivisionModel$Template) item).name;
            if (name != null) used.add(name.trim());
        }
        for (int suffix = 2; used.contains(t.name); suffix++) {
            t.name = NAMES[index] + " " + suffix;
        }
        return t;
    }

    private static DivisionModel$Template create(DivisionModel$State state, int index) {
        if (index < 0 || index >= COUNTS.length) return null;
        long id = freeId(state);
        if (id == 0) return null;
        DivisionModel$Template t = new DivisionModel$Template();
        t.id = id;
        t.name = NAMES[index];
        int pos = 0;
        for (int type = 0; type < COUNTS[index].length; type++) {
            int end = pos + COUNTS[index][type];
            Arrays.fill(t.line, pos, end, type);
            pos = end;
        }
        ArmyDesign398s.groupNew(t);
        int slot = 0;
        for (int company : COMPANIES[index]) t.setSupport(slot++, company);
        t.validate();
        state.sequence = id;
        state.next();
        return t;
    }

    // Called after country bounds checks. Read the owner directly,
    // since DivisionRuntime.state would create a missing country state.
    static boolean owns(int civ, DivisionModel$State state) {
        Civilization owner = CFG.game.getCiv(civ);
        return owner != null && owner.civGameData != null
                && owner.civGameData.divisionState == state && Ai318.ai(civ);
    }

    @SuppressWarnings("unchecked")
    static void appendWide(DivisionModel$State state, DivisionModel$Template wide) {
        if (state.templates.add(wide)) state.sequence = wide.id + 1;
    }

    private static final String FOOT = "AI·守备步兵师（18宽）";
    private static final String GUN = "AI·加强步兵师（21宽）";
    private static final String TANK = "AI·轻装甲师（16宽）";

    static boolean disabled(DivisionModel$Template t) {
        if (t == null) return false;
        if (TANK.equals(t.name)) return !CompleteConfig399s15.aiForceAndProdEnabled
                || !CompleteConfig399s15.armorTemplateEnabled;
        return (FOOT.equals(t.name) || GUN.equals(t.name))
                && (!CompleteConfig399s15.aiForceAndProdEnabled || !CompleteConfig399s15.infArtyTemplateEnabled);
    }

    // Ignore differences in row order and support companies, including the scenario's
    // existing 4 armor + 4 motorized design. Never normalize or validate the original.
    private static boolean matches(int[] line, int[] counts) {
        for (int type = 0; type < counts.length; type++) {
            int n = 0;
            for (int battalion : line) if (battalion == type) n++;
            if (n != counts[type]) return false;
        }
        return true;
    }

    @SuppressWarnings("unchecked")
    private static void add(DivisionModel$State state, int index, String name) {
        // Leave room for both wide upgrades and the legacy infantry fallback.
        if (state.templates.size() >= 32 - 3) return;
        boolean seed = false;
        for (Object item : state.templates) {
            if (!(item instanceof DivisionModel$Template)) return;
            DivisionModel$Template t = (DivisionModel$Template) item;
            if (name.equals(t.name)) return;
            if (t.legacyMen > 0 || t.line == null || t.line.length != 25
                    || t.support == null || t.support.length != 5) continue;
            if (matches(t.line, COUNTS[index])) return;
            if (!seed) {
                double width = CombatWidth.template(t);
                seed = width > 0 && width < 30;
            }
        }
        if (!seed) return;
        DivisionModel$Template t = create(state, index);
        if (t == null) return;
        t.name = name;
        state.templates.add(t);
    }

    static void infantry(DivisionModel$State state, double mil) {
        if (!CompleteConfig399s15.infArtyTemplateEnabled || !(mil >= 1)) return;
        add(state, 0, FOOT);
        if (mil >= CompleteConfig399s15.infArtyMinMilFactories) add(state, 1, GUN);
    }

    // Reached only after the native industry, year and force-size checks.
    static void armor(DivisionModel$State state) {
        add(state, 4, TANK);
    }
}
