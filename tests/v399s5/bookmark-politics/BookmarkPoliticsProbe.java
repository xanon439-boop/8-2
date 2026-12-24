package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import java.io.ObjectInputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

public final class BookmarkPoliticsProbe {
    private static final String GERMANY = "GER_保";
    private static final String FRANCE = "FRA_工";
    private static final String GERMAN_INCUMBENT = "kr_ger_social_conservative";
    private static final int GERMAN_SLOT = 6;
    private static final String CUSTOM_NAME = "作者自定义保守联盟";
    private static final int CUSTOM_COLOR = 0x1b82acff;

    private final Scenario_GameData original;
    private final Method prepare;
    private final Field lines;
    private final Field text;
    private final Field marker;

    private BookmarkPoliticsProbe(Path root) throws Exception {
        Gdx.files = (Files) Proxy.newProxyInstance(Files.class.getClassLoader(), new Class<?>[]{Files.class},
                (receiver, method, args) -> new FileHandle(root.resolve(method.getName()).resolve((String) args[0]).toFile()));
        CFG.game = allocate(Game.class);
        CFG.map = allocate(AoCMap.class);
        CFG.fontMain = new BitmapFont(new BitmapFont.BitmapFontData(), new TextureRegion(), false);
        CFG.TEXT_HEIGHT = 16;
        set(CFG.map, "sMAP_TAGS", List.of("Earth"));

        Game_Scenarios scenarios = allocate(Game_Scenarios.class);
        set(scenarios, "lScenarios_TagsList", List.of("kaissreich", "blank", "custom"));
        set(scenarios, "isInternal", List.of(true, true, false));
        set(scenarios, "lScenarios_Year", List.of(1936, 2000, 1936));
        set(scenarios, "lScenarios_Month", List.of(1, 1, 1));
        set(scenarios, "lScenarios_Day", List.of(1, 1, 1));
        set(CFG.game, "gameScenarios", scenarios);
        set(CFG.game, "lProvinces", new ArrayList<Province>());
        set(CFG.game, "iProvincesSize", 0);
        try (ObjectInputStream stream = new ObjectInputStream(java.nio.file.Files.newInputStream(
                root.resolve("internal/map/Earth/scenarios/kaissreich/kaissreich")))) {
            original = (Scenario_GameData) stream.readObject();
        }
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
        set(CFG.game, "scenarioID", row);
        List<Civilization> countries = new ArrayList<>();
        for (int id = 0; id <= original.lCivsTags.size(); id++) {
            Civilization civ = allocate(Civilization.class);
            String tag = id == 0 ? "" : original.lCivsTags.get(id - 1);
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

    private void applyOpening(String tag) {
        int slot = original.lCivsTags.indexOf(tag);
        PartyScenario.apply((ScenarioSetup.Data) original.initialCountrySetup.get(slot), CFG.game.getCiv(slot + 1));
    }

    private List<Row> preview(String tag) throws Exception {
        int id = original.lCivsTags.indexOf(tag) + 1;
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

    public static void main(String[] args) throws Exception {
        BookmarkPoliticsProbe probe = new BookmarkPoliticsProbe(Paths.get(args[0]));
        probe.select(0, true);
        List<Row> germany = probe.preview(GERMANY);
        check(germany.size() == 10, "unexpected Germany party row count");
        if (args[1].equals("baseline")) {
            String ruler = GERMAN_INCUMBENT + " 21.0%（执政）";
            int marker = 0x9da29fff;
            expect(germany, GERMAN_SLOT, ruler, marker);
            expectPie(ruler, marker, 0.21f);
            System.out.println("REPRO released standalone KR: raw party key and gray marker; authored incumbent is 21.0%");
            return;
        }
        String germanRuler = args[2] + " 21.0%（执政）";
        int germanColor = (int) Long.parseLong(args[3], 16);
        expect(germany, GERMAN_SLOT, germanRuler, germanColor);
        expectPie(germanRuler, germanColor, 0.21f);
        check(germany.get(3).text.endsWith("27.0%"), "27% party should not replace authored incumbent");
        List<Row> france = probe.preview(FRANCE);
        String frenchRuler = args[4] + " 25.0%（执政）";
        int frenchColor = (int) Long.parseLong(args[5], 16);
        expect(france, 1, frenchRuler, frenchColor);
        expectPie(frenchRuler, frenchColor, 0.25f);
        probe.select(1, false);
        for (Row row : probe.preview(GERMANY)) {
            check(!row.text.contains("kr_ger_") && !row.text.contains(args[2]) && !row.text.contains(CUSTOM_NAME),
                    "scenario without party declaration inherited the KR roster");
        }
        probe.select(2, true);
        String customRuler = CUSTOM_NAME + " 21.0%（执政）";
        expect(probe.preview(GERMANY), GERMAN_SLOT, customRuler, CUSTOM_COLOR);
        expectPie(customRuler, CUSTOM_COLOR, 0.21f);
        probe.select(0, true);
        expect(probe.preview(GERMANY), GERMAN_SLOT, germanRuler, germanColor);
        expectPie(germanRuler, germanColor, 0.21f);
        System.out.println("PASS KR Germany/France and German incumbent, empty scenario, author party name/color, restored KR");
    }
}
