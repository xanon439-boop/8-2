package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Texture;
import java.util.HashMap;

/**
 * v399s7：民族精神图标的查找、缓存与“首字方块”素材。只读，不碰任何存档字段；所有状态都是本类的静态变量。
 *
 * 查找顺序（结果按精神缓存，之后每帧不再访问文件系统）：
 *  1. assets/UI/national_spirits/<sIconName>；sIconName 没有扩展名时再试加 ".png"；再试 <sTag>.png；
 *  2. 现有 Hoi4Hud.uiIcon(sIconName)（UI/<档>/icons/ 下，名字没有扩展名时再试加 ".png"）；
 *  3. 都找不到返回 null，由 SpiritTile400s7 画“首字方块”（不再回退 default.png 或 goldenage）。
 */
final class SpiritIcons400s7 {
    private SpiritIcons400s7() {}

    /** 图标目录（assets 内路径，经 DefaultAndroidFiles 读取）。 */
    static final String DIR = "UI/national_spirits/";

    /** 读取入口；测试替换它来模拟“哪些文件存在”。返回 Image 或 null。 */
    interface Loader {
        /** 按 assets 内路径读取一张图，不存在返回 null。 */
        Object national(String path);

        /** 等同 Hoi4Hud.uiIcon(name)，不是 Image 或不存在返回 null。 */
        Object ui(String name);
    }

    static final class Real implements Loader {
        @Override
        public Object national(String path) {
            try {
                if (Gdx.files == null) return null;
                FileHandle file = Gdx.files.internal(path);
                if (file == null || !file.exists()) return null;
                String canonicalPath = canonicalAssetPath(file.path());
                synchronized (CACHE) {
                    OwnedIcon cached = OWNED.get(canonicalPath);
                    if (cached != null) return cached.image;

                    Texture texture = new Texture(file);
                    try {
                        OwnedIcon icon = new OwnedIcon(texture, new Image(texture));
                        OWNED.put(canonicalPath, icon);
                        return icon.image;
                    } catch (Throwable ignored) {
                        dispose(texture);
                        return null;
                    }
                }
            } catch (Throwable ignored) {
                return null;
            }
        }

        @Override
        public Object ui(String name) {
            try {
                Object icon = Hoi4Hud.uiIcon(name);
                return icon instanceof Image ? icon : null;
            } catch (Throwable ignored) {
                return null;
            }
        }
    }

    static Loader loader = new Real();

    private static final Object MISS = new Object();
    private static final HashMap<String, Object> CACHE = new HashMap<String, Object>();
    private static final HashMap<String, Object> BADGES = new HashMap<String, Object>();

    private static final HashMap<String, OwnedIcon> OWNED = new HashMap<String, OwnedIcon>();

    private static final class OwnedIcon {
        final Texture texture;
        final Image image;

        OwnedIcon(Texture texture, Image image) {
            this.texture = texture;
            this.image = image;
        }
    }

    private static String canonicalAssetPath(String path) {
        StringBuilder canonical = new StringBuilder(path.length());
        for (String segment : path.split("/")) {
            if (segment.isEmpty() || ".".equals(segment)) continue;
            if ("..".equals(segment)) {
                canonical.setLength(Math.max(0, canonical.lastIndexOf("/")));
                continue;
            }
            if (canonical.length() > 0) canonical.append('/');
            canonical.append(segment);
        }
        return canonical.toString();
    }

    private static void dispose(Texture texture) {
        try {
            texture.dispose();
        } catch (Throwable ignored) {
        }
    }

    static void clear() {
        synchronized (CACHE) {
            CACHE.clear();
            BADGES.clear();
            for (OwnedIcon icon : OWNED.values()) dispose(icon.texture);
            OWNED.clear();
        }
    }

    // ------------------------------------------------------------------ 文本小工具

    static String nz(String s) {
        return s == null ? "" : s;
    }

    static String trim(String s) {
        return nz(s).trim();
    }

    private static boolean hasExt(String name) {
        int dot = name.lastIndexOf('.');
        return dot > 0 && dot < name.length() - 1 && name.indexOf('/', dot) < 0;
    }

    /** 只允许相对路径，不接受 ".." 与反斜杠。 */
    private static boolean safe(String name) {
        return !name.isEmpty() && !name.startsWith("/") && !name.contains("..") && name.indexOf('\\') < 0;
    }

    static String key(CivBonus_GameData b) {
        return trim(b.sTag) + "\u0001" + trim(b.sIconName);
    }

    // ------------------------------------------------------------------ 图标

    /** 找到的图标（Image）或 null（用首字方块）。按精神缓存。 */
    static Object resolve(CivBonus_GameData b) {
        if (b == null) return null;
        String key = key(b);
        synchronized (CACHE) {
            Object hit = CACHE.get(key);
            if (hit != null) return hit == MISS ? null : hit;
            Object found = lookup(b);
            CACHE.put(key, found == null ? MISS : found);
            return found;
        }
    }

    private static Object lookup(CivBonus_GameData b) {
        String name = trim(b.sIconName);
        String tag = trim(b.sTag);
        boolean plain = safe(name);
        if (plain) {
            Object icon = loader.national(DIR + name);
            if (icon == null && !hasExt(name)) icon = loader.national(DIR + name + ".png");
            if (icon != null) return icon;
        }
        if (safe(tag)) {
            Object icon = loader.national(DIR + tag + ".png");
            if (icon != null) return icon;
        }
        if (plain) {
            Object icon = loader.ui(name);
            if (icon == null && !hasExt(name)) icon = loader.ui(name + ".png");
            if (icon != null) return icon;
        }
        return null;
    }

    /** 供 SpiritMenu382.icon 使用：找不到返回 null（SpiritIcon.image 为 null 时画首字方块）。 */
    static Image icon(CivBonus_GameData b) {
        Object icon = resolve(b);
        return icon instanceof Image ? (Image) icon : null;
    }

    // ------------------------------------------------------------------ 首字方块

    /** 8 种低饱和深色底（r, g, b）。 */
    static final float[][] BASE = {
        {0.20f, 0.26f, 0.30f}, {0.27f, 0.22f, 0.30f}, {0.30f, 0.25f, 0.20f}, {0.22f, 0.30f, 0.24f},
        {0.31f, 0.22f, 0.22f}, {0.22f, 0.24f, 0.32f}, {0.29f, 0.28f, 0.18f}, {0.20f, 0.28f, 0.28f},
    };

    /** 底色序号 0..7，按 sTag 哈希（没有 sTag 时按名称、图标名）。 */
    static int baseIndex(CivBonus_GameData b) {
        String seed = trim(b.sTag);
        if (seed.isEmpty()) seed = trim(b.sName);
        if (seed.isEmpty()) seed = trim(b.sIconName);
        return (seed.hashCode() & 0x7fffffff) % BASE.length;
    }

    /** 精神名第一个字（按码点取，名字为空用“民”）。 */
    static String letter(CivBonus_GameData b) {
        String name = trim(b.sName);
        if (name.isEmpty()) return "民";
        return name.substring(0, name.offsetByCodePoints(0, 1));
    }

    /** 主要修饰类别对应的 UI/H/icons 小图名；没有任何修饰返回 null。 */
    static String category(CivBonus_GameData b) {
        float[] score = new float[7];
        score[0] = abs(b.fModifier_EconomyGrowth) + abs(b.fModifier_IncomeTaxation) + abs(b.fModifier_IncomeProduction)
                + abs(b.systemConsumerGoods) + abs(b.systemFactorySpeed) + abs(b.systemExportShare);
        score[1] = abs(b.fModifier_AttackBonus) + abs(b.fModifier_DefenseBonus) + abs(b.fModifier_MovementPoints)
                + abs(b.fModifier_MilitaryUpkeep) + abs(b.systemMilitaryOutput) + abs(b.systemTrainingSpeed)
                + abs(b.systemCapitulationLimit);
        score[2] = abs(b.fModifier_Research);
        score[3] = abs(b.fModifier_PopGrowth);
        score[4] = abs(b.systemSupplyUse);
        score[5] = abs(b.systemWarSupport);
        score[6] = abs(b.systemStability);
        int best = -1;
        for (int i = 0; i < score.length; i++) {
            if (score[i] > 0f && (best < 0 || score[i] > score[best])) best = i;
        }
        return best < 0 ? null : CATEGORIES[best];
    }

    static final String[] CATEGORIES = {
        "economy.png", "military.png", "research.png", "population_growth.png", "supply.png", "war_support.png",
        "happiness.png",
    };

    private static float abs(float v) {
        return v != v || Float.isInfinite(v) ? 0f : Math.abs(v);
    }

    /** 类别角标 Image，找不到返回 null；按名缓存。 */
    static Image badge(String name) {
        if (name == null) return null;
        Object icon;
        synchronized (CACHE) {
            icon = BADGES.get(name);
            if (icon == null) {
                Object found = loader.ui(name);
                icon = found == null ? MISS : found;
                BADGES.put(name, icon);
            }
        }
        return icon instanceof Image ? (Image) icon : null;
    }
}
