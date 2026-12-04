package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.Arrays;
import java.io.ByteArrayOutputStream;
import java.nio.file.StandardCopyOption;
import java.io.ByteArrayInputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class PartyProbe {
    private static final String GERMANY = "GER_保";
    private static final String FRANCE = "FRA_工";
    private static final String GERMAN_INCUMBENT = "kr_ger_social_conservative";
    private static final int GERMAN_SLOT = 6;
    private static final String CUSTOM_NAME = "作者自定义保守联盟";
    private static final int CUSTOM_COLOR = 0x1b82acff;

    private final Scenario_GameData original;
    private final List<String> tags;
    private final Method prepare;
    private final Field lines;
    private final Field text;
    private final Field marker;

    private PartyProbe(Path root) throws Exception {
        Gdx.files = (Files) Proxy.newProxyInstance(Files.class.getClassLoader(), new Class<?>[]{Files.class},
                (receiver, method, args) -> new FileHandle(root.resolve(method.getName()).resolve((String) args[0]).toFile()));
        Gdx.app = (Application) Proxy.newProxyInstance(Application.class.getClassLoader(),
                new Class<?>[]{Application.class}, (receiver, method, args) ->
                        method.getName().equals("getType") ? Application.ApplicationType.Android : null);
        CFG.game = allocate(Game.class);
        CFG.map = allocate(AoCMap.class);
        CFG.fontMain = new BitmapFont(new BitmapFont.BitmapFontData(), new TextureRegion(), false);
        CFG.TEXT_HEIGHT = 16;
        set(CFG.map, "sMAP_TAGS", List.of("Earth"));

        Game_Scenarios scenarios = allocate(Game_Scenarios.class);
        set(scenarios, "lScenarios_TagsList", List.of("kaissreich", "blank", "no-defaults", "declared-defaults"));
        set(scenarios, "isInternal", List.of(true, true, false, false));
        set(scenarios, "lScenarios_Year", List.of(1936, 2000, 1936, 1936));
        set(scenarios, "lScenarios_Month", List.of(1, 1, 1, 1));
        set(scenarios, "lScenarios_Day", List.of(1, 1, 1, 1));
        set(CFG.game, "gameScenarios", scenarios);
        set(CFG.game, "lProvinces", new ArrayList<Province>());
        set(CFG.game, "iProvincesSize", 0);
        try (ObjectInputStream stream = new ObjectInputStream(java.nio.file.Files.newInputStream(
                root.resolve("internal/map/Earth/scenarios/kaissreich/kaissreich")))) {
            original = (Scenario_GameData) stream.readObject();
        }
        tags = (List<String>) field(Scenario_GameData.class, "lCivsTags").get(original);
        Class<?> screen = Class.forName(Kr373.class.getName());
        prepare = screen.getDeclaredMethod("prepareUiRows373", Civilization.class, int.class);
        prepare.setAccessible(true);
        lines = field(screen, "infoLines373");
        Class<?> line = Class.forName(screen.getName() + "$InfoLine373");
        text = field(line, "text");
        marker = field(line, "marker");
    }

    private static Field field(Class<?> owner, String key) throws Exception {
        Field field = owner.getDeclaredField(key);
        field.setAccessible(true);
        return field;
    }

    private static void set(Object owner, String key, Object value) throws Exception {
        field(owner.getClass(), key).set(owner, value);
    }

    private static <T> T allocate(Class<T> type) throws Exception {
        Class<?> unsafe = Class.forName("sun.misc.Unsafe");
        for (Field singleton : unsafe.getDeclaredFields()) {
            if (singleton.getType() == unsafe && Modifier.isStatic(singleton.getModifiers())) {
                singleton.setAccessible(true);
                return type.cast(unsafe.getMethod("allocateInstance", Class.class).invoke(singleton.get(null), type));
            }
        }
        throw new AssertionError("ART allocator unavailable");
    }

    private void select(int row, boolean authoredOpening) throws Exception {
        CFG.game.setScenarioID(row);
        List<Civilization> countries = new ArrayList<>();
        for (int id = 0; id <= tags.size(); id++) {
            Civilization civ = allocate(Civilization.class);
            String tag = id == 0 ? "" : tags.get(id - 1);
            civ.civGameData = new Save_Civ_GameData();
            civ.civGameData.sCivTag = tag;
            civ.civGameData.sCivName = tag;
            civ.civGameData.iCapitalProvinceID = -1;
            set(civ, "iCivID", id);
            set(civ, "lProvinces", new ArrayList<Integer>());
            countries.add(civ);
        }
        set(CFG.game, "lCivs", countries);
        set(CFG.game, "iCivsSize", countries.size());
        if (authoredOpening) {
            applyOpening(GERMANY);
            applyOpening(FRANCE);
        }
        Pick368.load();
    }

    private void applyOpening(String tag) throws Exception {
        int slot = tags.indexOf(tag);
        PartyScenario.apply((ScenarioSetup.Data) ((List<?>) field(Scenario_GameData.class, "initialCountrySetup").get(original)).get(slot), CFG.game.getCiv(slot + 1));
    }

    private List<Row> preview(String tag) throws Exception {
        int id = tags.indexOf(tag) + 1;
        check(id > 0, "missing original tag " + tag);
        Pick368.cache(id);
        field(Kr373.class, "tab").setInt(null, 1);
        prepare.invoke(null, CFG.game.getCiv(id), 1500);
        List<Row> rows = new ArrayList<>();
        for (Object line : (List<?>) lines.get(null)) {
            Color color = (Color) marker.get(line);
            rows.add(new Row((String) text.get(line), color == null ? 0 : Color.rgba8888(color)));
        }
        for (Row row : rows) {
            System.out.printf("%s %s #%08x%n", tag, row.text, row.marker);
        }
        return rows;
    }

    private static final class Row {
        final String text;
        final int marker;

        Row(String text, int marker) {
            this.text = text;
            this.marker = marker;
        }
    }

    private static void check(boolean result, String message) {
        if (!result) throw new AssertionError(message);
    }

    private static void expectPie(String title, int rgba, float share) {
        int ruler = Pick368.rulingRow;
        check(ruler >= 0 && title.equals(Pick368.partyRows.get(ruler)), "wrong ruler in bookmark pie legend");
        Color color = (Color) Pick368.partyColors.get(ruler);
        check(Color.rgba8888(color) == rgba, "wrong ruler color in bookmark pie legend");
        float fraction = (Float) Pick368.partyShares.get(ruler);
        check(Math.abs(fraction - share) < 0.00001f, "wrong ruler share in bookmark pie");
        int offset = 0;
        for (int index = 0; index < ruler; index++) {
            offset += 20 * (int) Math.ceil((Float) Pick368.partyShares.get(index) * 72);
        }
        float[] vertices = Pick368.pieVertices(0, 0, 100);
        check(vertices.length > offset + 2, "missing ruler sector in vertex batch");
        check(Float.floatToRawIntBits(vertices[offset + 2]) == Float.floatToRawIntBits(color.toFloatBits()),
                "bookmark pie vertex discarded ruler color");
        System.out.printf("BOOKMARK PIE %s #%08x%n", title, rgba);
    }

    private static void expect(List<Row> rows, int index, String title, int rgba) {
        Row row = rows.get(index);
        check(row.text.equals(title) && row.marker == rgba, "unexpected painted row: " + row.text
                + " #" + Integer.toHexString(row.marker) + ", expected " + title + " #" + Integer.toHexString(rgba));
    }

    private static Path partyFile(Path root) {
        return root.resolve("external/AoC2_Frontline/parties.json");
    }

    private static void install(Path root, String name) throws Exception {
        Path destination = partyFile(root);
        java.nio.file.Files.createDirectories(destination.getParent());
        java.nio.file.Files.copy(root.resolve(name), destination, StandardCopyOption.REPLACE_EXISTING);
    }

    private void blank() throws Exception {
        select(1, false);
        Civilization germany = CFG.game.getCiv(1);
        PartyScenario.apply(null, germany);
        check(PartyPolitics.state(1) == null && PartyPolitics.existing(germany) == null,
                "unconfigured opening created a saved party state");
        expect(preview(GERMANY), 0, "没有政党资料", 0);
        int condition = Checks398n.inspect(1, 1, 1, "", List.of("partyShare", "civic", "==", 0));
        check(condition == 1, "an empty party state did not satisfy the zero-share native event condition");
        check(Checks398n.inspect(1, 1, 1, "", List.of("partyShare", "civic", ">", 0)) == 0,
                "an empty party state satisfied a positive-share native event condition");
        check(!Party360.elections(germany) && Checks398n.inspect(1, 1, 1, "", List.of("elections")) == 0,
                "an empty political model reported active elections in a native event condition");
        check(PartyDecisions.readyCount(1) == 0 && PartyDrift.preferredFocus(1, List.of()) == null,
                "an empty political model proposed a party decision or preferred focus");
        check(Politics356.summary(1) == null && PartyGovernment.ruling(germany) == null,
                "an empty political model unexpectedly reported an incumbent in campaign views");
        set(germany, "iNumOfProvinces", 1);
        CFG.ideologiesManager = allocate(Ideologies_Manager.class);
        set(CFG.ideologiesManager, "lIdeologies", List.of());
        PartyElections.initialLeaders(CFG.game);
        PartyElections.advance();
        CFG.ideologiesManager = null;
        check(PartyPolitics.existing(germany) == null, "normal political turn settlement created a party in an empty country");
        System.out.println("PASS empty country crosses the native political/AI turn phase without creating a party");
        select(2, false);
        germany = CFG.game.getCiv(1);
        PartyScenario.apply(null, germany);
        check(PartyPolitics.state(1) == null && PartyPolitics.existing(germany) == null,
                "a directory without defaults created a saved party state");
        expect(preview(GERMANY), 0, "没有政党资料", 0);
        select(3, false);
        germany = CFG.game.getCiv(1);
        PartyScenario.apply(null, germany);
        PartyPolitics.State state = PartyPolitics.state(1);
        check(state != null && state.parties.length == 1 && state.incumbent.equals("author_civic")
                && state.shares[0] == 1000, "an explicitly authored default did not produce its opening");
        check(Party360.elections(germany) && Checks398n.inspect(1, 1, 1, "", List.of("elections")) == 1,
                "a populated, unpaused political model lost the native elections condition");
        field(PartyPolitics.State.class, "electionsPaused").setBoolean(state, true);
        check(Checks398n.inspect(1, 1, 1, "", List.of("elections")) == 0,
                "paused elections passed the native elections condition");
        expect(preview(GERMANY), 0, "作者议事会 100.0%（执政）", 0x367ac0ff);
        System.out.println("PASS blank and definitions-only openings remain empty; authored defaults still work");
    }

    private static byte[] save(Object data) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream output = new ObjectOutputStream(bytes)) {
            output.writeObject(data);
        }
        return bytes.toByteArray();
    }

    private static Map<String, byte[]> savedFields(Object value) throws Exception {
        Map<String, byte[]> fields = new LinkedHashMap<>();
        for (Field field : value.getClass().getDeclaredFields()) {
            int modifiers = field.getModifiers();
            if (Modifier.isStatic(modifiers) || Modifier.isTransient(modifiers)) continue;
            field.setAccessible(true);
            fields.put(field.getName(), save(field.get(value)));
        }
        return fields;
    }

    private void readOnly(Path root) throws Exception {
        select(0, true);
        Civilization germany = CFG.game.getCiv(1);
        PartyPolitics.State original = PartyPolitics.state(1);
        check(original.incumbent.equals(GERMAN_INCUMBENT) && original.parties.length == 10
                && original.shares[GERMAN_SLOT] == 210, "stock opening");
        Object ledger = field(PartyPolitics.State.class, "government").get(original);
        boolean pending = field(PartyPolitics.State.class, "initialLeaderPending").getBoolean(original);
        byte[] initialState = save(original);
        Map<String, byte[]> countryOpeningFields = savedFields(germany.civGameData);
        expect(preview(GERMANY), GERMAN_SLOT, "三月联盟·迪尔克森内阁 21.0%（执政）", 0x005d95ff);
        check(ledger == field(PartyPolitics.State.class, "government").get(original)
                && pending == field(PartyPolitics.State.class, "initialLeaderPending").getBoolean(original),
                "the first party bookmark wrote a government ledger or changed the pending leader");
        check(Arrays.equals(initialState, save(original)), "the first bookmark read changed serialized party state bytes");
        Map<String, byte[]> firstPreviewFields = savedFields(germany.civGameData);
        List<String> changed = new ArrayList<>();
        for (String key : countryOpeningFields.keySet()) {
            if (!Arrays.equals(countryOpeningFields.get(key), firstPreviewFields.get(key))) changed.add(key);
        }
        System.out.println("FIRST BOOKMARK native country fields initialized: " + changed);
        check(!changed.contains("partyPolitics184"), "the first bookmark wrote the stored party field");
        check(PartyGovernment.focusTreeTag(1, GERMANY).equals("ger"), "the actual German national focus tree was lost");
        check(Arrays.equals(initialState, save(original)), "national focus lookup changed serialized party state bytes");
        System.out.println("PASS first bookmark preserves all party bytes, the government ledger and the pending leader");
        byte[] before = save(germany.civGameData);
        install(root, "partial-parties.json");
        Thread.sleep(2250);
        check(PartyPolitics.definition(GERMAN_INCUMBENT) == null, "partial source did not load");
        check(PartyPolitics.state(1) == original, "query replaced the native state object");
        check(PartyPolitics.incumbent(original) == GERMAN_SLOT && original.shares[GERMAN_SLOT] == 210,
                "query changed the authored incumbent or support");
        check(Arrays.equals(before, save(germany.civGameData)), "campaign political reads changed native save bytes");
        expect(preview(GERMANY), GERMAN_SLOT, GERMAN_INCUMBENT + "（政党名册缺少定义） 21.0%（执政）", 0x9da29fff);
        check(Arrays.equals(before, save(germany.civGameData)), "refreshing the party bookmark changed native save bytes");
        byte[] wire = save(germany.civGameData);
        try (ObjectInputStream input = new ObjectInputStream(new ByteArrayInputStream(wire))) {
            germany.civGameData = (Save_Civ_GameData) input.readObject();
        }
        check(PartyPolitics.state(1).incumbent.equals(GERMAN_INCUMBENT), "reopened with a different incumbent");
        java.nio.file.Files.delete(partyFile(root));
        Thread.sleep(2250);
        check(PartyPolitics.displayName(PartyPolitics.state(1), GERMAN_SLOT).equals("三月联盟·迪尔克森内阁"),
                "restoring the correct catalogue did not restore the label");
        System.out.println("PASS absent definition is displayed with its ID, while the real native save remains identical");
        int child = tags.indexOf(FRANCE) + 1;
        PartyPolitics.State source = PartyPolitics.state(1);
        PartyPolitics.State daughter = PartyPolitics.state(child);
        CivilConflictIdentity281.bind(CFG.game, 1, child, source, daughter);
        byte[] afterBind = save(daughter);
        check(PartyGovernment.focusTreeTag(child, FRANCE).equals("ger"), "explicit civil-conflict focus inheritance was lost");
        check(Arrays.equals(afterBind, save(daughter)), "query changed an explicit civil-conflict binding");
        System.out.println("PASS explicit civil-conflict focus inheritance survives read-only lookup");
    }

    private void bookmark(Path root) throws Exception {
        select(0, true);
        String stock = "三月联盟·迪尔克森内阁 21.0%（执政）";
        expect(preview(GERMANY), GERMAN_SLOT, stock, 0x005d95ff);
        expectPie(stock, 0x005d95ff, 0.21f);
        install(root, "renamed-parties.json");
        Thread.sleep(2250);
        expect(preview(GERMANY), GERMAN_SLOT, CUSTOM_NAME + " 21.0%（执政）", CUSTOM_COLOR);
        expectPie(CUSTOM_NAME + " 21.0%（执政）", CUSTOM_COLOR, 0.21f);
        PartyPolitics.State sameState = PartyPolitics.state(1);
        sameState.shares[GERMAN_SLOT] = 220;
        sameState.shares[3] = 260;
        expect(preview(GERMANY), GERMAN_SLOT, CUSTOM_NAME + " 22.0%（执政）", CUSTOM_COLOR);
        expectPie(CUSTOM_NAME + " 22.0%（执政）", CUSTOM_COLOR, 0.22f);
        java.nio.file.Files.delete(partyFile(root));
        System.out.println("PASS current bookmark refreshes for both catalog and in-place support changes");
    }

    private void texture(Path root) throws Exception {
        select(0, true);
        PartyPolitics.State state = PartyPolitics.state(1);
        Class<?> chart = Class.forName("age.of.civilizations2.jakowski.lukasz.PartyChart");
        Class<?> pie = Class.forName(chart.getName() + "$Pie");
        var constructor = pie.getDeclaredConstructor(int[].class, String[].class, Texture.class, Pixmap.class);
        constructor.setAccessible(true);
        var texture = chart.getDeclaredMethod("texture", SpriteBatch.class, state.getClass(), int[].class);
        texture.setAccessible(true);
        List cache = (List) field(chart, "pies").get(null);
        Field colors = field(pie, "colors399s6");
        DrawBatch batch = allocate(DrawBatch.class);
        DrawTexture old = allocate(DrawTexture.class);
        DrawPixels pixels = allocate(DrawPixels.class);
        Object cached = constructor.newInstance(state.shares, state.parties, old, pixels);
        int[] rgba = new int[state.parties.length];
        for (int i = 0; i < rgba.length; i++) rgba[i] = PartyPolitics.party(state, i).rgba;
        colors.set(cached, rgba);
        cache.add(cached);
        check(texture.invoke(null, batch, state, state.shares) == old && !old.disposed,
                "unchanged chart key should use the existing texture");
        install(root, "renamed-parties.json");
        Thread.sleep(2250);
        try {
            Object refreshed = texture.invoke(null, batch, state, state.shares);
            check(refreshed != old, "the original texture was returned with different colors");
        } catch (InvocationTargetException failure) {
            // ART in this fixture has no libgdx native bitmap allocator.
            if (!(failure.getCause() instanceof UnsatisfiedLinkError)) throw failure;
        }
        check(batch.flushed && old.disposed && pixels.disposed && !cache.contains(cached),
                "stale chart texture and pixels were not released safely");
        byte[] wire = save(CFG.game.getCiv(1).civGameData);
        check(wire.length > 0, "state ceased to be serializable");
        java.nio.file.Files.delete(partyFile(root));
        System.out.println("PASS campaign pie refuses new RGBA on an old texture and disposes stale resources");
    }

    private static final class DrawBatch extends SpriteBatch {
        boolean flushed;
        @Override public void flush() { flushed = true; }
    }

    private static final class DrawTexture extends Texture {
        boolean disposed;
        DrawTexture() { super(1, 1, Pixmap.Format.RGBA8888); }
        @Override public void dispose() { disposed = true; }
    }

    private static final class DrawPixels extends Pixmap {
        boolean disposed;
        DrawPixels() { super(1, 1, Pixmap.Format.RGBA8888); }
        @Override public void dispose() { disposed = true; }
    }

    public static void main(String[] args) throws Exception {
        Path root = Paths.get(args[0]);
        for (int index = 1; index < args.length; index++) {
            PartyProbe probe = new PartyProbe(root);
            switch (args[index]) {
                case "blank": probe.blank(); break;
                case "stored": probe.readOnly(root); break;
                case "bookmark": probe.bookmark(root); break;
                case "texture": probe.texture(root); break;
                default: throw new IllegalArgumentException("unknown test " + args[index]);
            }
        }
    }
}
