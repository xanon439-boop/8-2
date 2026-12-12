package age.of.civilizations2.jakowski.lukasz;

import age.of.civilizations2.jakowski.lukasz.CountryPanelAssets399s9.Asset;
import age.of.civilizations2.jakowski.lukasz.CountryPanelInput399s9.ScrollState;
import age.of.civilizations2.jakowski.lukasz.CountryPanelLayout399s9.Layout;
import age.of.civilizations2.jakowski.lukasz.CountryPanelLayout399s9.Rect;
import age.of.civilizations2.jakowski.lukasz.CountryPanelRenderer399s9.*;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.scenes.scene2d.utils.ScissorStack;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

public final class CountryPanelSuite399s9 {
    private static final int ACTIONS = 8;
    private static final float DP = 1.35f;
    private static int failures;

    public static void main(String[] args) {
        run("breakpoints and geometry", CountryPanelSuite399s9::geometry);
        run("player and foreign focus", CountryPanelSuite399s9::focus);
        run("player-only management actions", CountryPanelSuite399s9::playerOnlyActions);
        run("spirit reachability, clipping and overlap", CountryPanelSuite399s9::spirits);
        run("C/E wheel routing", CountryPanelSuite399s9::wheel);
        run("texture and MISS lifecycle", CountryPanelSuite399s9::assets);
        run("five renderer assets and ten missing-texture cases", CountryPanelSuite399s9::renderer);
        run("Chinese labels and defensive copy", CountryPanelSuite399s9::labels);
        run("invisible spirit slots do not consume input", CountryPanelSuite399s9::invisibleSpirits);
        if (failures != 0) throw new AssertionError(failures + " test groups failed");
    }

    private static void run(String name, Runnable test) {
        try {
            test.run();
            System.out.println("PASS " + name);
        } catch (AssertionError | RuntimeException failure) {
            failures++;
            System.out.println("FAIL " + name);
            failure.printStackTrace(System.out);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static Layout layout(int width, int count) {
        return CountryPanelLayout399s9.compute(7, 0, width, 1110, DP, count, ACTIONS);
    }

    private static void valid(Rect r) {
        check(Float.isFinite(r.x) && Float.isFinite(r.y) && Float.isFinite(r.width)
                && Float.isFinite(r.height) && r.width >= 0 && r.height >= 0, "invalid rectangle");
        check(r.bottom() <= 1110f, "rectangle exceeds bottom limit");
    }

    private static void geometry() {
        for (int w : new int[] {560, 679, 680, 847}) {
            Layout l = layout(w, 12);
            check(l.isWide == (w >= 680), "wrong breakpoint at " + w);
            check(l.panelTopY + l.panelHeight <= 1110, "panel exceeds bottom at " + w);
            check(l.focusStrip.height >= 48f * DP && l.focusStrip.width >= 48f * DP, "small focus");
            for (Field field : Layout.class.getFields()) {
                try {
                    if (field.getType() == Rect.class) valid((Rect) field.get(l));
                    if (field.getType() == float.class) check(Float.isFinite(field.getFloat(l)), field.getName());
                } catch (IllegalAccessException failure) {
                    throw new AssertionError(failure);
                }
            }
            for (int i = 0; i < 4; i++) valid(l.powerCell(i));
            for (int i = 0; i < ACTIONS; i++) {
                Rect r = l.managementAction(i, 0, 0);
                check(Float.isFinite(r.width) && Float.isFinite(r.height)
                        && r.width >= 48f * DP && r.height >= 48f * DP, "small button " + i);
                float offset = Math.max(0, Math.min(l.managementScrollMaxY, r.y - l.management.y));
                Rect hit = l.managementHit(i, 0, offset);
                valid(hit);
                check(hit.height + .0001f >= 48f * DP && hit.width >= 48f * DP, "small reachable button " + i);
            }
        }
    }

    private static final String[] POWER = {"人力", "工厂总数", "陆军人数", "可用船坞"};
    private static final String[] MANAGEMENT = {"外交行动", "附庸/傀儡", "领土管理", "离开阵营", "迁都"};

    private static Model model(boolean player, int count, FocusInfo focus) {
        SpiritItem[] spirits = new SpiritItem[count];
        ActionItem[] actions = new ActionItem[ACTIONS];
        PowerStat[] power = new PowerStat[POWER.length];
        for (int i = 0; i < count; i++) spirits[i] = new SpiritItem("Tooltip " + i, "Effect", "Fixture", 3, true, "Category");
        for (int i = 0; i < ACTIONS; i++) actions[i] = new ActionItem(MANAGEMENT[i % MANAGEMENT.length], "M", false, true);
        for (int i = 0; i < POWER.length; i++) power[i] = new PowerStat(POWER[i], "42", "P");
        return new Model(player, "Country", "Leader", "Region", "Cabinet", "Ideology",
                new PartySlice[] {new PartySlice("Party", 100, null)}, 65, 34, focus, spirits, power, actions, 1110);
    }

    private static final class Actions implements CountryPanelInput399s9.Actions {
        int focusCalls;
        int spirit = -1;
        public void openFocusTree() { focusCalls++; }
        public void onSpiritClick(int index) { spirit = index; }
        public void onDiplomacy() { throw new AssertionError("unexpected diplomacy"); }
        public void onManagementAction(int index) { throw new AssertionError("unexpected action"); }
    }

    private static float cx(Rect r) { return r.x + r.width / 2; }
    private static float cy(Rect r) { return r.y + r.height / 2; }

    private static void playerOnlyActions() {
        ActionItem diplomacy = new ActionItem("外交行动", null, false, true);
        Layout layout = CountryPanelLayout399s9.compute(7, 0, 680, 1110, DP, 0, 2);
        ScrollState state = new ScrollState();
        int[] calls = {0, 0};
        CountryPanelInput399s9.Actions actions = new CountryPanelInput399s9.Actions() {
            public void openFocusTree() { throw new AssertionError("unexpected focus"); }
            public void onSpiritClick(int index) { throw new AssertionError("unexpected spirit"); }
            public void onDiplomacy() { calls[0]++; }
            public void onManagementAction(int index) {
                check(index == 1, "wrong management action index");
                calls[1]++;
            }
        };
        Rect diplomacyHit = layout.managementHit(0, 0, 0);
        Rect restrictedHit = layout.managementHit(1, 0, 0);
        ActionItem capital = new ActionItem("迁都", null, false, true);
        ActionItem leaveFaction = new ActionItem("离开阵营", null, false, true);
        check(capital.playerOnly && leaveFaction.playerOnly, "four-argument constructor missed player-only labels");
        for (ActionItem item : new ActionItem[] {capital, leaveFaction,
                new ActionItem("领土管理·解除附属关系", null, false, true, false)}) {
            ActionItem[] items = {diplomacy, item};
            Model foreign = new Model(false, "Foreign", null, null, null, null,
                    null, 0, 0, null, null, null, items, 1110);
            Model player = new Model(true, "Player", null, null, null, null,
                    null, 0, 0, null, null, null, items, 1110);
            int previous = calls[1];
            check(!CountryPanelInput399s9.click(layout, foreign, state, cx(restrictedHit), cy(restrictedHit), actions)
                    && calls[1] == previous && calls[0] == 0, "foreign action triggered: " + item.label);
            check(CountryPanelInput399s9.click(layout, player, state, cx(restrictedHit), cy(restrictedHit), actions)
                    && calls[1] == previous + 1 && calls[0] == 0, "player action failed: " + item.label);
            check(CountryPanelInput399s9.click(layout, foreign, state, cx(diplomacyHit), cy(diplomacyHit), actions)
                    && calls[0] == 1 && calls[1] == previous + 1, "foreign diplomacy failed");
            calls[0] = 0;
        }
    }

    private static void focus() {
        Layout l = layout(680, 0);
        ScrollState state = new ScrollState();
        Actions actions = new Actions();
        for (FocusInfo info : new FocusInfo[] {null, new FocusInfo(true, "Research", .5f, "3 天")}) {
            check(!CountryPanelInput399s9.click(l, model(false, 0, info), state, cx(l.focusStrip), cy(l.focusStrip), actions),
                    "foreign focus consumed");
            check(CountryPanelInput399s9.click(l, model(true, 0, info), state, cx(l.focusStrip), cy(l.focusStrip), actions),
                    "player focus ignored");
        }
        check(actions.focusCalls == 2, "unexpected focus callback count");
    }

    private static void spirits() {
        String overlap = null;
        for (int width : new int[] {560, 679, 680, 847}) {
            for (int count : new int[] {0, 1, 5, 9, 12}) {
                Layout l = layout(width, count);
                Model model = model(true, count, null);
                Rect v = l.spiritViewport;
                boolean[] reached = new boolean[count];
                for (int step = 0; step <= 16; step++) {
                    ScrollState state = new ScrollState();
                    CountryPanelInput399s9.scroll(l, state, cx(v), cy(v), l.spiritScrollMaxY * step / 16);
                    check(CountryPanelInput399s9.updateHover(l, state, cx(v), v.bottom()) == -1, "hover escaped viewport");
                    Rect[] hits = new Rect[count];
                    for (int i = 0; i < count; i++) {
                        Rect h = hits[i] = l.spiritSlot(i, state.spiritScrollY).touch;
                        Rect visual = l.spiritSlot(i, state.spiritScrollY).visual;
                        valid(h);
                        valid(visual);
                        check(h.x >= v.x && h.x + h.width <= v.x + v.width
                                && h.y >= v.y && h.bottom() <= v.bottom(), "touch escaped viewport");
                        if (h.width > 0 && h.height > 0) {
                            Actions actions = new Actions();
                            check(CountryPanelInput399s9.updateHover(l, state, cx(h), cy(h)) == i, "wrong hover " + i);
                            check(CountryPanelInput399s9.click(l, model, state, cx(h), cy(h), actions)
                                    && actions.spirit == i, "unreachable click " + i);
                            reached[i] = true;
                        }
                        for (int j = 0; j < i; j++) {
                            Rect a = hits[j];
                            float x = Math.max(a.x, h.x);
                            float y = Math.max(a.y, h.y);
                            if (overlap == null && a.contains(x, y) && h.contains(x, y)) {
                                overlap = width + "px, " + count + " spirits, scroll=" + state.spiritScrollY
                                        + ", slots " + j + "/" + i + " both contain (" + x + ", " + y + ")";
                            }
                        }
                    }
                }
                for (int i = 0; i < count; i++) check(reached[i], "never reached slot " + i + " at width " + width);
            }
        }
        check(overlap == null, overlap);
    }

    private static void wheel() {
        Layout l = layout(560, 12);
        ScrollState state = new ScrollState();
        Rect c = l.spiritViewport;
        Rect e = l.management;
        check(l.spiritScrollMaxY > 0 && l.managementScrollMaxY > 0, "fixture must overflow both zones");
        check(CountryPanelInput399s9.scroll(l, state, cx(c), cy(c), 10000)
                && state.spiritScrollY == l.spiritScrollMaxY && state.managementScrollY == 0, "C leaked to E");
        check(CountryPanelInput399s9.scroll(l, state, cx(c), cy(c), 1)
                && state.managementScrollY == 0, "C at limit leaked to E");
        check(CountryPanelInput399s9.scroll(l, state, cx(e), cy(e), 10000)
                && state.managementScrollY == l.managementScrollMaxY
                && state.spiritScrollY == l.spiritScrollMaxY, "E did not route independently");
        check(!CountryPanelInput399s9.scroll(l, state, cx(c), cy(c), Float.NaN)
                && !CountryPanelInput399s9.scroll(l, state, -1, -1, 1), "invalid wheel consumed");
        check(CountryPanelInput399s9.scroll(l, state, cx(e), cy(e), -10000)
                && state.managementScrollY == 0, "E did not clamp at top");
        check(!CountryPanelInput399s9.scroll(layout(560, 1), new ScrollState(), cx(c), cy(c), 1),
                "nonoverflowing C consumed wheel");
    }

    private static void invisibleSpirits() {
        Layout layout = layout(680, 2);
        Model model = model(true, 2, null);
        model.spirits[0] = null;
        Rect missing = layout.spiritSlot(0, 0).touch;
        ScrollState state = new ScrollState();
        Actions actions = new Actions();
        boolean consumed = CountryPanelInput399s9.click(layout, model, state, cx(missing), cy(missing), actions);
        check(!consumed && actions.spirit == -1,
                "null spirit consumed click=" + consumed + ", callback index=" + actions.spirit);
    }

    private static void assets() {
        int[] loads = {0};
        Asset missing = Asset.SECTION_RULE;
        CountryPanelAssets399s9.setLoaderForTesting(path -> {
            loads[0]++;
            return path.endsWith(missing.file) ? null : new Texture(new FileHandle(path, true));
        });
        try {
            Texture first = CountryPanelAssets399s9.get(Asset.HEADER_PLATE);
            check(first != null && CountryPanelAssets399s9.get(Asset.HEADER_PLATE) == first, "cache identity");
            for (int i = 0; i < 2; i++) check(CountryPanelAssets399s9.get(missing) == null, "expected MISS");
            check(loads[0] == 2, "cache did not suppress repeat loads");
            CountryPanelAssets399s9.clear();
            CountryPanelAssets399s9.clear();
            check(first.disposals == 1, "clear not idempotent");
            Texture second = CountryPanelAssets399s9.get(Asset.HEADER_PLATE);
            check(second != first && CountryPanelAssets399s9.get(missing) == null && loads[0] == 4, "clear did not reload");
            CountryPanelAssets399s9.dispose();
            CountryPanelAssets399s9.dispose();
            check(second.disposals == 1, "dispose not idempotent");
            check(CountryPanelAssets399s9.get(Asset.HEADER_PLATE) != second
                    && CountryPanelAssets399s9.get(missing) == null && loads[0] == 6, "dispose did not reload");
        } finally {
            CountryPanelAssets399s9.setLoaderForTesting(null);
        }
    }

    private static List<String> render(Model model, Asset missing, boolean hover) {
        ScissorStack.events.clear();
        CountryPanelAssets399s9.clear();
        Gdx.files = path -> new FileHandle(path, (missing == null || !path.equals(CountryPanelAssets399s9.DIR + missing.file))
                && Files.isRegularFile(Paths.get("assets", path)));
        try {
            SpriteBatch batch = new SpriteBatch();
            ScrollState scroll = new ScrollState();
            scroll.hoveredSpiritIndex = hover ? 0 : -1;
            CountryPanelRenderer399s9.draw(batch, layout(560, model.spirits.length), model, scroll);
            for (Asset asset : Asset.values()) {
                check((CountryPanelAssets399s9.get(asset) != null) == (asset != missing), "load mismatch " + asset);
            }
            check(batch.getPackedColor() == .25f, "batch color leaked");
            check(ScissorStack.depth() == 0, "scissor leaked");
            return ScissorStack.events;
        } finally {
            Gdx.files = null;
            CountryPanelAssets399s9.dispose();
        }
    }

    private static final Asset[] RENDERED = {Asset.HEADER_PLATE, Asset.POLITICS_FRAME, Asset.FOCUS_STRIP,
            Asset.SECTION_RULE, Asset.SPIRIT_SLOT};

    private static void renderer() {
        Model model = model(true, 12, null);
        verifyRender(model, null);
        for (Asset asset : Asset.values()) verifyRender(model, asset);
    }

    private static void verifyRender(Model model, Asset missing) {
        List<String> events = render(model, missing, true);
        for (Asset asset : RENDERED) {
            check(events.contains("texture:" + CountryPanelAssets399s9.DIR + asset.file) == (asset != missing),
                    "texture draw mismatch for " + asset + " when missing " + missing);
        }
        Layout l = layout(560, 12);
        Rect target = missing == Asset.HEADER_PLATE ? l.header
                : missing == Asset.POLITICS_FRAME ? l.politics : missing == Asset.FOCUS_STRIP ? l.focusStrip
                : missing == Asset.SECTION_RULE ? l.spiritHeader : l.spiritSlot(0, 0).visual;
        if (missing != null && java.util.Arrays.asList(RENDERED).contains(missing)) {
            float y = missing == Asset.SECTION_RULE ? target.bottom() - 3 : target.y;
            float bottom = target.bottom();
            String fill = "rect:" + Math.round(target.x) + ":" + Math.round(y) + ":"
                    + (Math.round(target.x + target.width) - Math.round(target.x)) + ":"
                    + (Math.round(bottom) - Math.round(y));
            check(events.contains(fill), "fallback fill missing for " + missing);
        }
        int title = events.indexOf("text:0:Tooltip 0");
        int lastPop = events.lastIndexOf("pop");
        check(lastPop >= 0 && events.indexOf("pop") < lastPop && title > lastPop, "tooltip before C/E pops");
        check(title >= 2 && events.get(title - 1).startsWith("rect:")
                && events.get(title - 2).startsWith("rect:") && title - 2 > lastPop, "tooltip frame before pop");
    }

    private static void labels() {
        String[] copy = CountryPanelText399s9.requiredZhStrings();
        String[] original = CountryPanelText399s9.requiredZhStrings();
        copy[0] = null;
        check(Arrays.equals(original, CountryPanelText399s9.requiredZhStrings()), "copy leaks backing data");
        HashSet<String> registered = new HashSet<>(Arrays.asList(original));
        String[] required = {"国家信息", "领袖", "地区", "政治", "执政党", "意识形态", "政党支持率",
                "稳定度", "战争支持度", "国策", "当前国策", "未选择国策", "当前无进行中国策", "点击开启国策树",
                "民族精神", "暂无民族精神", "向下滑动", "国家管理", "来源", "天", "回合", "暂未生效"};
        check(registered.containsAll(Arrays.asList(required)) && registered.containsAll(Arrays.asList(POWER))
                && registered.containsAll(Arrays.asList(MANAGEMENT)), "required Chinese label missing");
        HashSet<Integer> glyphs = new HashSet<>();
        for (String label : original) label.codePoints().forEach(glyphs::add);
        HashSet<String> uncovered = new HashSet<>();
        for (Model model : new Model[] {model(true, 12, null), model(false, 0, null),
                model(true, 1, new FocusInfo(true, "Research", .5f, "3 天"))}) {
            for (String event : render(model, null, model.spirits.length > 0)) {
                if (!event.startsWith("text:")) continue;
                event.codePoints().filter(cp -> Character.UnicodeScript.of(cp) == Character.UnicodeScript.HAN
                        && !glyphs.contains(cp)).forEach(cp -> uncovered.add(new String(Character.toChars(cp))));
            }
        }
        check(uncovered.isEmpty(), "rendered Han characters missing from registry: " + uncovered);
    }
}
