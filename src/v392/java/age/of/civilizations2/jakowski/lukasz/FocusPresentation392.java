package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Texture$TextureFilter;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/** Localize the shipped presentation while keeping saved rewards and custom rules intact. */
final class FocusPresentation392 {
    private static final String CATALOG_PATH = "frontline/focus392/catalog.json";
    private static final String LEGACY_SUFFIX = "（旧项目）";
    private static final String ATLAS_PREFIX = "focus392/atlas";
    private static final int PAGE_COUNT = 30, CELLS_PER_SIDE = 8, CELL = 64, CACHE_LIMIT = 6;
    private static final Map<Integer, Texture> pages = new LinkedHashMap<>(CACHE_LIMIT, 0.75f, true);
    private static final boolean[] failedPages = new boolean[PAGE_COUNT];
    private static volatile Map<?, ?> catalog;
    private static volatile boolean clearPages;

    private FocusPresentation392() {}

    private static Map<?, ?> catalog() {
        Map<?, ?> current = catalog;
        if (current != null) return current;
        synchronized (FocusPresentation392.class) {
            if (catalog != null) return catalog;
            if (Gdx.files == null) return Collections.emptyMap();
            try {
                String json = FocusTrees.readGdxFile("internal", CATALOG_PATH);
                Object parsed = json == null ? null : FocusTrees.parseConfig(json);
                catalog = parsed instanceof Map ? (Map<?, ?>) parsed : Collections.emptyMap();
            } catch (RuntimeException ignored) {
                catalog = Collections.emptyMap();
            }
            return catalog;
        }
    }

    private static Map<?, ?> entry(String id) {
        Object value = catalog().get(id);
        return value instanceof Map ? (Map<?, ?>) value : Collections.emptyMap();
    }

    private static String text(Map<?, ?> entry, String key) {
        Object value = entry.get(key);
        return value instanceof String ? (String) value : null;
    }

    private static boolean matches(String a, String b) {
        return a == null ? b == null || b.isEmpty() : a.equals(b) || a.isEmpty() && b == null;
    }

    private static String show(String current, String oldValue, String newValue) {
        return newValue != null && (matches(current, oldValue) || matches(current, newValue))
                ? newValue : current;
    }

    private static String title(String current, Map<?, ?> entry, boolean stable) {
        if (current == null) return null;
        String oldName = text(entry, "oldName"), newName = text(entry, "name");
        if (oldName == null || oldName.isEmpty() || newName == null || newName.isEmpty()) return current;
        boolean legacy = current.endsWith(LEGACY_SUFFIX);
        String name = legacy ? current.substring(0, current.length() - LEGACY_SUFFIX.length()) : current;
        if (!name.equals(oldName) && !name.equals(newName)) return current;
        return (stable ? oldName : newName) + (legacy ? LEGACY_SUFFIX : "");
    }

    static void apply(FocusTrees$Node node) {
        Map<?, ?> data = entry(node.id);
        node.name = title(node.name, data, false);
        String image = text(data, "image");
        if (image != null && !image.isEmpty())
            node.image = show(node.image, text(data, "oldImage"), image);
        node.krGateText391 = show(node.krGateText391, text(data, "oldGate"), text(data, "gate"));
        if ("".equals(node.krGateText391)) node.krGateText391 = null;
    }

    static String receiptName(FocusTrees$Node node) {
        return title(node.name, entry(node.id), true);
    }

    static String displayName(FocusTrees$Node node) {
        return title(node.name, entry(node.id), false);
    }

    static void restoreTitle(FocusTrees$Node node) {
        node.name = displayName(node);
    }

    static String historyName(int civ, String id) {
        FocusTrees$Node node = FocusTrees.findNode(FocusTrees.treeFor(civ), id);
        if (node != null && node.name != null && !node.name.isEmpty()) return displayName(node);
        String name = text(entry(id), "name");
        return name == null || name.isEmpty() ? "未命名项目" : name;
    }

    static String rewardText(String label) {
        if (label == null) return "待核对的奖励";
        if (!label.startsWith("属性 ")) return label;
        try {
            return "属性：" + EventData.spec(label.substring(3)).label;
        } catch (IllegalArgumentException ignored) {
            return "属性调整";
        }
    }

    static String historyReward(int civ, String id, String key) {
        FocusTrees$Node node = FocusTrees.findNode(FocusTrees.treeFor(civ), id);
        return actionText(node, key);
    }

    static String actionText(FocusTrees$Node node, String key) {
        if (node == null || key == null) return "待核对的奖励";
        try {
            return rewardText(FocusRewards.rewardLabel(node, key));
        } catch (IllegalArgumentException | IndexOutOfBoundsException ignored) {
            return "待核对的奖励";
        }
    }

    static String politicalEffect(int points) {
        return "政治点数 " + (points > 0 ? "+" : "") + points;
    }

    static synchronized void reload() {
        catalog = null;
        clearPages = true;
    }

    static void dispose() {
        for (Texture texture : pages.values()) texture.dispose();
        pages.clear();
        Arrays.fill(failedPages, false);
        clearPages = false;
    }

    static boolean draw(SpriteBatch batch, String image, int x, int y, int size) {
        if (image == null || !image.startsWith(ATLAS_PREFIX)) return false;
        int start = ATLAS_PREFIX.length();
        if ((image.length() != start + 8 && image.length() != start + 9)
                || !image.regionMatches(start + 2, ".png#", 0, 5)) return false;
        int page = number(image, start, start + 2);
        int cell = number(image, start + 7, image.length());
        if (page < 0 || page >= PAGE_COUNT || cell < 0 || cell >= CELLS_PER_SIDE * CELLS_PER_SIDE
                || size <= 0 || Gdx.files == null) return false;
        if (clearPages) {
            batch.flush();
            dispose();
        }
        Texture texture = texture(batch, page, image.substring(0, start + 6));
        if (texture == null) return false;

        int sourceX = cell % CELLS_PER_SIDE * CELL;
        int sourceY = cell / CELLS_PER_SIDE * CELL;
        Color color = batch.getColor();
        float r = color.r, g = color.g, b = color.b, a = color.a;
        try {
            batch.setColor(1f, 1f, 1f, 1f);
            batch.draw(texture, x, -y - size, size, size, sourceX, sourceY, CELL, CELL, false, false);
        } finally {
            batch.setColor(r, g, b, a);
        }
        return true;
    }

    private static int number(String path, int start, int end) {
        int number = 0;
        for (int i = start; i < end; i++) {
            int digit = path.charAt(i) - '0';
            if (digit < 0 || digit > 9) return -1;
            number = number * 10 + digit;
        }
        return number;
    }

    private static Texture texture(SpriteBatch batch, int page, String image) {
        Texture cached = pages.get(page);
        if (cached != null || failedPages[page]) return cached;
        Texture loaded = null;
        try {
            FileHandle file = Gdx.files.internal("frontline/" + image);
            if (file.exists()) {
                loaded = new Texture(file);
                if (loaded.getWidth() == CELLS_PER_SIDE * CELL && loaded.getHeight() == CELLS_PER_SIDE * CELL) {
                    loaded.setFilter(Texture$TextureFilter.Linear, Texture$TextureFilter.Linear);
                    if (pages.size() == CACHE_LIMIT) {
                        batch.flush();
                        Iterator<Texture> values = pages.values().iterator();
                        Texture oldest = values.next();
                        values.remove();
                        oldest.dispose();
                    }
                    pages.put(page, loaded);
                    return loaded;
                }
            }
        } catch (RuntimeException ignored) {
            // The original draw path supplies a fallback when the atlas cannot be loaded.
        }
        if (loaded != null) loaded.dispose();
        failedPages[page] = true;
        return null;
    }
}
