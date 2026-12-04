package age.of.civilizations2.jakowski.lukasz;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;

public final class EconomyCases {
    private static final int OIL = 1, ALUMINIUM = 3;

    private static void check(boolean ok, String message) {
        TradeFixture.check(ok, message);
    }

    private static Class<?> type(String member) throws Exception {
        return Class.forName("age.of.civilizations2.jakowski.lukasz." + member);
    }

    private static Method method(Class<?> cls, String name, Class<?>... types) throws Exception {
        return TradeFixture.method(cls, name, types);
    }

    private static Field field(Class<?> type, String name) throws Exception {
        Field result = type.getDeclaredField(name);
        result.setAccessible(true);
        return result;
    }

    private static Object invoke(Method call, Object... args) throws Exception {
        try {
            return call.invoke(null, args);
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof Exception) throw (Exception) e.getCause();
            throw e;
        }
    }

    private static byte[] save(Object value) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream stream = new ObjectOutputStream(bytes)) { stream.writeObject(value); }
        return bytes.toByteArray();
    }

    private static Object read(byte[] bytes) throws Exception {
        try (ObjectInputStream stream = new ObjectInputStream(new ByteArrayInputStream(bytes))) {
            return stream.readObject();
        }
    }

    private static void mineralConservation() throws Exception {
        Class<?> module = type("Economy399s5");
        Method seed = method(module, "seed", CampaignTrade.Result.class, IndustryRules.Country.class);
        Method publish = method(module, "publish", IndustryRules.Country.class, CampaignTrade.Result.class, boolean.class);
        Field carry = field(IndustryRules.Country.class, "materialHalfCarry399s5");
        for (int[] yields : new int[][]{{0, 0}, {1, 1}, {2, 2}, {3, 3}, {1, 0, 1, 3, 0, 1}}) {
            var country = new IndustryRules.Country();
            int total = 0;
            int turn = 1;
            for (int yield : yields) {
                var preview = new CampaignTrade.Result(turn);
                var settled = new CampaignTrade.Result(turn++);
                int opening = carry.getInt(country);
                for (CampaignTrade.Result result : new CampaignTrade.Result[]{preview, settled}) {
                    invoke(seed, result, country);
                    result.addDeposits(new int[]{0, yield, 0, yield, yield, yield});
                }
                check(Arrays.equals(preview.domestic, settled.domestic), "preview and settlement differ");
                check(carry.getInt(country) == opening, "preview changed saved carry");
                invoke(publish, country, settled, false);
                invoke(publish, country, preview, true);
                for (int raw = ALUMINIUM; raw < settled.domestic.length; raw++) {
                    check(settled.domestic[raw] == settled.domestic[ALUMINIUM], "inconsistent mineral carry");
                }
                total += settled.domestic[ALUMINIUM];
                country = (IndustryRules.Country) read(save(country));
                check(carry.getInt(country) == (((Arrays.stream(yields, 0, turn - 1).sum() & 1) == 0) ? 0 : 56),
                        "serialized carry differs");
            }
            check(total == Arrays.stream(yields).sum() / 2, "three-day mineral yield is not conserved");
        }
        System.out.println("PASS 0/1/2/3 mineral yields, changing deposits, preview, settlement replay and saved carry");
    }

    private static void oilLedger() throws Exception {
        var result = new CampaignTrade.Result(1);
        result.addDeposits(new int[]{0, 1, 0, 0, 0, 0});
        Class<?> deskType = type("CampaignTrade$Desk");
        Object desk = TradeFixture.allocate(deskType);
        TradeFixture.set(desk, "turn", 1);
        Class<?> panels = type("TradePanels399s");
        var text = new StringBuilder();
        invoke(method(panels, "account", StringBuilder.class, deskType, CampaignTrade.Result.class, int.class),
                text, desk, result, OIL);
        check(text.toString().contains("总产 0.5") && text.toString().contains("国产可用 0.5")
                && text.toString().contains("净额 0.5"), text.toString());
        Object escaped = invoke(method(panels, "figures", deskType, CampaignTrade.Result.class, int.class), desk, result, OIL);
        String[] rows = (String[]) invoke(method(type("TradeDeskView400"), "figureValues", escaped.getClass(), boolean.class),
                escaped, false);
        check(rows[1].equals("0.5") && rows[4].equals("0.5") && rows[7].equals("0.5"), "exact displayed oil rows");
        check(result.balance(OIL) == 0, "integer market shortage rule changed");
        System.out.println("PASS oil gross, available and net agree without changing integer market rules");
    }

    private static void aiLaw(int mobilization, int openingPP, boolean output, int expected, int remainingPP)
            throws Exception {
        int civ = TradeFixture.SELLER;
        var context = new TradeFixture.Fixture(42, 0, 0, 0, 0, 0, 0f, 0f);
        Civilization nation = context.game.getCiv(civ);
        TradeFixture.set(nation, "iNumOfProvinces", 1);
        TradeFixture.set(nation, "isAtWar", true);
        TradeFixture.set(nation.civGameData, "iEconomyLaw", mobilization);
        Game_Calendar.TURN_ID = 42;
        field(IndustryRules.class, "indexedGame").set(null, context.game);
        CampaignTrade.Result result = context.receipts[civ];
        if (output) {
            for (int raw = 0; raw < 3; raw++) {
                result.domestic[raw] = 10;
            }
            TradeFixture.set(result, "reservedExport399s", new int[]{8, 8, 8, 0, 0, 0});
        }
        for (int raw = 0; raw < 3; raw++) result.demand[raw] = 8;
        context.countries[civ].materialResult = result;
        check(CampaignTrade.current323(civ) == result && result.balance(0) < 0, "invalid AI fixture");
        PoliticalPower.set(civ, openingPP);
        Law341.ai(context.game);
        check(Law341.trade(civ) == expected && PoliticalPower.get(civ) == remainingPP, "AI law transaction");
    }

    private static void laws() throws Exception {
        aiLaw(1, 3000, true, 2, 1500);
        aiLaw(2, 3000, true, 3, 1500);
        aiLaw(1, 1499, true, 0, 1499);
        aiLaw(1, 3000, false, 0, 3000);
        System.out.println("PASS AI first choice, useful fallback, unchanged shortage and insufficient PP");
    }

    private static Age age(int beginning, int end, int days) throws Exception {
        Age age = TradeFixture.allocate(Age.class);
        TradeFixture.set(age, "iAgeBeginningYear", beginning);
        TradeFixture.set(age, "iAgeEndYear", end);
        TradeFixture.set(age, "GAME_DAYS_PER_TURN", days);
        return age;
    }

    private static void date(float speed, int month, int day, Age... ages) throws Exception {
        CFG.gameAges = TradeFixture.allocate(Game_Ages.class);
        TradeFixture.set(CFG.gameAges, "lAges", List.of(ages));
        TradeFixture.set(CFG.gameAges, "iAgesSize", ages.length);
        Game_Calendar.TURN_ID = 160;
        Game_Calendar.currentYear = 1936;
        Game_Calendar.currentMonth = month;
        Game_Calendar.currentDay = day;
        Game_Calendar.GAME_SPEED = speed;
    }

    private static void oldSave(Path fixtures) throws Exception {
        var full = TradeFixture.allocate(Save_GameData.class);
        var split = TradeFixture.allocate(Save_GameData_1.class);
        var province = TradeFixture.allocate(Save_Provinces_GameData.class);
        TradeFixture.set(province, "coreEnd357", 163);
        Files.write(fixtures.resolve("full.save"), save(full));
        Files.write(fixtures.resolve("split.save"), save(split));
        Files.write(fixtures.resolve("core.save"), save(province));
    }

    private static void restore(Object header) throws Exception {
        Class<?> tempo = type("Tempo390");
        invoke(method(tempo, "loadClock", int.class), field(header.getClass(), "tempoClock390").getInt(header));
        invoke(method(tempo, "restoreLegacyDate399s5", header.getClass()), header);
    }

    private static void expectCore(byte[] core, int expectedDays) throws Exception {
        var province = (Save_Provinces_GameData) read(core);
        Method remaining = method(type("Core357"), "daysLeft", Save_Provinces_GameData.class);
        check((Integer) invoke(remaining, province) == expectedDays, "legacy calendar duration");
        province = (Save_Provinces_GameData) read(save(province));
        check((Integer) invoke(remaining, province) == expectedDays, "core deadline migrated twice");
    }

    private static void deadlines(Path fixtures) throws Exception {
        byte[] core = Files.readAllBytes(fixtures.resolve("core.save"));
        Object full = read(Files.readAllBytes(fixtures.resolve("full.save")));
        Object split = read(Files.readAllBytes(fixtures.resolve("split.save")));
        date(1, 1, 1, age(1900, 2000, 6));
        restore(full);
        expectCore(core, 18);
        date(1, 1, 1, age(1900, 2000, 54));
        restore(split);
        expectCore(core, 162);
        Class<?> tempo = type("Tempo390");
        check((Integer) invoke(method(tempo, "oldGuarantee", int.class), 3) == 54, "legacy guarantee duration");
        Class<?> recruitType = type("DivisionModel$Recruit");
        Object recruit = TradeFixture.allocate(recruitType);
        TradeFixture.set(recruit, "created", 155);
        TradeFixture.set(recruit, "due", 163);
        Method recruitEnd = method(tempo, "recruitEnd", recruitType);
        check((Integer) invoke(recruitEnd, recruit) == 214 && (Integer) invoke(recruitEnd, recruit) == 214,
                "legacy training deadline and replay");
        check(field(recruitType, "duration390").getInt(recruit) == 144, "legacy training refund fraction");
        date(0.5f, 12, 30, age(1900, 1936, 55), age(1937, 2000, 7));
        restore(full);
        expectCore(core, 33);  // Truncate old 27.5 and 3.5 day turns before adding them.
        Class<?> clock = type("LegacyEconomyClock399s5");
        field(split.getClass(), "legacyDay399s5").setLong(split, (Long) invoke(method(clock, "savedDay")));
        field(split.getClass(), "legacySpeed399s5").setFloat(split, (Float) invoke(method(clock, "savedSpeed")));
        field(split.getClass(), "tempoClock390").setInt(split, (Integer) invoke(method(tempo, "saveClock")));
        Object reloaded = read(save(split));
        Game_Calendar.TURN_ID++;
        Game_Calendar.currentYear = 1937;
        Game_Calendar.currentMonth = 1;
        Game_Calendar.currentDay = 2;
        Game_Calendar.GAME_SPEED = 1;
        restore(reloaded);
        expectCore(core, 30);
        CFG.gameAges = null;
        try {
            expectCore(core, 30);
            throw new AssertionError("unknown legacy calendar silently migrated");
        } catch (IllegalStateException expected) {
            check(expected.getMessage().contains("时代日历"), "diagnostic does not identify missing calendar");
        }
        date(Float.NaN, 1, 1, age(1900, 2000, 6));
        try {
            restore(full);
            throw new AssertionError("invalid legacy speed silently migrated");
        } catch (IllegalStateException expected) {
            check(expected.getMessage().contains("日期速度"), "diagnostic does not identify invalid speed");
        }
        System.out.println("PASS actual old headers, core, guarantees, recruit, speed, age boundary and second load");
    }

    private static void catalogCost() throws Exception {
        var install = method(type("CatalogFilesAuthority"), "loadAdvisors", String.class);
        String catalog = "{\"advisors\":[{\"id\":\"fixture\",\"name\":\"Author\",\"costPP\":%d}]}";
        invoke(install, String.format(java.util.Locale.ROOT, catalog, Integer.MAX_VALUE / 10));
        try {
            invoke(install, String.format(java.util.Locale.ROOT, catalog, Integer.MAX_VALUE / 10 + 1));
            throw new AssertionError("advisor price outside storage was accepted");
        } catch (IllegalArgumentException expected) {
            check(expected.getMessage().contains("costPP"), "missing advisor cost field diagnostic");
        }
        System.out.println("PASS advisor PP conversion boundary, legal price retained");
    }

    public static void main(String[] args) throws Exception {
        Path fixtures = Paths.get(args[1]);
        if ("write".equals(args[0])) {
            oldSave(fixtures);
            return;
        }
        mineralConservation();
        oilLedger();
        laws();
        deadlines(fixtures);
        catalogCost();
    }
}
