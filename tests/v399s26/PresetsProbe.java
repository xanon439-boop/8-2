package age.of.civilizations2.jakowski.lukasz;

import age.of.civilizations2.jakowski.lukasz.DivisionModel.*;
import static age.of.civilizations2.jakowski.lukasz.RefitProbe.*;
import java.io.*;
import java.util.Arrays;
import java.util.HashMap;

@SuppressWarnings("unchecked")
public final class PresetsProbe {
    static double factories = 40;
    static boolean current;

    private static void grouped(Template t) {
        for (int col = 0; col < 5; col++) {
            int group = -1;
            for (int i = col; i < 25; i += 5) {
                if (t.line[i] < 0) continue;
                int actual = Designer398s.group(t.line[i]);
                assert group < 0 || group == actual : t.name + " mixed column " + col;
                group = actual;
            }
        }
    }

    private static void drafts() {
        int[] widths = {18, 21, 20, 18, 16, 30, 30};
        int[][] counts = {{9,0,0,0,0}, {9,0,1,0,0}, {7,0,2,0,0}, {0,0,0,9,0},
                          {0,0,0,4,4}, {0,0,0,7,8}, {12,0,2,0,0}};
        int[][] support = {{}, {0}, {0,2}, {1,4}, {0,4}, {0,1,4}, {0,2,4}};
        reset(false);
        Template old = get(0);
        old.id = 200;
        state.garrisonTemplate348 = 201;
        FormationRefit.setOrders(state, new HashMap<>());
        FormationRefit.orders(state).put(202L, new FormationRefit.Batch(old, 1));
        assert Presets399s26.draft(state, -1) == null && Presets399s26.draft(state, 7) == null;
        assert state.sequence == 100;
        for (int i = 0; i < widths.length; i++) {
            Template t = Presets399s26.draft(state, i);
            assert t.id == 203 + i && state.sequence == t.id + 1;
            assert state.templates.size() == 3 && get(0) == old && old.id == 200;
            t.validateEditedName(null);
            t.validate();
            grouped(t);
            assert CombatWidth.template(t) == widths[i] : t.name;
            for (int k = 0; k < 5; k++) assert count(t, k) == counts[i][k] : t.name;
            int[] slots = t.supportSlots();
            for (int k = 0; k < 6; k++)
                assert slots[k] == (k < support[i].length ? support[i][k] : -1) : t.name;
            t.line[0] = -1;
            assert Presets399s26.draft(new State(), i).line[0] >= 0;
        }
        old.id = Long.MAX_VALUE;
        long before = state.sequence;
        assert Presets399s26.draft(state, 0) == null && state.sequence == before;
    }

    private static void draftNames() {
        State catalog = new State();
        Template first = Presets399s26.draft(catalog, 1);
        assert first.name.equals("加强步兵师");
        catalog.templates.add(first);
        Template second = Presets399s26.draft(catalog, 1);
        assert second.name.equals("加强步兵师 2");
        catalog.templates.add(second);
        Template third = Presets399s26.draft(catalog, 1);
        assert third.name.equals("加强步兵师 3");
        catalog.templates.add(third);
        second.name = "自定义师";
        Template replacement = Presets399s26.draft(catalog, 1);
        replacement.validateEditedName(null);
        assert replacement.name.equals("加强步兵师 2");
        assert catalog.templates.size() == 3 && first.name.equals("加强步兵师");
        assert second.name.equals("自定义师") && third.name.equals("加强步兵师 3");
    }

    private static void legacyIds() {
        reset(false);
        get(0).id = 4;
        get(1).id = 3;
        get(2).id = 6;
        state.sequence = 3;
        assert state.next() == 5 && state.next() == 7 && state.sequence == 8;
        for (long invalid : new long[]{0, Long.MAX_VALUE}) {
            state.sequence = invalid;
            try {
                state.next();
                throw new AssertionError("accepted sequence " + invalid);
            } catch (IllegalArgumentException expected) {
                assert state.sequence == invalid;
            }
        }
    }

    // Serialize with the actual s25 classes. Preserve both a hidden company and a
    // six-company design, even after s26 projects the first onto the visible grid.
    private static void save(String mode, String path) throws Exception {
        State saved;
        if ("25".equals(mode)) {
            reset(false);
            saved = state;
            saved.templates.clear();
            Template hidden = make("Hidden", 8, 0);
            hidden.setSupport(5, 5);
            saved.templates.add(hidden);
            Template full = make("Full", 8, 0);
            for (int i = 0; i < 5; i++) full.setSupport(i, i);
            Ai310.add(full, 5);
            saved.templates.add(full);
            add(full);
        } else {
            try (ObjectInputStream in = new ObjectInputStream(new FileInputStream(path))) {
                saved = (State) in.readObject();
            }
        }
        Template hidden = (Template) saved.templates.get(0);
        Template full = (Template) saved.templates.get(1);
        assert hidden.supportSlots()[current ? 0 : 5] == 5;
        assert hidden.supportOrder[5] == 5;
        assert Arrays.equals(full.supportSlots(), new int[]{0,1,2,3,4,5});
        assert Arrays.equals(saved.divisions.get(0).template.supportSlots(), full.supportSlots());
        if ("readback".equals(mode)) {
            assert CombatWidth.template((Template) saved.templates.get(2)) == 21;
            return;
        }
        if (current) {
            Template copy = full.copy();
            copy.setSupport(2, -1);
            assert Arrays.equals(copy.supportSlots(), new int[]{0,1,5,3,4,-1});
            Ai310.add(copy, 2);
            assert !copy.support[2];
            copy.setSupport(2, -1);
            assert !TemplateSpecialties.hasAntitank(copy);
            copy.setSupport(4, 5);
            assert copy.supportSlots()[4] == 5 && !copy.support[4];
            try {
                copy.setSupport(5, 2);
                throw new AssertionError("accepted hidden slot");
            } catch (IllegalArgumentException expected) {}
            saved.templates.add(Presets399s26.draft(saved, 1));
        }
        try (ObjectOutputStream out = new ObjectOutputStream(new FileOutputStream(path))) {
            out.writeObject(saved);
        }
    }

    private static void start(int mil, int n) {
        factories = mil;
        reset(false);
        Equipment.ensure(1).scenarioRoster399s4 = false;
        state.templates.clear();
        Template seed = make("Starter", 8, 0);
        state.templates.add(seed);
        for (int i = 0; i < n; i++) add(seed);
    }

    private static void designs(int mil, int... widths) {
        start(mil, 20);
        long next = state.sequence;
        CFG.game.player = true;
        AiForceProd399s15.ensureUpgradedAiTemplates(1, state);
        LandWarfare399s14.ensureAiWideTemplates(1, state);
        CFG.game.player = false;
        AiForceProd399s15.ensureUpgradedAiTemplates(2, state);
        LandWarfare399s14.ensureAiWideTemplates(2, state);
        assert state.sequence == next && state.templates.size() == 1;
        for (int turn = 0; turn < 32; turn++, Game_Calendar.TURN_ID++) {
            AiForceProd399s15.ensureUpgradedAiTemplates(1, state);
            assert state.templates.size() == widths.length + 1 : mil;
            assert state.sequence == next + widths.length;
        }
        int[] actual = new int[widths.length];
        for (int i = 0; i < widths.length; i++) {
            Template t = get(i + 1);
            assert t.id == next + i;
            grouped(t);
            actual[i] = (int) CombatWidth.template(t);
            if (actual[i] == 16) assert count(t, 3) == 4 && count(t, 4) == 4;
        }
        Arrays.sort(actual);
        assert Arrays.equals(actual, widths) : Arrays.toString(actual);
    }

    private static void limits() {
        start(40, 20);
        Template custom = make("Custom", 9, 1);
        custom.setSupport(0, 4);
        state.templates.add(custom);
        int[] original = custom.line.clone();
        AiForceProd399s15.ensureUpgradedAiTemplates(1, state);
        int copies = 0;
        for (int i = 0; i < state.templates.size(); i++)
            if (count(get(i), 0) == 9 && count(get(i), 2) == 1) copies++;
        assert copies == 1 && Arrays.equals(custom.line, original) && custom.support[4];
        start(40, 20);
        while (state.templates.size() < 31) state.templates.add(make("Old", 8, 0));
        long next = state.sequence;
        for (int i = 0; i < 3; i++) AiForceProd399s15.ensureUpgradedAiTemplates(1, state);
        assert state.templates.size() == 32 && state.sequence == next + 1;
    }

    private static void step(int guns, int support, int width, int expected) {
        double[] stock = Equipment.ensure(1).equipmentStock;
        stock[1] = guns;
        stock[4] = support;
        double[] before = totals();
        Game_Calendar.TURN_ID++;
        int changed = Ai318.refit(1);
        assert changed == expected && CombatWidth.template(unit(0).template) == width
                : guns + "/" + support + " " + unit(0).template.name;
        assert !state.templates.contains(unit(0).template);
        conserved(before);
        checkBudget(new DivisionRuntime.World(1));
    }

    private static void staged() {
        start(10, 1);
        step(0, 0, current ? 18 : 16, current ? 1 : 0);
        step(29, 38, current ? 18 : 16, 0);
        step(30, 37, current ? 18 : 16, 0);
        step(30, 38, current ? 21 : 16, current ? 1 : 0);
        step(60, 38, 30, 1);
        for (int turn = 0; turn < 16; turn++) step(60, 38, 30, 0);
        assert state.templates.size() == (current ? 4 : 2);
        System.out.println(current ? "s26 refit widths 16 18 21 30" : "s25 refit widths 16 30");
    }

    private static void armor() {
        start(18, 0);
        Template light = get(0);
        Arrays.fill(light.line, -1);
        Arrays.fill(light.line, 0, 2, 3);
        Arrays.fill(light.line, 2, 4, 4);
        light.validate();
        for (int i = 0; i < 20; i++) add(light).moving = i != 0;
        // Two more tank battalions require 100 tanks plus a 25% reserve.
        for (int tanks : new int[]{124, 125, 500}) {
            Equipment.ensure(1).equipmentStock[3] = tanks;
            double[] before = totals();
            Game_Calendar.TURN_ID++;
            int changed = Ai318.refit(1);
            boolean middle = tanks == 125 && current;
            assert changed == (middle || tanks == 500 ? 1 : 0);
            assert CombatWidth.template(unit(0).template) == (middle ? 16 : tanks == 500 ? 30 : 8);
            conserved(before);
        }
        assert upgraded(unit(0).template, true);
    }

    private static void lowIndustry() {
        start(1, 1);
        step(0, 0, 18, 1);
        step(0, 0, 18, 0);
        assert state.templates.size() == 3;
        // The older wide-infantry fallback runs after the intermediate design.
        long id = state.next();
        for (int i = 0; i < state.templates.size(); i++)
            assert get(i).id < id : get(i).name + " collides with next id " + id;
    }

    public static void main(String[] args) throws Exception {
        current = "26".equals(args[0]);
        if (!"readback".equals(args[0])) {
            System.out.println("s" + args[0] + " running s23 refit regression");
            RefitProbe.main(new String[]{"23", args[1]});
            staged();
            armor();
        }
        save(args[0], args[2]);
        if (current) {
            drafts();
            draftNames();
            legacyIds();
            designs(0);
            designs(1, 18);
            designs(10, 18, 21, 30);
            designs(18, 16, 18, 21, 30, 30);
            limits();
            lowIndustry();
        }
        System.out.println(args[0] + " PASS");
    }
}
