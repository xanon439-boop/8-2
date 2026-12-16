package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import java.io.ByteArrayOutputStream;
import java.io.ObjectOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;

/** Same probe, separate VM per DEX export. All quantities below are per three-day turn. */
public final class IndustryProbe {
    static final String[] PROJECTS = {"industry1", "industry2", "industry3", "industry4", "tools"};
    static final int[] PREVIOUS_BONUS = {0, 6, 19, 39, 64, 70};
    static final double[] CAPS = {.60, .70, .80, .90, .95, 1};
    static final double[] COST = {.43, 3.5, 2.5, 12, 4};
    static final double[] MODEL_COST = {.43, .5, .58, .69, .69};
    static final Save_Civ_GameData data = CFG.game.civ.civGameData;
    static final IndustryRules.Site site = new IndustryRules.Site(0, 1);
    static IndustryRules.Factory line;
    static IndustryRules.Country country;
    static boolean updated;
    static int level;

    static double cap() { return updated ? CAPS[level] : 1; }

    static double factor() {
        return 1 + (updated ? 2 * level : PREVIOUS_BONUS[level]) / 100.0;
    }

    static void close(String label, double got, double expected) {
        if (!(Math.abs(got - expected) < 1e-10))
            throw new AssertionError(label + " " + got + " != " + expected);
    }

    static byte[] snapshot() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ObjectOutputStream stream = new ObjectOutputStream(bytes);
        stream.writeObject(new Object[]{site.factories, country, data.researchProjects});
        stream.close();
        return bytes.toByteArray();
    }

    static CampaignTrade.Result materials(int turn, int product, double amount) {
        CampaignTrade.Result r = new CampaignTrade.Result(turn);
        Arrays.fill(r.equipmentLines, true);
        r.factors = new double[8];
        Arrays.fill(r.factors, 1);
        r.factors[product] = amount;
        return r;
    }

    static Field trade(String name) throws Exception {
        Field field = CampaignTrade.class.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    // Seed only the material estimate, leaving output, model and efficiency calculations live.
    @SuppressWarnings("unchecked")
    static void estimate(double supply) throws Exception {
        trade("estimateGame").set(null, CFG.game);
        trade("estimateTurn").set(null, Game_Calendar.turn);
        Map<Integer, CampaignTrade.Result> map =
            (Map<Integer, CampaignTrade.Result>) trade("productionEstimates").get(null);
        map.put(1, materials(Game_Calendar.turn + 1, 0, supply));
    }

    static void reset(int product) {
        CFG.game.human = true;
        Game_Calendar.turn = 1;
        country = data.industry = new IndustryRules.Country();
        country.rifleBase350 = 1;
        country.rifleLegacy350a = new double[5];
        country.rifleStock350 = new double[5];
        country.opening398o = false;
        country.materialResult = materials(1, 0, 1);
        site.factories.clear();
        line = new IndustryRules.Factory(true);
        close("new line", line.efficiency, .5);
        line.product = product;
        line.manualEquipment = true;
        line.rifleLine350 = 1;
        site.factories.add(line);
        Equipment.ensure(1);
        Equipment.priority(1);
    }

    static double next(double e, double supply) {
        if (!updated) return Math.min(1, e + .01 * supply);
        e = Math.min(e, cap());
        for (int day = 1; day <= 3; day++)
            e = Math.min(cap(), e + .001 * supply * cap() * cap() / e);
        return e;
    }

    static double retained(double e) {
        return updated ? Math.max(.5, .8 * Math.min(cap(), e)) : .5;
    }

    static void runLine(int product, double supply) {
        reset(product);
        close("production factor", Equipment.productionFactor(1), factor());
        double expected = .5, output = 0;
        int reached = 0;
        for (int t = 1; t <= 251; t++) {
            Game_Calendar.turn = t;
            country.industryWorkTurn = t + 1;
            country.industryWorkMask = 0;
            country.materialResult = materials(t, product, supply);
            double amount = 13.5 / COST[product] * expected * factor() * supply;
            close("gross", IndustryRules.production(1, Collections.singletonList(site)), amount);
            close("before rounding", country.equipmentOutput[product], amount);
            expected = next(expected, supply);
            close("turn " + t, line.efficiency, expected);
            if (reached == 0 && Math.abs(line.efficiency - cap()) < 1e-12) reached = t;
            output += amount;
            Production398z.credit(1, country);
            Production398z.credit(1, country);
            close("credited once", country.equipmentStock[product], Math.floor(output + 1e-10));
            if (product == 0) {
                close("model inventory", country.rifleStock350[0], country.equipmentStock[0]);
                if (t == 1 || t == 50 || t == 100 || t == 125)
                    System.out.printf(Locale.ROOT, "ROW,%d,%.0f,%d,%.6f,%.0f%n",
                        level, supply * 100, t, line.efficiency * 100, country.equipmentStock[0]);
            }
        }
        assert (supply == 0) == (reached == 0);
        if (product == 0)
            System.out.printf(Locale.ROOT, "CAP,%d,%.0f,%d%n", level, supply * 100, reached);
    }

    static void openingStock() throws Exception {
        // Existing KR lines may start at 100%. A capped first turn must leave
        // the old model inventory intact and add only the newly completed units.
        for (int p = 0; p < 5; p++) {
            reset(p);
            country.opening398o = true;
            line.efficiency = 1;
            country.equipmentStock[p] = 19;
            if (p == 0) country.rifleStock350[1] = 19;
            estimate(1);
            byte[] before = snapshot();
            double forecast = EquipmentPlanning.forecast(1, new Equipment.Need())[p];
            assert Arrays.equals(before, snapshot()) : "opening forecast changed save";
            double amount = 13.5 / COST[p] * cap() * factor();
            close("opening preview", forecast, amount);
            close("recorded production",
                EquipmentPlanning.historicalOutput(1, Collections.singletonList(site))[p], amount);
            close("opening production", IndustryRules.production(1, Collections.singletonList(site)), amount);
            close("opening cap", line.efficiency, cap());
            country.industryWorkTurn = Game_Calendar.turn + 1;
            Production398z.credit(1, country);
            close("old stock", country.equipmentStock[p], 19 + Math.floor(amount + 1e-10));
            if (p == 0) {
                close("old model preserved", country.rifleStock350[1], 19);
                close("new units", country.rifleStock350[0], Math.floor(amount + 1e-10));
            }
        }
    }

    static void resume() {
        reset(0);
        // Resume after construction, with a recorded half-supply receipt even
        // though this turn's market now shows full supply. Replay the same turn.
        country.industryWorkTurn = Game_Calendar.turn + 1;
        country.industryWorkMask = 512 | 1 | 2;
        country.industryWorkMaterials = materials(1, 0, .5);
        for (int attempt = 0; attempt < 2; attempt++) {
            IndustrySettlement.settle(1, country, 1);
            close("resumed efficiency", line.efficiency, next(.5, .5));
            close("resumed stock", country.equipmentStock[0], Math.floor(13.5 / .43 * .5 * factor() * .5));
            assert (country.industryWorkMask & 12) == 12;
        }
    }

    static void stops() {
        for (int mode = 0; mode < 5; mode++) {
            reset(0);
            if (mode == 0) line.health = 0;
            if (mode == 1) line.military = false;
            if (mode == 2) line.product = -1;
            if (mode == 3) country.outputOffset = -1;
            if (mode == 4) line.health = .4;
            double total = IndustryRules.production(1, Collections.singletonList(site));
            close("damage or idle", total, mode == 4 ? 13.5 / .43 * .5 * .4 * factor() : 0);
            boolean active = mode == 4 || (!updated && mode == 3);
            close("growth if active", line.efficiency, active ? next(.5, 1) : .5);
        }
        if (updated) {
            reset(0);
            for (double invalid : new double[]{Double.NaN, Double.POSITIVE_INFINITY, -.2, 1.2}) {
                line.efficiency = invalid;
                CampaignTrade.efficiency(1, line);
                close("invalid save", line.efficiency, invalid == 1.2 ? 1 : .5);
            }
        }
        reset(5);
        CampaignTrade.efficiency(1, line);
        close("legacy fuel", line.efficiency, .51);
    }

    static void forecasts() throws Exception {
        Research.grant(data.researchProjects, "rifle2");
        close("unrelated project", Research.effect(1, 4), factor() - 1);
        for (boolean human : new boolean[]{true, false}) {
            for (int m = 0; m <= 4; m++) {
                reset(0);
                CFG.game.human = human;
                line.rifleLine350 = m + 1;
                line.efficiency = 1;
                estimate(.5);
                byte[] before = snapshot();
                double forecast = EquipmentPlanning.forecast(1, new Equipment.Need())[0];
                assert Arrays.equals(before, snapshot()) : "forecast changed save";
                int selected = human ? m : Math.max(2, m);
                double start = selected == m ? cap() : retained(1);
                double actual = 13.5 / MODEL_COST[selected] * start * .5 * factor();
                close("forecast", forecast, updated ? actual : 13.5 / MODEL_COST[m] * .5 * factor());
                country.materialResult = materials(1, 0, .5);
                close("automatic switch", IndustryRules.production(1, Collections.singletonList(site)), actual);
                assert line.rifleLine350 == selected + 1;
                close("post-switch growth", line.efficiency, next(start, .5));
                country.industryWorkTurn = Game_Calendar.turn + 1;
                Production398z.credit(1, country);
                close("selected model", country.rifleStock350[selected], Math.floor(actual));
            }
        }
    }

    static void legacyForecasts() throws Exception {
        // Missing line and base in old saves imply the highest researched model,
        // without an efficiency penalty. An explicit line still belongs to the player.
        for (boolean human : new boolean[]{true, false}) {
            for (int explicit = 0; explicit <= 1; explicit++) {
                reset(0);
                CFG.game.human = human;
                country.rifleLegacy350a = null;
                country.rifleBase350 = 0;
                line.rifleLine350 = explicit;
                line.efficiency = 1;
                estimate(.5);
                byte[] before = snapshot();
                double preview = EquipmentPlanning.forecast(1, new Equipment.Need())[0];
                assert Arrays.equals(before, snapshot()) : "forecast migrated old save";
                country.materialResult = materials(1, 0, .5);
                double actual = IndustryRules.production(1, Collections.singletonList(site));
                int selected = human && explicit == 1 ? 0 : 2;
                double e = !human && explicit == 1 ? retained(1) : cap();
                close("legacy output", actual, 13.5 / MODEL_COST[selected] * e * .5 * factor());
                close("legacy forecast", preview, updated ? actual : 13.5 / .43 * .5 * factor());
            }
        }
        reset(0);
        CFG.game.human = false;
        Research.State original = data.researchProjects;
        data.researchProjects = null;
        estimate(.5);
        byte[] before = snapshot();
        double empty = EquipmentPlanning.forecast(1, new Equipment.Need())[0];
        close("unresearched", empty, 13.5 / .43 * .5 * .5);
        assert Arrays.equals(before, snapshot()) : "created research on preview";
        data.researchProjects = original;
    }

    static double[] plan(Equipment.Need need) throws Exception {
        estimate(1);
        byte[] before = snapshot();
        double[] preview = EquipmentPlanning.forecast(1, need);
        assert Arrays.equals(before, snapshot()) : "forecast reassigned a factory";
        Method plan = EquipmentPlanning.class.getDeclaredMethod(
            "assignments", int.class, boolean.class, boolean.class, Equipment.Need.class);
        plan.setAccessible(true);
        plan.invoke(null, 1, false, true, need);
        return preview;
    }

    static void twoFactories() throws Exception {
        // Scale demand with output to keep the same allocation thresholds on both versions.
        for (boolean human : new boolean[]{false, true}) {
            for (int demand : new int[]{16, 23, 29}) {
                reset(0);
                CFG.game.human = human;
                country.autoEquipment = true;
                line.manualEquipment = false;
                line.efficiency = .9;
                IndustryRules.Factory other = new IndustryRules.Factory(true);
                other.product = 1;
                other.efficiency = 1;
                other.rifleLine350 = 1;
                site.factories.add(other);
                Equipment.Need need = new Equipment.Need();
                need.stage[0][0] = demand * factor();
                double[] preview = plan(need);
                double first = 13.5 / MODEL_COST[human ? 0 : 2] * (human ? .9 : retained(.9));
                boolean reassign = demand > (updated ? first : 13.5 / .43 * .9);
                assert line.product == 0 && other.product == (reassign ? 0 : 1) : demand;
                close("category change", other.efficiency, reassign ? .5 : 1);
                IndustryRules.production(1, Collections.singletonList(site));
                // The AI only upgrades one line per turn, even if both qualify.
                assert line.rifleLine350 == (human ? 1 : 3) && other.rifleLine350 == 1;
                double extra = reassign ? 13.5 / .43 * .5 : 0;
                close("two-factory output", country.equipmentOutput[0], (first + extra) * factor());
                close("two-factory estimate", preview[0], ((updated ? first : 13.5 / .43 * .9) + extra) * factor());
                close("other line", preview[1], reassign ? 0 : 13.5 / 3.5 * factor());
                close("other output", country.equipmentOutput[1], preview[1]);
            }
        }
    }

    static void mixedLines() throws Exception {
        // The first line is more advanced than the current research. The next
        // two both qualify and appear in the reverse of efficiency sort order.
        reset(0);
        CFG.game.human = false;
        line.rifleLine350 = 5;
        line.efficiency = .8;
        IndustryRules.Factory first = new IndustryRules.Factory(true);
        IndustryRules.Factory second = new IndustryRules.Factory(true);
        first.rifleLine350 = 2;
        second.rifleLine350 = 1;
        first.efficiency = .9;
        second.efficiency = .65;
        site.factories.add(first);
        site.factories.add(second);
        double advanced = .8;
        for (int turn = 1; turn <= 2; turn++) {
            Game_Calendar.turn = turn;
            country.materialResult = materials(turn, 0, 1);
            double[] preview = plan(new Equipment.Need());
            double gross = IndustryRules.production(1, Collections.singletonList(site));
            assert line.rifleLine350 == 5 && first.rifleLine350 == 3;
            assert second.rifleLine350 == (turn == 1 ? 1 : 3) : "AI upgrade order";
            if (updated) close("mixed lines", preview[0], gross);
            advanced = next(advanced, 1);
            close("unrelated line", line.efficiency, advanced);
        }
    }

    static void opening() throws Exception {
        for (boolean blocked : new boolean[]{false, true}) {
            reset(blocked ? 1 : 0);
            CFG.game.human = false;
            country.opening398o = true;
            line.manualEquipment = false;
            line.efficiency = .9;
            line.rifleLine350 = blocked ? 1 : 0;
            line.openingAssigned398z = blocked;
            if (blocked) {
                IndustryRules.Factory idle = new IndustryRules.Factory(true);
                idle.health = 0;
                site.factories.add(idle);
            }
            assert Production398z.opening(1, false) != blocked;
            int product = blocked ? 0 : 1;
            Equipment.Need need = new Equipment.Need();
            need.stage[0][product] = 30;
            double[] preview = plan(need);
            assert line.product == product;
            close("opening exemption", line.efficiency, blocked ? .5 : .9);
            double output = IndustryRules.production(1, Collections.singletonList(site));
            close("opening output", output, (blocked ? 13.5 / .58 * .5 : 13.5 / 3.5 * .9) * factor());
            close("opening estimate", preview[product], updated || !blocked ? output : 13.5 / .43 * .9 * factor());
        }
    }

    static void menu() throws Exception {
        reset(0);
        line.efficiency = 1;
        estimate(.5); // Last settlement had full supply. Only the estimate has half.
        byte[] before = snapshot();
        RifleMenu350.models(new IndustryUi$Panel(), site, line, 0);
        assert Arrays.equals(before, snapshot()) : "menu changed save";
        assert OrderMenu.rows.size() == 3;
        assert OrderMenu.title.contains(updated ? "80%" : "降至 50%");
        for (int i = 0; i < 3; i++) {
            double e = i == 0 ? cap() : retained(1);
            double output = 13.5 / MODEL_COST[i] * e * factor() * (updated ? .5 : 1);
            assert OrderMenu.rows.get(i).contains("预计 " + IndustryRules.fmt(output) + " 套/回合")
                : OrderMenu.rows;
        }
        OrderMenu.action.choose(0);
        close("same model", line.efficiency, 1);
        double e = 1;
        for (int i = 1; i <= 4; i++) {
            estimate(.5);
            RifleMenu350.models(new IndustryUi$Panel(), site, line, 0);
            OrderMenu.action.choose(i % 2);
            assert line.rifleLine350 == i % 2 + 1;
            e = retained(e);
            close("repeated switches", line.efficiency, e);
        }
    }

    static void dashboard() throws Exception {
        reset(0);
        line.efficiency = 1;
        site.factories.add(new IndustryRules.Factory(true));
        byte[] before = snapshot();
        close("mean of limited efficiencies", Equipment.efficiency(1, 0), (cap() + .5) / 2);
        String title = ProductionBoard.title(new IndustryUi$Panel(), "test");
        assert title.equals("生产与军需" + (updated ? " · 装备效率上限 " + Math.round(cap() * 100) + "%" : "")) : title;
        assert Arrays.equals(before, snapshot()) : "dashboard changed save";
    }

    static void summary(String key, int points) {
        Research.Project project = Research.catalog.get(key);
        String text = ResearchUi.effectsSummary(project.n);
        assert text.equals(project.year + " · 产出+2% 上限+" + points + "%") : text;
    }

    static void variants(Method ceiling, String path) throws Exception {
        System.setProperty("industry.catalogs", path);
        Gdx.files = new AssetFiles();
        data.researchProjects = null;
        Research.State state = Research.state(1);
        Research.grant(state, "industry1");
        close("KR scenario override", (Double) ceiling.invoke(null, 1), .68);
        summary("industry1", 8);
        Research.grant(state, "industry2");
        close("KR shared fallback", (Double) ceiling.invoke(null, 1), .77);
        summary("industry2", 9);
        close("KR output", Research.effect(1, 4), .04);

        // A scenario switch must clear the old cap table, even in the same VM.
        Game_Scenarios.tag = "custom";
        Research.load();
        close("custom legacy cap", (Double) ceiling.invoke(null, 1), 1);
        close("custom legacy output", Research.effect(1, 4), .19);
        assert !ResearchUi.effectsSummary(Research.catalog.get("industry2").n).contains("上限");
    }

    public static void main(String[] args) throws Exception {
        updated = args[0].equals("28");
        Gdx.files = new AssetFiles();
        IndustryRules.indexedGame = CFG.game;
        IndustryRules.INDEX.put(0, site);
        IndustryRules.controlDirty = true;
        Research.State state = Research.state(1);
        Method ceiling = updated ? Class.forName(IndustryProbe.class.getPackage().getName()
            + ".IndustryResearch399s28").getDeclaredMethod("cap", int.class) : null;
        for (int i = 0; i < CAPS.length; i++) {
            level = i;
            if (i > 0) {
                Research.grant(state, PROJECTS[i - 1]);
                Research.grant(state, PROJECTS[i - 1]);
            }
            close("scenario bonus", Research.effect(1, 4), factor() - 1);
            if (updated) {
                close("scenario cap", (Double) ceiling.invoke(null, 1), cap());
                if (level > 0) summary(PROJECTS[level - 1], level <= 3 ? 10 : 5);
            }
            for (int p = 0; p < 5; p++) {
                runLine(p, 1);
                if (i == 0 || i == 5) {
                    runLine(p, .5);
                    runLine(p, 0);
                }
            }
            dashboard();
            openingStock();
            forecasts();
            menu();
        }
        resume();
        stops();
        legacyForecasts();
        twoFactories();
        mixedLines();
        opening();
        if (updated) variants(ceiling, args[1]);
    }
}
